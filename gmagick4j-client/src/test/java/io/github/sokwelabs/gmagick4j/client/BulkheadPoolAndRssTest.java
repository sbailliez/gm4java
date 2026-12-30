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
package io.github.sokwelabs.gmagick4j.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.time.Duration;
import java.util.List;
import java.util.OptionalLong;
import java.util.concurrent.atomic.AtomicLong;

class BulkheadPoolAndRssTest {

    @Test
    void rssReader_parsesProcStatusAndPsOutput() {
        String procStatus = """
                Name:\tgm
                VmPeak:\t  123456 kB
                VmRSS:\t   42100 kB
                Threads:\t1
                """;
        assertThat(ProcessRssReader.parseProcStatusVmRss(procStatus))
                .isEqualTo(OptionalLong.of(42100L * 1024L));
        assertThat(ProcessRssReader.parseProcStatusVmRss("Name:\tgm\n")).isEmpty();
        assertThat(ProcessRssReader.parsePsRssKb("  15360 \n"))
                .isEqualTo(OptionalLong.of(15360L * 1024L));
        assertThat(ProcessRssReader.parsePsRssKb("   ")).isEmpty();
        assertThat(ProcessRssReader.SYSTEM.readRssBytes(-1L)).isEmpty();
        OptionalLong selfRss = ProcessRssReader.SYSTEM.readRssBytes(ProcessHandle.current().pid());
        if (java.nio.file.Files.isReadable(java.nio.file.Path.of("/proc/self/status"))) {
            assertThat(selfRss).isPresent();
        }
        selfRss.ifPresent(value -> assertThat(value).isPositive());
    }

    @Test
    void pool_retiresWorkerOnRssUseCountLifetimeAndError() {
        AtomicLong clock = new AtomicLong(0L);
        AtomicLong fakeRss = new AtomicLong(100L);
        BatchWorker worker = mock(BatchWorker.class);
        when(worker.isHealthy()).thenReturn(true);
        when(worker.isAlive()).thenReturn(true);
        when(worker.pid()).thenReturn(42L);
        when(worker.createdNanos()).thenReturn(0L);
        when(worker.uses()).thenReturn(1L);
        when(worker.execute(any(), any())).thenReturn(new GMResult.Ok<>("ok"));

        // 1. RSS retirement
        GMClientConfig rssCfg = GMClientConfig.builder()
                .fastLaneWorkers(1)
                .maxWorkerRssBytes(50L)
                .asyncReplacement(false)
                .build();
        try (BulkheadPool pool = new BulkheadPool(() -> worker, rssCfg, 1, pid -> OptionalLong.of(fakeRss.get()),
                clock::get)) {
            assertThat(pool.execute(List.of("ping"), Duration.ofSeconds(1)).isOk()).isTrue();
            assertThat(pool.retiredForRss()).isEqualTo(1L);
            verify(worker).closeGracefully();
        }

        // 2. Use-count retirement
        BatchWorker useWorker = mock(BatchWorker.class);
        when(useWorker.isHealthy()).thenReturn(true);
        when(useWorker.isAlive()).thenReturn(true);
        when(useWorker.uses()).thenReturn(2L);
        when(useWorker.execute(any(), any())).thenReturn(new GMResult.Ok<>("ok"));
        GMClientConfig useCfg = GMClientConfig.builder()
                .maxWorkerUses(2)
                .asyncReplacement(false)
                .build();
        try (BulkheadPool pool = new BulkheadPool(() -> useWorker, useCfg, 1, pid -> OptionalLong.empty(),
                clock::get)) {
            assertThat(pool.execute(List.of("ping"), Duration.ofSeconds(1)).isOk()).isTrue();
            assertThat(pool.retiredForUseCount()).isEqualTo(1L);
        }

        // 3. Lifetime retirement
        BatchWorker lifeWorker = mock(BatchWorker.class);
        when(lifeWorker.isHealthy()).thenReturn(true);
        when(lifeWorker.isAlive()).thenReturn(true);
        when(lifeWorker.createdNanos()).thenReturn(0L);
        when(lifeWorker.execute(any(), any())).thenAnswer(inv -> {
            clock.set(Duration.ofSeconds(10).toNanos());
            return new GMResult.Ok<>("ok");
        });
        GMClientConfig lifeCfg = GMClientConfig.builder()
                .maxWorkerLifetime(Duration.ofSeconds(5))
                .asyncReplacement(false)
                .build();
        try (BulkheadPool pool = new BulkheadPool(() -> lifeWorker, lifeCfg, 1, pid -> OptionalLong.empty(),
                clock::get)) {
            assertThat(pool.execute(List.of("ping"), Duration.ofSeconds(1)).isOk()).isTrue();
            assertThat(pool.retiredForLifetime()).isEqualTo(1L);
        }

        // 4. Error destruction
        BatchWorker errWorker = mock(BatchWorker.class);
        when(errWorker.isHealthy()).thenReturn(false);
        when(errWorker.isAlive()).thenReturn(false);
        when(errWorker.execute(any(), any())).thenReturn(new GMResult.TimedOut<>(Duration.ofMillis(10), "timeout"));
        GMClientConfig errCfg = GMClientConfig.builder().asyncReplacement(false).build();
        try (BulkheadPool pool = new BulkheadPool(() -> errWorker, errCfg, 1, pid -> OptionalLong.empty(),
                clock::get)) {
            assertThat(pool.execute(List.of("ping"), Duration.ofSeconds(1)))
                    .isInstanceOf(GMResult.TimedOut.class);
            assertThat(pool.destroyedOnError()).isEqualTo(1L);
            verify(errWorker).close();
        }
    }

