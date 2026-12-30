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
package io.github.sokwelabs.gmagick4j.benchmarks;

import io.github.sokwelabs.gmagick4j.client.GMClient;
import io.github.sokwelabs.gmagick4j.client.GMRecipe;
import io.github.sokwelabs.gmagick4j.ffm.GMFfm;
import io.github.sokwelabs.gmagick4j.ffm.enums.FilterType;
import org.openjdk.jmh.annotations.Benchmark;
import org.openjdk.jmh.annotations.BenchmarkMode;
import org.openjdk.jmh.annotations.Level;
import org.openjdk.jmh.annotations.Mode;
import org.openjdk.jmh.annotations.OutputTimeUnit;
import org.openjdk.jmh.annotations.Scope;
import org.openjdk.jmh.annotations.Setup;
import org.openjdk.jmh.annotations.State;
import org.openjdk.jmh.annotations.TearDown;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.TimeUnit;

/**
 * Workload 4: concurrent throughput scaling (run with {@code -t 1}, {@code -t 4}, {@code -t 8})
 * comparing multi-process {@link GMClient} pools against in-process {@link GMFfm} confined arenas.
 */
@BenchmarkMode(Mode.Throughput)
@OutputTimeUnit(TimeUnit.SECONDS)
@State(Scope.Benchmark)
public class ConcurrencyBenchmark {
    private GMClient client;
    private Path tempDir;
    private Path inputPath;
    private byte[] inputBytes;
    private GMRecipe recipe;

    @Setup(Level.Trial)
    public void setup() throws IOException {
        client = BenchmarkFixtures.createClient();
        tempDir = Files.createTempDirectory("gmagick4j-bench-concurrency-");
        inputBytes = BenchmarkFixtures.createRealisticJpeg(
                BenchmarkFixtures.SMALL_WIDTH, BenchmarkFixtures.SMALL_HEIGHT);
        inputPath = tempDir.resolve("input.jpg");
        Files.write(inputPath, inputBytes);
        recipe = GMRecipe.builder()
                .option("-filter", "Lanczos")
                .strip()
                .resize(BenchmarkFixtures.THUMB_WIDTH, BenchmarkFixtures.THUMB_HEIGHT, "!")
                .quality(BenchmarkFixtures.JPEG_QUALITY)
                .build();
    }

    @TearDown(Level.Trial)
    public void tearDown() throws IOException {
        client.close();
        BenchmarkFixtures.deleteRecursively(tempDir);
    }

    /**
     * Per-thread output file to avoid cross-thread temp file contention.
     */
    @State(Scope.Thread)
    public static class ThreadOutput {
        private Path outputPath;

        @Setup(Level.Trial)
        public void setup(ConcurrencyBenchmark shared) throws IOException {
            outputPath = Files.createTempFile(shared.tempDir, "thread-out-", ".jpg");
        }

        @TearDown(Level.Trial)
        public void tearDown() throws IOException {
            Files.deleteIfExists(outputPath);
        }
    }

    @Benchmark
    public long gmClientBatchConcurrent(ThreadOutput threadOutput) throws IOException {
        BenchmarkFixtures.unwrap(client.transform(inputPath, threadOutput.outputPath, recipe));
        return Files.size(threadOutput.outputPath);
    }

    @Benchmark
    public int gmClientStreamingConcurrent() {
        return BenchmarkFixtures.unwrap(client.transform(inputBytes, recipe)).length;
    }

    @Benchmark
    public int gmFfmConcurrent() {
        return GMFfm.run(session -> session.newWand()
                .setSizeHint(BenchmarkFixtures.THUMB_WIDTH * 2, BenchmarkFixtures.THUMB_HEIGHT * 2)
                .readBytes(inputBytes)
                .strip()
                .resize(BenchmarkFixtures.THUMB_WIDTH, BenchmarkFixtures.THUMB_HEIGHT, FilterType.LANCZOS, 1.0)
                .setCompressionQuality(BenchmarkFixtures.JPEG_QUALITY)
                .writeBytes("JPEG").length);
    }
}
