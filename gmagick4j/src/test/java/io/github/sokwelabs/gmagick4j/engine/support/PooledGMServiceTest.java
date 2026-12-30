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
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import io.github.sokwelabs.gmagick4j.engine.GMConnection;
import io.github.sokwelabs.gmagick4j.engine.GMException;
import io.github.sokwelabs.gmagick4j.engine.GMServiceException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

/**
 * Test cases for {@link PooledGMService}.
 *
 * @author Kenneth Xu
 */
@ExtendWith(MockitoExtension.class)
class PooledGMServiceTest {
    private static final String PATH_TO_GM = "path to gm";
    private static final String CREATE_PROCESS_FAILURE = "Something bad happened";
    private static final String GM_COMMAND = "convert something";

    @Mock
    private GMConnectionPool pool;
    @Mock
    private PooledGMConnection connection;

    private PooledGMService sut;

    @BeforeEach
    void setup() throws Exception {
        lenient().when(pool.borrowObject()).thenReturn(connection);
        lenient().when(pool.getExecutionListener()).thenReturn(io.github.sokwelabs.gmagick4j.engine.GMExecutionListener.NOOP);
        sut = new PooledGMService(pool);
    }

    @Test
    void constructor_chokes_onNullConfig() {
        assertThatThrownBy(() -> new PooledGMService((GMConnectionPoolConfig) null))
                .isInstanceOf(NullPointerException.class)
                .hasMessageContaining("config");
    }

    @Test
    void constructor_passesConfigToPool() throws Exception {
        GMConnectionPoolConfig config = new GMConnectionPoolConfig();
        config.setGMPath(PATH_TO_GM);
        try (PooledGMService service = new PooledGMService(config)) {
            ReaderWriterProcess process = mock(ReaderWriterProcess.class);
            when(process.isAlive()).thenReturn(true);
            GMProcessFactory factory = mock(GMProcessFactory.class);
            when(factory.getProcess()).thenReturn(process);
            GMProcessFactory.Builder builder = mock(GMProcessFactory.Builder.class);
            when(builder.buildFactory(eq(PATH_TO_GM), anyMap())).thenReturn(factory);

            service.setProcessFactoryBuilder(builder);
            try (GMConnection c = service.getConnection()) {
                assertThat(service.getNumActive()).isEqualTo(1);
                assertThat(c).isNotNull();
            }
            assertThat(service.getNumIdle()).isEqualTo(1);
            verify(builder).buildFactory(eq(PATH_TO_GM), anyMap());
        }
    }

    @Test
    void getConnection_chokes_whenBorrowObjectChokes() throws Exception {
        when(pool.borrowObject()).thenThrow(new GMServiceException(CREATE_PROCESS_FAILURE));
        assertThatThrownBy(() -> sut.getConnection())
                .isInstanceOf(GMServiceException.class)
                .hasMessageContaining(CREATE_PROCESS_FAILURE);
    }

    @Test
    void getConnection_close_returnsBorrowedConnectionInsteadOfClosingIt() throws Exception {
        GMConnection c = sut.getConnection();
        c.close();

        verify(connection, never()).close();
        verify(pool).releaseObject(connection);
    }

    @Test
    void getConnection_close_canBeCalledMultipleTimes() throws Exception {
        GMConnection p = sut.getConnection();
        p.close();
        p.close();
        verify(pool).releaseObject(connection);
    }

    @Test
    void getConnection_execute_chokes_afterClose() throws Exception {
        GMConnection p = sut.getConnection();
        p.close();

        assertThatThrownBy(() -> p.execute(GM_COMMAND))
                .isInstanceOf(GMServiceException.class)
                .hasMessageContaining("closed");
    }

    @Test
    void getConnection_executeByList_chokes_afterClose() throws Exception {
        GMConnection p = sut.getConnection();
        p.close();

        assertThatThrownBy(() -> p.execute(List.of(GM_COMMAND)))
                .isInstanceOf(GMServiceException.class)
                .hasMessageContaining("closed");
    }

    @Test
    void getConnection_execute_delegatesToBorrowedConnection() throws Exception {
        String expected = "result 9465";
        when(connection.execute(GM_COMMAND)).thenReturn(expected);
        try (GMConnection p = sut.getConnection()) {
            assertThat(p.execute(GM_COMMAND)).isEqualTo(expected);
        }
        verify(connection).execute(GM_COMMAND);
    }

