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
import io.github.sokwelabs.gmagick4j.client.ImageMetadata;
import io.github.sokwelabs.gmagick4j.ffm.GMFfm;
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
 * Workload 1: metadata probe ({@code identify}) comparing {@link GMClient} (warm batch and streaming)
 * against {@link GMFfm} ({@code MagickPingImage} and {@code MagickReadImageBlob}).
 */
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.MILLISECONDS)
@State(Scope.Benchmark)
public class IdentifyBenchmark {
    @Param({"800x600", "4000x3000"})
    private String size = "800x600";

    private GMClient client;
    private Path tempDir;
    private Path imagePath;
    private byte[] imageBytes;

    @Setup(Level.Trial)
    public void setup() throws IOException {
        client = BenchmarkFixtures.createClient();
        tempDir = Files.createTempDirectory("gmagick4j-bench-identify-");
        int w = "4000x3000".equals(size) ? BenchmarkFixtures.LARGE_WIDTH : BenchmarkFixtures.SMALL_WIDTH;
        int h = "4000x3000".equals(size) ? BenchmarkFixtures.LARGE_HEIGHT : BenchmarkFixtures.SMALL_HEIGHT;
        imageBytes = BenchmarkFixtures.createRealisticJpeg(w, h);
        imagePath = tempDir.resolve("input.jpg");
        Files.write(imagePath, imageBytes);
    }

    @TearDown(Level.Trial)
    public void tearDown() throws IOException {
        client.close();
        BenchmarkFixtures.deleteRecursively(tempDir);
    }

    @Benchmark
    public ImageMetadata gmClientIdentifyPath() {
        return BenchmarkFixtures.unwrap(client.identify(imagePath));
    }

    @Benchmark
    public ImageMetadata gmClientIdentifyBytes() {
        return BenchmarkFixtures.unwrap(client.identify(imageBytes));
    }

    @Benchmark
    public ImageMetadata gmFfmIdentifyPath() {
        return GMFfm.run(session -> session.identify(imagePath));
    }

    @Benchmark
    public ImageMetadata gmFfmIdentifyBytes() {
        return GMFfm.run(session -> session.identify(imageBytes));
    }
}
