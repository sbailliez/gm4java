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
package io.github.sokwelabs.gmagick4j.engine.support;

import io.github.sokwelabs.gmagick4j.engine.GMOutputLimitExceededException;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import io.github.sokwelabs.gmagick4j.engine.GMConnection;
import io.github.sokwelabs.gmagick4j.engine.GMServiceException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.StringReader;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/**
 * Test cases for {@link BasicGMConnection}.
 *
 * @author Kenneth Xu
 */
class BasicGMConnectionTest extends AbstractGMConnectionTest {
    private BasicGMConnection sut;

    @Override
    @BeforeEach
    void setup() throws Exception {
        super.setup();
        sut = new BasicGMConnection(process);
    }

    @Test
    void constructor_chokes_onNullProcess() {
        assertThatThrownBy(() -> new BasicGMConnection(null))
                .isInstanceOf(NullPointerException.class)
                .hasMessageContaining("process");
    }

    @Test
    void constructor_chokes_onNegativeMaxOutputChars() {
        assertThatThrownBy(() -> new BasicGMConnection(process, Duration.ZERO, -1))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("maxOutputChars");
    }

    @Test
    void constructor_acceptsNullAndNegativeTimeout() throws Exception {
        BasicGMConnection nullTimeout = new BasicGMConnection(process, null, 0);
        BasicGMConnection negTimeout = new BasicGMConnection(process, Duration.ofSeconds(-1), 0);
        when(reader.readLine()).thenReturn("ok-line", "OK");

        assertThat(nullTimeout.execute("ping")).isEqualTo("ok-line");
        when(reader.readLine()).thenReturn("ok-line-2", "OK");
        assertThat(negTimeout.execute("ping")).isEqualTo("ok-line-2");
    }