    @Test
    void getConnection_executeByList_delegatesToBorrowedConnection() throws Exception {
        String expected = "result 9465";
        List<String> command = List.of(GM_COMMAND);
        when(connection.execute(command)).thenReturn(expected);
        try (GMConnection p = sut.getConnection()) {
            assertThat(p.execute(command)).isEqualTo(expected);
        }
        verify(connection).execute(command);
    }

    @Test
    void execute_chokes_whenBorrowObjectChokes() throws Exception {
        when(pool.borrowObject()).thenThrow(new GMServiceException(CREATE_PROCESS_FAILURE));
        assertThatThrownBy(() -> sut.execute(GM_COMMAND))
                .isInstanceOf(GMServiceException.class)
                .hasMessageContaining(CREATE_PROCESS_FAILURE);
    }

    @Test
    void executeByList_chokes_whenBorrowObjectChokes() throws Exception {
        when(pool.borrowObject()).thenThrow(new GMServiceException(CREATE_PROCESS_FAILURE));
        assertThatThrownBy(() -> sut.execute(List.of(GM_COMMAND)))
                .isInstanceOf(GMServiceException.class)
                .hasMessageContaining(CREATE_PROCESS_FAILURE);
    }

    @Test
    void execute_delegatesToBorrowedConnection() throws Exception {
        String expected = "result 9465";
        when(connection.execute(GM_COMMAND)).thenReturn(expected);
        assertThat(sut.execute(GM_COMMAND)).isEqualTo(expected);
        verify(connection).execute(GM_COMMAND);
        verify(pool).releaseObject(connection);
    }

    @Test
    void executeByList_delegatesToBorrowedConnection() throws Exception {
        String expected = "result 9465";
        List<String> command = List.of(GM_COMMAND);
        when(connection.execute(command)).thenReturn(expected);
        assertThat(sut.execute(command)).isEqualTo(expected);
        verify(connection).execute(command);
        verify(pool).releaseObject(connection);
    }

    @Test
    void execute_releasesBorrowedConnection_onError() throws Exception {
        when(connection.execute(GM_COMMAND)).thenThrow(new GMException("bad"));
        assertThatThrownBy(() -> sut.execute(GM_COMMAND)).isInstanceOf(GMException.class);
        verify(pool).releaseObject(connection);
    }

    @Test
    void execute_preservesOriginalException_whenConnectionBecomesUnhealthy() throws Exception {
        GMConnectionPoolConfig config = new GMConnectionPoolConfig();
        try (PooledGMService realService = new PooledGMService(config)) {
            ReaderWriterProcess process = mock(ReaderWriterProcess.class);
            when(process.isAlive()).thenReturn(true);
            when(process.getWriter()).thenReturn(mock(java.io.Writer.class));
            when(process.getPassSentinel()).thenReturn(Constants.GM_PASS);
            when(process.getFailSentinel()).thenReturn(Constants.GM_FAIL);
            java.io.BufferedReader reader = mock(java.io.BufferedReader.class);
            when(reader.readLine()).thenThrow(new IllegalStateException("original root cause"));
            when(process.getReader()).thenReturn(reader);
            GMProcessFactory factory = mock(GMProcessFactory.class);
            when(factory.getProcess()).thenReturn(process);
            realService.setProcessFactoryBuilder(path -> factory);

            assertThatThrownBy(() -> realService.execute(GM_COMMAND))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessage("original root cause");
            verify(process).destroy();
            assertThat(realService.getNumActive()).isZero();
        }
    }

    @Test
    void isHealthy_usesPingWithoutIncrementingUseCount() throws Exception {
        when(connection.ping()).thenReturn(true, false);
        assertThat(sut.isHealthy()).isTrue();
        assertThat(sut.isHealthy()).isFalse();
        verify(pool, org.mockito.Mockito.times(2)).releaseObject(connection);
    }

    @Test
    void isHealthy_returnsFalse_whenBorrowFails() throws Exception {
        when(pool.borrowObject()).thenThrow(new GMServiceException("down"));
        assertThat(sut.isHealthy()).isFalse();
    }

    @Test
    void operabilityMethods_delegateToPool() throws Exception {
        PoolStats stats = new PoolStats(1, 2, 0, 3, 10, 9, 1, java.time.Duration.ofMillis(5));
        when(pool.getPoolStats()).thenReturn(stats);
        when(pool.getGraphicsMagickVersion()).thenReturn(new GMVersion(1, 3, 49));

        sut.preparePool();
        verify(pool).preparePoolSafely();
        assertThat(sut.getGraphicsMagickVersion()).isEqualTo("1.3.49");
        assertThat(sut.getPoolStats()).isEqualTo(stats);
    }

