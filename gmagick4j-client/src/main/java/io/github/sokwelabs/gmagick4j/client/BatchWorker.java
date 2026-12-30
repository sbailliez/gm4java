/*
 * Copyright (c) 2011 Original Authors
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
package io.github.sokwelabs.gmagick4j.client;

import org.jspecify.annotations.Nullable;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.Closeable;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.lang.ref.Cleaner;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Stream;

/**
 * Self-contained GraphicsMagick {@code batch} worker process with random per-process sentinels, UTF-8 batch-buffer
 * validation, bounded chunked stdout reading, virtual-thread timeout termination, and graceful {@code exit} teardown.
 */
final class BatchWorker {

    static final int MAX_BATCH_COMMAND_BYTES = 4096;

    private static final System.Logger LOGGER = System.getLogger(BatchWorker.class.getName());
    private static final Cleaner CLEANER = Cleaner.create();
    private static final String PASS_PREFIX = "__GMAGICK4J_OK_";
    private static final String FAIL_PREFIX = "__GMAGICK4J_NG_";
    private static final String SENTINEL_SUFFIX = "__";
    private static final String EOL = System.lineSeparator();
    private static final int EOL_LEN = EOL.length();
    private static final int EOL_UTF8_BYTES = EOL.getBytes(StandardCharsets.UTF_8).length;
    private static final int READ_BUFFER_SIZE = 8192;
    private static final int NORMAL_BUFFER_SIZE = 4096;
    private static final int DEFAULT_CMD_CAPACITY = 128;
    private static final char QUOTE = '"';

    private static final int UTF8_1_BYTE_MAX = 0x7F;
    private static final int UTF8_2_BYTE_MAX = 0x7FF;
    private static final int UTF8_2_BYTES = 2;
    private static final int UTF8_3_BYTES = 3;
    private static final int UTF8_4_BYTES = 4;

    private static final int STATE_RUNNING = 0;
    private static final int STATE_COMPLETED = 1;
    private static final int STATE_TIMED_OUT = 2;

    private static final long GRACEFUL_EXIT_WAIT_MILLIS = 200L;
    private static final long GRACEFUL_DESTROY_WAIT_MILLIS = 500L;
    private static final long FORCE_DESTROY_WAIT_MILLIS = 250L;
    private static final Duration MAX_NANOS_DURATION = Duration.ofNanos(Long.MAX_VALUE);

    private final Process process;
    private final String passSentinel;
    private final String failSentinel;
    private final Writer writer;
    private final BufferedReader reader;
    private final CleanupState cleanup;
    private final Cleaner.Cleanable cleanable;
    private final int maxOutputChars;
    private final long createdNanos;
    private final char[] readBuf = new char[READ_BUFFER_SIZE];
    private final StringBuilder sb = new StringBuilder();
    private final StringBuilder lineBuf = new StringBuilder();
    private int readPos;
    private int readLimit;
    private boolean skipLF;
    private long uses;
    private boolean poisoned;

    private BatchWorker(
            Process process,
            String passSentinel,
            String failSentinel,
            int maxOutputChars,
            long createdNanos) {
        this.process = process;
        this.passSentinel = passSentinel;
        this.failSentinel = failSentinel;
        OutputStream out = process.getOutputStream();
        InputStream in = process.getInputStream();
        this.writer = new BufferedWriter(new OutputStreamWriter(out, StandardCharsets.UTF_8));
        this.reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
        this.cleanup = new CleanupState(process, out, in, writer, reader);
        this.maxOutputChars = maxOutputChars;
        this.createdNanos = createdNanos;
        CleanupState state = this.cleanup;
        this.cleanable = CLEANER.register(this, () -> {
            if (!state.isDestroyed()) {
                Thread.ofVirtual().name("gmagick4j-client-cleaner").start(state);
            }
        });
    }

