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

import com.sun.management.UnixOperatingSystemMXBean;
import io.github.sokwelabs.gmagick4j.engine.GMCommand;
import io.github.sokwelabs.gmagick4j.engine.GMConnection;
import io.github.sokwelabs.gmagick4j.engine.GMException;
import io.github.sokwelabs.gmagick4j.engine.GMServiceException;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIf;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.io.InputStream;
import java.lang.management.ManagementFactory;
import java.lang.management.ThreadMXBean;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Opt-in stress and leak verification tests against a real GraphicsMagick ({@code gm}) binary.
 * <p>
 * Run via {@code mvn test -Psoak -Dgroups=soak} or {@code mvn verify -Psoak}.
 */
@Tag("soak")
@EnabledIf("io.github.sokwelabs.gmagick4j.engine.support.GMIntegrationTest#isGraphicsMagickAvailable")
class GMSoakAndLeakTest {

    private static final int SIMPLE_CHURN_CYCLES = 150;
    private static final int CHAOS_WORKERS = 16;
    private static final Duration CHAOS_DURATION = Duration.ofSeconds(4);
    private static final int EVICTOR_CYCLES = 30;
    private static final int FD_TOLERANCE_SMALL = 10;
    private static final int FD_TOLERANCE_CONCURRENT = 12;
    private static final int THREAD_TOLERANCE = 5;

    @TempDir
    Path tempDir;

    private Path copySampleImage() throws IOException {
        Path target = tempDir.resolve("sample.png");
        if (!Files.exists(target)) {
            try (InputStream in = getClass().getResourceAsStream("/a.png")) {
                assertThat(in).isNotNull();
                Files.copy(in, target);
            }
        }
        return target;
    }

    private static long liveDescendantCount() {
        return ProcessHandle.current().descendants()
                .filter(ProcessHandle::isAlive)
                .count();
    }

    private static void awaitZeroDescendants(Duration timeout) throws InterruptedException {
        long deadline = System.nanoTime() + timeout.toNanos();
        while (liveDescendantCount() > 0 && System.nanoTime() < deadline) {
            Thread.sleep(25);
        }
        assertThat(liveDescendantCount())
                .as("Live descendant OS processes after cleanup")
                .isZero();
    }

    private static long openFileDescriptorCount() {
        if (ManagementFactory.getOperatingSystemMXBean() instanceof UnixOperatingSystemMXBean unix) {
            return unix.getOpenFileDescriptorCount();
        }
        return -1L;
    }

    private static void assertNoDeadlocks() {
        ThreadMXBean threads = ManagementFactory.getThreadMXBean();
        long[] deadlocked = threads.findDeadlockedThreads();
        assertThat(deadlocked)
                .as("Deadlocked JVM threads")
                .isNull();
    }

    private static void assertFileDescriptorsNearBaseline(long baselineFd, long tolerance)
            throws InterruptedException {
        if (baselineFd < 0) {
            return;
        }
        long deadline = System.nanoTime() + Duration.ofSeconds(1).toNanos();
        long current = openFileDescriptorCount();
        while (current > baselineFd + tolerance && System.nanoTime() < deadline) {
            System.gc();
            Thread.sleep(50);
            current = openFileDescriptorCount();
        }
        assertThat(current)
                .as("Open file descriptors (baseline=%d, tolerance=%d)", baselineFd, tolerance)
                .isLessThanOrEqualTo(baselineFd + tolerance);
    }

    @Test
    void simpleGMService_processAndFileDescriptorChurn_doesNotLeak() throws Exception {
        Path input = copySampleImage();
        Path missing = tempDir.resolve("missing.png");

        SimpleGMService service = new SimpleGMService();
        service.setCommandTimeout(Duration.ofSeconds(5));
        for (int i = 0; i < 10; i++) {
            assertThat(service.execute("identify", "-ping", "-format", "%m", input.toString())).isEqualTo("PNG");
        }
        awaitZeroDescendants(Duration.ofSeconds(3));
        long baselineFd = openFileDescriptorCount();

        for (int i = 0; i < SIMPLE_CHURN_CYCLES; i++) {
            switch (i % 4) {
                case 0 -> {
                    service.setMaxOutputChars(0);
                    String out = service.execute("identify", "-ping", "-format", "%w %h", input.toString());
                    assertThat(out).isEqualTo("300 500");
                }
                case 1 -> {
                    service.setMaxOutputChars(0);
                    assertThatThrownBy(() -> service.execute("notacommand", "arg"))
                            .isInstanceOf(GMException.class);
                }
                case 2 -> {
                    service.setMaxOutputChars(0);
                    assertThatThrownBy(() -> service.execute("identify", missing.toString()))
                            .isInstanceOf(IOException.class);
                }
                default -> {
                    service.setMaxOutputChars(20);
                    assertThatThrownBy(() -> service.execute("version"))
                            .isInstanceOf(GMServiceException.class)
                            .hasMessageContaining("exceeded maximum allowed size");
                }
            }
        }

        awaitZeroDescendants(Duration.ofSeconds(3));
        assertFileDescriptorsNearBaseline(baselineFd, FD_TOLERANCE_SMALL);
        assertNoDeadlocks();
    }