    @Test
    void isAlive_returnsFalseAfterClose() {
        assertThat(sut.isAlive()).isTrue();
        sut.close();
        assertThat(sut.isAlive()).isFalse();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "", "   ", "# comment", "ping\nversion", "ping\rversion",
            "identify\0a.png", "convert \"unclosed", "set -feedback off", "  SET -pass x"
    })
    void execute_rejectsDangerousOrBlankRawCommand_withoutWriting(String badCommand) {
        assertThatThrownBy(() -> sut.execute(badCommand))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(writer.toString()).isEmpty();
    }

    @Test
    void execute_rejectsNulInArgumentsAndSetSubcommandInList() {
        assertThatThrownBy(() -> sut.execute("identify", "bad\0arg"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("NUL");
        assertThatThrownBy(() -> sut.execute(List.of("set", "-feedback", "off")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("set");
        assertThat(writer.toString()).isEmpty();
    }

    @Test
    void execute_rejectsMultiByteUtf8CommandExceeding4096Bytes() {
        String cjk = "中".repeat(1360);
        assertThat(cjk.length()).isLessThan(BasicGMConnection.MAX_BATCH_COMMAND_LENGTH);
        assertThatThrownBy(() -> sut.execute("identify", "-format", cjk, "xc:white"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("UTF-8 bytes");
        assertThat(writer.toString()).isEmpty();
        assertThat(BasicGMConnection.utf8ByteLength("aé中😀")).isEqualTo(1 + 2 + 3 + 4);
    }

    @Test
    void execute_enforcesMaxOutputChars_whenFirstLineIsSentinelPrefix() throws Exception {
        when(process.getPassSentinel()).thenReturn("__GMAGICK4J_OK_0123456789abcdef__");
        when(process.getFailSentinel()).thenReturn("__GMAGICK4J_NG_0123456789abcdef__");
        BasicGMConnection bounded = new BasicGMConnection(process, Duration.ZERO, 5);
        when(process.getReader()).thenReturn(
                new BufferedReader(new StringReader("__GMAGICK4J_OK_\n__GMAGICK4J_OK_0123456789abcdef__\n")));

        assertThatThrownBy(() -> bounded.execute("identify"))
                .isInstanceOf(io.github.sokwelabs.gmagick4j.engine.GMOutputLimitExceededException.class)
                .hasMessageContaining("maximum allowed size")
                .satisfies(ex -> assertThat(
                        ((GMOutputLimitExceededException) ex).getMaxOutputChars()).isEqualTo(5));
        verify(process).destroy();
    }

    @Test
    void execute_readsBoundedOutputAcrossMultiple8KbChunks_andHandlesBareCr() throws Exception {
        String payload = "x".repeat(10_000);
        BasicGMConnection bounded = new BasicGMConnection(process, Duration.ZERO, 12_000);
        when(process.getReader()).thenReturn(new BufferedReader(new StringReader(payload + "\rOK\r")));

        assertThat(bounded.execute("identify")).isEqualTo(payload);
    }

    @Test
    void executeByList_rejectsBlankFirstElement_withoutWriting() {
        assertThatThrownBy(() -> sut.execute(List.of("   ", "arg")))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(writer.toString()).isEmpty();
    }

    @Test
    void execute_rejectsCommandExceeding4096Chars_withoutWriting() {
        String hugeArg = "a".repeat(BasicGMConnection.MAX_BATCH_COMMAND_LENGTH) + "\nidentify";
        assertThatThrownBy(() -> sut.execute("convert", hugeArg))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("4096");
        assertThat(writer.toString()).isEmpty();
    }

    @Test
    void execute_usesCustomSentinels_soOutputContainingOkAndNgIsPreserved() throws Exception {
        when(process.getPassSentinel()).thenReturn("__PASS_TOKEN__");
        when(process.getFailSentinel()).thenReturn("__FAIL_TOKEN__");
        when(reader.readLine()).thenReturn("OK", "NG", "still running", "__PASS_TOKEN__");

        String result = sut.execute("identify", "-format", "%c", "img.miff");

        assertThat(result).isEqualTo("OK" + EOL + "NG" + EOL + "still running");
    }

    @Test
    void execute_enforcesMaxOutputChars_forMultiLineOutput() throws Exception {
        BasicGMConnection bounded = new BasicGMConnection(process, Duration.ZERO, 10);
        when(process.getReader()).thenReturn(new BufferedReader(new StringReader("123456\n789012\nOK\n")));

        assertThatThrownBy(() -> bounded.execute("identify"))
                .isInstanceOf(io.github.sokwelabs.gmagick4j.engine.GMOutputLimitExceededException.class)
                .hasMessageContaining("maximum allowed size")
                .satisfies(ex -> assertThat(
                        ((GMOutputLimitExceededException) ex).getMaxOutputChars()).isEqualTo(10));
        verify(process).destroy();
    }

    @Test
    void execute_enforcesMaxOutputChars_forSingleNewlineFreeLine() throws Exception {
        BasicGMConnection bounded = new BasicGMConnection(process, Duration.ZERO, 10);
        when(process.getReader()).thenReturn(new BufferedReader(new StringReader("123456789012345")));

        assertThatThrownBy(() -> bounded.execute("identify"))
                .isInstanceOf(io.github.sokwelabs.gmagick4j.engine.GMOutputLimitExceededException.class)
                .hasMessageContaining("maximum allowed size")
                .satisfies(ex -> assertThat(
                        ((GMOutputLimitExceededException) ex).getMaxOutputChars()).isEqualTo(10));
        verify(process).destroy();
    }

    @Test
    void execute_allowsOutputExactlyMatchingMaxOutputChars_andHandlesCrLf() throws Exception {
        BasicGMConnection bounded = new BasicGMConnection(process, Duration.ZERO, 10);
        when(process.getReader()).thenReturn(new BufferedReader(new StringReader("1234567890\r\nOK\r\n")));

        assertThat(bounded.execute("identify")).isEqualTo("1234567890");
    }

    @Test
    void execute_allowsHugeTimeoutWithoutOverflow() throws Exception {
        BasicGMConnection hugeTimeout = new BasicGMConnection(process, Duration.ofDays(200_000));
        when(reader.readLine()).thenReturn("done", "OK");

        assertThat(hugeTimeout.execute("ping")).isEqualTo("done");
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "err [No such file].\nextra",
            "err [No such file].\r\nextra",
            "Unable to access file",
            "Unable to read image",
            "Unable to write image"
    })
    void execute_classifiesAllIOErrorVariantsAsIOException(String message) throws Exception {
        when(reader.readLine()).thenReturn(message, "NG");
        assertThatThrownBy(() -> sut.execute("identify")).isInstanceOf(IOException.class);
    }

    @Test
    void execute_timesOutAndDestroysProcess_whenCommandExceedsTimeout() throws Exception {
        BasicGMConnection timed = new BasicGMConnection(process, Duration.ofMillis(50));
        CountDownLatch destroyed = new CountDownLatch(1);
        doAnswer(invocation -> {
            destroyed.countDown();
            return null;
        }).when(process).destroy();
        when(reader.readLine()).thenAnswer(invocation -> {
            assertThat(destroyed.await(2, TimeUnit.SECONDS))
                    .as("Process was not destroyed by timeout")
                    .isTrue();
            throw new IOException("Stream closed");
        });

        assertThatThrownBy(() -> timed.execute("convert"))
                .isInstanceOf(GMServiceException.class)
                .hasMessageContaining("timed out");
        verify(process, atLeastOnce()).destroy();
        assertThat(timed.isAlive()).isFalse();
    }

    @Test
    void execute_timesOut_whenReaderReturnsNullAfterDestroy() throws Exception {
        BasicGMConnection timed = new BasicGMConnection(process, Duration.ofMillis(50));
        CountDownLatch destroyed = new CountDownLatch(1);
        doAnswer(invocation -> {
            destroyed.countDown();
            return null;
        }).when(process).destroy();
        when(reader.readLine()).thenAnswer(invocation -> {
            assertThat(destroyed.await(2, TimeUnit.SECONDS))
                    .as("Process was not destroyed by timeout")
                    .isTrue();
            return null;
        });

        assertThatThrownBy(() -> timed.execute("convert"))
                .isInstanceOf(GMServiceException.class)
                .hasMessageContaining("timed out");
        verify(process, atLeastOnce()).destroy();
    }

    @Test
    void execute_realProcessTimeout_doesNotDeadlockOnBufferedReaderLock() throws Exception {
        ReaderWriterProcess sleeping = new ReaderWriterProcessImpl("sleep", "5");
        BasicGMConnection timed = new BasicGMConnection(sleeping, Duration.ofMillis(100));
        long startNanos = System.nanoTime();

        assertThatThrownBy(() -> timed.execute("ping"))
                .isInstanceOf(io.github.sokwelabs.gmagick4j.engine.GMTimeoutException.class)
                .hasMessageContaining("timed out")
                .satisfies(ex -> assertThat(((io.github.sokwelabs.gmagick4j.engine.GMTimeoutException) ex).getTimeout())
                        .isEqualTo(Duration.ofMillis(100)));

        long elapsedMillis = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startNanos);
        assertThat(elapsedMillis).isLessThan(2000L);
        assertThat(sleeping.isAlive()).isFalse();
    }

    @Test
    void execute_withExplicitTimeout_overridesDefaultTimeout() throws Exception {
        // Default disabled (ZERO), short per-command timeout fires GMTimeoutException
        ReaderWriterProcess sleeping = new ReaderWriterProcessImpl("sleep", "5");
        BasicGMConnection noDefault = new BasicGMConnection(sleeping, Duration.ZERO);
        Duration shortTimeout = Duration.ofMillis(80);
        assertThatThrownBy(() -> noDefault.execute(List.of("ping"), shortTimeout))
                .isInstanceOf(io.github.sokwelabs.gmagick4j.engine.GMTimeoutException.class)
                .satisfies(ex -> assertThat(((io.github.sokwelabs.gmagick4j.engine.GMTimeoutException) ex).getTimeout())
                        .isEqualTo(shortTimeout));
        assertThat(sleeping.isAlive()).isFalse();

        // Short default timeout overridden by Duration.ZERO succeeds without timing out
        BasicGMConnection shortDefault = new BasicGMConnection(process, Duration.ofMillis(1));
        when(reader.readLine()).thenAnswer(inv -> {
            Thread.sleep(30);
            return "OK";
        });
        assertThat(shortDefault.execute(List.of("ping"), Duration.ZERO)).isEmpty();
    }

    @Override
    protected GMConnection sut() {
        return sut;
    }
}
