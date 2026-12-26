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
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.gm4java.engine.GMServiceException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.Writer;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Test cases for {@link GMConnectionPool}.
 *
 * @author Kenneth Xu
 */
@ExtendWith(MockitoExtension.class)
class GMConnectionPoolTest {
    private static final String READER_WRITER_PROCESS_FAILURE = "Something bad happened";
    private static final String GM_COMMAND = "convert something";

    @Mock
    private Writer writer;
    @Mock
    private BufferedReader reader;
    @Mock
    private ReaderWriterProcess process;
    @Mock
    private GMProcessFactory factory;
    @Mock
    private GMProcessFactory.Builder builder;

    private GMConnectionPoolConfig config;
    private GMConnectionPool sut;

    @BeforeEach
    void setup() throws Exception {
        config = new GMConnectionPoolConfig();

        lenient().when(reader.readLine()).thenReturn("OK");
        lenient().when(process.getWriter()).thenReturn(writer);
        lenient().when(process.getReader()).thenReturn(reader);
        lenient().when(process.getPassSentinel()).thenReturn(Constants.GM_PASS);
        lenient().when(process.getFailSentinel()).thenReturn(Constants.GM_FAIL);
        lenient().when(process.isAlive()).thenReturn(true);
        ArgumentCaptor<String> gmPathCaptor = ArgumentCaptor.forClass(String.class);
        lenient().when(builder.buildFactory(gmPathCaptor.capture(), anyMap())).thenReturn(factory);
        lenient().when(factory.getProcess()).thenReturn(process);
        lenient().when(factory.getGMPath()).thenAnswer(invocation -> gmPathCaptor.getValue());

        sut = new GMConnectionPool(config);
        sut.setProcessFactoryBuilder(builder);
    }

    @AfterEach
    void teardown() {
        if (sut != null) {
            sut.close();
        }
    }

    @Test
    void constructor_chokes_onNullConfig() {
        assertThatThrownBy(() -> new GMConnectionPool(null))
                .isInstanceOf(NullPointerException.class)
                .hasMessageContaining("config");
    }

    @Test
    void borrowObject_chokes_whenCreateReaderWriterFails() throws Exception {
        when(factory.getProcess()).thenThrow(new IOException(READER_WRITER_PROCESS_FAILURE));

        assertThatThrownBy(() -> sut.borrowObject())
                .isInstanceOf(GMServiceException.class)
                .hasMessageContaining(READER_WRITER_PROCESS_FAILURE);
    }

    @Test
    void borrowObject_propagatesRuntimeException() throws Exception {
        when(factory.getProcess()).thenThrow(new NullPointerException(READER_WRITER_PROCESS_FAILURE));

        assertThatThrownBy(() -> sut.borrowObject())
                .isInstanceOf(NullPointerException.class)
                .hasMessageContaining(READER_WRITER_PROCESS_FAILURE);
    }

    @Test
    void borrowObject_doesNotReturnUnhealthyConnection() throws Exception {
        when(reader.readLine()).thenThrow(new IOException(READER_WRITER_PROCESS_FAILURE));
        PooledGMConnection connection = sut.borrowObject();
        assertThatThrownBy(() -> connection.execute(GM_COMMAND)).isInstanceOf(GMServiceException.class);
        sut.releaseObject(connection);

        PooledGMConnection connection2 = sut.borrowObject();

        assertThat(connection2).isNotSameAs(connection);
        connection2.ensureHealthy();
    }

    @Test
    void setEvictAfterNumberOfUse_limitsTheUseOfConnection() throws Exception {
        PooledGMConnection connection = sut.borrowObject();
        int limit = 5;
        sut.setEvictAfterNumberOfUse(limit);
        for (int i = 0; i <= limit; i++) {
            connection.execute(GM_COMMAND);
        }
        sut.releaseObject(connection);

        PooledGMConnection connection2 = sut.borrowObject();

        assertThat(connection2).isNotSameAs(connection);
        connection2.ensureHealthy();
    }

    @Test
    void pingValidation_doesNotCountTowardEvictAfterNumberOfUse() throws Exception {
        sut.setTestOnBorrow(true);
        sut.setTestOnReturn(true);
        sut.setEvictAfterNumberOfUse(2);

        PooledGMConnection connection = sut.borrowObject();
        connection.execute(GM_COMMAND);
        sut.releaseObject(connection);

        PooledGMConnection reused = sut.borrowObject();
        assertThat(reused).isSameAs(connection);
        reused.execute(GM_COMMAND);
        sut.releaseObject(reused);

        PooledGMConnection stillHealthy = sut.borrowObject();
        assertThat(stillHealthy).isSameAs(connection);
    }

