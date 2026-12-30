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
import org.openjdk.jmh.annotations.Param;
import org.openjdk.jmh.annotations.Scope;
import org.openjdk.jmh.annotations.Setup;
import org.openjdk.jmh.annotations.State;
import org.openjdk.jmh.annotations.TearDown;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.TimeUnit;

/**
 * Workload 2: in-memory {@code byte[] -> resize(300x225) -> byte[]} comparing {@link GMClient} batch with
 * temp files, {@link GMClient} zero-temp-file streaming pipes, and {@link GMFfm} with and without DCT
 * shrink-on-load size hints.
 */
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.MILLISECONDS)
@State(Scope.Benchmark)
public class ResizeBenchmark {
    @Param({"800x600", "4000x3000"})
    private String size = "800x600";

    private GMClient client;
    private Path tempDir;
    private byte[] imageBytes;
    private GMRecipe recipe;

    @Setup(Level.Trial)
    public void setup() throws IOException {
        client = BenchmarkFixtures.createClient();
        tempDir = Files.createTempDirectory("gmagick4j-bench-resize-");
        int w = "4000x3000".equals(size) ? BenchmarkFixtures.LARGE_WIDTH : BenchmarkFixtures.SMALL_WIDTH;
        int h = "4000x3000".equals(size) ? BenchmarkFixtures.LARGE_HEIGHT : BenchmarkFixtures.SMALL_HEIGHT;
        imageBytes = BenchmarkFixtures.createRealisticJpeg(w, h);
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

    @Benchmark
    public byte[] gmClientBatchTempFiles() throws IOException {
        Path in = Files.createTempFile(tempDir, "in-", ".jpg");
        Path out = Files.createTempFile(tempDir, "out-", ".jpg");
        try {
            Files.write(in, imageBytes);
            BenchmarkFixtures.unwrap(client.transform(in, out, recipe));
            return BenchmarkFixtures.readFileBytes(out);
        } finally {
            Files.deleteIfExists(in);
            Files.deleteIfExists(out);
        }
    }

    @Benchmark
    public byte[] gmClientStreamingBytes() {
        return BenchmarkFixtures.unwrap(client.transform(imageBytes, recipe));
    }

    @Benchmark
    public byte[] gmFfmBytesWithSizeHint() {
        return GMFfm.run(session -> session.newWand()
                .setSizeHint(BenchmarkFixtures.THUMB_WIDTH * 2, BenchmarkFixtures.THUMB_HEIGHT * 2)
                .readBytes(imageBytes)
                .strip()
                .resize(BenchmarkFixtures.THUMB_WIDTH, BenchmarkFixtures.THUMB_HEIGHT, FilterType.LANCZOS, 1.0)
                .setCompressionQuality(BenchmarkFixtures.JPEG_QUALITY)
                .writeBytes("JPEG"));
    }

    @Benchmark
    public byte[] gmFfmBytesNoSizeHint() {
        return GMFfm.run(session -> session.readBytes(imageBytes)
                .strip()
                .resize(BenchmarkFixtures.THUMB_WIDTH, BenchmarkFixtures.THUMB_HEIGHT, FilterType.LANCZOS, 1.0)
                .setCompressionQuality(BenchmarkFixtures.JPEG_QUALITY)
                .writeBytes("JPEG"));
    }
}
