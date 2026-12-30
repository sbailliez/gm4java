/*
 * Copyright (c) 2011 Original Authors
 * Modified in 2026 by the gmagick4j authors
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
package dev.sokwelabs.gmagick4j.engine.support;

import dev.sokwelabs.gmagick4j.engine.GMService;
import org.jspecify.annotations.Nullable;

import java.io.IOException;
import java.io.InterruptedIOException;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Supplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Implementation of {@link GMProcessFactory} that detects the installed GraphicsMagick version once (thread safely)
 * and assigns unique per-process {@code -pass}/{@code -fail} sentinel tokens to prevent batch protocol desync.
 * <p>
 * Currently, it removes the {@code -safe-mode} option when starting GraphicsMagick 1.3.22 and later versions.
 *
 * @author Roy Sindre Norangshol
 * @author Kenneth Xu
 */
class GMProcessFactoryImpl implements GMProcessFactory {
    /** Default builder creating {@link GMProcessFactoryImpl} instances. */
    public static final GMProcessFactory.Builder BUILDER = new GMProcessFactory.Builder() {
        @Override
        public GMProcessFactory buildFactory(String gmPath) {
            return new GMProcessFactoryImpl(ReaderWriterProcessImpl.FACTORY, gmPath, Map.of());
        }

        @Override
        public GMProcessFactory buildFactory(String gmPath, Map<String, String> environment) {
            return new GMProcessFactoryImpl(ReaderWriterProcessImpl.FACTORY, gmPath, environment);
        }
    };

    private static final String PASS_PREFIX = "__GMAGICK4J_OK_";
    private static final String FAIL_PREFIX = "__GMAGICK4J_NG_";
    private static final String SENTINEL_SUFFIX = "__";

    private static final int MAX_VERSION_SCAN_LINES = 20;
    private static final Duration DEFAULT_VERSION_TIMEOUT = Duration.ofSeconds(10);
    private static final int STATE_RUNNING = 0;
    private static final int STATE_COMPLETED = 1;
    private static final int STATE_TIMED_OUT = 2;

    private static final Pattern VERSION_LINE_PATTERN = Pattern.compile("^GraphicsMagick\\s+(\\S+)");
    private static final GMVersion VERSION_1_3_22 = new GMVersion(1, 3, 22);

    private record DetectedFeatures(GMVersion version, boolean safeMode, String gmPath) {
    }

    private final ReaderWriterProcess.Factory factory;
    private final String gmPath;
    private final Map<String, String> environment;
    private final Duration versionTimeout;
    private final Supplier<Optional<Path>> fallbackResolver;
    private final ReentrantLock detectionLock = new ReentrantLock();
    private volatile @Nullable DetectedFeatures features;

    GMProcessFactoryImpl(ReaderWriterProcess.Factory factory, String gmPath) {
        this(factory, gmPath, Map.of(), DEFAULT_VERSION_TIMEOUT, GMService::findExecutable);
    }

    GMProcessFactoryImpl(ReaderWriterProcess.Factory factory, String gmPath, Map<String, String> environment) {
        this(factory, gmPath, environment, DEFAULT_VERSION_TIMEOUT, GMService::findExecutable);
    }

    GMProcessFactoryImpl(
            ReaderWriterProcess.Factory factory,
            String gmPath,
            Map<String, String> environment,
            Duration versionTimeout) {
        this(factory, gmPath, environment, versionTimeout, GMService::findExecutable);
    }

    GMProcessFactoryImpl(
            ReaderWriterProcess.Factory factory,
            String gmPath,
            Map<String, String> environment,
            Duration versionTimeout,
            Supplier<Optional<Path>> fallbackResolver) {
        this.factory = Objects.requireNonNull(factory, "factory");
        this.gmPath = Objects.requireNonNull(gmPath, "gmPath");
        this.environment = Map.copyOf(Objects.requireNonNull(environment, "environment"));
        this.versionTimeout = Objects.requireNonNull(versionTimeout, "versionTimeout");
        this.fallbackResolver = Objects.requireNonNull(fallbackResolver, "fallbackResolver");
    }

    @Override
    public GMVersion getVersion() throws IOException {
        return ensureFeatures().version();
    }

    @Override
    public String getGMPath() {
        return gmPath;
    }

    @Override
    public ReaderWriterProcess getProcess() throws IOException {
        DetectedFeatures detected = ensureFeatures();
        String token = UUID.randomUUID().toString().replace("-", "");
        String passSentinel = PASS_PREFIX + token + SENTINEL_SUFFIX;
        String failSentinel = FAIL_PREFIX + token + SENTINEL_SUFFIX;
        String[] gmCommand = buildGMCommand(detected.gmPath(), detected.safeMode(), passSentinel, failSentinel);
        return factory.getProcess(environment, passSentinel, failSentinel, gmCommand);
    }

