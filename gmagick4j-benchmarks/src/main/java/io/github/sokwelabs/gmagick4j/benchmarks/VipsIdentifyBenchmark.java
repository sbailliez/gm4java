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

import app.photofox.vipsffm.VImage;
import app.photofox.vipsffm.VipsOption;
import app.photofox.vipsffm.enums.VipsAccess;
import io.github.sokwelabs.gmagick4j.client.ImageMetadata;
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
import java.lang.foreign.Arena;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.TimeUnit;

/**
 * Workload 1 ({@code vips-ffm}): lazy header-only metadata probe from file path and byte array.
 */
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.MILLISECONDS)
@State(Scope.Benchmark)
public class VipsIdentifyBenchmark {
    @Param({"800x600", "4000x3000"})
    private String size = "800x600";

    private Path tempDir;
    private Path imagePath;
    private byte[] imageBytes;

    @Setup(Level.Trial)
    public void setup() throws IOException {
        VipsSupport.ensureInitialized();
        tempDir = Files.createTempDirectory("gmagick4j-bench-vips-identify-");
        int w = "4000x3000".equals(size) ? BenchmarkFixtures.LARGE_WIDTH : BenchmarkFixtures.SMALL_WIDTH;
        int h = "4000x3000".equals(size) ? BenchmarkFixtures.LARGE_HEIGHT : BenchmarkFixtures.SMALL_HEIGHT;
        imageBytes = BenchmarkFixtures.createRealisticJpeg(w, h);
        imagePath = tempDir.resolve("input.jpg");
        Files.write(imagePath, imageBytes);
    }

    @TearDown(Level.Trial)
    public void tearDown() throws IOException {
        BenchmarkFixtures.deleteRecursively(tempDir);
    }

    @Benchmark
    public ImageMetadata vipsIdentifyPath() {
        try (Arena arena = Arena.ofConfined()) {
            VImage img = VImage.newFromFile(
                    arena, imagePath.toString(), VipsOption.Enum("access", VipsAccess.ACCESS_SEQUENTIAL));
            return VipsSupport.identifyMetadata(img);
        }
    }

    @Benchmark
    public ImageMetadata vipsIdentifyBytes() {
        try (Arena arena = Arena.ofConfined()) {
            VImage img = VImage.newFromBytes(
                    arena, imageBytes, VipsOption.Enum("access", VipsAccess.ACCESS_SEQUENTIAL));
            return VipsSupport.identifyMetadata(img);
        }
    }
}
