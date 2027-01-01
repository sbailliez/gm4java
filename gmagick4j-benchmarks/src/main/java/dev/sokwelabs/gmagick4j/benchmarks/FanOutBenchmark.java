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

import dev.sokwelabs.gmagick4j.client.GMClient;
import dev.sokwelabs.gmagick4j.client.GMRecipe;
import dev.sokwelabs.gmagick4j.client.ImageFormat;
import dev.sokwelabs.gmagick4j.ffm.GMFfm;
import dev.sokwelabs.gmagick4j.ffm.enums.FilterType;
import dev.sokwelabs.gmagick4j.ffm.wand.MagickWand;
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
 * Workload 3: generating 3 JPEG variants ({@code 1600x1200}, {@code 800x600}, {@code 300x225}) from a
 * {@code 4000x3000} (12 MP) JPEG using single-decode cascades vs naive 3x separate decodes.
 */
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.MILLISECONDS)
@State(Scope.Benchmark)
public class FanOutBenchmark {
    private GMClient client;
    private Path tempDir;
    private Path sourcePath;
    private byte[] sourceBytes;
    private GMRecipe heroRecipe;
    private GMRecipe mediumRecipe;
    private GMRecipe thumbRecipe;
    private Path outHero;
    private Path outMedium;
    private Path outThumb;

    @Setup(Level.Trial)
    public void setup() throws IOException {
        client = BenchmarkFixtures.createClient();
        tempDir = Files.createTempDirectory("gmagick4j-bench-fanout-");
        sourceBytes = BenchmarkFixtures.createRealisticJpeg(
                BenchmarkFixtures.LARGE_WIDTH, BenchmarkFixtures.LARGE_HEIGHT);
        sourcePath = tempDir.resolve("source.jpg");
        Files.write(sourcePath, sourceBytes);
        outHero = tempDir.resolve("hero.jpg");
        outMedium = tempDir.resolve("medium.jpg");
        outThumb = tempDir.resolve("thumb.jpg");
        heroRecipe = recipeFor(BenchmarkFixtures.HERO_WIDTH, BenchmarkFixtures.HERO_HEIGHT);
        mediumRecipe = recipeFor(BenchmarkFixtures.MEDIUM_WIDTH, BenchmarkFixtures.MEDIUM_HEIGHT);
        thumbRecipe = recipeFor(BenchmarkFixtures.THUMB_WIDTH, BenchmarkFixtures.THUMB_HEIGHT);
    }

    @TearDown(Level.Trial)
    public void tearDown() throws IOException {
        client.close();
        BenchmarkFixtures.deleteRecursively(tempDir);
    }

    @Benchmark
    public int gmClientPipelinePath() throws IOException {
        BenchmarkFixtures.unwrap(client.pipeline(sourcePath)
                .option("-filter", "Lanczos")
                .strip()
                .quality(BenchmarkFixtures.JPEG_QUALITY)
                .resize(BenchmarkFixtures.HERO_WIDTH, BenchmarkFixtures.HERO_HEIGHT, "!")
                .write(ImageFormat.JPEG, outHero)
                .resize(BenchmarkFixtures.MEDIUM_WIDTH, BenchmarkFixtures.MEDIUM_HEIGHT, "!")
                .write(ImageFormat.JPEG, outMedium)
                .resize(BenchmarkFixtures.THUMB_WIDTH, BenchmarkFixtures.THUMB_HEIGHT, "!")
                .write(ImageFormat.JPEG, outThumb)
                .execute());
        return BenchmarkFixtures.readFileBytes(outHero).length
                + BenchmarkFixtures.readFileBytes(outMedium).length
                + BenchmarkFixtures.readFileBytes(outThumb).length;
    }

    @Benchmark
    public int gmClientNaiveThreeBatch() throws IOException {
        BenchmarkFixtures.unwrap(client.transform(sourcePath, outHero, heroRecipe));
        BenchmarkFixtures.unwrap(client.transform(sourcePath, outMedium, mediumRecipe));
        BenchmarkFixtures.unwrap(client.transform(sourcePath, outThumb, thumbRecipe));
        return BenchmarkFixtures.readFileBytes(outHero).length
                + BenchmarkFixtures.readFileBytes(outMedium).length
                + BenchmarkFixtures.readFileBytes(outThumb).length;
    }

    @Benchmark
    public int gmFfmCloneCascadeBytes() {
        return GMFfm.run(session -> {
            MagickWand wand = session.readBytes(sourceBytes)
                    .strip()
                    .resize(BenchmarkFixtures.HERO_WIDTH, BenchmarkFixtures.HERO_HEIGHT, FilterType.LANCZOS, 1.0)
                    .setCompressionQuality(BenchmarkFixtures.JPEG_QUALITY);
            byte[] hero = wand.cloneWand().writeBytes("JPEG");
            wand.resize(BenchmarkFixtures.MEDIUM_WIDTH, BenchmarkFixtures.MEDIUM_HEIGHT, FilterType.LANCZOS, 1.0);
            byte[] medium = wand.cloneWand().writeBytes("JPEG");
            wand.resize(BenchmarkFixtures.THUMB_WIDTH, BenchmarkFixtures.THUMB_HEIGHT, FilterType.LANCZOS, 1.0);
            byte[] thumb = wand.writeBytes("JPEG");
            return hero.length + medium.length + thumb.length;
        });
    }

    @Benchmark
    public int gmFfmNaiveThreeBytes() {
        return GMFfm.run(session -> {
            byte[] hero = session.readBytesForResize(
                    sourceBytes, BenchmarkFixtures.HERO_WIDTH, BenchmarkFixtures.HERO_HEIGHT)
                    .strip()
                    .resize(BenchmarkFixtures.HERO_WIDTH, BenchmarkFixtures.HERO_HEIGHT, FilterType.LANCZOS, 1.0)
                    .setCompressionQuality(BenchmarkFixtures.JPEG_QUALITY)
                    .writeBytes("JPEG");
            byte[] medium = session.readBytesForResize(
                    sourceBytes, BenchmarkFixtures.MEDIUM_WIDTH, BenchmarkFixtures.MEDIUM_HEIGHT)
                    .strip()
                    .resize(BenchmarkFixtures.MEDIUM_WIDTH, BenchmarkFixtures.MEDIUM_HEIGHT, FilterType.LANCZOS, 1.0)
                    .setCompressionQuality(BenchmarkFixtures.JPEG_QUALITY)
                    .writeBytes("JPEG");
            byte[] thumb = session.readBytesForResize(
                    sourceBytes, BenchmarkFixtures.THUMB_WIDTH, BenchmarkFixtures.THUMB_HEIGHT)
                    .strip()
                    .resize(BenchmarkFixtures.THUMB_WIDTH, BenchmarkFixtures.THUMB_HEIGHT, FilterType.LANCZOS, 1.0)
                    .setCompressionQuality(BenchmarkFixtures.JPEG_QUALITY)
                    .writeBytes("JPEG");
            return hero.length + medium.length + thumb.length;
        });
    }

    private static GMRecipe recipeFor(int width, int height) {
        return GMRecipe.builder()
                .option("-filter", "Lanczos")
                .strip()
                .resize(width, height, "!")
                .quality(BenchmarkFixtures.JPEG_QUALITY)
                .build();
    }
}