    static BatchWorker start(
            String gmPath,
            boolean safeMode,
            Map<String, String> environment,
            int maxOutputChars) throws IOException {
        String token = UUID.randomUUID().toString().replace("-", "");
        String pass = PASS_PREFIX + token + SENTINEL_SUFFIX;
        String fail = FAIL_PREFIX + token + SENTINEL_SUFFIX;
        String[] cmd = safeMode
                ? new String[] {
                        gmPath, "batch", "-escape", "windows", "-feedback", "on",
                        "-pass", pass, "-fail", fail, "-prompt", "off", "-echo", "off", "-safe-mode", "on", "-"
                }
                : new String[] {
                        gmPath, "batch", "-escape", "windows", "-feedback", "on",
                        "-pass", pass, "-fail", fail, "-prompt", "off", "-echo", "off", "-"
                };
        ProcessBuilder pb = new ProcessBuilder(cmd).redirectErrorStream(true);
        if (!environment.isEmpty()) {
            pb.environment().putAll(environment);
        }
        return new BatchWorker(pb.start(), pass, fail, maxOutputChars, System.nanoTime());
    }

    long pid() {
        try {
            return process.pid();
        } catch (UnsupportedOperationException e) {
            return -1L;
        }
    }

    long createdNanos() {
        return createdNanos;
    }

    long uses() {
        return uses;
    }

    boolean isAlive() {
        return !cleanup.isDestroyed() && process.isAlive();
    }

    boolean isHealthy() {
        return !poisoned && isAlive();
    }

    boolean ping(Duration timeout) {
        return executeFormatted("ping" + EOL, timeout, false).isOk();
    }

    GMResult<String> execute(List<String> command, Duration timeout) {
        Objects.requireNonNull(command, "command");
        Objects.requireNonNull(timeout, "timeout");
        String formatted;
        try {
            formatted = formatCommandLine(command);
        } catch (IllegalArgumentException e) {
            return new GMResult.Failed<>(e.getMessage() != null ? e.getMessage() : "Invalid command", e);
        }
        uses++;
        return executeFormatted(formatted, timeout, true);
    }

    void closeGracefully() {
        if (poisoned || !isAlive()) {
            close();
            return;
        }
        cleanup.runGracefully();
        cleanable.clean();
    }

    void close() {
        cleanup.run();
        cleanable.clean();
    }

    private GMResult<String> executeFormatted(String formattedLine, Duration timeout, boolean failPoisonOnError) {
        if (poisoned || cleanup.isDestroyed()) {
            return new GMResult.Failed<>("Worker process is closed", null);
        }
        AtomicInteger timeoutState = null;
        ScheduledFuture<?> timeoutTask = null;
        if (!timeout.isZero() && !timeout.isNegative()) {
            timeoutState = new AtomicInteger(STATE_RUNNING);
            AtomicInteger stateRef = timeoutState;
            timeoutTask = scheduleDestroy(timeout, () -> {
                if (stateRef.compareAndSet(STATE_RUNNING, STATE_TIMED_OUT)) {
                    Thread.ofVirtual().name("gmagick4j-client-destroy").start(cleanup);
                }
            });
        }
        try {
            writer.write(formattedLine);
            writer.flush();
            GMResult<String> result = readResult();
            if (timeoutState != null && !timeoutState.compareAndSet(STATE_RUNNING, STATE_COMPLETED)) {
                poisoned = true;
                close();
                return new GMResult.TimedOut<>(timeout, "GraphicsMagick command timed out after " + timeout);
            }
            if (result instanceof GMResult.ResourceLimitExceeded<?> || result instanceof GMResult.Failed<?>) {
                if (failPoisonOnError && result instanceof GMResult.ResourceLimitExceeded<?>) {
                    poisoned = true;
                    close();
                }
            }
            return result;
        } catch (OutputExceededSignal e) {
            return outputExceeded();
        } catch (IOException e) {
            if (timeoutState != null && !timeoutState.compareAndSet(STATE_RUNNING, STATE_COMPLETED)) {
                poisoned = true;
                close();
                return new GMResult.TimedOut<>(timeout, "GraphicsMagick command timed out after " + timeout);
            }
            poisoned = true;
            close();
            return new GMResult.Failed<>("GraphicsMagick communication failed: " + e.getMessage(), e);
        } finally {
            if (timeoutTask != null) {
                timeoutTask.cancel(false);
            }
        }
    }

