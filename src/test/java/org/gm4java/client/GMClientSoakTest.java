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
package org.gm4java.client;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIf;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.io.InputStream;
import java.lang.management.ManagementFactory;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

/**
 * Opt-in soak and leak test for {@link GMClient}.
 */
@Tag("soak")
@EnabledIf("org.gm4java.engine.support.GMIntegrationTest#isGraphicsMagickAvailable")
class GMClientSoakTest {

    private static final int WORKERS = 12;
    private static final int ITERATIONS_PER_WORKER = 10;

    @TempDir
    Path tempDir;

    private Path copySampleImage() throws IOException {
        Path target = tempDir.resolve("sample.png");
        try (InputStream in = getClass().getResourceAsStream("/a.png")) {
            assertThat(in).isNotNull();
            Files.copy(in, target);
        }
        return target;
    }

    @Test
    void concurrentBulkheadStreamingAndPipeline_noLeaksOrDeadlocks() throws Exception {
        Path sample = copySampleImage();
        byte[] sampleBytes = Files.readAllBytes(sample);
        GMRecipe recipe = GMRecipe.builder()
                .resize(60, 100)
                .quality(80)
                .outputFormat(ImageFormat.JPEG)
                .build();

        GMClientConfig config = GMClientConfig.builder()
                .fastLaneWorkers(2)
                .slowLaneWorkers(2)
                .maxWorkerUses(8)
                .memoryLimit("128MiB")
                .build();

        CopyOnWriteArrayList<Throwable> errors = new CopyOnWriteArrayList<>();
        try (GMClient client = GMClient.create(config);
                ExecutorService executor = Executors.newFixedThreadPool(WORKERS)) {
            List<Future<?>> futures = new ArrayList<>();
            for (int w = 0; w < WORKERS; w++) {
                final int wid = w;
                futures.add(executor.submit(() -> {
                    for (int i = 0; i < ITERATIONS_PER_WORKER; i++) {
                        try {
                            switch (i % 3) {
                                case 0 -> {
                                    ImageMetadata meta = client.identify(sample).orElseThrow();
                                    assertThat(meta.width()).isEqualTo(300);
                                }
                                case 1 -> {
                                    byte[] out = client.transform(sampleBytes, recipe).orElseThrow();
                                    assertThat(ImageSniffer.sniff(out)).isEqualTo(ImageFormat.JPEG);
                                }
                                default -> {
                                    Path o1 = tempDir.resolve("p_" + wid + "_" + i + "_a.jpg");
                                    Path o2 = tempDir.resolve("p_" + wid + "_" + i + "_b.png");
                                    GMPipeline pipeline = GMPipeline.from(sample)
                                            .resize(60, 100).write(ImageFormat.JPEG, o1)
                                            .resize(30, 50).write(ImageFormat.PNG, o2)
                                            .build();
                                    client.execute(pipeline).orElseThrow();
                                    Files.deleteIfExists(o1);
                                    Files.deleteIfExists(o2);
                                }
                            }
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
            ClientStats stats = client.stats();
            assertThat(stats.fastLaneActive()).isZero();
            assertThat(stats.slowLaneActive()).isZero();
            assertThat(stats.workersRetiredForUseCount()).isPositive();
            assertThat(stats.streamingExecutions()).isPositive();
        }

        long deadline = System.nanoTime() + Duration.ofSeconds(3).toNanos();
        while (ProcessHandle.current().descendants().anyMatch(ProcessHandle::isAlive)
                && System.nanoTime() < deadline) {
            Thread.sleep(25);
        }
        assertThat(ProcessHandle.current().descendants().filter(ProcessHandle::isAlive).count()).isZero();
        assertThat(ManagementFactory.getThreadMXBean().findDeadlockedThreads()).isNull();
    }
}
