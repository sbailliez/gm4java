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

import dev.sokwelabs.gmagick4j.engine.GMConnection;
import dev.sokwelabs.gmagick4j.engine.GMException;
import dev.sokwelabs.gmagick4j.engine.GMOutputLimitExceededException;
import dev.sokwelabs.gmagick4j.engine.GMServiceException;
import dev.sokwelabs.gmagick4j.engine.GMTimeoutException;
import org.jspecify.annotations.Nullable;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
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
    private static final int READ_BUFFER_SIZE = 8192;
    private static final int DEFAULT_COMMAND_CAPACITY = 128;
    private static final String EOL = System.lineSeparator();
    private static final int EOL_SIZE = EOL.length();
    private static final int EOL_UTF8_BYTES = EOL.getBytes(StandardCharsets.UTF_8).length;
    private static final char QUOTE = '"';
    private static final Duration MAX_NANOS_DURATION = Duration.ofNanos(Long.MAX_VALUE);

    private static final int UTF8_1_BYTE_MAX = 0x7F;
    private static final int UTF8_2_BYTE_MAX = 0x7FF;
    private static final int UTF8_2_BYTES = 2;
    private static final int UTF8_3_BYTES = 3;
    private static final int UTF8_4_BYTES = 4;

    private static final int STATE_RUNNING = 0;
    private static final int STATE_COMPLETED = 1;
    private static final int STATE_TIMED_OUT = 2;

    private volatile @Nullable ReaderWriterProcess process;
    private final Duration commandTimeout;
    private final int maxOutputChars;
    private final StringBuilder sb = new StringBuilder();
    private final StringBuilder lineBuf = new StringBuilder();
    private char @Nullable [] readBuf;
    private int readPos;
    private int readLimit;
    private boolean skipLF;
    private @Nullable BufferedReader lastBoundedReader;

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
        String formattedLine = formatCommandLine(command, argList);
        return executeFormatted(formattedLine, commandTimeout);
    }

    @Override
    public final String execute(List<String> command) throws IOException, GMException, GMServiceException {
        return executeFormatted(formatListCommand(command), commandTimeout);
    }

    @Override
    public final String execute(List<String> command, Duration timeout)
            throws IOException, GMException, GMServiceException {
        Objects.requireNonNull(timeout, "timeout");
        return executeFormatted(formatListCommand(command), timeout);
    }

    private static String formatListCommand(List<String> command) {
        Objects.requireNonNull(command, "Argument 'command' must not be null");
        if (command.isEmpty()) {
            throw new IllegalArgumentException("Argument 'command' must not be empty");
        }
        validateArguments(command);
        String subcommand = command.getFirst();
        if (subcommand.isBlank()) {
            throw new IllegalArgumentException("Argument 'command' must not be blank");
        }
        if (subcommand.trim().equalsIgnoreCase("set")) {
            throw new IllegalArgumentException("Command 'set' is not permitted in batch mode");
        }
        return formatCommandLine(null, command);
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

    void closeGracefully() {
        ReaderWriterProcess current = process;
        if (current == null) {
            return;
        }
        process = null;
        if (current instanceof ReaderWriterProcessImpl impl) {
            impl.destroyGracefully();
        } else {
            current.destroy();
        }
    }

    boolean isAlive() {
        ReaderWriterProcess current = process;
        return current != null && current.isAlive();
    }

    protected String executeFormatted(String formattedLine)
            throws IOException, GMException, GMServiceException {
        return executeFormatted(formattedLine, commandTimeout);
    }

    protected String executeFormatted(String formattedLine, Duration effectiveTimeout)
            throws IOException, GMException, GMServiceException {
        ReaderWriterProcess current = process;
        if (current == null) {
            throw new GMServiceException("GMConnection is already closed.");
        }

        AtomicInteger timeoutState = null;
        ScheduledFuture<?> timeoutTask = null;
        if (!effectiveTimeout.isZero() && !effectiveTimeout.isNegative()) {
            timeoutState = new AtomicInteger(STATE_RUNNING);
            timeoutTask = scheduleTimeout(current, effectiveTimeout, timeoutState);
        }
        try {
            sendCommandLine(current, formattedLine);
            String result = readResult(current);
            if (timeoutState != null && !timeoutState.compareAndSet(STATE_RUNNING, STATE_COMPLETED)) {
                process = null;
                current.destroy();
                throw timeoutException(effectiveTimeout, null);
            }
            return result;
        } catch (Throwable t) {
            if (timeoutState != null && !timeoutState.compareAndSet(STATE_RUNNING, STATE_COMPLETED)) {
                process = null;
                current.destroy();
                throw timeoutException(effectiveTimeout, t);
            }
            throw t;
        } finally {
            if (timeoutTask != null) {
                timeoutTask.cancel(false);
            }
        }
    }

    static String pingCommandLine() {
        return "ping" + EOL;
    }

    private static void validateRawCommand(String command) {
        if (command.isBlank()) {
            throw new IllegalArgumentException("Argument 'command' must not be blank");
        }
        if (command.indexOf('\n') >= 0 || command.indexOf('\r') >= 0) {
            throw new IllegalArgumentException("Argument 'command' must not contain line breaks");
        }
        if (command.indexOf('\0') >= 0) {
            throw new IllegalArgumentException("Argument 'command' must not contain NUL characters");
        }
        String trimmed = command.trim();
        if (trimmed.startsWith("#")) {
            throw new IllegalArgumentException("Argument 'command' must not start with '#'");
        }
        int quotes = 0;
        for (int i = 0; i < command.length(); i++) {
            if (command.charAt(i) == QUOTE) {
                quotes++;
            }
        }
        if ((quotes & 1) != 0) {
            throw new IllegalArgumentException("Argument 'command' has unbalanced double quotes");
        }
        String firstToken = extractFirstToken(trimmed);
        if (firstToken.equalsIgnoreCase("set")) {
            throw new IllegalArgumentException("Command 'set' is not permitted in batch mode");
        }
    }

    private static String extractFirstToken(String trimmed) {
        int end = 0;
        while (end < trimmed.length() && !Character.isWhitespace(trimmed.charAt(end))) {
            end++;
        }
        String token = trimmed.substring(0, end);
        if (token.length() >= 2 && token.charAt(0) == QUOTE && token.charAt(token.length() - 1) == QUOTE) {
            return token.substring(1, token.length() - 1);
        }
        return token;
    }

    private static void validateArguments(List<String> arguments) {
        for (String arg : arguments) {
            if (arg == null) {
                throw new NullPointerException("Command arguments must not contain null elements");
            }
            if (arg.indexOf('\0') >= 0) {
                throw new IllegalArgumentException("Command arguments must not contain NUL characters");
            }
        }
    }

    static ScheduledFuture<?> scheduleDestroy(Duration timeout, Runnable destroyAction) {
        long timeoutNanos = timeout.compareTo(MAX_NANOS_DURATION) > 0 ? Long.MAX_VALUE : timeout.toNanos();
        return TimeoutScheduler.INSTANCE.schedule(destroyAction, timeoutNanos, TimeUnit.NANOSECONDS);
    }

    private ScheduledFuture<?> scheduleTimeout(
            ReaderWriterProcess current,
            Duration effectiveTimeout,
            AtomicInteger timeoutState) {
        return scheduleDestroy(effectiveTimeout, () -> {
            if (timeoutState.compareAndSet(STATE_RUNNING, STATE_TIMED_OUT)) {
                Thread.ofVirtual().name("gmagick4j-destroy").start(current::destroy);
            }
        });
    }

    private GMTimeoutException timeoutException(Duration effectiveTimeout, @Nullable Throwable cause) {
        return cause == null
                ? new GMTimeoutException(effectiveTimeout)
                : new GMTimeoutException(effectiveTimeout, cause);
    }

    private static String formatCommandLine(@Nullable String command, List<String> arguments) {
        StringBuilder line = new StringBuilder(DEFAULT_COMMAND_CAPACITY);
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
        if (utf8ByteLength(line) + EOL_UTF8_BYTES > MAX_BATCH_COMMAND_LENGTH) {
            throw new IllegalArgumentException(
                    "Serialized GraphicsMagick batch command exceeds maximum length of "
                            + MAX_BATCH_COMMAND_LENGTH + " UTF-8 bytes");
        }
        line.append(EOL);
        return line.toString();
    }

    static int utf8ByteLength(CharSequence sequence) {
        int bytes = 0;
        int length = sequence.length();
        for (int i = 0; i < length; i++) {
            char ch = sequence.charAt(i);
            if (ch <= UTF8_1_BYTE_MAX) {
                bytes++;
            } else if (ch <= UTF8_2_BYTE_MAX) {
                bytes += UTF8_2_BYTES;
            } else if (Character.isHighSurrogate(ch) && i + 1 < length
                    && Character.isLowSurrogate(sequence.charAt(i + 1))) {
                bytes += UTF8_4_BYTES;
                i++;
            } else {
                bytes += UTF8_3_BYTES;
            }
        }
        return bytes;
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
                if (maxOutputChars > 0 && line.length() > maxOutputChars) {
                    throw outputExceededException();
                }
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
        trimBuffersIfOversized();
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

    @SuppressWarnings("ReferenceEquality")
    private @Nullable String readBoundedLine(
            BufferedReader reader,
            int maxReadChars,
            String passSentinel,
            String failSentinel,
            int remainingOutputChars) throws GMServiceException {
        if (readBuf == null) {
            readBuf = new char[READ_BUFFER_SIZE];
        }
        if (lastBoundedReader != reader) {
            readPos = 0;
            readLimit = 0;
            skipLF = false;
            lastBoundedReader = reader;
        }
        char[] buf = readBuf;
        lineBuf.setLength(0);
        boolean matchesPass = true;
        boolean matchesFail = true;
        int passLen = passSentinel.length();
        int failLen = failSentinel.length();
        try {
            while (true) {
                if (readPos >= readLimit) {
                    int n = reader.read(buf, 0, buf.length);
                    if (n == -1) {
                        return lineBuf.isEmpty() ? null : lineBuf.toString();
                    }
                    readPos = 0;
                    readLimit = n;
                }
                if (skipLF) {
                    skipLF = false;
                    if (buf[readPos] == '\n') {
                        readPos++;
                        continue;
                    }
                }
                int start = readPos;
                int baseLen = lineBuf.length();
                while (readPos < readLimit) {
                    char ch = buf[readPos];
                    if (ch == '\n' || ch == '\r') {
                        lineBuf.append(buf, start, readPos - start);
                        readPos++;
                        if (ch == '\r') {
                            skipLF = true;
                        }
                        return lineBuf.toString();
                    }
                    int idx = baseLen + (readPos - start);
                    if (matchesPass) {
                        matchesPass = idx < passLen && ch == passSentinel.charAt(idx);
                    }
                    if (matchesFail) {
                        matchesFail = idx < failLen && ch == failSentinel.charAt(idx);
                    }
                    if (idx >= maxReadChars || (idx >= remainingOutputChars && !matchesPass && !matchesFail)) {
                        throw outputExceededException();
                    }
                    readPos++;
                }
                lineBuf.append(buf, start, readPos - start);
            }
        } catch (IOException e) {
            trimBuffersIfOversized();
            throw new GMServiceException(e.getMessage(), e);
        }
    }

    private GMOutputLimitExceededException outputExceededException() {
        trimBuffersIfOversized();
        sb.setLength(0);
        lineBuf.setLength(0);
        close();
        return new GMOutputLimitExceededException(maxOutputChars);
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
                Thread thread = new Thread(runnable, "gmagick4j-command-timeout");
                thread.setDaemon(true);
                return thread;
            });
            executor.setRemoveOnCancelPolicy(true);
            return executor;
        }
    }
}
