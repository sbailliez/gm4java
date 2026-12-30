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

import app.photofox.vipsffm.VBlob;
import app.photofox.vipsffm.VImage;
import app.photofox.vipsffm.VipsOption;
import app.photofox.vipsffm.enums.VipsSize;
import org.openjdk.jmh.annotations.Benchmark;
import org.openjdk.jmh.annotations.BenchmarkMode;
import org.openjdk.jmh.annotations.Level;
import org.openjdk.jmh.annotations.Mode;
import org.openjdk.jmh.annotations.OutputTimeUnit;
import org.openjdk.jmh.annotations.Scope;
import org.openjdk.jmh.annotations.Setup;
import org.openjdk.jmh.annotations.State;

import java.io.IOException;
import java.lang.foreign.Arena;
import java.util.concurrent.TimeUnit;

/**
 * Workload 4 ({@code vips-ffm}): concurrent throughput scaling (run with {@code -t 1}, {@code -t 4},
 * {@code -t 8}) with per-operation libvips concurrency pinned to {@code 1}.
 */
@BenchmarkMode(Mode.Throughput)
@OutputTimeUnit(TimeUnit.SECONDS)
@State(Scope.Benchmark)
public class VipsConcurrencyBenchmark {
    private byte[] inputBytes;

    @Setup(Level.Trial)
    public void setup() throws IOException {
        VipsSupport.ensureInitialized();
        inputBytes = BenchmarkFixtures.createRealisticJpeg(
                BenchmarkFixtures.SMALL_WIDTH, BenchmarkFixtures.SMALL_HEIGHT);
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
                    VipsOption.Enum("size", VipsSize.SIZE_FORCE));
            return thumb.jpegsaveBuffer(VipsSupport.jpegSaveOptions()).getBytes().length;
        }
    }
}
