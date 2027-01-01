/*
 * Copyright (c) 2026 the gmagick4j authors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package dev.sokwelabs.gmagick4j.client;

import org.jspecify.annotations.Nullable;

import java.io.BufferedInputStream;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.SequenceInputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Modern Java 25 GraphicsMagick client combining:
 * <ul>
 *   <li>A zero-dependency RSS-aware bulkhead pool (separate fast lane for {@code identify} and slow lane for
 *       transforms)</li>
 *   <li>Single-decode multi-output {@link GMPipeline} execution</li>
 *   <li>Streaming pipe execution for {@code byte[]} and {@link InputStream}/{@link OutputStream}, with a temporary
 *       input file only for HEIF and AVIF</li>
 *   <li>Pure-Java magic-byte input sniffing ({@link ImageSniffer}) and automatic JPEG shrink-on-load hints</li>
 *   <li>Immutable reusable {@link GMRecipe} values, typed {@link ImageMetadata}, and sealed {@link GMResult}</li>
 * </ul>
 */
public final class GMClient implements AutoCloseable {

    private static final String SPOOL_PREFIX = "gmagick4j-";
    private static final String READ_TIMEOUT_MESSAGE = "Reading the image stream timed out after ";
    private static final int MAX_VERSION_BYTES = 4096;
    private static final long VERSION_TIMEOUT_SECONDS = 10L;
    private static final Pattern VERSION_LINE_PATTERN = Pattern.compile("^GraphicsMagick\\s+(\\S+)");
    private static final int SAFE_MODE_CUTOFF_MAJOR = 1;
    private static final int SAFE_MODE_CUTOFF_MINOR = 3;
    private static final int SAFE_MODE_CUTOFF_PATCH = 22;
    private static final int PATCH_GROUP = 3;
    private static final Pattern SEMVER_PATTERN = Pattern.compile("^(\\d+)(?:\\.(\\d+))?(?:\\.(\\d+))?.*$");

    private final GMClientConfig config;
    private final String effectiveGmPath;
    private final String version;
    private final BulkheadPool fastLane;
    private final BulkheadPool slowLane;
    private final StreamingExecutor streaming;
    private final ClientExecutionListener executionListener;

    private GMClient(GMClientConfig config, String effectiveGmPath, String version, boolean safeMode) {
        this.config = config;
        this.effectiveGmPath = effectiveGmPath;
        this.version = version;
        this.executionListener = config.executionListener();
        BulkheadPool.WorkerFactory factory = () ->
                BatchWorker.start(effectiveGmPath, safeMode, config.environment(), config.maxOutputChars());
        this.fastLane = new BulkheadPool(
                factory, config, config.fastLaneWorkers(), ProcessRssReader.SYSTEM, System::nanoTime);
        this.slowLane = new BulkheadPool(
                factory, config, config.slowLaneWorkers(), ProcessRssReader.SYSTEM, System::nanoTime);
        this.streaming = new StreamingExecutor(
                effectiveGmPath, config.environment(), config.maxStreamingOutputBytes());
    }

    /**
     * Creates a {@link GMClient} with default configuration.
     *
     * @return a new {@link GMClient}
     */
    public static GMClient create() {
        return create(GMClientConfig.defaults());
    }

    /**
     * Creates a {@link GMClient} with the given configuration, verifying the GraphicsMagick executable and version.
     *
     * @param config
     *            client configuration
     * @return a new {@link GMClient}
     * @throws IllegalStateException
     *             if GraphicsMagick cannot be executed or its version cannot be parsed
     */
    public static GMClient create(GMClientConfig config) {
        Objects.requireNonNull(config, "config");
        DetectedGm detected = detectGraphicsMagick(config);
        return new GMClient(config, detected.path(), detected.version(), detected.safeMode());
    }

