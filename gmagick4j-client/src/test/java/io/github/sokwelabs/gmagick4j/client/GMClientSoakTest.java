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

import com.sun.management.UnixOperatingSystemMXBean;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIf;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.lang.management.ManagementFactory;
import java.nio.charset.StandardCharsets;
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
 * Opt-in stress and leak verification suite for {@link GMClient} against a real GraphicsMagick ({@code gm}) binary.
 * <p>
 * Run via {@code mvn test -Psoak -Dgroups=soak} or {@code mvn verify -Psoak}.
 */
@Tag("soak")
@EnabledIf("io.github.sokwelabs.gmagick4j.client.GMClientIntegrationTest#isGraphicsMagickAvailable")
class GMClientSoakTest {

    private static final int CHAOS_WORKERS = 16;
    private static final Duration CHAOS_DURATION = Duration.ofSeconds(4);
    private static final int STREAMING_CHURN_CYCLES = 100;
    private static final int LIFECYCLE_CYCLES = 20;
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
        assertThat(ManagementFactory.getThreadMXBean().findDeadlockedThreads())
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
    void concurrentChaosStorm_bulkheadsStreamingAndPipelines_noDesyncNoDeadlockNoLeaks() throws Exception {
        Path sample = copySampleImage();
        byte[] sampleBytes = Files.readAllBytes(sample);
        Path missing = tempDir.resolve("missing.png");
        Path fakeSvg = tempDir.resolve("disguised.jpg");
        Files.writeString(fakeSvg, "<svg xmlns=\"http://www.w3.org/2000/svg\"></svg>");
        String oversizedUtf8 = "中".repeat(1400);

        GMRecipe recipe = GMRecipe.builder()
                .resize(60, 100)
                .quality(80)
                .outputFormat(ImageFormat.JPEG)
                .build();

        try (GMClient warmup = GMClient.create()) {
            assertThat(warmup.identify(sample).isOk()).isTrue();
        }
        awaitZeroDescendants(Duration.ofSeconds(3));
        long baselineFd = openFileDescriptorCount();

        GMClientConfig config = GMClientConfig.builder()
                .fastLaneWorkers(2)
                .slowLaneWorkers(2)
                .maxWorkerUses(6)
                .maxWorkerLifetime(Duration.ofMillis(750))
                .memoryLimit("128MiB")
                .build();

        CopyOnWriteArrayList<Throwable> errors = new CopyOnWriteArrayList<>();
        AtomicLong totalOps = new AtomicLong();
        long endTime = System.nanoTime() + CHAOS_DURATION.toNanos();

        try (GMClient client = GMClient.create(config);
                ExecutorService executor = Executors.newFixedThreadPool(CHAOS_WORKERS)) {
            List<Future<?>> futures = new ArrayList<>();
            for (int w = 0; w < CHAOS_WORKERS; w++) {
                final int wid = w;
                futures.add(executor.submit(() -> {
                    int iter = 0;
                    while (System.nanoTime() < endTime && errors.isEmpty()) {
                        try {
                            String token = "CTOK_" + wid + "_" + iter;
                            switch (iter % 8) {
                                case 0 -> {
                                    String got = client.executeFast(
                                            List.of("identify", "-format", token, "xc:white"),
                                            Duration.ofSeconds(5)).orElseThrow();
                                    assertThat(got).isEqualTo(token);
                                }
                                case 1 -> {
                                    String got = client.executeSlow(
                                            List.of("identify", "-format", "OK\nNG\n" + token, "xc:white"),
                                            Duration.ofSeconds(5)).orElseThrow();
                                    assertThat(got.lines().toList()).containsExactly("OK", "NG", token);
                                }
                                case 2 -> {
                                    ImageMetadata meta = client.identify(sample).orElseThrow();
                                    assertThat(meta.width()).isEqualTo(300);
                                }
                                case 3 -> {
                                    byte[] out = client.transform(sampleBytes, recipe).orElseThrow();
                                    assertThat(ImageSniffer.sniff(out)).isEqualTo(ImageFormat.JPEG);
                                }
                                case 4 -> {
                                    ByteArrayOutputStream os = new ByteArrayOutputStream();
                                    long written = client.transform(new ByteArrayInputStream(sampleBytes), os, recipe)
                                            .orElseThrow();
                                    assertThat(written).isEqualTo(os.size()).isPositive();
                                }
                                case 5 -> {
                                    Path o1 = tempDir.resolve("p_" + wid + "_" + iter + "_a.jpg");
                                    Path o2 = tempDir.resolve("p_" + wid + "_" + iter + "_b.png");
                                    GMPipeline pipeline = GMPipeline.from(sample)
                                            .resize(60, 100).write(ImageFormat.JPEG, o1)
                                            .resize(30, 50).write(ImageFormat.PNG, o2)
                                            .build();
                                    client.execute(pipeline).orElseThrow();
                                    Files.deleteIfExists(o1);
                                    Files.deleteIfExists(o2);
                                }
                                case 6 -> {
                                    assertThat(client.identify(fakeSvg)).isInstanceOf(GMResult.InvalidImage.class);
                                    assertThat(client.identify(missing)).isInstanceOf(GMResult.InvalidImage.class);
                                    assertThat(client.executeFast(List.of("convert", oversizedUtf8),
                                            Duration.ofSeconds(5))).isInstanceOf(GMResult.Failed.class);
                                }
                                default -> assertThat(client.isHealthy()).isTrue();
                            }
                            totalOps.incrementAndGet();
                            iter++;
                        } catch (Throwable t) {
                            errors.add(t);
                        }
                    }
                }));
            }
            for (Future<?> f : futures) {
                f.get(30, TimeUnit.SECONDS);
            }
            assertThat(errors).isEmpty();
            assertThat(totalOps.get()).isGreaterThan(150L);
            ClientStats stats = client.stats();
            assertThat(stats.fastLaneActive()).isZero();
            assertThat(stats.slowLaneActive()).isZero();
            assertThat(stats.workersRetiredForUseCount() + stats.workersRetiredForLifetime()).isPositive();
            assertThat(stats.streamingExecutions()).isPositive();
            assertThat(client.isHealthy()).isTrue();
        }

        awaitZeroDescendants(Duration.ofSeconds(3));
        assertFileDescriptorsNearBaseline(baselineFd, FD_TOLERANCE_CONCURRENT);
        assertNoDeadlocks();
    }

