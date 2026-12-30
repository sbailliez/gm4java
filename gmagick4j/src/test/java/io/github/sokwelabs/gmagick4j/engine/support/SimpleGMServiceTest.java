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

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import io.github.sokwelabs.gmagick4j.engine.GMConnection;
import io.github.sokwelabs.gmagick4j.engine.GMException;
import io.github.sokwelabs.gmagick4j.engine.GMServiceException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

/**
 * Test cases for {@link SimpleGMService}.
 *
 * @author Kenneth Xu
 */
class SimpleGMServiceTest extends AbstractGMConnectionTest {
    private static final String CREATE_PROCESS_FAILURE = "Something bad happened";

    @Mock
    private GMProcessFactory.Builder builder;

    private SimpleGMService sut;
    private GMConnection connection;

    @Override
    @BeforeEach
    void setup() throws Exception {
        super.setup();
        ArgumentCaptor<String> gmPathCaptor = ArgumentCaptor.forClass(String.class);
        lenient().when(builder.buildFactory(gmPathCaptor.capture(), anyMap())).thenReturn(factory);
        lenient().when(factory.getProcess()).thenReturn(process);
        lenient().when(factory.getGMPath()).thenAnswer(invocation -> gmPathCaptor.getValue());
        sut = new SimpleGMService(builder);
    }

    @Test
    void getConnection_chokes_whenFactoryFails() throws Exception {
        when(factory.getProcess()).thenThrow(new IOException(CREATE_PROCESS_FAILURE));
        assertThatThrownBy(() -> sut.getConnection())
                .isInstanceOf(GMServiceException.class)
                .hasMessageContaining(CREATE_PROCESS_FAILURE);
    }

    @Test
    void execute_delegatesToConnection() throws Exception {
        String command = "some command";
        String expected = "some result";
        when(process.getWriter()).thenReturn(mockWriter);
        when(reader.readLine()).thenReturn(expected, "OK");

        String result = sut.execute(command);

        verify(mockWriter).write(command + EOL);
        assertThat(result).isEqualTo(expected);
    }

    @Test
    void executeByList_delegatesToConnection() throws Exception {
        String command = "some command";
        String expected = "some result";
        when(process.getWriter()).thenReturn(mockWriter);
        when(reader.readLine()).thenReturn(expected, "OK");

        String result = sut.execute(List.of(command));

        verify(mockWriter).write(" \"" + command + '"' + EOL);
        assertThat(result).isEqualTo(expected);
    }

    @Test
    void execute_chokes_onGMError() throws Exception {
        when(reader.readLine()).thenReturn("NG");
        assertThatThrownBy(() -> sut.execute("any")).isInstanceOf(GMException.class);
    }

    @Test
    void executeByList_chokes_onGMError() throws Exception {
        when(reader.readLine()).thenReturn("NG");
        assertThatThrownBy(() -> sut.execute(List.of("any"))).isInstanceOf(GMException.class);
    }

    @Test
    void execute_destroysProcess_onSuccess() throws Exception {
        when(reader.readLine()).thenReturn("OK");
        sut.execute("any");
        verify(process).destroy();
    }

    @Test
    void executeByList_destroysProcess_onSuccess() throws Exception {
        when(reader.readLine()).thenReturn("OK");
        sut.execute(List.of("any"));
        verify(process).destroy();
    }

    @Test
    void execute_destroysProcess_onFailure() throws Exception {
        when(reader.readLine()).thenReturn("NG");
        assertThatThrownBy(() -> sut.execute("any")).isInstanceOf(GMException.class);
        verify(process).destroy();
    }

    @Test
    void executeByList_destroysProcess_onFailure() throws Exception {
        when(reader.readLine()).thenReturn("NG");
        assertThatThrownBy(() -> sut.execute(List.of("any"))).isInstanceOf(GMException.class);
        verify(process).destroy();
    }

    @Test
    void setGMPath_chokes_onNullPath() {
        assertThatThrownBy(() -> sut.setGMPath((String) null))
                .isInstanceOf(NullPointerException.class)
                .hasMessageContaining("gmPath");
        assertThatThrownBy(() -> sut.setGMPath((Path) null))
                .isInstanceOf(NullPointerException.class)
                .hasMessageContaining("gmPath");
    }