    /**
     * Locates the GraphicsMagick ({@code gm}) executable without spawning a subprocess.
     *
     * @return the resolved executable path, or {@link Optional#empty()} if not found
     */
    public static Optional<Path> findExecutable() {
        return ExecutableLocator.findExecutable(List.of());
    }

    /**
     * Locates the GraphicsMagick ({@code gm}) executable without spawning a subprocess, checking
     * {@code extraCandidates} first before falling back to {@code PATH} and standard Unix directories.
     *
     * @param extraCandidates
     *            additional candidate paths, directories, or executable names
     * @return the resolved executable path, or {@link Optional#empty()} if not found
     */
    public static Optional<Path> findExecutable(String... extraCandidates) {
        Objects.requireNonNull(extraCandidates, "extraCandidates");
        return ExecutableLocator.findExecutable(Arrays.asList(extraCandidates));
    }

    /**
     * Locates the GraphicsMagick ({@code gm}) executable without spawning a subprocess, checking
     * {@code extraCandidates} first before falling back to {@code PATH} and standard Unix directories.
     *
     * @param extraCandidates
     *            additional candidate paths, directories, or executable names
     * @return the resolved executable path, or {@link Optional#empty()} if not found
     */
    public static Optional<Path> findExecutable(List<String> extraCandidates) {
        return ExecutableLocator.findExecutable(extraCandidates);
    }

    /**
     * Starts a fluent single-decode multi-output pipeline bound to this client so callers can finish with
     * {@link GMPipeline.Builder#execute()}.
     *
     * @param source
     *            source image path
     * @return a client-bound pipeline builder
     */
    public GMPipeline.Builder pipeline(Path source) {
        return GMPipeline.forClient(this, source);
    }

    /**
     * Returns the detected GraphicsMagick version string (for example {@code "1.3.49"}).
     *
     * @return version string
     */
    public String graphicsMagickVersion() {
        return version;
    }

    /**
     * Returns the resolved GraphicsMagick executable path.
     *
     * @return executable path
     */
    public String executablePath() {
        return effectiveGmPath;
    }

    /**
     * Checks whether the fast-lane worker pool can respond to a lightweight {@code ping}.
     *
     * @return {@code true} if healthy
     */
    public boolean isHealthy() {
        return fastLane.isHealthy(config.fastLaneTimeout());
    }

    /**
     * Returns a snapshot of operational metrics across both bulkhead lanes and streaming executions.
     *
     * @return current {@link ClientStats}
     */
    public ClientStats stats() {
        return new ClientStats(
                fastLane.activeCount(),
                fastLane.idleCount(),
                slowLane.activeCount(),
                slowLane.idleCount(),
                fastLane.createdCount() + slowLane.createdCount(),
                fastLane.retiredForRss() + slowLane.retiredForRss(),
                fastLane.retiredForUseCount() + slowLane.retiredForUseCount(),
                fastLane.retiredForLifetime() + slowLane.retiredForLifetime(),
                fastLane.destroyedOnError() + slowLane.destroyedOnError(),
                streaming.executionCount());
    }

    /**
     * Identifies an image file using the fast-lane bulkhead pool (and optional magic-byte sniffing).
     *
     * @param path
     *            image file path
     * @return typed {@link ImageMetadata} wrapped in {@link GMResult}
     */
    public GMResult<ImageMetadata> identify(Path path) {
        Objects.requireNonNull(path, "path");
        return observe(ClientExecutionListener.Lane.FAST, "identify", () -> {
            ImageFormat sniffed = ImageFormat.UNKNOWN;
            if (config.sniffInputs()) {
                try {
                    sniffed = ImageSniffer.sniff(path);
                } catch (IOException e) {
                    return new GMResult.InvalidImage<>("Unable to read image file: " + path, e);
                }
                if (!sniffed.isSafeRaster()) {
                    return new GMResult.InvalidImage<>(
                            "Rejected unsupported or unsafe image format: " + sniffed, null);
                }
            }
            String inputArg = GMRecipe.formatInputArg(sniffed, path.toString(), false);
            List<String> cmd = List.of("identify", "-ping", "-format", ImageMetadata.IDENTIFY_FORMAT, inputArg);
            return parseMetadata(fastLane.execute(cmd, config.fastLaneTimeout()));
        });
    }