    @Test
    void close_closesUnderlyingPool() {
        sut.close();
        verify(pool).close();
    }

    @Test
    void metrics_delegateToPool() {
        when(pool.getNumActive()).thenReturn(2);
        when(pool.getNumIdle()).thenReturn(3);
        when(pool.getNumWaiters()).thenReturn(1);

        assertThat(sut.getNumActive()).isEqualTo(2);
        assertThat(sut.getNumIdle()).isEqualTo(3);
        assertThat(sut.getNumWaiters()).isEqualTo(1);
    }

    @Test
    void executionListener_recordsOutcomesAndSwallowsListenerFailures() throws Exception {
        java.util.List<io.github.sokwelabs.gmagick4j.engine.GMExecutionListener.ExecutionEvent> events =
                new java.util.ArrayList<>();
        when(pool.getExecutionListener()).thenReturn(events::add);
        java.time.Duration timeout = java.time.Duration.ofSeconds(2);
        List<String> cmd = List.of("identify", "-ping");

        when(connection.execute("identify -ping")).thenReturn("ok");
        assertThat(sut.execute("identify -ping")).isEqualTo("ok");

        when(connection.execute(cmd, timeout)).thenThrow(new io.github.sokwelabs.gmagick4j.engine.GMTimeoutException(timeout));
        assertThatThrownBy(() -> sut.execute(cmd, timeout))
                .isInstanceOf(io.github.sokwelabs.gmagick4j.engine.GMTimeoutException.class);

        when(connection.execute(cmd)).thenThrow(new io.github.sokwelabs.gmagick4j.engine.GMOutputLimitExceededException(10));
        assertThatThrownBy(() -> sut.execute(cmd))
                .isInstanceOf(io.github.sokwelabs.gmagick4j.engine.GMOutputLimitExceededException.class);

        when(connection.execute("convert")).thenThrow(new java.io.IOException("no file"));
        assertThatThrownBy(() -> sut.execute("convert")).isInstanceOf(java.io.IOException.class);

        when(connection.execute("bad")).thenThrow(new GMException("bad"));
        assertThatThrownBy(() -> sut.execute("bad")).isInstanceOf(GMException.class);

        // ConnectionWrapper also reports to the listener
        when(connection.execute("version")).thenReturn("1.3.49");
        try (GMConnection wrapper = sut.getConnection()) {
            assertThat(wrapper.execute("version")).isEqualTo("1.3.49");
            assertThat(wrapper.execute(cmd, java.time.Duration.ofSeconds(5))).isNull();
        }

        // Borrow failure emits SERVICE_ERROR
        when(pool.borrowObject()).thenThrow(new GMServiceException("exhausted"));
        assertThatThrownBy(() -> sut.execute("ping")).isInstanceOf(GMServiceException.class);

        assertThat(events).extracting(io.github.sokwelabs.gmagick4j.engine.GMExecutionListener.ExecutionEvent::outcome)
                .containsExactly(
                        io.github.sokwelabs.gmagick4j.engine.GMExecutionListener.Outcome.SUCCESS,
                        io.github.sokwelabs.gmagick4j.engine.GMExecutionListener.Outcome.TIMEOUT,
                        io.github.sokwelabs.gmagick4j.engine.GMExecutionListener.Outcome.OUTPUT_LIMIT_EXCEEDED,
                        io.github.sokwelabs.gmagick4j.engine.GMExecutionListener.Outcome.IO_ERROR,
                        io.github.sokwelabs.gmagick4j.engine.GMExecutionListener.Outcome.GM_ERROR,
                        io.github.sokwelabs.gmagick4j.engine.GMExecutionListener.Outcome.SUCCESS,
                        io.github.sokwelabs.gmagick4j.engine.GMExecutionListener.Outcome.SUCCESS,
                        io.github.sokwelabs.gmagick4j.engine.GMExecutionListener.Outcome.SERVICE_ERROR);

        // Listener RuntimeException must not break execution or pool release
        org.mockito.Mockito.doReturn(connection).when(pool).borrowObject();
        when(pool.getExecutionListener()).thenReturn(event -> {
            throw new IllegalStateException("listener boom");
        });
        assertThat(sut.execute("version")).isEqualTo("1.3.49");
    }
}
