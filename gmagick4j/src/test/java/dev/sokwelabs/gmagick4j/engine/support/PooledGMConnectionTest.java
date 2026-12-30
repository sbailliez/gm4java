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
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

import dev.sokwelabs.gmagick4j.engine.GMConnection;
import dev.sokwelabs.gmagick4j.engine.GMException;
import dev.sokwelabs.gmagick4j.engine.GMServiceException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;

import java.io.IOException;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Test cases for {@link PooledGMConnection}.
 *
 * @author Kenneth Xu
 */
class PooledGMConnectionTest extends AbstractGMConnectionTest {
    private static final String READER_WRITER_PROCESS_FAILURE = "Something bad happened";
    private static final String GM_COMMAND = "convert something";

    @Mock
    private GMConnectionPool pool;

    private PooledGMConnection sut;

    @Override
    @BeforeEach
    void setup() throws Exception {
        super.setup();
        lenient().when(pool.createProcess()).thenReturn(process);
        lenient().when(pool.getCommandTimeout()).thenReturn(Duration.ZERO);
        sut = new PooledGMConnection(pool);
    }

    @Test
    void constructor_chokes_onNullPool() {
        assertThatThrownBy(() -> new PooledGMConnection(null))
                .isInstanceOf(NullPointerException.class)
                .hasMessageContaining("pool");
    }

    @Test
    void constructor_chokes_whenCreateReaderWriterFails() throws Exception {
        when(pool.createProcess()).thenThrow(new GMServiceException(READER_WRITER_PROCESS_FAILURE));

        assertThatThrownBy(() -> new PooledGMConnection(pool))
                .isInstanceOf(GMServiceException.class)
                .hasMessageContaining(READER_WRITER_PROCESS_FAILURE);
    }

    @Test
    void ensureHealthy_happyDay_whenWithinLimit() throws Exception {
        int limit = 10;
        when(pool.getEvictAfterNumberOfUse()).thenReturn(limit);
        executeCommands(limit);
        sut.ensureHealthy();
    }

    @Test
    void ensureHealthy_happyDay_onNoLimit() throws Exception {
        when(pool.getEvictAfterNumberOfUse()).thenReturn(0);
        executeCommands(10);
        sut.ensureHealthy();
    }

    @Test
    void ensureHealthy_chokes_whenOutOfLimit() throws Exception {
        int limit = 10;
        when(pool.getEvictAfterNumberOfUse()).thenReturn(limit);
        executeCommands(limit + 1);
        assertThatThrownBy(() -> sut.ensureHealthy()).isInstanceOf(GMServiceException.class);
    }

    @Test
    void ping_doesNotIncrementCommandCount() throws Exception {
        when(pool.getEvictAfterNumberOfUse()).thenReturn(1);
        when(reader.readLine()).thenReturn("OK");

        assertThat(sut.ping()).isTrue();
        assertThat(sut.ping()).isTrue();
        sut.execute(GM_COMMAND);
        sut.ensureHealthy();
    }

    @Test
    void ensureHealthy_chokes_whenProcessDied() {
        when(process.isAlive()).thenReturn(false);
        assertThat(sut.isHealthy()).isFalse();
        assertThatThrownBy(() -> sut.ensureHealthy())
                .isInstanceOf(GMServiceException.class)
                .hasMessageContaining("alive");
    }

    @Test
    void ensureHealthy_chokes_whenMaxConnectionLifetimeExceeded() throws Exception {
        AtomicLong clock = new AtomicLong(0L);
        when(pool.getMaxConnectionLifetime()).thenReturn(Duration.ofSeconds(10));
        PooledGMConnection aged = new PooledGMConnection(pool, clock::get);

        assertThat(aged.isHealthy()).isTrue();
        aged.ensureHealthy();

        clock.set(Duration.ofSeconds(10).toNanos());
        assertThat(aged.isHealthy()).isFalse();
        assertThatThrownBy(aged::ensureHealthy)
                .isInstanceOf(GMServiceException.class)
                .hasMessageContaining("lifetime");
    }

    @Test
    void ensureHealthy_handlesForeverMaxConnectionLifetimeWithoutOverflow() throws Exception {
        when(pool.getMaxConnectionLifetime()).thenReturn(java.time.temporal.ChronoUnit.FOREVER.getDuration());
        assertThat(sut.isHealthy()).isTrue();
        sut.ensureHealthy();
    }

    @Test
    void execute_nullArgumentElement_doesNotPoisonHealthyConnection() throws Exception {
        when(pool.getEvictAfterNumberOfUse()).thenReturn(1);
        when(reader.readLine()).thenReturn("OK");

        assertThatThrownBy(() -> sut.execute(GM_COMMAND, "ok", null))
                .isInstanceOf(NullPointerException.class);
        assertThat(sut.isHealthy()).isTrue();
        sut.execute(GM_COMMAND);
        sut.ensureHealthy();
    }

    @Test
    void execute_oversizedCommand_doesNotPoisonHealthyConnection() throws Exception {
        when(pool.getEvictAfterNumberOfUse()).thenReturn(1);
        when(reader.readLine()).thenReturn("OK");

        assertThatThrownBy(() -> sut.execute("convert", "a".repeat(5000)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(sut.isHealthy()).isTrue();
        sut.execute(GM_COMMAND);
        sut.ensureHealthy();
    }

    @Test
    void execute_failsFast_whenConnectionAlreadyPoisoned() throws Exception {
        when(reader.readLine()).thenThrow(new IOException("broken pipe"));
        assertThatThrownBy(() -> sut.execute(GM_COMMAND)).isInstanceOf(GMServiceException.class);
        assertThatThrownBy(() -> sut.execute(GM_COMMAND)).isInstanceOf(GMServiceException.class);
    }

    @Test
    void ensureHealthy_chokes_whenServiceExceptionWasThrown() throws Exception {
        when(reader.readLine()).thenThrow(new IOException("boom"));
        assertThatThrownBy(() -> sut.execute(GM_COMMAND)).isInstanceOf(GMServiceException.class);
        assertThatThrownBy(() -> sut.ensureHealthy()).isInstanceOf(GMServiceException.class);
    }

    @Test
    void ensureHealthy_happyDay_whenGMExceptionWasThrown() throws Exception {
        when(reader.readLine()).thenReturn("NG");
        assertThatThrownBy(() -> sut.execute(GM_COMMAND)).isInstanceOf(GMException.class);
        sut.ensureHealthy();
    }

    @Test
    void ensureHealthy_chokes_whenRuntimeExceptionWasThrown() throws Exception {
        when(reader.readLine()).thenThrow(new RuntimeException("boom"));
        assertThatThrownBy(() -> sut.execute(GM_COMMAND)).isInstanceOf(RuntimeException.class);
        assertThatThrownBy(() -> sut.ensureHealthy()).isInstanceOf(GMServiceException.class);
    }

    @Test
    void ensureHealthy_chokes_whenErrorWasThrown() throws Exception {
        when(reader.readLine()).thenThrow(new Error("fatal"));
        assertThatThrownBy(() -> sut.execute(GM_COMMAND)).isInstanceOf(Error.class);
        assertThatThrownBy(() -> sut.ensureHealthy()).isInstanceOf(GMServiceException.class);
    }

    private void executeCommands(int count) throws Exception {
        when(reader.readLine()).thenReturn("OK");
        for (int i = 0; i < count; i++) {
            sut.execute(GM_COMMAND);
        }
    }

    @Override
    protected GMConnection sut() {
        return sut;
    }
}