    /**
     * Identifies an in-memory image using streaming pipes (HEIF and AVIF input goes through a temporary file).
     *
     * @param input
     *            raw image bytes
     * @return typed {@link ImageMetadata} wrapped in {@link GMResult}
     */
    public GMResult<ImageMetadata> identify(byte[] input) {
        Objects.requireNonNull(input, "input");
        return identify(new ByteArrayInputStream(input));
    }

    /**
     * Identifies a streamed image using pipes after sniffing the first
     * {@link ImageSniffer#HEADER_BYTES} bytes.
     *
     * @param input
     *            image input stream (caller retains close responsibility)
     * @return typed {@link ImageMetadata} wrapped in {@link GMResult}
     */
    public GMResult<ImageMetadata> identify(InputStream input) {
        Objects.requireNonNull(input, "input");
        return observe(ClientExecutionListener.Lane.STREAMING, "identify", () -> {
            SniffedStream sniffed;
            try {
                sniffed = sniffAndReplay(input);
            } catch (IOException e) {
                return new GMResult.InvalidImage<>("Unable to read image stream", e);
            }
            if (config.sniffInputs() && !sniffed.format().isSafeRaster()) {
                return new GMResult.InvalidImage<>(
                        "Rejected unsupported or unsafe image format: " + sniffed.format(), null);
            }
            GMResult<byte[]> raw = withSource(sniffed, config.fastLaneTimeout(), (source, stdin, timeout) ->
                    streaming.executeToBytes(
                            List.of("identify", "-ping", "-format", ImageMetadata.IDENTIFY_FORMAT,
                                    GMRecipe.formatInputArg(sniffed.format(), source, false)),
                            stdin, timeout));
            return parseMetadata(switch (raw) {
                case GMResult.Ok<byte[]>(byte[] bytes) -> new GMResult.Ok<>(new String(bytes, StandardCharsets.UTF_8));
                case GMResult.InvalidImage<byte[]>(String m, Throwable c) -> new GMResult.InvalidImage<>(m, c);
                case GMResult.TimedOut<byte[]>(Duration t, String m) -> new GMResult.TimedOut<>(t, m);
                case GMResult.ResourceLimitExceeded<byte[]>(String m) -> new GMResult.ResourceLimitExceeded<>(m);
                case GMResult.Failed<byte[]>(String m, Throwable c) -> new GMResult.Failed<>(m, c);
            });
        });
    }

    /**
     * Transforms a file using an immutable {@link GMRecipe} on the slow-lane bulkhead pool.
     *
     * @param input
     *            source image file
     * @param output
     *            destination image file
     * @param recipe
     *            immutable transformation recipe
     * @return destination path wrapped in {@link GMResult}
     */
    public GMResult<Path> transform(Path input, Path output, GMRecipe recipe) {
        Objects.requireNonNull(input, "input");
        Objects.requireNonNull(output, "output");
        Objects.requireNonNull(recipe, "recipe");
        return observe(ClientExecutionListener.Lane.SLOW, "transform", () -> {
            ImageFormat sniffed = ImageFormat.UNKNOWN;
            boolean useShrinkHint = true;
            if (config.sniffInputs()) {
                try {
                    sniffed = ImageSniffer.sniff(input);
                    useShrinkHint = canShrink(recipe.shrinkHint(sniffed), input);
                } catch (IOException e) {
                    return new GMResult.InvalidImage<>("Unable to read image file: " + input, e);
                }
                if (!sniffed.isSafeRaster()) {
                    return new GMResult.InvalidImage<>(
                            "Rejected unsupported or unsafe image format: " + sniffed, null);
                }
            }
            List<String> cmd = buildRecipeCommand(
                    sniffed,
                    GMRecipe.formatInputArg(sniffed, input.toString(), recipe.singleFrameOnly()),
                    GMRecipe.formatOutputArg(recipe.outputFormat().orElse(null), output.toString()),
                    recipe,
                    useShrinkHint);
            Duration timeout = recipe.timeout().orElse(config.slowLaneTimeout());
            return mapOk(slowLane.execute(cmd, timeout), output);
        });
    }

