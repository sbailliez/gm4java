/*
 * Copyright (c) 2026 the gmagick4j authors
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
package dev.sokwelabs.gmagick4j.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import java.io.IOException;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.List;
import java.util.OptionalLong;
import java.util.Queue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;

/** Timeouts, interrupts, and failures of {@link BulkheadPool}. After each one, the pool must still give a worker. */
@Timeout(30)
class BulkheadPoolFailureTest {

    private static final Duration LONG = Duration.ofSeconds(20);
    private static final Duration SHORT = Duration.ofMillis(50);
    private static final GMResult<String> OK = new GMResult.Ok<>("ok");

    @Test
    void aBusyPoolTimesOutThenServesTheNextCaller() throws Exception {
        CountDownLatch started = new CountDownLatch(1);
        CountDownLatch finish = new CountDownLatch(1);
        BatchWorker worker = healthyWorker();
        when(worker.execute(any(), any())).thenAnswer(_ -> {
            started.countDown();
            finish.await();
            return OK;
        }).thenReturn(OK);
        when(worker.ping(any())).thenReturn(true);
        try (BulkheadPool pool = pool(config().borrowTimeout(SHORT), () -> worker)) {
            CompletableFuture<GMResult<String>> first = CompletableFuture.supplyAsync(() -> execute(pool));
            started.await();
            assertThat(pool.activeCount()).isEqualTo(1);
            assertThat(execute(pool)).isInstanceOf(GMResult.TimedOut.class);
            assertThat(pool.isHealthy(SHORT)).isFalse();
            finish.countDown();
            assertThat(first.get()).isEqualTo(OK);
            assertThat(execute(pool)).isEqualTo(OK);
            assertThat(pool.isHealthy(LONG)).isTrue();
        }
    }

    @Test
    void aNegativeBorrowTimeoutWaitsForAWorker() {
        BatchWorker worker = healthyWorker();
        when(worker.execute(any(), any())).thenReturn(OK);
        try (BulkheadPool pool = pool(config().borrowTimeout(Duration.ofSeconds(-1)), () -> worker)) {
            assertThat(execute(pool)).isEqualTo(OK);
        }
    }

    @Test
    void anInterruptedCallerFailsAndKeepsTheInterrupt() {
        BatchWorker worker = healthyWorker();
        when(worker.execute(any(), any())).thenReturn(OK);
        try (BulkheadPool pool = pool(config(), () -> worker)) {
            Thread.currentThread().interrupt();
            assertThat(execute(pool)).isInstanceOf(GMResult.Failed.class);
            assertThat(Thread.interrupted()).isTrue();

            Thread.currentThread().interrupt();
            assertThat(pool.isHealthy(LONG)).isFalse();
            assertThat(Thread.interrupted()).isTrue();

            assertThat(execute(pool)).isEqualTo(OK);
        }
    }

    @Test
    void anExceptionFromAWorkerRemovesTheWorker() {
        BatchWorker broken = healthyWorker();
        when(broken.execute(any(), any())).thenThrow(new IllegalStateException("broken"));
        BatchWorker next = healthyWorker();
        when(next.execute(any(), any())).thenReturn(OK);
        try (BulkheadPool pool = pool(config(), inOrder(broken, next))) {
            assertThatThrownBy(() -> execute(pool)).isInstanceOf(IllegalStateException.class);
            assertThat(pool.activeCount()).isZero();
            assertThat(pool.destroyedOnError()).isEqualTo(1);
            assertThat(execute(pool)).isEqualTo(OK);
        }
        verify(broken).close();
    }

    @Test
    void anIdleWorkerThatStoppedIsReplaced() {
        BatchWorker stopped = healthyWorker();
        when(stopped.execute(any(), any())).thenReturn(OK);
        BatchWorker next = healthyWorker();
        when(next.execute(any(), any())).thenReturn(OK);
        try (BulkheadPool pool = pool(config(), inOrder(stopped, next))) {
            assertThat(execute(pool)).isEqualTo(OK);
            when(stopped.isHealthy()).thenReturn(false);
            assertThat(execute(pool)).isEqualTo(OK);
            assertThat(pool.createdCount()).isEqualTo(2);
            assertThat(pool.destroyedOnError()).isEqualTo(1);
        }
        verify(stopped).close();
    }

    @Test
    void aFailedPingRemovesTheWorker() {
        BatchWorker worker = healthyWorker();
        when(worker.ping(any())).thenReturn(false);
        try (BulkheadPool pool = pool(config(), () -> worker)) {
            assertThat(pool.isHealthy(LONG)).isFalse();
            assertThat(pool.destroyedOnError()).isEqualTo(1);
            assertThat(pool.idleCount()).isZero();
            assertThat(pool.activeCount()).isZero();
        }
    }

