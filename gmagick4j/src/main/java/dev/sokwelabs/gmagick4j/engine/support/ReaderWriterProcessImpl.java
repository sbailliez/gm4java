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

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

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
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

/**
 * Implementation of {@link ReaderWriterProcess}.
 *
 * @author Kenneth Xu
 */
class ReaderWriterProcessImpl implements ReaderWriterProcess {
    /** Default factory creating {@link ReaderWriterProcessImpl} instances. */
    public static final Factory FACTORY = new Factory() {
        @Override
        public ReaderWriterProcess getProcess(String... command) throws IOException {
            return new ReaderWriterProcessImpl(command);
        }

        @Override
        public ReaderWriterProcess getProcess(
                Map<String, String> environment,
                String passSentinel,
                String failSentinel,
                String... command) throws IOException {
            return new ReaderWriterProcessImpl(environment, passSentinel, failSentinel, command);
        }
    };

    private static final Logger LOGGER = LoggerFactory.getLogger(ReaderWriterProcessImpl.class);
    private static final Cleaner CLEANER = Cleaner.create();
    private static final long GRACEFUL_EXIT_WAIT_MILLIS = 200L;
    private static final long GRACEFUL_DESTROY_TIMEOUT_MILLIS = 500L;
    private static final long FORCE_DESTROY_WAIT_MILLIS = 250L;

    private final Process process;
    private final BufferedReader reader;
    private final Writer writer;
    private final String passSentinel;
    private final String failSentinel;
    private final CleanupState state;
    private final Cleaner.Cleanable cleanable;

    ReaderWriterProcessImpl(String... command) throws IOException {
        this(Map.of(), Constants.GM_PASS, Constants.GM_FAIL, command);
    }

    ReaderWriterProcessImpl(
            Map<String, String> environment,
            String passSentinel,
            String failSentinel,
            String... command) throws IOException {
        this(
                Objects.requireNonNull(passSentinel, "passSentinel"),
                Objects.requireNonNull(failSentinel, "failSentinel"),
                startProcess(environment, command));
    }

    ReaderWriterProcessImpl(Process process) {
        this(Constants.GM_PASS, Constants.GM_FAIL, process);
    }

    private ReaderWriterProcessImpl(String passSentinel, String failSentinel, Process process) {
        this.process = Objects.requireNonNull(process, "process");
        this.passSentinel = Objects.requireNonNull(passSentinel, "passSentinel");
        this.failSentinel = Objects.requireNonNull(failSentinel, "failSentinel");
        OutputStream outputStream = process.getOutputStream();
        InputStream inputStream = process.getInputStream();
        this.writer = new BufferedWriter(new OutputStreamWriter(outputStream, StandardCharsets.UTF_8));
        this.reader = new BufferedReader(new InputStreamReader(inputStream, StandardCharsets.UTF_8));
        this.state = new CleanupState(process, outputStream, inputStream, writer, reader);
        CleanupState cleanupState = this.state;
        // Offload GC-triggered cleanup to a virtual thread so waiting on unresponsive child processes
        // never blocks the single JVM-wide Cleaner thread.
        this.cleanable = CLEANER.register(this, () -> {
            if (!cleanupState.isDestroyed()) {
                Thread.ofVirtual().name("gmagick4j-cleaner").start(cleanupState);
            }
        });
    }

    private static Process startProcess(Map<String, String> environment, String... command) throws IOException {
        Objects.requireNonNull(environment, "environment");
        Objects.requireNonNull(command, "command");
        if (command.length == 0) {
            throw new IllegalArgumentException("command must not be empty");
        }
        ProcessBuilder builder = new ProcessBuilder(command).redirectErrorStream(true);
        if (!environment.isEmpty()) {
            builder.environment().putAll(environment);
        }
        return builder.start();
    }

    @Override
    public Writer getWriter() {
        return writer;
    }

    @Override
    public BufferedReader getReader() {
        return reader;
    }

    @Override
    public String getPassSentinel() {
        return passSentinel;
    }

    @Override
    public String getFailSentinel() {
        return failSentinel;
    }

    @Override
    public boolean isAlive() {
        return process.isAlive();
    }

    @Override
    public void destroy() {
        // Run synchronously so callers (including timeout handlers and pool release) wait until
        // an in-progress termination finishes, then unregister from Cleaner.
        state.run();
        cleanable.clean();
    }

    void destroyGracefully() {
        state.runGracefully();
        cleanable.clean();
    }

    private static final class CleanupState implements Runnable {
        private final Process process;
        private final OutputStream outputStream;
        private final InputStream inputStream;
        private final Writer writer;
        private final BufferedReader reader;
        private volatile boolean destroyed;

        private CleanupState(
                Process process,
                OutputStream outputStream,
                InputStream inputStream,
                Writer writer,
                BufferedReader reader) {
            this.process = process;
            this.outputStream = outputStream;
            this.inputStream = inputStream;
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
            // Terminate the child process and any delegate descendants FIRST so callers blocked inside
            // BufferedReader.read() or BufferedWriter.write() unblock instead of deadlocking on stream locks.
            try {
                terminateProcess();
            } finally {
                quietlyClose(outputStream);
                quietlyClose(inputStream);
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
                    writer.write("exit" + System.lineSeparator());
                    writer.flush();
                } catch (IOException e) {
                    LOGGER.debug("Failed to send graceful exit to GraphicsMagick: {}", e.getMessage(), e);
                }
                quietlyClose(writer);
                quietlyClose(outputStream);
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
                quietlyClose(outputStream);
                quietlyClose(inputStream);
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
                    if (!process.waitFor(GRACEFUL_DESTROY_TIMEOUT_MILLIS, TimeUnit.MILLISECONDS)) {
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
            // Sweep any surviving delegates even if the parent already exited.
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

        private static void destroyDescendants(List<ProcessHandle> descendants, boolean forcibly) {
            for (ProcessHandle handle : descendants) {
                try {
                    if (handle.isAlive()) {
                        if (forcibly) {
                            handle.destroyForcibly();
                        } else {
                            handle.destroy();
                        }
                    }
                } catch (Exception e) {
                    LOGGER.debug(e.getMessage(), e);
                }
            }
        }

        private static void quietlyClose(Closeable closeable) {
            try {
                closeable.close();
            } catch (Exception e) {
                LOGGER.debug(e.getMessage(), e);
            }
        }
    }
}