    /**
     * Transforms an in-memory image using streaming pipes (HEIF and AVIF input goes through a temporary file).
     *
     * @param input
     *            source image bytes
     * @param recipe
     *            immutable transformation recipe
     * @return transformed image bytes wrapped in {@link GMResult}
     */
    public GMResult<byte[]> transform(byte[] input, GMRecipe recipe) {
        Objects.requireNonNull(input, "input");
        Objects.requireNonNull(recipe, "recipe");
        return observe(ClientExecutionListener.Lane.STREAMING, "transform", () -> {
            SniffedStream sniffed;
            try {
                sniffed = sniffAndReplay(new ByteArrayInputStream(input));
            } catch (IOException e) {
                return new GMResult.InvalidImage<>("Unable to read image bytes", e);
            }
            if (config.sniffInputs() && !sniffed.format().isSafeRaster()) {
                return new GMResult.InvalidImage<>(
                        "Rejected unsupported or unsafe image format: " + sniffed.format(), null);
            }
            ImageFormat outFormat = recipe.outputFormat()
                    .orElse(sniffed.format().isSafeRaster() ? sniffed.format() : null);
            if (outFormat == null) {
                return new GMResult.InvalidImage<>("Unable to determine output format for streaming transform", null);
            }
            return transformStream(sniffed, outFormat, recipe, streaming::executeToBytes);
        });
    }

    /**
     * Transforms a streamed image directly to an output stream using pipes (HEIF and AVIF input goes through a
     * temporary file).
     *
     * @param input
     *            source image stream (caller retains close responsibility)
     * @param output
     *            destination output stream (caller retains close responsibility)
     * @param recipe
     *            immutable transformation recipe
     * @return number of bytes written wrapped in {@link GMResult}
     */
    public GMResult<Long> transform(InputStream input, OutputStream output, GMRecipe recipe) {
        Objects.requireNonNull(input, "input");
        Objects.requireNonNull(output, "output");
        Objects.requireNonNull(recipe, "recipe");
        return observe(ClientExecutionListener.Lane.STREAMING, "transform", () -> {
            SniffedStream sniffed;
            try {
                sniffed = sniffAndReplay(input);
            } catch (IOException e) {
                return new GMResult.InvalidImage<>("Unable to read image stream", e);
            }
            if (config.sniffInputs() && !sniffed.format().isSafeRaster()) {
                return new GMResult.InvalidImage<>(
                        "Rejected unsupported or unsafe image format: " + sniffed.format(), null);
            }
            ImageFormat outFormat = recipe.outputFormat()
                    .orElse(sniffed.format().isSafeRaster() ? sniffed.format() : null);
            if (outFormat == null) {
                return new GMResult.InvalidImage<>("Unable to determine output format for streaming transform", null);
            }
            return transformStream(sniffed, outFormat, recipe, (command, stdin, timeout) ->
                    streaming.executeToStream(command, stdin, output, timeout));
        });
    }

