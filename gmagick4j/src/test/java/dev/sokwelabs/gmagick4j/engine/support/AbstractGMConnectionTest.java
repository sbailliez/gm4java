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

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.sokwelabs.gmagick4j.engine.GMConnection;
import dev.sokwelabs.gmagick4j.engine.GMException;
import dev.sokwelabs.gmagick4j.engine.GMServiceException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.BufferedReader;
import java.io.CharArrayWriter;
import java.io.IOException;
import java.io.Writer;
import java.util.Arrays;
import java.util.List;

/**
 * Common test cases for implementations of {@link GMConnection}.
 *
 * @author Kenneth Xu
 */
@ExtendWith(MockitoExtension.class)
public abstract class AbstractGMConnectionTest {
    protected static final String EOL = System.lineSeparator();
    private static final String GM_COMMAND = "convert something";

    @Mock
    protected GMProcessFactory factory;
    @Mock
    protected ReaderWriterProcess process;
    @Mock
    protected Writer mockWriter;
    protected CharArrayWriter writer;
    @Mock
    protected BufferedReader reader;

    @BeforeEach
    void setup() throws Exception {
        writer = new CharArrayWriter();
        lenient().when(process.getWriter()).thenReturn(writer);
        lenient().when(process.getReader()).thenReturn(reader);
        lenient().when(process.getPassSentinel()).thenReturn(Constants.GM_PASS);
        lenient().when(process.getFailSentinel()).thenReturn(Constants.GM_FAIL);
        lenient().when(process.isAlive()).thenReturn(true);
    }

    protected abstract GMConnection sut() throws Exception;

    @Test
    void execute_chokes_whenErrorSendingCommandToProcess() throws Exception {
        when(process.getWriter()).thenReturn(mockWriter);
        doThrow(new IOException("write failed")).when(mockWriter).write(anyString());
        assertThatThrownBy(() -> sut().execute(GM_COMMAND)).isInstanceOf(GMServiceException.class);
    }

    @Test
    void executeByList_chokes_whenErrorSendingCommandToProcess() throws Exception {
        when(process.getWriter()).thenReturn(mockWriter);
        doThrow(new IOException("write failed")).when(mockWriter).write(anyString());
        assertThatThrownBy(() -> sut().execute(List.of(GM_COMMAND))).isInstanceOf(GMServiceException.class);
    }

    @Test
    void execute_chokes_whenErrorReadingResultFromProcess() throws Exception {
        doThrow(new IOException("read failed")).when(reader).readLine();
        assertThatThrownBy(() -> sut().execute(GM_COMMAND)).isInstanceOf(GMServiceException.class);
    }

    @Test
    void executeByList_chokes_whenErrorReadingResultFromProcess() throws Exception {
        doThrow(new IOException("read failed")).when(reader).readLine();
        assertThatThrownBy(() -> sut().execute(List.of(GM_COMMAND))).isInstanceOf(GMServiceException.class);
    }

    @Test
    void execute_chokes_whenCommunicationInterrupts() throws Exception {
        assertThatThrownBy(() -> sut().execute(GM_COMMAND)).isInstanceOf(GMServiceException.class);
    }

    @Test
    void executeByList_chokes_whenCommunicationInterrupts() throws Exception {
        assertThatThrownBy(() -> sut().execute(List.of(GM_COMMAND))).isInstanceOf(GMServiceException.class);
    }

    @Test
    void execute_throwsIOException_whenGMReturnsIOError() throws Exception {
        String line1 = "error line 1";
        String line2 = "convert: Unable to open file (a.jpg) [No such file or directory].";
        when(reader.readLine()).thenReturn(line1, line2, "NG");

        assertThatThrownBy(() -> sut().execute(GM_COMMAND))
                .isInstanceOf(IOException.class)
                .hasMessageContaining(line1)
                .hasMessageContaining(line2);
    }

    @Test
    void execute_throwsIOException_whenGMReturnsModernMultiLineIOError() throws Exception {
        String line1 = "identify: Unable to open file (missing.png).";
        String line2 = "identify: Request did not return an image.";
        when(reader.readLine()).thenReturn(line1, line2, "NG");

        assertThatThrownBy(() -> sut().execute(GM_COMMAND))
                .isInstanceOf(IOException.class)
                .hasMessageContaining(line1)
                .hasMessageContaining(line2);
    }

    @Test
    void execute_throwsGMException_whenGMReturnsError() throws Exception {
        String line1 = "error line 1";
        String line2 = "line 2";
        when(reader.readLine()).thenReturn(line1, line2, "NG");

        assertThatThrownBy(() -> sut().execute(GM_COMMAND))
                .isInstanceOf(GMException.class)
                .hasMessageContaining(line1)
                .hasMessageContaining(line2);
    }

    @Test
    void executeByList_throwsGMException_whenGMReturnsError() throws Exception {
        String line1 = "error line 1";
        String line2 = "line 2";
        when(reader.readLine()).thenReturn(line1, line2, "NG");

        assertThatThrownBy(() -> sut().execute(List.of(GM_COMMAND)))
                .isInstanceOf(GMException.class)
                .hasMessageContaining(line1)
                .hasMessageContaining(line2);
    }

