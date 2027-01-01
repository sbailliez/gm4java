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
import app.photofox.vipsffm.enums.VipsAccess;
import app.photofox.vipsffm.enums.VipsKernel;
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
 * Workload 2 ({@code vips-ffm}): in-memory {@code byte[] -> resize(300x225) -> byte[]} comparing
 * {@code thumbnailBuffer} (with DCT shrink-on-load) against {@code jpegloadBuffer} + {@code resize}.
 */
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.MILLISECONDS)
@State(Scope.Benchmark)
public class VipsResizeBenchmark {
    @Param({"800x600", "4000x3000"})
    private String size = "800x600";

    private byte[] imageBytes;

    @Setup(Level.Trial)
    public void setup() throws IOException {
        VipsSupport.ensureInitialized();
        int w = "4000x3000".equals(size) ? BenchmarkFixtures.LARGE_WIDTH : BenchmarkFixtures.SMALL_WIDTH;
        int h = "4000x3000".equals(size) ? BenchmarkFixtures.LARGE_HEIGHT : BenchmarkFixtures.SMALL_HEIGHT;
        imageBytes = BenchmarkFixtures.createRealisticJpeg(w, h);
    }

    @Benchmark
    public byte[] vipsThumbnailBytes() {
        try (Arena arena = Arena.ofConfined()) {
            VBlob blob = VBlob.newFromBytes(arena, imageBytes);
            VImage thumb = VImage.thumbnailBuffer(
                    arena,
                    blob,
                    BenchmarkFixtures.THUMB_WIDTH,
                    VipsOption.Int("height", BenchmarkFixtures.THUMB_HEIGHT),
                    VipsOption.Enum("size", VipsSize.SIZE_FORCE),
                    VipsOption.Boolean("no-rotate", true));
            return thumb.jpegsaveBuffer(VipsSupport.jpegSaveOptions()).getBytes();
        }
    }

    @Benchmark
    public byte[] vipsResizeBytesNoShrinkOnLoad() {
        try (Arena arena = Arena.ofConfined()) {
            VBlob blob = VBlob.newFromBytes(arena, imageBytes);
            VImage img = VImage.jpegloadBuffer(
                    arena, blob, VipsOption.Enum("access", VipsAccess.ACCESS_SEQUENTIAL));
            double scale = (double) BenchmarkFixtures.THUMB_WIDTH / img.getWidth();
            VImage resized = img.resize(scale, VipsOption.Enum("kernel", VipsKernel.KERNEL_LANCZOS3));
            return resized.jpegsaveBuffer(VipsSupport.jpegSaveOptions()).getBytes();
        }
    }
}