    @Test
    void setGMPath_changesPathPassedToFactory() throws Exception {
        String expectedPath = "some path";
        sut.setGMPath(expectedPath);
        sut.getConnection();

        assertThat(sut.getGMPath()).isEqualTo(expectedPath);
        verify(builder).buildFactory(eq(expectedPath), anyMap());

        Path path = Path.of("/opt/homebrew/bin/gm");
        sut.setGMPath(path);
        assertThat(sut.getGMPath()).isEqualTo(path.toString());
        verify(builder).buildFactory(eq(path.toString()), anyMap());
    }

    @Test
    void environmentAndVersionAndMaxOutputChars_workAsExpected() throws Exception {
        sut.putEnvironment("OMP_NUM_THREADS", "1");
        assertThat(sut.getEnvironment()).containsEntry("OMP_NUM_THREADS", "1");
        sut.setEnvironment(java.util.Map.of("MAGICK_LIMIT_MEMORY", "128MiB"));
        assertThat(sut.getEnvironment()).containsOnlyKeys("MAGICK_LIMIT_MEMORY");

        sut.setMaxOutputChars(4096);
        assertThat(sut.getMaxOutputChars()).isEqualTo(4096);
        assertThatThrownBy(() -> sut.setMaxOutputChars(-1)).isInstanceOf(IllegalArgumentException.class);

        when(factory.getVersion()).thenReturn(new GMVersion(1, 3, 49));
        assertThat(sut.getGraphicsMagickVersion()).isEqualTo("1.3.49");

        sut.setCommandTimeout(java.time.Duration.ofSeconds(5));
        assertThat(sut.getCommandTimeout()).isEqualTo(java.time.Duration.ofSeconds(5));

        when(process.getReader()).thenReturn(new java.io.BufferedReader(new java.io.StringReader("OK\n")));
        assertThat(sut.isHealthy()).isTrue();

        when(process.getReader()).thenReturn(reader);
        when(reader.read()).thenThrow(new IOException("down"));
        assertThat(sut.isHealthy()).isFalse();

        when(factory.getVersion()).thenThrow(new IOException("missing gm"));
        assertThatThrownBy(() -> sut.getGraphicsMagickVersion())
                .isInstanceOf(GMServiceException.class)
                .hasMessageContaining("missing gm");
    }

    @Test
    void executionListener_andTimeoutOverride_workOnSimpleGMService() throws Exception {
        java.util.List<io.github.sokwelabs.gmagick4j.engine.GMExecutionListener.ExecutionEvent> events =
                new java.util.ArrayList<>();
        sut.setExecutionListener(events::add);
        assertThat(sut.getExecutionListener()).isNotNull();
        assertThatThrownBy(() -> sut.setExecutionListener(null)).isInstanceOf(NullPointerException.class);

        when(process.getReader()).thenReturn(
                new java.io.BufferedReader(new java.io.StringReader("ok\nOK\n")),
                new java.io.BufferedReader(new java.io.StringReader("bad\nNG\n")),
                new java.io.BufferedReader(new java.io.StringReader("ok2\nOK\n")));
        assertThat(sut.execute("identify -ping")).isEqualTo("ok");
        assertThatThrownBy(() -> sut.execute(List.of("bad"))).isInstanceOf(GMException.class);
        assertThat(sut.execute(List.of("ping"), java.time.Duration.ofSeconds(5))).isEqualTo("ok2");

        assertThat(events).extracting(io.github.sokwelabs.gmagick4j.engine.GMExecutionListener.ExecutionEvent::command)
                .containsExactly("identify", "bad", "ping");
        assertThat(events).extracting(io.github.sokwelabs.gmagick4j.engine.GMExecutionListener.ExecutionEvent::outcome)
                .containsExactly(
                        io.github.sokwelabs.gmagick4j.engine.GMExecutionListener.Outcome.SUCCESS,
                        io.github.sokwelabs.gmagick4j.engine.GMExecutionListener.Outcome.GM_ERROR,
                        io.github.sokwelabs.gmagick4j.engine.GMExecutionListener.Outcome.SUCCESS);
    }

    @Override
    protected GMConnection sut() throws Exception {
        if (connection == null) {
            connection = sut.getConnection();
        }
        return connection;
    }
}