    private GMResult<String> readResult() throws IOException {
        String firstLine = null;
        boolean multiLine = false;
        sb.setLength(0);
        while (true) {
            int buffered = multiLine ? sb.length() : (firstLine == null ? 0 : firstLine.length() + EOL_LEN);
            String line = readNextLine(buffered);
            if (line == null) {
                String partial = multiLine ? finishOutput() : (firstLine == null ? "" : firstLine);
                poisoned = true;
                trimBuffersIfOversized();
                return new GMResult.Failed<>(
                        "GraphicsMagick stream closed unexpectedly after receiving: " + partial, null);
            }
            if (line.equals(passSentinel)) {
                return new GMResult.Ok<>(multiLine ? finishOutput() : (firstLine == null ? "" : firstLine));
            }
            if (line.equals(failSentinel)) {
                String output = multiLine ? finishOutput() : (firstLine == null ? "" : firstLine);
                return classifyErrorOutput(output);
            }
            if (!multiLine && firstLine == null) {
                if (maxOutputChars > 0 && line.length() > maxOutputChars) {
                    return outputExceeded();
                }
                firstLine = line;
            } else {
                if (!multiLine) {
                    sb.append(firstLine).append(EOL);
                    multiLine = true;
                }
                if (maxOutputChars > 0 && line.length() > maxOutputChars - sb.length()) {
                    return outputExceeded();
                }
                sb.append(line).append(EOL);
            }
        }
    }

    private @Nullable String readNextLine(int bufferedChars) throws IOException {
        int remaining = maxOutputChars > 0 ? Math.max(0, maxOutputChars - bufferedChars) : Integer.MAX_VALUE;
        int sentinelAllowance = Math.max(passSentinel.length(), failSentinel.length());
        int maxRead = maxOutputChars > 0
                ? (remaining > Integer.MAX_VALUE - sentinelAllowance
                        ? Integer.MAX_VALUE : remaining + sentinelAllowance)
                : Integer.MAX_VALUE;
        lineBuf.setLength(0);
        boolean matchesPass = true;
        boolean matchesFail = true;
        int passLen = passSentinel.length();
        int failLen = failSentinel.length();
        while (true) {
            if (readPos >= readLimit) {
                int n = reader.read(readBuf, 0, readBuf.length);
                if (n == -1) {
                    return lineBuf.isEmpty() ? null : lineBuf.toString();
                }
                readPos = 0;
                readLimit = n;
            }
            if (skipLF) {
                skipLF = false;
                if (readBuf[readPos] == '\n') {
                    readPos++;
                    continue;
                }
            }
            int start = readPos;
            int baseLen = lineBuf.length();
            while (readPos < readLimit) {
                char ch = readBuf[readPos];
                if (ch == '\n' || ch == '\r') {
                    lineBuf.append(readBuf, start, readPos - start);
                    readPos++;
                    if (ch == '\r') {
                        skipLF = true;
                    }
                    return lineBuf.toString();
                }
                if (maxOutputChars > 0) {
                    int idx = baseLen + (readPos - start);
                    if (matchesPass) {
                        matchesPass = idx < passLen && ch == passSentinel.charAt(idx);
                    }
                    if (matchesFail) {
                        matchesFail = idx < failLen && ch == failSentinel.charAt(idx);
                    }
                    if (idx >= maxRead || (idx >= remaining && !matchesPass && !matchesFail)) {
                        throw new OutputExceededSignal();
                    }
                }
                readPos++;
            }
            lineBuf.append(readBuf, start, readPos - start);
        }
    }

    private GMResult<String> outputExceeded() {
        poisoned = true;
        trimBuffersIfOversized();
        sb.setLength(0);
        lineBuf.setLength(0);
        close();
        return new GMResult.ResourceLimitExceeded<>(
                "GraphicsMagick output exceeded maximum allowed size of " + maxOutputChars + " characters");
    }

