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
package org.gm4java.engine.support;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.BufferedReader;
import java.io.Closeable;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.lang.ref.Cleaner;
import java.nio.charset.StandardCharsets;
import java.util.Objects;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Implementation of {@link ReaderWriterProcess}.
 *
 * @author Kenneth Xu
 */
class ReaderWriterProcessImpl implements ReaderWriterProcess {
    /** Default factory creating {@link ReaderWriterProcessImpl} instances. */
    public static final Factory FACTORY = ReaderWriterProcessImpl::new;

    private static final Logger LOGGER = LoggerFactory.getLogger(ReaderWriterProcessImpl.class);
    private static final Cleaner CLEANER = Cleaner.create();
    private static final long GRACEFUL_DESTROY_TIMEOUT_MILLIS = 500L;

    private final Process process;
    private final BufferedReader reader;
    private final Writer writer;
    private final Cleaner.Cleanable cleanable;

    ReaderWriterProcessImpl(String... command) throws IOException {
        this(startProcess(command));
    }

    ReaderWriterProcessImpl(Process process) {
        this.process = Objects.requireNonNull(process, "process");
        OutputStream outputStream = process.getOutputStream();
        InputStream inputStream = process.getInputStream();
        this.writer = new OutputStreamWriter(outputStream, StandardCharsets.UTF_8);
        this.reader = new BufferedReader(new InputStreamReader(inputStream, StandardCharsets.UTF_8));
        CleanupState state = new CleanupState(process, outputStream, inputStream, writer, reader);
        this.cleanable = CLEANER.register(this, state);
    }

    private static Process startProcess(String... command) throws IOException {
        Objects.requireNonNull(command, "command");
        if (command.length == 0) {
            throw new IllegalArgumentException("command must not be empty");
        }
        return new ProcessBuilder(command).redirectErrorStream(true).start();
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
    public boolean isAlive() {
        return process.isAlive();
    }

    @Override
    public void destroy() {
        cleanable.clean();
    }

    private static final class CleanupState implements Runnable {
        private final Process process;
        private final OutputStream outputStream;
        private final InputStream inputStream;
        private final Writer writer;
        private final BufferedReader reader;
        private final AtomicBoolean destroyed = new AtomicBoolean();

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

        @Override
        public void run() {
            if (!destroyed.compareAndSet(false, true)) {
                return;
            }
            try {
                quietlyClose(writer);
                quietlyClose(outputStream);
                quietlyClose(reader);
                quietlyClose(inputStream);
            } finally {
                terminateProcess();
            }
        }

        private void terminateProcess() {
            process.destroy();
            if (!process.isAlive()) {
                return;
            }
            try {
                if (!process.waitFor(GRACEFUL_DESTROY_TIMEOUT_MILLIS, TimeUnit.MILLISECONDS)) {
                    process.destroyForcibly();
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                process.destroyForcibly();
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