    @Test
    void pooledGMService_concurrentChaosStorm_noDesyncNoDeadlockNoLeaks() throws Exception {
        Path input = copySampleImage();
        Path missing = tempDir.resolve("does-not-exist.png");
        String oversizedWithNewline = "x".repeat(4100) + "\nidentify -format INJECTED " + input;
        String multiByteOversized = "中".repeat(1400);

        // Warm up once before capturing FD baseline
        try (SimpleGMService warmup = new SimpleGMService()) {
            assertThat(warmup.execute("identify", "-format", "WARM", "xc:white")).isEqualTo("WARM");
        }
        awaitZeroDescendants(Duration.ofSeconds(3));
        long baselineFd = openFileDescriptorCount();

        GMConnectionPoolConfig config = GMConnectionPoolConfig.builder()
                .maxActive(4)
                .maxIdle(4)
                .minIdle(2)
                .evictAfterNumberOfUse(5)
                .maxConnectionLifetime(Duration.ofMillis(750))
                .timeBetweenEvictionRuns(Duration.ofMillis(100))
                .testOnGet(true)
                .testWhileIdle(true)
                .maxOutputChars(65536)
                .commandTimeout(Duration.ofSeconds(5))
                .openMpThreads(1)
                .memoryLimit("128MiB")
                .build();

        CopyOnWriteArrayList<Throwable> errors = new CopyOnWriteArrayList<>();
        AtomicLong totalOps = new AtomicLong();
        long endTime = System.nanoTime() + CHAOS_DURATION.toNanos();

        try (PooledGMService service = new PooledGMService(config)) {
            service.preparePool();
            try (ExecutorService executor = Executors.newFixedThreadPool(CHAOS_WORKERS)) {
                List<Future<?>> futures = new ArrayList<>();
                for (int workerId = 0; workerId < CHAOS_WORKERS; workerId++) {
                    final int tid = workerId;
                    futures.add(executor.submit(() -> {
                        int iter = 0;
                        while (System.nanoTime() < endTime && errors.isEmpty()) {
                            try {
                                String token = "TOKEN_" + tid + "_" + iter;
                                switch (iter % 7) {
                                    case 0 -> {
                                        String result = service.execute("identify", "-format", token, "xc:white");
                                        assertThat(result).isEqualTo(token);
                                    }
                                    case 1 -> {
                                        String result = service.execute(
                                                "identify", "-format", "OK\nNG\n" + token, "xc:white");
                                        assertThat(result.lines().toList())
                                                .containsExactly("OK", "NG", token);
                                    }
                                    case 2 -> {
                                        Path outFile = tempDir.resolve("chaos_" + tid + "_" + iter + ".png");
                                        GMCommand.convert()
                                                .sizeHint(100, 100)
                                                .inputFirstFrame(input)
                                                .resize(100, 100)
                                                .output(outFile)
                                                .execute(service);
                                        String dims = GMCommand.identify()
                                                .ping()
                                                .format("%w %h")
                                                .input(outFile)
                                                .execute(service);
                                        assertThat(dims).isEqualTo("60 100");
                                        Files.deleteIfExists(outFile);
                                    }
                                    case 3 -> assertThatThrownBy(() -> service.execute("invalidcmd", "arg"))
                                            .isInstanceOf(GMException.class);
                                    case 4 -> assertThatThrownBy(() -> service.execute("identify", missing.toString()))
                                            .isInstanceOf(IOException.class);
                                    case 5 -> {
                                        String bad = (iter & 1) == 0 ? oversizedWithNewline : multiByteOversized;
                                        assertThatThrownBy(() -> service.execute("convert", bad))
                                                .isInstanceOf(IllegalArgumentException.class);
                                    }
                                    default -> {
                                        try (GMConnection conn = service.getConnection()) {
                                            assertThat(conn.execute("identify", "-format", token + "_A", "xc:white"))
                                                    .isEqualTo(token + "_A");
                                            assertThat(conn.execute("identify", "-format", token + "_B", "xc:black"))
                                                    .isEqualTo(token + "_B");
                                        }
                                    }
                                }
                                totalOps.incrementAndGet();
                                iter++;
                            } catch (Throwable t) {
                                errors.add(t);
                            }
                        }
                    }));
                }
                for (Future<?> future : futures) {
                    future.get(30, TimeUnit.SECONDS);
                }
            }

            assertThat(errors).isEmpty();
            assertThat(totalOps.get()).isGreaterThan(200);
            assertThat(service.getNumActive()).isZero();
            assertThat(service.getNumWaiters()).isZero();
            assertThat(service.isHealthy()).isTrue();
            assertThat(service.execute("identify", "-format", "AFTER_STORM", "xc:white"))
                    .isEqualTo("AFTER_STORM");

            PoolStats stats = service.getPoolStats();
            assertThat(stats.destroyedCount()).isPositive();
            assertThat(stats.createdCount() - stats.destroyedCount())
                    .isEqualTo((long) stats.numActive() + stats.numIdle());
        }

        awaitZeroDescendants(Duration.ofSeconds(3));
        assertFileDescriptorsNearBaseline(baselineFd, FD_TOLERANCE_CONCURRENT);
        assertNoDeadlocks();
    }

