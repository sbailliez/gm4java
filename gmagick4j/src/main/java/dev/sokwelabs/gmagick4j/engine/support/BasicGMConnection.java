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
    private static final int NORMAL_BUFFER_SIZE = 4096;
    private static final int READ_BUFFER_SIZE = 8192;
    private static final String EOL = System.lineSeparator();
    private static final int EOL_SIZE = EOL.length();
    private static final Duration MAX_NANOS_DURATION = Duration.ofNanos(Long.MAX_VALUE);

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
        List<String> argList = arguments == null || arguments.length == 0 ? List.of() : Arrays.asList(arguments);
        return executeFormatted(BatchCommand.format(command, argList), commandTimeout);
    }

    @Override
    public final String execute(List<String> command) throws IOException, GMException, GMServiceException {
        return executeFormatted(BatchCommand.format(command), commandTimeout);
    }

    @Override
    public final String execute(List<String> command, Duration timeout)
            throws IOException, GMException, GMServiceException {
        Objects.requireNonNull(timeout, "timeout");
        return executeFormatted(BatchCommand.format(command), timeout);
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