    @Test
    void borrowObject_reusesObjectReturnedToPool() throws Exception {
        PooledGMConnection connection = sut.borrowObject();
        sut.returnObject(connection);

        PooledGMConnection connection2 = sut.borrowObject();

        assertThat(connection2).isSameAs(connection);
    }

    @Test
    void setTestOnX_noEffect_whenOff() throws Exception {
        lenient().when(reader.readLine()).thenThrow(new IOException(READER_WRITER_PROCESS_FAILURE));
        sut.setTestOnBorrow(false);
        sut.setTestOnReturn(false);

        PooledGMConnection connection = sut.borrowObject();
        sut.returnObject(connection);
        PooledGMConnection connection2 = sut.borrowObject();

        assertThat(connection2).isSameAs(connection);
    }

    @Test
    void setTestOnBorrow_removesTestFailedConnection() throws Exception {
        when(reader.readLine()).thenReturn("OK", "NG", "OK");
        sut.setTestOnBorrow(true);

        PooledGMConnection connection = sut.borrowObject();
        sut.returnObject(connection);
        PooledGMConnection connection2 = sut.borrowObject();

        assertThat(connection2).isNotSameAs(connection);
    }

    @Test
    void setTestOnReturn_removesTestFailedConnection() throws Exception {
        when(reader.readLine()).thenReturn("NG", "OK");
        sut.setTestOnReturn(true);

        PooledGMConnection connection = sut.borrowObject();
        sut.returnObject(connection);
        PooledGMConnection connection2 = sut.borrowObject();

        assertThat(connection2).isNotSameAs(connection);
    }

    @Test
    void borrowObject_evictsConnectionWhoseProcessDied() throws Exception {
        ReaderWriterProcess deadProcess = mock(ReaderWriterProcess.class);
        ReaderWriterProcess aliveProcess = mock(ReaderWriterProcess.class);
        when(deadProcess.isAlive()).thenReturn(true, false);
        when(aliveProcess.isAlive()).thenReturn(true);
        when(factory.getProcess()).thenReturn(deadProcess, aliveProcess);

        PooledGMConnection connection = sut.borrowObject();
        sut.returnObject(connection);

        PooledGMConnection replacement = sut.borrowObject();

        assertThat(replacement).isNotSameAs(connection);
        verify(deadProcess).destroy();
    }

    @Test
    void setGMPath_chokes_onNullPath() {
        assertThatThrownBy(() -> sut.setGMPath(null))
                .isInstanceOf(NullPointerException.class)
                .hasMessageContaining("gmPath");
    }

    @Test
    void setGMPath_changesCommandSentToGM() throws Exception {
        String gmPath = "random string";
        sut.setGMPath(gmPath);

        sut.borrowObject();

        assertThat(sut.getGMPath()).isEqualTo(gmPath);
        verify(builder).buildFactory(eq(gmPath), anyMap());
    }