    @Test
    void pooledGMService_timeoutOutputAbortAndInterruptStorm_noDeadlockOrPermitOrProcessLeak() throws Exception {
        Path input = copySampleImage();
        try (SimpleGMService warmup = new SimpleGMService()) {
            assertThat(warmup.execute("identify", "-format", "WARM", "xc:white")).isEqualTo("WARM");
        }
        awaitZeroDescendants(Duration.ofSeconds(3));
        long baselineFd = openFileDescriptorCount();

        // Part A: timeout + maxOutputChars abort storm
        GMConnectionPoolConfig timeoutConfig = GMConnectionPoolConfig.builder()
                .maxActive(2)
                .commandTimeout(Duration.ofMillis(80))
                .maxOutputChars(64)
                .openMpThreads(1)
                .build();
        try (PooledGMService service = new PooledGMService(timeoutConfig);
                ExecutorService executor = Executors.newFixedThreadPool(4)) {
            List<Future<?>> futures = new ArrayList<>();
            for (int i = 0; i < 12; i++) {
                final int idx = i;
                futures.add(executor.submit(() -> {
                    if ((idx & 1) == 0) {
                        assertThatThrownBy(() -> service.execute(
                                "convert", "-size", "1200x1200", "plasma:fractal", "-blur", "0x15", "null:"))
                                .isInstanceOf(io.github.sokwelabs.gmagick4j.engine.GMTimeoutException.class);
                    } else {
                        assertThatThrownBy(() -> service.execute("identify", "-verbose", input.toString()))
                                .isInstanceOf(io.github.sokwelabs.gmagick4j.engine.GMOutputLimitExceededException.class)
                                .hasMessageContaining("exceeded maximum allowed size");
                    }
                }));
            }
            for (Future<?> future : futures) {
                future.get(15, TimeUnit.SECONDS);
            }
            assertThat(service.getNumActive()).isZero();
            assertThat(service.getNumWaiters()).isZero();
        }
        awaitZeroDescendants(Duration.ofSeconds(3));
        assertNoDeadlocks();

        // Part B: interrupt storm on exhausted pool
        GMConnectionPoolConfig waitConfig = GMConnectionPoolConfig.builder()
                .maxActive(2)
                .maxWait(Duration.ofSeconds(10))
                .openMpThreads(1)
                .build();
        try (PooledGMService service = new PooledGMService(waitConfig)) {
            GMConnection held1 = service.getConnection();
            GMConnection held2 = service.getConnection();
            int waiterCount = 8;
            CountDownLatch started = new CountDownLatch(waiterCount);
            CopyOnWriteArrayList<Throwable> errors = new CopyOnWriteArrayList<>();
            List<Thread> waiters = new ArrayList<>();
            for (int i = 0; i < waiterCount; i++) {
                Thread t = new Thread(() -> {
                    started.countDown();
                    try {
                        service.execute("identify", "-format", "WAIT", "xc:white");
                        errors.add(new AssertionError("Expected interrupt exception"));
                    } catch (GMServiceException expected) {
                        if (!Thread.currentThread().isInterrupted()) {
                            errors.add(new AssertionError("Interrupted flag was not preserved"));
                        }
                        Thread.interrupted();
                    } catch (Throwable other) {
                        errors.add(other);
                    }
                }, "soak-waiter-" + i);
                waiters.add(t);
                t.start();
            }
            assertThat(started.await(5, TimeUnit.SECONDS)).isTrue();
            long waitDeadline = System.nanoTime() + Duration.ofSeconds(2).toNanos();
            while (service.getNumWaiters() < waiterCount && System.nanoTime() < waitDeadline) {
                Thread.sleep(10);
            }
            for (Thread t : waiters) {
                t.interrupt();
            }
            for (Thread t : waiters) {
                t.join(5000);
                assertThat(t.isAlive()).isFalse();
            }
            assertThat(errors).isEmpty();

            held1.close();
            held2.close();
            assertThat(service.getNumActive()).isZero();
            assertThat(service.getNumWaiters()).isZero();

            // Confirm zero lost pool permits: both slots can be borrowed concurrently
            try (GMConnection c1 = service.getConnection();
                    GMConnection c2 = service.getConnection()) {
                assertThat(c1.execute("identify", "-format", "P1", "xc:white")).isEqualTo("P1");
                assertThat(c2.execute("identify", "-format", "P2", "xc:black")).isEqualTo("P2");
            }
            assertThat(service.getNumActive()).isZero();
        }

        awaitZeroDescendants(Duration.ofSeconds(3));
        assertFileDescriptorsNearBaseline(baselineFd, FD_TOLERANCE_CONCURRENT);
        assertNoDeadlocks();
    }