    /**
     * Executes a single-decode multi-output {@link GMPipeline} on the slow-lane bulkhead pool.
     *
     * @param pipeline
     *            pipeline to execute
     * @return list of output paths wrapped in {@link GMResult}
     */
    public GMResult<List<Path>> execute(GMPipeline pipeline) {
        Objects.requireNonNull(pipeline, "pipeline");
        return observe(ClientExecutionListener.Lane.SLOW, "pipeline", () -> {
            ImageFormat sniffed = ImageFormat.UNKNOWN;
            boolean useShrinkHint = true;
            if (config.sniffInputs()) {
                try {
                    sniffed = ImageSniffer.sniff(pipeline.source());
                    useShrinkHint = canShrink(pipeline.shrinkHint(sniffed), pipeline.source());
                } catch (IOException e) {
                    return new GMResult.InvalidImage<>("Unable to read image file: " + pipeline.source(), e);
                }
                if (!sniffed.isSafeRaster()) {
                    return new GMResult.InvalidImage<>(
                            "Rejected unsupported or unsafe image format: " + sniffed, null);
                }
            }
            List<String> cmd = pipeline.toCommandList(sniffed, useShrinkHint);
            Duration timeout = pipeline.timeout().orElse(config.slowLaneTimeout());
            return mapOk(slowLane.execute(cmd, timeout), pipeline.outputs());
        });
    }

    /**
     * Executes a raw command on the fast-lane bulkhead pool.
     *
     * @param command
     *            command and arguments
     * @param timeout
     *            per-command timeout
     * @return command stdout wrapped in {@link GMResult}
     */
    public GMResult<String> executeFast(List<String> command, Duration timeout) {
        String op = command.isEmpty() ? "" : command.getFirst();
        return observe(ClientExecutionListener.Lane.FAST, op, () -> fastLane.execute(command, timeout));
    }

    /**
     * Executes a raw command on the slow-lane bulkhead pool.
     *
     * @param command
     *            command and arguments
     * @param timeout
     *            per-command timeout
     * @return command stdout wrapped in {@link GMResult}
     */
    public GMResult<String> executeSlow(List<String> command, Duration timeout) {
        String op = command.isEmpty() ? "" : command.getFirst();
        return observe(ClientExecutionListener.Lane.SLOW, op, () -> slowLane.execute(command, timeout));
    }

    private <T> GMResult<T> observe(
            ClientExecutionListener.Lane lane,
            String operation,
            Supplier<GMResult<T>> action) {
        if (ClientExecutionListener.NOOP.equals(executionListener)) {
            return action.get();
        }
        long start = System.nanoTime();
        GMResult<T> result = action.get();
        Duration elapsed = Duration.ofNanos(System.nanoTime() - start);
        try {
            executionListener.onExecution(
                    new ClientExecutionListener.ExecutionEvent(lane, operation, elapsed, result));
        } catch (RuntimeException e) {
            System.getLogger(GMClient.class.getName())
                    .log(System.Logger.Level.DEBUG, "ClientExecutionListener threw an exception", e);
        }
        return result;
    }

    /**
     * Closes both bulkhead pools and terminates all worker processes.
     */
    @Override
    public void close() {
        fastLane.close();
        slowLane.close();
    }

    private static List<String> buildStreamCommand(
            ImageFormat inputFormat,
            String source,
            ImageFormat outputFormat,
            GMRecipe recipe,
            boolean useShrinkHint) {
        return buildRecipeCommand(
                inputFormat,
                GMRecipe.formatInputArg(inputFormat, source, recipe.singleFrameOnly()),
                GMRecipe.formatOutputArg(outputFormat, "-"),
                recipe,
                useShrinkHint);
    }

    private static List<String> buildRecipeCommand(
            ImageFormat inputFormat,
            String inputArg,
            String outputArg,
            GMRecipe recipe,
            boolean useShrinkHint) {
        List<String> cmd = new ArrayList<>();
        cmd.add("convert");
        if (useShrinkHint || recipe.shrinkHint(inputFormat).isEmpty()) {
            recipe.resolveSizeHint(inputFormat).ifPresent(hint -> {
                cmd.add("-size");
                cmd.add(hint);
            });
        }
        cmd.add(inputArg);
        cmd.addAll(GMRecipe.inputNormalization(inputFormat));
        cmd.addAll(recipe.operations());
        cmd.add(outputArg);
        return List.copyOf(cmd);
    }