    @Test
    @SuppressWarnings("deprecation")
    void config_mapsWhenExhaustedActionToPool2() {
        GMConnectionPoolConfig failConfig = new GMConnectionPoolConfig();
        failConfig.setWhenExhaustedAction(WhenExhaustedAction.FAIL);
        assertThat(failConfig.toPool2Config().getBlockWhenExhausted()).isFalse();

        GMConnectionPoolConfig blockConfig = new GMConnectionPoolConfig();
        blockConfig.setWhenExhaustedAction(WhenExhaustedAction.BLOCK);
        assertThat(blockConfig.toPool2Config().getBlockWhenExhausted()).isTrue();

        GMConnectionPoolConfig growConfig = new GMConnectionPoolConfig();
        growConfig.setMaxActive(2);
        growConfig.setWhenExhaustedAction(WhenExhaustedAction.GROW);
        assertThat(growConfig.toPool2Config().getBlockWhenExhausted()).isFalse();
        assertThat(growConfig.toPool2Config().getMaxTotal()).isEqualTo(-1);
        @SuppressWarnings("deprecation")
        GMConnectionPoolConfig config2 = GMConnectionPoolConfig.builder()
                .maxActive(4)
                .maxIdle(2)
                .minIdle(1)
                .whenExhaustedAction(WhenExhaustedAction.BLOCK)
                .maxWait(java.time.Duration.ofSeconds(5))
                .testOnGet(true)
                .testOnReturn(true)
                .testWhileIdle(true)
                .timeBetweenEvictionRuns(java.time.Duration.ofMinutes(1))
                .numTestsPerEvictionRun(2)
                .minEvictableIdleDuration(java.time.Duration.ofMinutes(5))
                .softMinEvictableIdleDuration(java.time.Duration.ofMinutes(2))
                .lifo(false)
                .jmxEnabled(false)
                .gmPath("/opt/gm")
                .evictAfterNumberOfUse(100)
                .commandTimeout(java.time.Duration.ofSeconds(30))
                .maxConnectionLifetime(java.time.Duration.ofMinutes(10))
                .maxOutputChars(65536)
                .openMpThreads(1)
                .tempDirectory(java.nio.file.Path.of("/tmp"))
                .memoryLimit("256MiB")
                .mapLimit("512MiB")
                .diskLimit("1GiB")
                .pixelsLimit("100MP")
                .widthLimit("10KP")
                .heightLimit("10KP")
                .environment("CUSTOM", "value")
                .build();

        assertThat(config2.getMaxActive()).isEqualTo(4);
        assertThat(config2.getMaxIdle()).isEqualTo(2);
        assertThat(config2.getMinIdle()).isEqualTo(1);
        assertThat(config2.getWhenExhaustedAction()).isEqualTo(WhenExhaustedAction.BLOCK);
        assertThat(config2.getMaxWaitDuration()).isEqualTo(java.time.Duration.ofSeconds(5));
        assertThat(config2.getTestOnGet()).isTrue();
        assertThat(config2.getTestOnReturn()).isTrue();
        assertThat(config2.getTestWhileIdle()).isTrue();
        assertThat(config2.getTimeBetweenEvictionRuns()).isEqualTo(java.time.Duration.ofMinutes(1));
        assertThat(config2.getNumTestsPerEvictionRun()).isEqualTo(2);
        assertThat(config2.getMinEvictableIdleDuration()).isEqualTo(java.time.Duration.ofMinutes(5));
        assertThat(config2.getSoftMinEvictableIdleDuration()).isEqualTo(java.time.Duration.ofMinutes(2));
        assertThat(config2.isLifo()).isFalse();
        assertThat(config2.isJmxEnabled()).isFalse();
        assertThat(config2.getGMPath()).isEqualTo("/opt/gm");
        assertThat(config2.getEvictAfterNumberOfUse()).isEqualTo(100);
        assertThat(config2.getCommandTimeout()).isEqualTo(java.time.Duration.ofSeconds(30));
        assertThat(config2.getMaxConnectionLifetime()).isEqualTo(java.time.Duration.ofMinutes(10));
        assertThat(config2.getMaxOutputChars()).isEqualTo(65536);
        assertThat(config2.getEnvironment())
                .containsEntry("OMP_NUM_THREADS", "1")
                .containsEntry("MAGICK_TMPDIR", "/tmp")
                .containsEntry("MAGICK_MEMORY_LIMIT", "256MiB")
                .containsEntry("MAGICK_MAP_LIMIT", "512MiB")
                .containsEntry("MAGICK_DISK_LIMIT", "1GiB")
                .containsEntry("MAGICK_PIXELS_LIMIT", "100MP")
                .containsEntry("MAGICK_WIDTH_LIMIT", "10KP")
                .containsEntry("MAGICK_HEIGHT_LIMIT", "10KP")
                .containsEntry("CUSTOM", "value");

        assertThatThrownBy(() -> config2.setOpenMpThreads(0)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> config2.setMaxOutputChars(-1)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void close_destroysAllProcesses() throws Exception {
        int processCount = 3;
        PooledGMConnection[] pooled = new PooledGMConnection[processCount];
        ReaderWriterProcess[] processes = new ReaderWriterProcess[processCount];
        for (int i = 0; i < processCount; i++) {
            processes[i] = mock(ReaderWriterProcess.class);
            when(processes[i].isAlive()).thenReturn(true);
        }
        AtomicInteger index = new AtomicInteger();
        when(factory.getProcess()).thenAnswer(invocation -> processes[index.getAndIncrement()]);

        for (int i = 0; i < processCount; i++) {
            pooled[i] = sut.borrowObject();
        }
        for (int i = 0; i < processCount; i++) {
            sut.returnObject(pooled[i]);
        }

        sut.close();

        for (int i = 0; i < processCount; i++) {
            verify(processes[i]).destroy();
        }
    }
}
