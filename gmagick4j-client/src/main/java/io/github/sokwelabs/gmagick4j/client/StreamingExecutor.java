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

import java.io.ByteArrayOutputStream;
import java.io.Closeable;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Stream;

/**
 * Zero-temp-file streaming executor using one-shot {@code gm ... -} pipes with virtual-thread stdin/stderr pumping.
 */
final class StreamingExecutor {

    private static final int COPY_BUFFER_SIZE = 8192;
    private static final int MAX_STDERR_BYTES = 16_384;
    private static final Duration HELPER_JOIN_TIMEOUT = Duration.ofSeconds(1);
    private static final int STATE_RUNNING = 0;
    private static final int STATE_COMPLETED = 1;
    private static final int STATE_TIMED_OUT = 2;

    private final String gmPath;
    private final Map<String, String> environment;
    private final long maxOutputBytes;
    private final AtomicLong executionCount = new AtomicLong();

    StreamingExecutor(String gmPath, Map<String, String> environment, long maxOutputBytes) {
        this.gmPath = gmPath;
        this.environment = environment;
        this.maxOutputBytes = maxOutputBytes;
    }

    long executionCount() {
        return executionCount.get();
    }

    GMResult<byte[]> executeToBytes(List<String> command, InputStream input, Duration timeout) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        GMResult<Long> result = executeToStream(command, input, out, timeout);
        return switch (result) {
            case GMResult.Ok<Long> ignored -> new GMResult.Ok<>(out.toByteArray());
            case GMResult.InvalidImage<Long>(String msg, Throwable cause) -> new GMResult.InvalidImage<>(msg, cause);
            case GMResult.TimedOut<Long>(Duration t, String msg) -> new GMResult.TimedOut<>(t, msg);
            case GMResult.ResourceLimitExceeded<Long>(String msg) -> new GMResult.ResourceLimitExceeded<>(msg);
            case GMResult.Failed<Long>(String msg, Throwable cause) -> new GMResult.Failed<>(msg, cause);
        };
    }

    GMResult<Long> executeToStream(
            List<String> command,
            InputStream input,
            OutputStream output,
            Duration timeout) {
        executionCount.incrementAndGet();
        ProcessBuilder pb = new ProcessBuilder(prependGmPath(command)).redirectErrorStream(false);
        if (!environment.isEmpty()) {
            pb.environment().putAll(environment);
        }
        Process process;
        try {
            process = pb.start();
        } catch (IOException e) {
            return new GMResult.Failed<>("Failed to start GraphicsMagick streaming process: " + e.getMessage(), e);
        }

        AtomicInteger state = new AtomicInteger(STATE_RUNNING);
        ScheduledFuture<?> timeoutTask = null;
        if (!timeout.isZero() && !timeout.isNegative()) {
            timeoutTask = BatchWorker.scheduleDestroy(timeout, () -> {
                if (state.compareAndSet(STATE_RUNNING, STATE_TIMED_OUT)) {
                    Thread.ofVirtual().name("gmagick4j-stream-destroy").start(() -> destroyProcessTree(process));
                }
            });
        }

        ByteArrayOutputStream stderrBuf = new ByteArrayOutputStream();
        AtomicReference<@Nullable Throwable> pumpError = new AtomicReference<>();

        Thread stdinPumper = Thread.ofVirtual().name("gmagick4j-pipe-in").start(() -> {
            try (OutputStream procIn = process.getOutputStream()) {
                input.transferTo(procIn);
            } catch (IOException e) {
                // Broken pipe happens normally when gm rejects input early before EOF.
                pumpError.compareAndSet(null, e);
            }
        });
        Thread stderrDrainer = Thread.ofVirtual().name("gmagick4j-pipe-err").start(() -> {
            byte[] buf = new byte[COPY_BUFFER_SIZE];
            try (InputStream procErr = process.getErrorStream()) {
                int n;
                while ((n = procErr.read(buf)) >= 0) {
                    int remaining = MAX_STDERR_BYTES - stderrBuf.size();
                    if (remaining > 0) {
                        stderrBuf.write(buf, 0, Math.min(n, remaining));
                    }
                }
            } catch (IOException ignored) {
                // Process terminated
            }
        });

        long bytesWritten = 0L;
        boolean outputLimitExceeded = false;
        IOException stdoutError = null;
        try (InputStream procOut = process.getInputStream()) {
            byte[] buf = new byte[COPY_BUFFER_SIZE];
            int n;
            while ((n = procOut.read(buf)) >= 0) {
                if (bytesWritten > maxOutputBytes - n) {
                    outputLimitExceeded = true;
                    destroyProcessTree(process);
                    break;
                }
                output.write(buf, 0, n);
                bytesWritten += n;
            }
        } catch (IOException e) {
            stdoutError = e;
        }

        int exitCode;
        try {
            exitCode = process.waitFor();
            if (stdinPumper.isAlive()) {
                stdinPumper.interrupt();
            }
            stdinPumper.join(HELPER_JOIN_TIMEOUT);
            stderrDrainer.join(HELPER_JOIN_TIMEOUT);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            destroyProcessTree(process);
            stdinPumper.interrupt();
            return new GMResult.Failed<>("Interrupted waiting for GraphicsMagick streaming process", e);
        } finally {
            if (timeoutTask != null) {
                timeoutTask.cancel(false);
            }
            destroyProcessTree(process);
        }

        if (!state.compareAndSet(STATE_RUNNING, STATE_COMPLETED)) {
            return new GMResult.TimedOut<>(timeout, "GraphicsMagick streaming command timed out after " + timeout);
        }
        if (outputLimitExceeded) {
            return new GMResult.ResourceLimitExceeded<>(
                    "GraphicsMagick streaming output exceeded maximum allowed size of " + maxOutputBytes + " bytes");
        }
        if (stdoutError != null) {
            return new GMResult.Failed<>("Failed reading GraphicsMagick output stream: " + stdoutError.getMessage(),
                    stdoutError);
        }
        if (exitCode != 0) {
            String stderr = stderrBuf.toString(StandardCharsets.UTF_8).trim();
            if (stderr.isEmpty() && pumpError.get() != null) {
                return new GMResult.Failed<>("Failed streaming input to GraphicsMagick", pumpError.get());
            }
            return classifyFailure(stderr.isEmpty() ? "GraphicsMagick exited with code " + exitCode : stderr);
        }
        return new GMResult.Ok<>(bytesWritten);
    }

    private String[] prependGmPath(List<String> command) {
        String[] full = new String[command.size() + 1];
        full[0] = gmPath;
        for (int i = 0; i < command.size(); i++) {
            full[i + 1] = command.get(i);
        }
        return full;
    }

    private static void destroyProcessTree(Process process) {
        try {
            Stream<ProcessHandle> descendants = process.descendants();
            if (descendants != null) {
                for (ProcessHandle handle : descendants.toList()) {
                    try {
                        if (handle.isAlive()) {
                            handle.destroyForcibly();
                        }
                    } catch (Exception ignored) {
                        // Best-effort descendant cleanup
                    }
                }
            }
        } catch (UnsupportedOperationException ignored) {
            // Not supported on this platform
        }
        process.destroyForcibly();
        quietlyClose(process.getOutputStream());
        quietlyClose(process.getErrorStream());
    }

    private static void quietlyClose(Closeable closeable) {
        try {
            closeable.close();
        } catch (IOException ignored) {
            // Best-effort pipe close
        }
    }

    private static <T> GMResult<T> classifyFailure(String message) {
        if (message.contains("Unable to open")
                || message.contains("Unable to read")
                || message.contains("Corrupt image")
                || message.contains("No decode delegate")
                || message.contains("Not a ")
                || message.contains("Unexpected end-of-file")) {
            return new GMResult.InvalidImage<>(message, null);
        }
        if (message.contains("Memory allocation failed") || message.contains("limit exceeded")) {
            return new GMResult.ResourceLimitExceeded<>(message);
        }
        return new GMResult.Failed<>(message, null);
    }
}