    private GMResult<String> classifyErrorOutput(String output) {
        if (output.endsWith("].")
                || output.contains("].\n")
                || output.contains("].\r\n")
                || output.contains("Unable to open file (")
                || output.contains("Unable to access ")
                || output.contains("Unable to read ")
                || output.contains("Unable to write ")
                || output.contains("Corrupt image")
                || output.contains("No decode delegate")) {
            return new GMResult.InvalidImage<>(output, null);
        }
        if (output.contains("Memory allocation failed") || output.contains("limit exceeded")) {
            return new GMResult.ResourceLimitExceeded<>(output);
        }
        return new GMResult.Failed<>(output, null);
    }

    private String finishOutput() {
        int size = sb.length() - EOL_LEN;
        if (size >= 0) {
            sb.setLength(size);
        }
        String result = sb.toString();
        if (sb.length() > NORMAL_BUFFER_SIZE) {
            sb.setLength(0);
            sb.trimToSize();
        }
        return result;
    }

    private void trimBuffersIfOversized() {
        if (sb.capacity() > NORMAL_BUFFER_SIZE) {
            sb.setLength(0);
            sb.trimToSize();
        }
        if (lineBuf.capacity() > NORMAL_BUFFER_SIZE) {
            lineBuf.setLength(0);
            lineBuf.trimToSize();
        }
    }

    static String formatCommandLine(List<String> command) {
        if (command.isEmpty()) {
            throw new IllegalArgumentException("Command must not be empty");
        }
        String first = command.getFirst();
        if (first == null || first.isBlank()) {
            throw new IllegalArgumentException("Command must not be blank");
        }
        if (first.trim().equalsIgnoreCase("set")) {
            throw new IllegalArgumentException("Command 'set' is not permitted in batch mode");
        }
        StringBuilder line = new StringBuilder(DEFAULT_CMD_CAPACITY);
        for (String arg : command) {
            if (arg == null) {
                throw new IllegalArgumentException("Command arguments must not contain null");
            }
            if (arg.indexOf('\0') >= 0) {
                throw new IllegalArgumentException("Command arguments must not contain NUL characters");
            }
            line.append(' ').append(QUOTE);
            int idx = arg.indexOf(QUOTE);
            if (idx < 0) {
                line.append(arg);
            } else {
                int start = 0;
                do {
                    line.append(arg, start, idx + 1).append(QUOTE);
                    start = idx + 1;
                    idx = arg.indexOf(QUOTE, start);
                } while (idx >= 0);
                if (start < arg.length()) {
                    line.append(arg, start, arg.length());
                }
            }
            line.append(QUOTE);
        }
        if (utf8ByteLength(line) + EOL_UTF8_BYTES > MAX_BATCH_COMMAND_BYTES) {
            throw new IllegalArgumentException(
                    "Serialized GraphicsMagick batch command exceeds maximum length of "
                            + MAX_BATCH_COMMAND_BYTES + " UTF-8 bytes");
        }
        line.append(EOL);
        return line.toString();
    }

    private static int utf8ByteLength(CharSequence sequence) {
        int bytes = 0;
        int len = sequence.length();
        for (int i = 0; i < len; i++) {
            char ch = sequence.charAt(i);
            if (ch <= UTF8_1_BYTE_MAX) {
                bytes++;
            } else if (ch <= UTF8_2_BYTE_MAX) {
                bytes += UTF8_2_BYTES;
            } else if (Character.isHighSurrogate(ch) && i + 1 < len
                    && Character.isLowSurrogate(sequence.charAt(i + 1))) {
                bytes += UTF8_4_BYTES;
                i++;
            } else {
                bytes += UTF8_3_BYTES;
            }
        }
        return bytes;
    }

    static ScheduledFuture<?> scheduleDestroy(Duration timeout, Runnable action) {
        long nanos = timeout.compareTo(MAX_NANOS_DURATION) > 0 ? Long.MAX_VALUE : timeout.toNanos();
        return TimeoutScheduler.INSTANCE.schedule(action, nanos, TimeUnit.NANOSECONDS);
    }