    private static GMResult<ImageMetadata> parseMetadata(GMResult<String> raw) {
        return switch (raw) {
            case GMResult.Ok<String>(String output) -> {
                try {
                    yield new GMResult.Ok<>(ImageMetadata.parse(output));
                } catch (IllegalArgumentException e) {
                    yield new GMResult.InvalidImage<>("Could not parse image metadata: " + output, e);
                }
            }
            case GMResult.InvalidImage<String>(String m, Throwable c) -> new GMResult.InvalidImage<>(m, c);
            case GMResult.TimedOut<String>(Duration t, String m) -> new GMResult.TimedOut<>(t, m);
            case GMResult.ResourceLimitExceeded<String>(String m) -> new GMResult.ResourceLimitExceeded<>(m);
            case GMResult.Failed<String>(String m, Throwable c) -> new GMResult.Failed<>(m, c);
        };
    }

    private static <T> GMResult<T> mapOk(GMResult<String> raw, T value) {
        return switch (raw) {
            case GMResult.Ok<String> ignored -> new GMResult.Ok<>(value);
            case GMResult.InvalidImage<String>(String m, Throwable c) -> new GMResult.InvalidImage<>(m, c);
            case GMResult.TimedOut<String>(Duration t, String m) -> new GMResult.TimedOut<>(t, m);
            case GMResult.ResourceLimitExceeded<String>(String m) -> new GMResult.ResourceLimitExceeded<>(m);
            case GMResult.Failed<String>(String m, Throwable c) -> new GMResult.Failed<>(m, c);
        };
    }

    private record SniffedStream(ImageFormat format, InputStream replay) {
    }

    @FunctionalInterface
    private interface SourceAction<T> {
        GMResult<T> run(String source, InputStream stdin, Duration timeout);
    }

    @FunctionalInterface
    private interface StreamAction<T> {
        GMResult<T> run(List<String> command, InputStream stdin, Duration timeout);
    }

    @FunctionalInterface
    private interface ReadAction {
        void run() throws IOException;
    }

    /**
     * Runs {@code action} with standard input as its source, or with a temporary file for a HEIF container, which some
     * versions of GraphicsMagick cannot read from standard input. The copy to the file counts in {@code timeout}.
     */
    private <T> GMResult<T> withSource(SniffedStream sniffed, Duration timeout, SourceAction<T> action) {
        if (!sniffed.format().isHeifContainer()) {
            return action.run("-", sniffed.replay(), timeout);
        }
        long start = System.nanoTime();
        Path file;
        try {
            file = createSpoolFile();
        } catch (IOException e) {
            return new GMResult.Failed<>("Unable to create a temporary file for the image", e);
        }
        try {
            Optional<GMResult<T>> failure = spool(sniffed.replay(), file, timeout);
            if (failure.isPresent()) {
                return failure.get();
            }
            return runWithRemaining(start, timeout, remaining ->
                    action.run(file.toString(), InputStream.nullInputStream(), remaining));
        } finally {
            deleteSpoolFile(file);
        }
    }

    private static <T> GMResult<T> runWithRemaining(
            long start, Duration timeout, Function<Duration, GMResult<T>> action) {
        if (!timeout.isPositive()) {
            return action.apply(timeout);
        }
        Duration remaining = timeout.minusNanos(System.nanoTime() - start);
        return remaining.isPositive()
                ? action.apply(remaining)
                : new GMResult.TimedOut<>(timeout, READ_TIMEOUT_MESSAGE + timeout);
    }