    @Test
    void aWorkerBelowEachLimitStaysInThePool() {
        BatchWorker worker = healthyWorker();
        when(worker.uses()).thenReturn(1L);
        when(worker.execute(any(), any())).thenReturn(OK);
        GMClientConfig.Builder limits = config()
                .maxWorkerUses(2).maxWorkerLifetime(Duration.ofSeconds(1)).maxWorkerRssBytes(100);
        AtomicInteger reads = new AtomicInteger();
        try (BulkheadPool pool = new BulkheadPool(() -> worker, limits.build(), 1,
                _ -> reads.getAndIncrement() == 0 ? OptionalLong.empty() : OptionalLong.of(100), () -> 0L)) {
            execute(pool);
            execute(pool);
            assertThat(reads).hasValue(2);
            assertThat(pool.idleCount()).isEqualTo(1);
            assertThat(pool.createdCount()).isEqualTo(1);
        }
    }

    @Test
    void aClosedPoolStopsTheBusyWorkerAndRefusesTheWaitingCaller() throws Exception {
        CountDownLatch started = new CountDownLatch(1);
        CountDownLatch finish = new CountDownLatch(1);
        BatchWorker worker = healthyWorker();
        when(worker.execute(any(), any())).thenAnswer(_ -> {
            started.countDown();
            finish.await();
            return OK;
        });
        BulkheadPool pool = pool(config().borrowTimeout(LONG), () -> worker);
        CompletableFuture<GMResult<String>> busy = CompletableFuture.supplyAsync(() -> execute(pool));
        started.await();
        AtomicInteger waiting = new AtomicInteger();
        Thread executeCaller = Thread.ofPlatform().start(() -> {
            if (execute(pool) instanceof GMResult.Failed<String>) {
                waiting.incrementAndGet();
            }
        });
        awaitTimedWaiting(executeCaller);
        Thread healthCaller = Thread.ofPlatform().start(() -> {
            if (!pool.isHealthy(LONG)) {
                waiting.incrementAndGet();
            }
        });
        awaitTimedWaiting(healthCaller);

        pool.close();
        verify(worker).close();
        finish.countDown();
        assertThat(busy.get()).isEqualTo(OK);
        executeCaller.join();
        healthCaller.join();
        assertThat(waiting).hasValue(2);
        assertThat(pool.idleCount()).isZero();
        verify(worker, never()).ping(any());
    }

    @Test
    void aWorkerThatStartsDuringTheCloseIsStopped() {
        BatchWorker worker = healthyWorker();
        BulkheadPool[] holder = new BulkheadPool[1];
        holder[0] = pool(config(), () -> {
            holder[0].close();
            return worker;
        });
        assertThat(execute(holder[0])).isInstanceOf(GMResult.Failed.class);
        verify(worker).close();
        verify(worker, never()).execute(any(), any());
    }

    @Test
    void aFailedWarmUpLeavesThePoolUsable() throws Exception {
        BatchWorker first = healthyWorker();
        when(first.uses()).thenReturn(1L);
        when(first.execute(any(), any())).thenReturn(OK);
        BatchWorker last = healthyWorker();
        when(last.execute(any(), any())).thenReturn(OK);
        CountDownLatch warmUp = new CountDownLatch(1);
        AtomicInteger created = new AtomicInteger();
        try (BulkheadPool pool = pool(config().maxWorkerUses(1).asyncReplacement(true).borrowTimeout(LONG), () ->
                switch (created.getAndIncrement()) {
                    case 0 -> first;
                    case 1 -> {
                        warmUp.countDown();
                        throw new IOException("no more processes");
                    }
                    default -> last;
                })) {
            assertThat(execute(pool)).isEqualTo(OK);
            warmUp.await();
            assertThat(execute(pool)).isEqualTo(OK);
        }
    }

    private static void awaitTimedWaiting(Thread thread) throws InterruptedException {
        while (thread.getState() != Thread.State.TIMED_WAITING) {
            Thread.sleep(5);
        }
    }

    private static GMResult<String> execute(BulkheadPool pool) {
        return pool.execute(List.of("ping"), LONG);
    }

    private static GMClientConfig.Builder config() {
        return GMClientConfig.builder().asyncReplacement(false);
    }

    private static BulkheadPool pool(GMClientConfig.Builder config, BulkheadPool.WorkerFactory factory) {
        return new BulkheadPool(factory, config.build(), 1, _ -> OptionalLong.empty(), System::nanoTime);
    }

    private static BulkheadPool.WorkerFactory inOrder(BatchWorker... workers) {
        Queue<BatchWorker> queue = new ArrayDeque<>(List.of(workers));
        return queue::remove;
    }

    private static BatchWorker healthyWorker() {
        BatchWorker worker = mock(BatchWorker.class);
        when(worker.isHealthy()).thenReturn(true);
        when(worker.isAlive()).thenReturn(true);
        return worker;
    }
}