    private static final class OutputExceededSignal extends IOException {
        private static final long serialVersionUID = 1L;
    }

    private static final class TimeoutScheduler {
        private static final ScheduledThreadPoolExecutor INSTANCE = create();

        private static ScheduledThreadPoolExecutor create() {
            ScheduledThreadPoolExecutor executor = new ScheduledThreadPoolExecutor(1, runnable -> {
                Thread t = new Thread(runnable, "gmagick4j-client-timeout");
                t.setDaemon(true);
                return t;
            });
            executor.setRemoveOnCancelPolicy(true);
            return executor;
        }
    }

    private static final class CleanupState implements Runnable {
        private final Process process;
        private final OutputStream out;
        private final InputStream in;
        private final Writer writer;
        private final BufferedReader reader;
        private volatile boolean destroyed;

        private CleanupState(Process process, OutputStream out, InputStream in, Writer writer, BufferedReader reader) {
            this.process = process;
            this.out = out;
            this.in = in;
            this.writer = writer;
            this.reader = reader;
        }

        boolean isDestroyed() {
            return destroyed;
        }

        @Override
        public synchronized void run() {
            if (destroyed) {
                return;
            }
            destroyed = true;
            try {
                terminateProcess();
            } finally {
                quietlyClose(out);
                quietlyClose(in);
                quietlyClose(writer);
                quietlyClose(reader);
            }
        }

        synchronized void runGracefully() {
            if (destroyed) {
                return;
            }
            destroyed = true;
            boolean exited = false;
            try {
                try {
                    writer.write("exit" + EOL);
                    writer.flush();
                } catch (IOException e) {
                    LOGGER.log(System.Logger.Level.DEBUG, "Failed to send graceful exit to GraphicsMagick", e);
                }
                quietlyClose(writer);
                quietlyClose(out);
                try {
                    exited = !process.isAlive() || process.waitFor(GRACEFUL_EXIT_WAIT_MILLIS, TimeUnit.MILLISECONDS);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
                if (!exited) {
                    terminateProcess();
                } else {
                    destroyDescendants(snapshotDescendants(), true);
                }
            } finally {
                quietlyClose(out);
                quietlyClose(in);
                quietlyClose(writer);
                quietlyClose(reader);
            }
        }

        private void terminateProcess() {
            List<ProcessHandle> descendants = snapshotDescendants();
            destroyDescendants(descendants, false);
            process.destroy();
            if (process.isAlive()) {
                try {
                    if (!process.waitFor(GRACEFUL_DESTROY_WAIT_MILLIS, TimeUnit.MILLISECONDS)) {
                        destroyDescendants(descendants, true);
                        process.destroyForcibly();
                        process.waitFor(FORCE_DESTROY_WAIT_MILLIS, TimeUnit.MILLISECONDS);
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    destroyDescendants(descendants, true);
                    process.destroyForcibly();
                }
            }
            destroyDescendants(descendants, true);
            destroyDescendants(snapshotDescendants(), true);
        }

        private List<ProcessHandle> snapshotDescendants() {
            try {
                Stream<ProcessHandle> stream = process.descendants();
                return stream == null ? List.of() : stream.toList();
            } catch (UnsupportedOperationException e) {
                return List.of();
            }
        }

        private static void destroyDescendants(List<ProcessHandle> handles, boolean forcibly) {
            for (ProcessHandle handle : handles) {
                try {
                    if (handle.isAlive()) {
                        if (forcibly) {
                            handle.destroyForcibly();
                        } else {
                            handle.destroy();
                        }
                    }
                } catch (Exception e) {
                    LOGGER.log(System.Logger.Level.DEBUG, "Cleanup error", e);
                }
            }
        }

        private static void quietlyClose(Closeable closeable) {
            try {
                closeable.close();
            } catch (Exception e) {
                LOGGER.log(System.Logger.Level.DEBUG, "Cleanup error", e);
            }
        }
    }
}
