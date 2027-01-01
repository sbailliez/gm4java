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
package dev.sokwelabs.gmagick4j.benchmarks;

import app.photofox.vipsffm.VBlob;
import app.photofox.vipsffm.VImage;
import app.photofox.vipsffm.VipsOption;
import app.photofox.vipsffm.enums.VipsSize;
import org.openjdk.jmh.annotations.Benchmark;
import org.openjdk.jmh.annotations.BenchmarkMode;
import org.openjdk.jmh.annotations.Level;
import org.openjdk.jmh.annotations.Mode;
import org.openjdk.jmh.annotations.OutputTimeUnit;
import org.openjdk.jmh.annotations.Param;
import org.openjdk.jmh.annotations.Scope;
import org.openjdk.jmh.annotations.Setup;
import org.openjdk.jmh.annotations.State;

import java.io.IOException;
import java.lang.foreign.Arena;
import java.util.concurrent.TimeUnit;

/**
 * Workload 4 ({@code vips-ffm}): concurrent throughput scaling (run with {@code -t 1}, {@code -t 4},
 * {@code -t 8}) with {@code benchmark.threadsPerOperation} libvips workers per operation.
 */
@BenchmarkMode(Mode.Throughput)
@OutputTimeUnit(TimeUnit.SECONDS)
@State(Scope.Benchmark)
public class VipsConcurrencyBenchmark {
    @Param({"800x600", "4000x3000"})
    private String size = "800x600";

    private byte[] inputBytes;

    @Setup(Level.Trial)
    public void setup() throws IOException {
        VipsSupport.ensureInitialized();
        inputBytes = BenchmarkFixtures.createSource(size);
    }

    @Benchmark
    public int vipsThumbnailConcurrent() {
        try (Arena arena = Arena.ofConfined()) {
            VBlob blob = VBlob.newFromBytes(arena, inputBytes);
            VImage thumb = VImage.thumbnailBuffer(
                    arena,
                    blob,
                    BenchmarkFixtures.THUMB_WIDTH,
                    VipsOption.Int("height", BenchmarkFixtures.THUMB_HEIGHT),
                    VipsOption.Enum("size", VipsSize.SIZE_FORCE),
                    VipsOption.Boolean("no-rotate", true));
            return thumb.jpegsaveBuffer(VipsSupport.jpegSaveOptions()).getBytes().length;
        }
    }
}