    @Test
    void timeoutOutputLimitAndBorrowInterruptStorm_noDeadlockOrPermitOrProcessLeak() throws Exception {
        Path sample = copySampleImage();
        byte[] sampleBytes = Files.readAllBytes(sample);
        try (GMClient warmup = GMClient.create()) {
            assertThat(warmup.identify(sample).isOk()).isTrue();
        }
        awaitZeroDescendants(Duration.ofSeconds(3));
        long baselineFd = openFileDescriptorCount();

        // Part A: concurrent batch timeouts, batch output limits, streaming timeouts & streaming output limits
        GMClientConfig stormConfig = GMClientConfig.builder()
                .fastLaneWorkers(2)
                .slowLaneWorkers(2)
                .maxOutputChars(64)
                .maxStreamingOutputBytes(64L)
                .build();
        try (GMClient client = GMClient.create(stormConfig);
                ExecutorService executor = Executors.newFixedThreadPool(4)) {
            List<Future<?>> futures = new ArrayList<>();
            for (int i = 0; i < 12; i++) {
                final int idx = i;
                futures.add(executor.submit(() -> {
                    switch (idx % 4) {
                        case 0 -> assertThat(client.executeSlow(
                                List.of("convert", "-size", "1200x1200", "plasma:fractal", "-blur", "0x15", "null:"),
                                Duration.ofMillis(80)))
                                .isInstanceOf(GMResult.TimedOut.class);
                        case 1 -> assertThat(client.executeFast(
                                List.of("identify", "-verbose", sample.toString()),
                                Duration.ofSeconds(5)))
                                .isInstanceOf(GMResult.ResourceLimitExceeded.class);
                        case 2 -> assertThat(client.transform(
                                sampleBytes,
                                GMRecipe.builder().outputFormat(ImageFormat.PNG).timeout(Duration.ofSeconds(5)).build()))
                                .isInstanceOf(GMResult.ResourceLimitExceeded.class);
                        default -> assertThat(client.executeSlow(
                                List.of("convert", "-size", "1200x1200", "plasma:fractal", "-blur", "0x15", "null:"),
                                Duration.ofMillis(60)))
                                .isInstanceOf(GMResult.TimedOut.class);
                    }
                }));
            }
            for (Future<?> f : futures) {
                f.get(15, TimeUnit.SECONDS);
            }
            assertThat(client.stats().fastLaneActive()).isZero();
            assertThat(client.stats().slowLaneActive()).isZero();
        }
        awaitZeroDescendants(Duration.ofSeconds(3));
        assertNoDeadlocks();

        // Part B: interrupt storm on exhausted 1-worker bulkhead lane preserves permits & interrupt flag
        GMClientConfig waitConfig = GMClientConfig.builder()
                .slowLaneWorkers(1)
                .borrowTimeout(Duration.ofSeconds(10))
                .build();
        try (GMClient client = GMClient.create(waitConfig)) {
            CountDownLatch holding = new CountDownLatch(1);
            Thread holder = new Thread(() -> {
                holding.countDown();
                client.executeSlow(
                        List.of("convert", "-size", "1000x1000", "plasma:fractal", "-blur", "0x10", "null:"),
                        Duration.ofSeconds(5));
            }, "client-soak-holder");
            holder.start();
            assertThat(holding.await(2, TimeUnit.SECONDS)).isTrue();
            Thread.sleep(50);

            int waiterCount = 6;
            CopyOnWriteArrayList<Throwable> errors = new CopyOnWriteArrayList<>();
            List<Thread> waiters = new ArrayList<>();
            for (int i = 0; i < waiterCount; i++) {
                Thread t = new Thread(() -> {
                    GMResult<String> res = client.executeSlow(List.of("ping"), Duration.ofSeconds(2));
                    if (!(res instanceof GMResult.Failed<?>)) {
                        errors.add(new AssertionError("Expected interrupted failure, got " + res));
                    } else if (!Thread.currentThread().isInterrupted()) {
                        errors.add(new AssertionError("Interrupt flag was lost"));
                    }
                    Thread.interrupted();
                }, "client-soak-waiter-" + i);
                waiters.add(t);
                t.start();
            }
            Thread.sleep(40);
            for (Thread t : waiters) {
                t.interrupt();
            }
            for (Thread t : waiters) {
                t.join(5000);
                assertThat(t.isAlive()).isFalse();
            }
            holder.join(10_000);
            assertThat(holder.isAlive()).isFalse();
            assertThat(errors).isEmpty();
            assertThat(client.stats().slowLaneActive()).isZero();
            assertThat(client.executeSlow(List.of("identify", "-format", "OK_AFTER", "xc:white"),
                    Duration.ofSeconds(5)).orElseThrow()).isEqualTo("OK_AFTER");
        }

        awaitZeroDescendants(Duration.ofSeconds(3));
        assertFileDescriptorsNearBaseline(baselineFd, FD_TOLERANCE_CONCURRENT);
        assertNoDeadlocks();
    }