    @Test
    void pool_handlesClosedStartFailureAndBorrowTimeout() {
        GMClientConfig cfg = GMClientConfig.builder()
                .borrowTimeout(Duration.ofMillis(50))
                .asyncReplacement(false)
                .build();
        try (BulkheadPool failing = new BulkheadPool(() -> {
            throw new IOException("spawn failed");
        }, cfg, 1, pid -> OptionalLong.empty(), System::nanoTime)) {
            assertThat(failing.execute(List.of("ping"), Duration.ofSeconds(1)))
                    .isInstanceOf(GMResult.Failed.class);
            assertThat(failing.isHealthy(Duration.ofMillis(50))).isFalse();
        }

        BulkheadPool closed = new BulkheadPool(() -> mock(BatchWorker.class), cfg, 1, pid -> OptionalLong.empty(),
                System::nanoTime);
        closed.close();
        closed.close();
        assertThat(closed.execute(List.of("ping"), Duration.ofSeconds(1)))
                .isInstanceOf(GMResult.Failed.class);
        assertThat(closed.isHealthy(Duration.ofMillis(50))).isFalse();
    }

    @Test
    void batchWorker_formatsQuotesAndValidatesUtf8LimitAndBuiltins() {
        assertThat(BatchWorker.formatCommandLine(List.of("convert", "a\"b", "c.png")))
                .isEqualTo(" \"convert\" \"a\"\"b\" \"c.png\"" + System.lineSeparator());
        assertThat(BatchWorker.formatCommandLine(List.of("convert", "é", "中", "\uD83D\uDE00")))
                .contains("é", "中", "\uD83D\uDE00");
        assertThatThrownBy(() -> BatchWorker.formatCommandLine(List.of()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> BatchWorker.formatCommandLine(List.of("   ")))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> BatchWorker.formatCommandLine(List.of("set", "-feedback", "off")))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> BatchWorker.formatCommandLine(List.of("convert", "a\0b")))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> BatchWorker.formatCommandLine(List.of("convert", "中".repeat(1400))))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("4096");
    }

    @Test
    void pool_handlesAsyncWarmupAndClosedIdleRejection() throws Exception {
        BatchWorker w1 = mock(BatchWorker.class);
        BatchWorker w2 = mock(BatchWorker.class);
        when(w1.isHealthy()).thenReturn(true);
        when(w1.isAlive()).thenReturn(true);
        when(w1.uses()).thenReturn(1L);
        when(w1.execute(any(), any())).thenReturn(new GMResult.Ok<>("ok"));
        when(w2.isHealthy()).thenReturn(true);
        when(w2.isAlive()).thenReturn(true);

        java.util.concurrent.atomic.AtomicInteger created = new java.util.concurrent.atomic.AtomicInteger();
        GMClientConfig cfg = GMClientConfig.builder()
                .maxWorkerUses(1)
                .asyncReplacement(true)
                .build();
        try (BulkheadPool pool = new BulkheadPool(
                () -> created.getAndIncrement() == 0 ? w1 : w2, cfg, 2, pid -> OptionalLong.empty(), System::nanoTime)) {
            assertThat(pool.execute(List.of("ping"), Duration.ofSeconds(1)).isOk()).isTrue();
            long deadline = System.nanoTime() + Duration.ofSeconds(2).toNanos();
            while (pool.idleCount() == 0 && System.nanoTime() < deadline) {
                Thread.sleep(10);
            }
            assertThat(pool.idleCount()).isEqualTo(1);
            assertThat(pool.createdCount()).isEqualTo(2L);
            assertThat(pool.activeCount()).isZero();
        }
        verify(w1).closeGracefully();
        verify(w2).closeGracefully();
    }

    @Test
    void pool_isHealthyDoesNotLeakActiveCount_andHugeBorrowTimeoutDoesNotOverflow() {
        BatchWorker worker = mock(BatchWorker.class);
        when(worker.isHealthy()).thenReturn(true);
        when(worker.isAlive()).thenReturn(true);
        when(worker.ping(any())).thenReturn(true);
        when(worker.execute(any(), any())).thenReturn(new GMResult.Ok<>("ok"));

        GMClientConfig cfg = GMClientConfig.builder()
                .borrowTimeout(Duration.ofDays(200_000))
                .asyncReplacement(false)
                .build();
        try (BulkheadPool pool = new BulkheadPool(() -> worker, cfg, 1, pid -> OptionalLong.empty(), System::nanoTime)) {
            assertThat(pool.isHealthy(Duration.ofSeconds(1))).isTrue();
            assertThat(pool.isHealthy(Duration.ofSeconds(1))).isTrue();
            assertThat(pool.activeCount()).isZero();
            assertThat(pool.idleCount()).isEqualTo(1);
            assertThat(pool.execute(List.of("ping"), Duration.ofSeconds(1)).isOk()).isTrue();
            assertThat(pool.activeCount()).isZero();
        }
    }
}
