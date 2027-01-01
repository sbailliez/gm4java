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
import org.openjdk.jmh.annotations.Scope;
import org.openjdk.jmh.annotations.Setup;
import org.openjdk.jmh.annotations.State;

import java.io.IOException;
import java.lang.foreign.Arena;
import java.util.concurrent.TimeUnit;

/**
 * Workload 3 ({@code vips-ffm}): generating 3 JPEG variants ({@code 1600x1200}, {@code 800x600},
 * {@code 300x225}) from a {@code 4000x3000} (12 MP) JPEG using a single-decode cascade vs 3 independent
 * {@code thumbnailBuffer} calls.
 */
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.MILLISECONDS)
@State(Scope.Benchmark)
public class VipsFanOutBenchmark {
    private byte[] sourceBytes;

    @Setup(Level.Trial)
    public void setup() throws IOException {
        VipsSupport.ensureInitialized();
        sourceBytes = BenchmarkFixtures.createRealisticJpeg(
                BenchmarkFixtures.LARGE_WIDTH, BenchmarkFixtures.LARGE_HEIGHT);
    }

    @Benchmark
    public int vipsCascadeBytes() {
        try (Arena arena = Arena.ofConfined()) {
            VBlob blob = VBlob.newFromBytes(arena, sourceBytes);
            VImage heroImg = VImage.thumbnailBuffer(
                    arena,
                    blob,
                    BenchmarkFixtures.HERO_WIDTH,
                    VipsOption.Int("height", BenchmarkFixtures.HERO_HEIGHT),
                    VipsOption.Enum("size", VipsSize.SIZE_FORCE),
                    VipsOption.Boolean("no-rotate", true))
                    .copyMemory();
            byte[] hero = heroImg.jpegsaveBuffer(VipsSupport.jpegSaveOptions()).getBytes();

            VImage medImg = heroImg.thumbnailImage(
                    BenchmarkFixtures.MEDIUM_WIDTH,
                    VipsOption.Int("height", BenchmarkFixtures.MEDIUM_HEIGHT),
                    VipsOption.Enum("size", VipsSize.SIZE_FORCE),
                    VipsOption.Boolean("no-rotate", true))
                    .copyMemory();
            byte[] medium = medImg.jpegsaveBuffer(VipsSupport.jpegSaveOptions()).getBytes();

            VImage thumbImg = medImg.thumbnailImage(
                    BenchmarkFixtures.THUMB_WIDTH,
                    VipsOption.Int("height", BenchmarkFixtures.THUMB_HEIGHT),
                    VipsOption.Enum("size", VipsSize.SIZE_FORCE),
                    VipsOption.Boolean("no-rotate", true));
            byte[] thumb = thumbImg.jpegsaveBuffer(VipsSupport.jpegSaveOptions()).getBytes();
            return hero.length + medium.length + thumb.length;
        }
    }

    @Benchmark
    public int vipsNaiveThreeThumbnailBytes() {
        try (Arena arena = Arena.ofConfined()) {
            VBlob blob = VBlob.newFromBytes(arena, sourceBytes);
            byte[] hero = VImage.thumbnailBuffer(
                    arena, blob, BenchmarkFixtures.HERO_WIDTH,
                    VipsOption.Int("height", BenchmarkFixtures.HERO_HEIGHT),
                    VipsOption.Enum("size", VipsSize.SIZE_FORCE),
                    VipsOption.Boolean("no-rotate", true))
                    .jpegsaveBuffer(VipsSupport.jpegSaveOptions()).getBytes();
            byte[] medium = VImage.thumbnailBuffer(
                    arena, blob, BenchmarkFixtures.MEDIUM_WIDTH,
                    VipsOption.Int("height", BenchmarkFixtures.MEDIUM_HEIGHT),
                    VipsOption.Enum("size", VipsSize.SIZE_FORCE),
                    VipsOption.Boolean("no-rotate", true))
                    .jpegsaveBuffer(VipsSupport.jpegSaveOptions()).getBytes();
            byte[] thumb = VImage.thumbnailBuffer(
                    arena, blob, BenchmarkFixtures.THUMB_WIDTH,
                    VipsOption.Int("height", BenchmarkFixtures.THUMB_HEIGHT),
                    VipsOption.Enum("size", VipsSize.SIZE_FORCE),
                    VipsOption.Boolean("no-rotate", true))
                    .jpegsaveBuffer(VipsSupport.jpegSaveOptions()).getBytes();
            return hero.length + medium.length + thumb.length;
        }
    }
}