    @Test
    void streamingChurn_highVolumeZeroTempFilePipes_doesNotLeakFdsOrProcesses() throws Exception {
        Path sample = copySampleImage();
        byte[] sampleBytes = Files.readAllBytes(sample);
        byte[] badBytes = "not-an-image".getBytes(StandardCharsets.UTF_8);
        GMRecipe recipe = GMRecipe.builder().resize(48, 48).quality(75).outputFormat(ImageFormat.JPEG).build();
        GMClientConfig config = GMClientConfig.builder().sniffInputs(false).build();

        try (GMClient client = GMClient.create(config)) {
            for (int i = 0; i < 5; i++) {
                assertThat(client.identify(sampleBytes).isOk()).isTrue();
            }
            awaitZeroDescendants(Duration.ofSeconds(3));
            long baselineFd = openFileDescriptorCount();

            for (int i = 0; i < STREAMING_CHURN_CYCLES; i++) {
                if (i % 3 == 0) {
                    assertThat(client.identify(badBytes)).isInstanceOf(GMResult.InvalidImage.class);
                } else {
                    byte[] out = client.transform(sampleBytes, recipe).orElseThrow();
                    assertThat(ImageSniffer.sniff(out)).isEqualTo(ImageFormat.JPEG);
                }
            }
            awaitZeroDescendants(Duration.ofSeconds(3));
            assertFileDescriptorsNearBaseline(baselineFd, FD_TOLERANCE_SMALL);
            assertNoDeadlocks();
        }
    }

    @Test
    void repeatedCreateAndClose_doesNotLeakThreadsProcessesOrFds() throws Exception {
        Path sample = copySampleImage();
        for (int i = 0; i < 2; i++) {
            runLifecycleCycle(sample);
        }
        awaitZeroDescendants(Duration.ofSeconds(3));
        long baselineThreads = ManagementFactory.getThreadMXBean().getThreadCount();
        long baselineFd = openFileDescriptorCount();

        for (int i = 0; i < LIFECYCLE_CYCLES; i++) {
            runLifecycleCycle(sample);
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

    private void runLifecycleCycle(Path sample) {
        GMClientConfig cfg = GMClientConfig.builder()
                .fastLaneWorkers(1)
                .slowLaneWorkers(1)
                .maxWorkerUses(2)
                .build();
        try (GMClient client = GMClient.create(cfg)) {
            assertThat(client.isHealthy()).isTrue();
            assertThat(client.identify(sample).orElseThrow().width()).isEqualTo(300);
            assertThat(client.executeSlow(List.of("identify", "-format", "OK", "xc:white"),
                    Duration.ofSeconds(5)).orElseThrow()).isEqualTo("OK");
        }
    }
}
