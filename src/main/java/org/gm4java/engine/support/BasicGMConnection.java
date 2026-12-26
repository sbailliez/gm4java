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
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * An implementation of {@link GMConnection} that serves as base of other implementations, and also used by
 * {@link SimpleGMService}.
 *
 * @author Kenneth Xu
 */
class BasicGMConnection implements GMConnection {
    static final int MAX_BATCH_COMMAND_LENGTH = 4096;

    private static final int NORMAL_BUFFER_SIZE = 4096;
    private static final String EOL = System.lineSeparator();
    private static final int EOL_SIZE = EOL.length();
    private static final char QUOTE = '"';
    private static final Duration MAX_NANOS_DURATION = Duration.ofNanos(Long.MAX_VALUE);

    private static final int STATE_RUNNING = 0;
    private static final int STATE_COMPLETED = 1;
    private static final int STATE_TIMED_OUT = 2;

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
        validateRawCommand(command);
        List<String> argList = arguments == null || arguments.length == 0 ? List.of() : Arrays.asList(arguments);
        validateArguments(argList);
        return execute(command, argList);
    }

    @Override
    public final String execute(List<String> command) throws IOException, GMException, GMServiceException {
        Objects.requireNonNull(command, "Argument 'command' must not be null");
        if (command.isEmpty()) {
            throw new IllegalArgumentException("Argument 'command' must not be empty");
        }
        validateArguments(command);
        if (command.getFirst().isBlank()) {
            throw new IllegalArgumentException("Argument 'command' must not be blank");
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
        String formattedLine = formatCommandLine(command, arguments);

        AtomicInteger timeoutState = null;
        ScheduledFuture<?> timeoutTask = null;
        if (!commandTimeout.isZero() && !commandTimeout.isNegative()) {
            timeoutState = new AtomicInteger(STATE_RUNNING);
            timeoutTask = scheduleTimeout(current, timeoutState);
        }
        try {
            sendCommandLine(current, formattedLine);
            String result = readResult(current);
            if (timeoutState != null && !timeoutState.compareAndSet(STATE_RUNNING, STATE_COMPLETED)) {
                process = null;
                throw timeoutException(null);
            }
            return result;
        } catch (GMServiceException | IOException | GMException e) {
            if (timeoutState != null && !timeoutState.compareAndSet(STATE_RUNNING, STATE_COMPLETED)) {
                process = null;
                throw timeoutException(e);
            }
            throw e;
        } finally {
            if (timeoutTask != null) {
                timeoutTask.cancel(false);
            }
        }
    }

    private static void validateRawCommand(String command) {
        if (command.isBlank()) {
            throw new IllegalArgumentException("Argument 'command' must not be blank");
        }
        if (command.indexOf('\n') >= 0 || command.indexOf('\r') >= 0) {
            throw new IllegalArgumentException("Argument 'command' must not contain line breaks");
        }
        if (command.trim().startsWith("#")) {
            throw new IllegalArgumentException("Argument 'command' must not start with '#'");
        }
    }

    private static void validateArguments(List<String> arguments) {
        for (String arg : arguments) {
            if (arg == null) {
                throw new NullPointerException("Command arguments must not contain null elements");
            }
        }
    }

    static ScheduledFuture<?> scheduleDestroy(Duration timeout, Runnable destroyAction) {
        long timeoutNanos = timeout.compareTo(MAX_NANOS_DURATION) > 0 ? Long.MAX_VALUE : timeout.toNanos();
        return TimeoutScheduler.INSTANCE.schedule(destroyAction, timeoutNanos, TimeUnit.NANOSECONDS);
    }

    private ScheduledFuture<?> scheduleTimeout(ReaderWriterProcess current, AtomicInteger timeoutState) {
        return scheduleDestroy(commandTimeout, () -> {
            if (timeoutState.compareAndSet(STATE_RUNNING, STATE_TIMED_OUT)) {
                Thread.ofVirtual().name("gm4java-destroy").start(current::destroy);
            }
        });
    }

    private GMServiceException timeoutException(@Nullable Throwable cause) {
        String message = "GraphicsMagick command timed out after " + commandTimeout;
        return cause == null ? new GMServiceException(message) : new GMServiceException(message, cause);
    }

    private static String formatCommandLine(@Nullable String command, List<String> arguments) {
        StringBuilder line = new StringBuilder();
        if (command != null) {
            line.append(command);
        }
        for (String s : arguments) {
            line.append(' ').append(QUOTE);
            int index = s.indexOf(QUOTE);
            if (index < 0) {
                line.append(s);
            } else {
                int start = 0;
                do {
                    line.append(s, start, index + 1).append(QUOTE);
                    start = index + 1;
                    index = s.indexOf(QUOTE, start);
                } while (index >= 0);
                if (start < s.length()) {
                    line.append(s, start, s.length());
                }
            }
            line.append(QUOTE);
        }
        if (line.length() + EOL_SIZE > MAX_BATCH_COMMAND_LENGTH) {
            throw new IllegalArgumentException(
                    "Serialized GraphicsMagick batch command exceeds maximum length of "
                            + MAX_BATCH_COMMAND_LENGTH + " characters");
        }
        line.append(EOL);
        return line.toString();
    }

    private static void sendCommandLine(ReaderWriterProcess current, String formattedLine)
            throws GMServiceException {
        Writer toGm = current.getWriter();
        try {
            toGm.write(formattedLine);
            toGm.flush();
        } catch (IOException e) {
            throw new GMServiceException(e.getMessage(), e);
        }
    }

    private String readResult(ReaderWriterProcess current)
            throws IOException, GMServiceException, GMException {
        String passSentinel = current.getPassSentinel();
        String failSentinel = current.getFailSentinel();
        BufferedReader fromGm = current.getReader();
        String firstLine = null;
        boolean multiLine = false;
        sb.setLength(0);
        String line;
        while ((line = nextLine(fromGm, passSentinel, failSentinel, multiLine ? sb.length() : (firstLine == null
                ? 0 : firstLine.length() + EOL_SIZE))) != null) {
            if (line.equals(passSentinel)) {
                if (!multiLine) {
                    return firstLine == null ? "" : firstLine;
                }
                return getGMOutput();
            }
            if (line.equals(failSentinel)) {
                String output = multiLine ? getGMOutput() : (firstLine == null ? "" : firstLine);
                if (isIOError(output)) {
                    throw new IOException(output);
                }
                throw new GMException(output);
            }
            if (!multiLine && firstLine == null) {
                firstLine = line;
            } else {
                if (!multiLine) {
                    sb.append(firstLine).append(EOL);
                    multiLine = true;
                }
                if (maxOutputChars > 0 && line.length() > maxOutputChars - sb.length()) {
                    throw outputExceededException();
                }
                sb.append(line).append(EOL);
            }
        }
        String partial = multiLine ? getGMOutput() : (firstLine == null ? "" : firstLine);
        throw new GMServiceException("Input from GraphicsMagick was closed unexpectedly after receiving: " + partial);
    }

    private @Nullable String nextLine(
            BufferedReader reader,
            String passSentinel,
            String failSentinel,
            int bufferedChars) throws GMServiceException {
        if (maxOutputChars <= 0) {
            return readLine(reader);
        }
        int remaining = Math.max(0, maxOutputChars - bufferedChars);
        int sentinelAllowance = Math.max(passSentinel.length(), failSentinel.length());
        int maxAllowed = remaining > Integer.MAX_VALUE - sentinelAllowance
                ? Integer.MAX_VALUE
                : remaining + sentinelAllowance;
        return readBoundedLine(reader, maxAllowed, passSentinel, failSentinel, remaining);
    }

    private @Nullable String readBoundedLine(
            BufferedReader reader,
            int maxReadChars,
            String passSentinel,
            String failSentinel,
            int remainingOutputChars) throws GMServiceException {
        StringBuilder lineBuf = new StringBuilder();
        try {
            int ch;
            while ((ch = reader.read()) != -1) {
                if (ch == '\n') {
                    return lineBuf.toString();
                }
                if (ch == '\r') {
                    reader.mark(1);
                    int next = reader.read();
                    if (next != '\n' && next != -1) {
                        reader.reset();
                    }
                    return lineBuf.toString();
                }
                if (lineBuf.length() >= maxReadChars) {
                    throw outputExceededException();
                }
                lineBuf.append((char) ch);
                if (lineBuf.length() > remainingOutputChars
                        && !isPrefixOf(lineBuf, passSentinel)
                        && !isPrefixOf(lineBuf, failSentinel)) {
                    throw outputExceededException();
                }
            }
        } catch (IOException e) {
            throw new GMServiceException(e.getMessage(), e);
        }
        return lineBuf.isEmpty() ? null : lineBuf.toString();
    }

    private static boolean isPrefixOf(CharSequence prefix, String target) {
        if (prefix.length() > target.length()) {
            return false;
        }
        for (int i = 0; i < prefix.length(); i++) {
            if (prefix.charAt(i) != target.charAt(i)) {
                return false;
            }
        }
        return true;
    }

    private GMServiceException outputExceededException() {
        sb.setLength(0);
        sb.trimToSize();
        close();
        return new GMServiceException(
                "GraphicsMagick output exceeded maximum allowed size of " + maxOutputChars + " characters");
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

    private static @Nullable String readLine(BufferedReader reader) throws GMServiceException {
        try {
            return reader.readLine();
        } catch (IOException e) {
            throw new GMServiceException(e.getMessage(), e);
        }
    }

    private static final class TimeoutScheduler {
        private static final ScheduledThreadPoolExecutor INSTANCE = createExecutor();

        private TimeoutScheduler() {
        }

        private static ScheduledThreadPoolExecutor createExecutor() {
            ScheduledThreadPoolExecutor executor = new ScheduledThreadPoolExecutor(1, runnable -> {
                Thread thread = new Thread(runnable, "gm4java-command-timeout");
                thread.setDaemon(true);
                return thread;
            });
            executor.setRemoveOnCancelPolicy(true);
            return executor;
        }
    }
}