    /**
     * Runs the recipe on a stream. If the recipe has an automatic size hint, this method first reads the header of the
     * JPEG, and {@code gm} then gets the same bytes again. That time counts in the timeout.
     */
    private <T> GMResult<T> transformStream(
            SniffedStream sniffed, ImageFormat outFormat, GMRecipe recipe, StreamAction<T> action) {
        Duration timeout = recipe.timeout().orElse(config.slowLaneTimeout());
        Optional<ShrinkHint> hint = recipe.shrinkHint(sniffed.format()).filter(ShrinkHint::needsImageSize);
        if (hint.isEmpty()) {
            return withSource(sniffed, timeout, (source, stdin, remaining) -> action.run(
                    buildStreamCommand(sniffed.format(), source, outFormat, recipe, true), stdin, remaining));
        }
        long start = System.nanoTime();
        InputStream replay = new BufferedInputStream(sniffed.replay());
        AtomicBoolean fits = new AtomicBoolean();
        Optional<GMResult<T>> failure = readInput(() -> {
            replay.mark(JpegSize.MAX_HEADER_BYTES);
            fits.set(JpegSize.read(replay).filter(hint.get()::fits).isPresent());
            replay.reset();
        }, timeout);
        if (failure.isPresent()) {
            return failure.get();
        }
        return runWithRemaining(start, timeout, remaining -> action.run(
                buildStreamCommand(sniffed.format(), "-", outFormat, recipe, fits.get()), replay, remaining));
    }

    private Path createSpoolFile() throws IOException {
        String directory = config.environment().get("MAGICK_TMPDIR");
        return directory == null
                ? Files.createTempFile(SPOOL_PREFIX, null)
                : Files.createTempFile(Path.of(directory), SPOOL_PREFIX, null);
    }

    private static void deleteSpoolFile(Path file) {
        try {
            Files.deleteIfExists(file);
        } catch (IOException e) {
            System.getLogger(GMClient.class.getName())
                    .log(System.Logger.Level.WARNING, "Unable to delete temporary file " + file, e);
        }
    }

    /**
     * Copies {@code input} to {@code file}. Returns the failure, if any.
     * This method opens the existing file and closes it before it returns. A copy that is late then fails at its next
     * write, and cannot make the file again after its removal.
     */
    private static <T> Optional<GMResult<T>> spool(InputStream input, Path file, Duration timeout) {
        try (OutputStream out = Files.newOutputStream(file, StandardOpenOption.WRITE, LinkOption.NOFOLLOW_LINKS)) {
            return readInput(() -> input.transferTo(out), timeout);
        } catch (IOException e) {
            return Optional.of(new GMResult.Failed<>("Unable to write the image to a temporary file", e));
        }
    }

    /** Reads on a virtual thread, so a stalled input cannot hold the caller. Returns the failure, if any. */
    private static <T> Optional<GMResult<T>> readInput(ReadAction action, Duration timeout) {
        AtomicReference<@Nullable IOException> error = new AtomicReference<>();
        Thread reader = Thread.ofVirtual().name("gmagick4j-read").start(() -> {
            try {
                action.run();
            } catch (IOException e) {
                error.set(e);
            }
        });
        try {
            if (!timeout.isPositive()) {
                reader.join();
            } else if (!reader.join(timeout)) {
                reader.interrupt();
                return Optional.of(new GMResult.TimedOut<>(timeout, READ_TIMEOUT_MESSAGE + timeout));
            }
        } catch (InterruptedException e) {
            reader.interrupt();
            Thread.currentThread().interrupt();
            return Optional.of(new GMResult.Failed<>("Interrupted reading the image stream", e));
        }
        IOException failure = error.get();
        return failure == null
                ? Optional.empty()
                : Optional.of(new GMResult.InvalidImage<>("Unable to read image stream", failure));
    }

    /** Tells if the JPEG file is large enough for the hint. If the size is not known, the hint is not used. */
    private static boolean canShrink(Optional<ShrinkHint> hint, Path file) throws IOException {
        if (hint.isEmpty() || !hint.get().needsImageSize()) {
            return true;
        }
        return JpegSize.read(file).filter(hint.get()::fits).isPresent();
    }