    @Test
    void execute_chokes_onNullCommand() throws Exception {
        assertThatThrownBy(() -> sut().execute((String) null))
                .isInstanceOf(NullPointerException.class)
                .hasMessageContaining("command")
                .hasMessageContaining("null");
    }

    @Test
    void executeByList_chokes_onNullCommand() throws Exception {
        assertThatThrownBy(() -> sut().execute((List<String>) null))
                .isInstanceOf(NullPointerException.class)
                .hasMessageContaining("command")
                .hasMessageContaining("null");
    }

    @Test
    void execute_chokes_onNullArgumentElement_beforeWriting() throws Exception {
        assertThatThrownBy(() -> sut().execute(GM_COMMAND, "arg1", null, "arg2"))
                .isInstanceOf(NullPointerException.class)
                .hasMessageContaining("null");
        assertThat(writer.toString()).isEmpty();
    }

    @Test
    void executeByList_chokes_onNullElement_beforeWriting() throws Exception {
        assertThatThrownBy(() -> sut().execute(Arrays.asList(GM_COMMAND, null)))
                .isInstanceOf(NullPointerException.class)
                .hasMessageContaining("null");
        assertThat(writer.toString()).isEmpty();
    }

    @Test
    void execute_chokes_onEmptyListCommand() throws Exception {
        assertThatThrownBy(() -> sut().execute(List.of()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("command")
                .hasMessageContaining("empty");
    }

    @Test
    void execute_sendsCommandToProcess() throws Exception {
        when(reader.readLine()).thenReturn("OK");
        String result = sut().execute(GM_COMMAND);
        assertThat(result).isEmpty();
        assertThat(writer.toString()).isEqualTo(GM_COMMAND + EOL);
    }

    @Test
    void executeByList_sendsCommandToProcess() throws Exception {
        when(reader.readLine()).thenReturn("OK");
        String result = sut().execute(List.of(GM_COMMAND));
        assertThat(result).isEmpty();
        assertThat(writer.toString()).isEqualTo(" \"" + GM_COMMAND + '"' + EOL);
    }

    @Test
    void executeNullArguments_sendsCommandToProcess() throws Exception {
        when(reader.readLine()).thenReturn("OK");
        String result = sut().execute(GM_COMMAND, (String[]) null);
        assertThat(result).isEmpty();
        assertThat(writer.toString()).isEqualTo(GM_COMMAND + EOL);
    }

    @Test
    void executeWithArguments_sendsArgumentsToProcess() throws Exception {
        when(reader.readLine()).thenReturn("OK");
        String result = sut().execute(GM_COMMAND, "arg1", "arg2");
        assertThat(result).isEmpty();
        assertThat(writer.toString()).isEqualTo(GM_COMMAND + " \"arg1\" \"arg2\"" + EOL);
    }

    @Test
    void executeWithArguments_escapesQuoteInArgument() throws Exception {
        when(reader.readLine()).thenReturn("OK");
        String result = sut().execute(GM_COMMAND, "arg with \"quotes\"");
        assertThat(result).isEmpty();
        assertThat(writer.toString()).isEqualTo(GM_COMMAND + " \"arg with \"\"quotes\"\"\"" + EOL);
    }

    @Test
    void executeWithArguments_preservesTrailingTextAfterQuote() throws Exception {
        when(reader.readLine()).thenReturn("OK");
        String result = sut().execute(GM_COMMAND, "arg with \"quotes\" and trailing text");
        assertThat(result).isEmpty();
        assertThat(writer.toString()).isEqualTo(GM_COMMAND + " \"arg with \"\"quotes\"\" and trailing text\"" + EOL);
    }

    @Test
    void execute_returns_whenGMReturns() throws Exception {
        String line1 = "error line 1";
        String line2 = "line 2";
        when(reader.readLine()).thenReturn(line1, line2, "OK");

        String result = sut().execute(GM_COMMAND);

        assertThat(result).isEqualTo(line1 + EOL + line2);
    }

    @Test
    void execute_returnsEmptyString_whenGMOutputsSingleEmptyLine() throws Exception {
        when(reader.readLine()).thenReturn("", "OK");

        String result = sut().execute(GM_COMMAND);

        assertThat(result).isEmpty();
    }

    @Test
    void execute_canHandle_largeGMResult() throws Exception {
        String large = "a".repeat(10_000);
        when(reader.readLine()).thenReturn(large, "OK");

        String result = sut().execute(GM_COMMAND);

        assertThat(result).isEqualTo(large);
    }

    @Test
    void execute_chokes_afterClose() throws Exception {
        sut().close();
        assertThatThrownBy(() -> sut().execute(GM_COMMAND))
                .isInstanceOf(GMServiceException.class)
                .hasMessageContaining("closed");
    }

    @Test
    void executeByList_chokes_afterClose() throws Exception {
        sut().close();
        assertThatThrownBy(() -> sut().execute(List.of(GM_COMMAND)))
                .isInstanceOf(GMServiceException.class)
                .hasMessageContaining("closed");
    }

    @Test
    void close_destroysProcess() throws Exception {
        sut().close();
        verify(process).destroy();
    }

    @Test
    void close_canBeCalledMultipleTimes() throws Exception {
        sut().close();
        sut().close();
        verify(process, times(1)).destroy();
    }
}