    @Test
    void pooledGMService_unclosedConnections_reclaimedByCleaner() throws Exception {
        GMConnectionPoolConfig config = GMConnectionPoolConfig.builder()
                .maxActive(2)
                .maxWait(Duration.ofSeconds(5))
                .openMpThreads(1)
                .build();

        try (PooledGMService service = new PooledGMService(config)) {
            leakTwoConnections(service);
            assertThat(service.getNumActive()).isEqualTo(2);

            long deadline = System.nanoTime() + Duration.ofSeconds(5).toNanos();
            while (service.getNumActive() > 0 && System.nanoTime() < deadline) {
                byte[] garbage = new byte[1024 * 1024];
                assertThat(garbage.length).isPositive();
                System.gc();
                Thread.sleep(50);
            }

            assertThat(service.getNumActive())
                    .as("Leaked GMConnection wrappers should be reclaimed by Cleaner")
                    .isZero();
            assertThat(service.execute("identify", "-format", "RECLAIMED", "xc:white"))
                    .isEqualTo("RECLAIMED");
        }

        awaitZeroDescendants(Duration.ofSeconds(3));
        assertNoDeadlocks();
    }

    private static void leakTwoConnections(PooledGMService service) throws GMServiceException {
        GMConnection c1 = service.getConnection();
        GMConnection c2 = service.getConnection();
        assertThat(c1).isNotSameAs(c2);
    }

    @Test
    void pooledGMService_repeatedCreateAndCloseWithEvictor_doesNotLeakThreadsProcessesOrFds() throws Exception {
        for (int i = 0; i < 2; i++) {
            runEvictorServiceCycle();
        }
        awaitZeroDescendants(Duration.ofSeconds(3));
        long baselineThreads = ManagementFactory.getThreadMXBean().getThreadCount();
        long baselineFd = openFileDescriptorCount();

        for (int i = 0; i < EVICTOR_CYCLES; i++) {
            runEvictorServiceCycle();
        }

        awaitZeroDescendants(Duration.ofSeconds(3));
        long deadline = System.nanoTime() + Duration.ofSeconds(3).toNanos();
        int currentThreads = ManagementFactory.getThreadMXBean().getThreadCount();
        while (currentThreads > baselineThreads + THREAD_TOLERANCE && System.nanoTime() < deadline) {
            Thread.sleep(50);
            currentThreads = ManagementFactory.getThreadMXBean().getThreadCount();
        }
        assertThat(currentThreads)
                .as("Live JVM thread count (baseline=%d, tolerance=%d)", baselineThreads, THREAD_TOLERANCE)
                .isLessThanOrEqualTo((int) (baselineThreads + THREAD_TOLERANCE));
        assertFileDescriptorsNearBaseline(baselineFd, FD_TOLERANCE_SMALL);
        assertNoDeadlocks();
    }

    private static void runEvictorServiceCycle() throws Exception {
        GMConnectionPoolConfig config = GMConnectionPoolConfig.builder()
                .maxActive(2)
                .minIdle(1)
                .timeBetweenEvictionRuns(Duration.ofMillis(50))
                .openMpThreads(1)
                .build();
        try (PooledGMService service = new PooledGMService(config)) {
            service.preparePool();
            assertThat(service.execute("identify", "-format", "OK", "xc:white")).isEqualTo("OK");
        }
    }
}