    private static SniffedStream sniffAndReplay(InputStream input) throws IOException {
        byte[] header = new byte[ImageSniffer.HEADER_BYTES];
        int totalRead = 0;
        while (totalRead < header.length) {
            int n = input.read(header, totalRead, header.length - totalRead);
            if (n < 0) {
                break;
            }
            totalRead += n;
        }
        ImageFormat format = ImageSniffer.sniff(header, 0, totalRead);
        byte[] prefix = totalRead == header.length ? header : Arrays.copyOf(header, totalRead);
        return new SniffedStream(format, new SequenceInputStream(new ByteArrayInputStream(prefix), input));
    }

    private record DetectedGm(String path, String version, boolean safeMode) {
    }

    private static DetectedGm detectGraphicsMagick(GMClientConfig config) {
        String configuredPath = config.gmPath();
        String effectivePath = configuredPath;
        Process proc;
        try {
            proc = startVersionProcess(effectivePath, config);
        } catch (IOException firstError) {
            if (!GMClientConfig.DEFAULT_GM_PATH.equals(configuredPath)) {
                throw new IllegalStateException("Unable to execute GraphicsMagick at '" + configuredPath + "'",
                        firstError);
            }
            Optional<Path> fallback = findExecutable();
            if (fallback.isEmpty()) {
                throw new IllegalStateException("Unable to locate GraphicsMagick executable 'gm'", firstError);
            }
            effectivePath = fallback.get().toString();
            try {
                proc = startVersionProcess(effectivePath, config);
            } catch (IOException secondError) {
                firstError.addSuppressed(secondError);
                throw new IllegalStateException("Unable to locate GraphicsMagick executable 'gm'", firstError);
            }
        }
        try {
            // The output fits in the pipe, and a read first would wait for a process that hangs
            if (!proc.waitFor(VERSION_TIMEOUT_SECONDS, TimeUnit.SECONDS)) {
                throw new IllegalStateException("Timed out detecting GraphicsMagick version for '" + effectivePath + "'");
            }
            byte[] buf;
            try (InputStream in = proc.getInputStream()) {
                buf = in.readNBytes(MAX_VERSION_BYTES);
            }
            String text = new String(buf, StandardCharsets.UTF_8);
            for (String line : text.lines().toList()) {
                Matcher matcher = VERSION_LINE_PATTERN.matcher(line.trim());
                if (matcher.find()) {
                    String ver = matcher.group(1);
                    return new DetectedGm(effectivePath, ver, needsSafeMode(ver));
                }
            }
            throw new IllegalStateException("Unexpected output from '" + effectivePath + " version': " + text);
        } catch (IOException e) {
            throw new IllegalStateException("Failed reading GraphicsMagick version for '" + effectivePath + "'", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while detecting GraphicsMagick version", e);
        } finally {
            proc.destroyForcibly();
        }
    }

    private static Process startVersionProcess(String path, GMClientConfig config) throws IOException {
        ProcessBuilder pb = new ProcessBuilder(path, "version").redirectErrorStream(true);
        if (!config.environment().isEmpty()) {
            pb.environment().putAll(config.environment());
        }
        return pb.start();
    }

    static boolean needsSafeMode(String version) {
        Matcher matcher = SEMVER_PATTERN.matcher(version.trim());
        if (!matcher.matches()) {
            return false;
        }
        int major = Integer.parseInt(matcher.group(1));
        int minor = matcher.group(2) != null ? Integer.parseInt(matcher.group(2)) : 0;
        int patch = matcher.group(PATCH_GROUP) != null ? Integer.parseInt(matcher.group(PATCH_GROUP)) : 0;
        if (major != SAFE_MODE_CUTOFF_MAJOR) {
            return major < SAFE_MODE_CUTOFF_MAJOR;
        }
        if (minor != SAFE_MODE_CUTOFF_MINOR) {
            return minor < SAFE_MODE_CUTOFF_MINOR;
        }
        return patch < SAFE_MODE_CUTOFF_PATCH;
    }
}
