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

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.doCallRealMethod;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.Writer;
import java.nio.charset.StandardCharsets;

/**
 * Test cases for {@link ReaderWriterProcessImpl}.
 *
 * @author Kenneth Xu
 */
@ExtendWith(MockitoExtension.class)
class ReaderWriterProcessImplTest {
    private static final String TEXT = "some string with café";

    @Mock
    private OutputStream outputStream;
    @Mock
    private InputStream inputStream;
    @Mock
    private Process process;

    @BeforeEach
    void setup() {
        lenient().when(process.getInputStream()).thenReturn(inputStream);
        lenient().when(process.getOutputStream()).thenReturn(outputStream);
    }

    private ReaderWriterProcessImpl sut() {
        return new ReaderWriterProcessImpl(process);
    }

    private ReaderWriterProcessImpl sut(InputStream in, OutputStream out) {
        when(process.getInputStream()).thenReturn(in);
        when(process.getOutputStream()).thenReturn(out);
        return new ReaderWriterProcessImpl(process);
    }

    @Test
    void constructor_rejectsEmptyCommand() {
        assertThatThrownBy(ReaderWriterProcessImpl::new).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void getWriter_write_chokes_onStreamError() throws Exception {
        doCallRealMethod().when(outputStream).write(any(byte[].class), anyInt(), anyInt());
        doThrow(new IOException("write failed")).when(outputStream).write(anyInt());

        Writer writer = sut().getWriter();
        writer.write(TEXT);
        assertThatThrownBy(writer::flush).isInstanceOf(IOException.class);
    }

    @Test
    void getWriter_write_sendsUtf8StringToStream() throws Exception {
        ByteArrayOutputStream stream = new ByteArrayOutputStream();

        Writer writer = sut(inputStream, stream).getWriter();
        writer.write(TEXT);
        writer.flush();

        assertThat(stream.toByteArray()).isEqualTo(TEXT.getBytes(StandardCharsets.UTF_8));
    }

    @Test
    void getReader_read_chokes_onStreamError() throws Exception {
        doCallRealMethod().when(inputStream).read(any(byte[].class), anyInt(), anyInt());
        doThrow(new IOException("read failed")).when(inputStream).read();

        BufferedReader reader = sut().getReader();
        assertThatThrownBy(reader::readLine).isInstanceOf(IOException.class);
    }

    @Test
    void getReader_read_receivesUtf8StringFromStream() throws Exception {
        ByteArrayInputStream stream = new ByteArrayInputStream(TEXT.getBytes(StandardCharsets.UTF_8));

        BufferedReader reader = sut(stream, outputStream).getReader();
        assertThat(reader.readLine()).isEqualTo(TEXT);
    }

    @Test
    void isAlive_delegatesToProcess() {
        when(process.isAlive()).thenReturn(true, false);
        ReaderWriterProcessImpl impl = sut();
        assertThat(impl.isAlive()).isTrue();
        assertThat(impl.isAlive()).isFalse();
    }

    @Test
    void destroy_destroysProcessAndClosesStreams() throws Exception {
        sut().destroy();

        verify(process).destroy();
        verify(inputStream, atLeastOnce()).close();
        verify(outputStream, atLeastOnce()).close();
    }

    @Test
    void destroy_forciblyDestroysProcess_ifStillAliveAfterGracePeriod() throws Exception {
        when(process.isAlive()).thenReturn(true);
        when(process.waitFor(any(Long.class), any())).thenReturn(false);

        sut().destroy();

        verify(process).destroy();
        verify(process).destroyForcibly();
    }

    @Test
    void destroy_destroys_onStreamError() throws Exception {
        doThrow(new AssertionError("fatal close")).when(outputStream).close();

        assertThatThrownBy(() -> sut().destroy()).isInstanceOf(AssertionError.class);
        verify(process).destroy();
    }

    @Test
    void destroy_destroysAndCloses_onOutputStreamException() throws Exception {
        doThrow(new RuntimeException(TEXT)).when(outputStream).close();

        sut().destroy();

        verify(process).destroy();
        verify(inputStream, atLeastOnce()).close();
    }

    @Test
    void destroy_destroysAndCloses_onInputStreamException() throws Exception {
        doThrow(new IOException(TEXT)).when(inputStream).close();

        sut().destroy();

        verify(process).destroy();
        verify(outputStream, atLeastOnce()).close();
    }
}
