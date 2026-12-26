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

import org.gm4java.engine.GMConnection;
import org.gm4java.engine.GMException;
import org.gm4java.engine.GMServiceException;
import org.jspecify.annotations.Nullable;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.Writer;
import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * An implementation of {@link GMConnection} that serves as base of other implementations, and also used by
 * {@link SimpleGMService}.
 *
 * @author Kenneth Xu
 */
class BasicGMConnection implements GMConnection {
    private static final int NORMAL_BUFFER_SIZE = 4096;
    private static final String EOL = System.lineSeparator();
    private static final int EOL_SIZE = EOL.length();
    private static final char QUOTE = '"';

    private @Nullable ReaderWriterProcess process;
    private final Duration commandTimeout;
    private final int maxOutputChars;
    private final StringBuilder sb = new StringBuilder();

    BasicGMConnection(ReaderWriterProcess process) throws GMServiceException {
        this(process, Duration.ZERO, 0);
    }

    BasicGMConnection(ReaderWriterProcess process, @Nullable Duration commandTimeout) throws GMServiceException {
        this(process, commandTimeout, 0);
    }

    BasicGMConnection(ReaderWriterProcess process, @Nullable Duration commandTimeout, int maxOutputChars)
            throws GMServiceException {
        this.process = Objects.requireNonNull(process, "process");
        this.commandTimeout = commandTimeout == null ? Duration.ZERO : commandTimeout;
        if (maxOutputChars < 0) {
            throw new IllegalArgumentException("maxOutputChars must not be negative");
        }
        this.maxOutputChars = maxOutputChars;
    }

    @Override
    public final String execute(String command, String @Nullable ... arguments)
            throws IOException, GMException, GMServiceException {
        Objects.requireNonNull(command, "Argument 'command' must not be null");
        List<String> argList = arguments == null || arguments.length == 0 ? List.of() : Arrays.asList(arguments);
        return execute(command, argList);
    }

    @Override
    public final String execute(List<String> command) throws IOException, GMException, GMServiceException {
        Objects.requireNonNull(command, "Argument 'command' must not be null");
        if (command.isEmpty()) {
            throw new IllegalArgumentException("Argument 'command' must not be empty");
        }
        return execute(null, command);
    }

    @Override
    public void close() {
        ReaderWriterProcess current = process;
        if (current == null) {
            return;
        }
        process = null;
        current.destroy();
    }

    boolean isAlive() {
        ReaderWriterProcess current = process;
        return current != null && current.isAlive();
    }

    protected String execute(@Nullable String command, List<String> arguments)
            throws IOException, GMException, GMServiceException {
        ReaderWriterProcess current = process;
        if (current == null) {
            throw new GMServiceException("GMConnection is already closed.");
        }
        validateArguments(arguments);

        AtomicBoolean timedOut = new AtomicBoolean();
        ScheduledFuture<?> timeoutTask = scheduleTimeout(current, timedOut);
        try {
            sendCommand(current, command, arguments);
            return readResult(current, timedOut);
        } catch (GMServiceException e) {
            if (timedOut.get()) {
                throw timeoutException(e);
            }
            throw e;
        } finally {
            if (timeoutTask != null) {
                timeoutTask.cancel(false);
            }
        }
    }

    private static void validateArguments(List<String> arguments) {
        for (String arg : arguments) {
            if (arg == null) {
                throw new NullPointerException("Command arguments must not contain null elements");
            }
        }
    }

    private @Nullable ScheduledFuture<?> scheduleTimeout(ReaderWriterProcess current, AtomicBoolean timedOut) {
        if (commandTimeout.isZero() || commandTimeout.isNegative()) {
            return null;
        }
        long timeoutNanos = commandTimeout.toNanos();
        return TimeoutScheduler.INSTANCE.schedule(() -> {
            timedOut.set(true);
            Thread.ofVirtual().name("gm4java-destroy").start(current::destroy);
        }, timeoutNanos, TimeUnit.NANOSECONDS);
    }

    private GMServiceException timeoutException(@Nullable Throwable cause) {
        String message = "GraphicsMagick command timed out after " + commandTimeout;
        return cause == null ? new GMServiceException(message) : new GMServiceException(message, cause);
    }

    private void sendCommand(ReaderWriterProcess current, @Nullable String command, List<String> arguments)
            throws GMServiceException {
        Writer toGm = current.getWriter();
        try {
            if (command != null) {
                toGm.write(command);
            }
            for (String s : arguments) {
                toGm.write(' ');
                toGm.write(QUOTE);
                int index = s.indexOf(QUOTE);
                if (index < 0) {
                    toGm.write(s);
                } else {
                    int start = 0;
                    do {
                        toGm.write(s, start, index - start + 1);
                        toGm.write(QUOTE);
                        start = index + 1;
                        index = s.indexOf(QUOTE, start);
                    } while (index >= 0);
                    if (start < s.length()) {
                        toGm.write(s, start, s.length() - start);
                    }
                }
                toGm.write(QUOTE);
            }
            toGm.write(EOL);
            toGm.flush();
        } catch (IOException e) {
            throw new GMServiceException(e.getMessage(), e);
        }
    }

    private String readResult(ReaderWriterProcess current, AtomicBoolean timedOut)
            throws IOException, GMServiceException, GMException {
        String passSentinel = current.getPassSentinel();
        String failSentinel = current.getFailSentinel();
        String line;
        BufferedReader fromGm = current.getReader();
        sb.setLength(0);
        while ((line = readLine(fromGm)) != null) {
            if (line.equals(passSentinel)) {
                return getGMOutput();
            }
            if (line.equals(failSentinel)) {
                String output = getGMOutput();
                if (isIOError(output)) {
                    throw new IOException(output);
                }
                throw new GMException(output);
            }
            if (maxOutputChars > 0 && sb.length() + line.length() > maxOutputChars) {
                sb.setLength(0);
                sb.trimToSize();
                close();
                throw new GMServiceException(
                        "GraphicsMagick output exceeded maximum allowed size of " + maxOutputChars + " characters");
            }
            sb.append(line).append(EOL);
        }
        if (timedOut.get()) {
            throw timeoutException(null);
        }
        throw new GMServiceException("Input from GraphicsMagick was closed unexpectedly after receiving: "
                + getGMOutput());
    }

    private static boolean isIOError(String output) {
        return output.endsWith("].")
                || output.contains("].\n")
                || output.contains("].\r\n")
                || output.contains("Unable to open file (")
                || output.contains("Unable to access ")
                || output.contains("Unable to read ")
                || output.contains("Unable to write ");
    }

    private String getGMOutput() {
        int size = sb.length() - EOL_SIZE;
        if (size >= 0) {
            sb.setLength(size);
        }
        String output = sb.toString();
        if (sb.length() > NORMAL_BUFFER_SIZE) {
            sb.setLength(0);
            sb.trimToSize();
        }
        return output;
    }

    private String readLine(BufferedReader reader) throws GMServiceException {
        try {
            return reader.readLine();
        } catch (IOException e) {
            throw new GMServiceException(e.getMessage(), e);
        }
    }

    private static final class TimeoutScheduler {
        private static final ScheduledExecutorService INSTANCE = Executors.newSingleThreadScheduledExecutor(runnable -> {
            Thread thread = new Thread(runnable, "gm4java-command-timeout");
            thread.setDaemon(true);
            return thread;
        });

        private TimeoutScheduler() {
        }
    }
}