    static String[] buildGMCommand(String gmPath, boolean safeMode, String passSentinel, String failSentinel) {
        if (safeMode) {
            return new String[] {
                    gmPath, "batch",
                    "-escape", "windows",
                    "-feedback", "on",
                    "-pass", passSentinel,
                    "-fail", failSentinel,
                    "-prompt", "off",
                    "-echo", "off",
                    "-safe-mode", "on",
                    "-"
            };
        }
        return new String[] {
                gmPath, "batch",
                "-escape", "windows",
                "-feedback", "on",
                "-pass", passSentinel,
                "-fail", failSentinel,
                "-prompt", "off",
                "-echo", "off",
                "-"
        };
    }

    private DetectedFeatures ensureFeatures() throws IOException {
        DetectedFeatures current = features;
        if (current != null) {
            return current;
        }
        try {
            detectionLock.lockInterruptibly();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new InterruptedIOException("Interrupted while waiting to detect GraphicsMagick version");
        }
        try {
            current = features;
            if (current != null) {
                return current;
            }
            String effectivePath = gmPath;
            ReaderWriterProcess proc;
            try {
                proc = startVersionProcess(effectivePath);
            } catch (IOException firstError) {
                if (!Constants.DEFAULT_GM_PATH.equals(gmPath)) {
                    throw firstError;
                }
                Optional<Path> fallback = fallbackResolver.get();
                if (fallback.isEmpty()) {
                    throw firstError;
                }
                String fallbackPath = fallback.get().toString();
                if (fallbackPath.equals(gmPath)) {
                    throw firstError;
                }
                try {
                    proc = startVersionProcess(fallbackPath);
                    effectivePath = fallbackPath;
                } catch (IOException fallbackError) {
                    firstError.addSuppressed(fallbackError);
                    throw firstError;
                }
            }
            final ReaderWriterProcess targetProc = proc;
            AtomicInteger state = new AtomicInteger(STATE_RUNNING);
            ScheduledFuture<?> timeoutTask = BasicGMConnection.scheduleDestroy(versionTimeout, () -> {
                if (state.compareAndSet(STATE_RUNNING, STATE_TIMED_OUT)) {
                    Thread.ofVirtual().name("gmagick4j-version-destroy").start(targetProc::destroy);
                }
            });
            // Version output typically begins with:
            // GraphicsMagick 1.3.49 2026-10-08 Q16 http://www.GraphicsMagick.org/
            try {
                GMVersion version = readVersion(proc, effectivePath);
                if (!state.compareAndSet(STATE_RUNNING, STATE_COMPLETED)) {
                    throw new IOException("Timed out detecting GraphicsMagick version for '" + effectivePath + "'");
                }
                boolean safeMode = version.compareTo(VERSION_1_3_22) < 0;
                current = new DetectedFeatures(version, safeMode, effectivePath);
                features = current;
                return current;
            } catch (IOException e) {
                if (!state.compareAndSet(STATE_RUNNING, STATE_COMPLETED)) {
                    throw new IOException("Timed out detecting GraphicsMagick version for '" + effectivePath + "'", e);
                }
                throw e;
            } finally {
                timeoutTask.cancel(false);
                proc.destroy();
            }
        } finally {
            detectionLock.unlock();
        }
    }

    private ReaderWriterProcess startVersionProcess(String path) throws IOException {
        return factory.getProcess(environment, Constants.GM_PASS, Constants.GM_FAIL, path, "version");
    }

    private GMVersion readVersion(ReaderWriterProcess proc, String effectivePath) throws IOException {
        String firstNonBlank = null;
        for (int i = 0; i < MAX_VERSION_SCAN_LINES; i++) {
            String line = proc.getReader().readLine();
            if (line == null) {
                break;
            }
            String trimmed = line.trim();
            if (trimmed.isEmpty()) {
                continue;
            }
            if (firstNonBlank == null) {
                firstNonBlank = trimmed;
            }
            Matcher matcher = VERSION_LINE_PATTERN.matcher(trimmed);
            if (matcher.find()) {
                try {
                    return GMVersion.parse(matcher.group(1));
                } catch (IllegalArgumentException e) {
                    throw new IOException(String.format(
                            "Could not parse GraphicsMagick version from '%s version': %s", effectivePath, trimmed), e);
                }
            }
        }
        if (firstNonBlank == null) {
            throw new IOException(String.format(
                    "Could not detect your GraphicsMagick version, is '%s' in PATH?", effectivePath));
        }
        throw new IOException(String.format(
                "Unexpected output from '%s version': %s", effectivePath, firstNonBlank));
    }
}
