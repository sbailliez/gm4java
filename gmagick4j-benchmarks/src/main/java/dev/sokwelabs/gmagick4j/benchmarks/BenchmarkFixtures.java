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
import dev.sokwelabs.gmagick4j.client.GMClientConfig;
import dev.sokwelabs.gmagick4j.client.GMResult;
import dev.sokwelabs.gmagick4j.ffm.GMFfm;
import dev.sokwelabs.gmagick4j.ffm.enums.ResourceType;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.FileInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Iterator;
import java.util.Random;
import java.util.stream.Stream;
import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageOutputStream;

/**
 * Shared fixture generator and {@link GMClient} factory for apples-to-apples benchmarks.
 * Generates deterministic photographic-like JPEG images (gradient + shapes + fine noise) so libjpeg DCT
 * encode/decode costs reflect real uploads rather than flat solid colors.
 */
public final class BenchmarkFixtures {
    /** Small image dimensions ({@code 800x600}). */
    public static final int SMALL_WIDTH = 800;
    /** Small image height. */
    public static final int SMALL_HEIGHT = 600;
    /** Large 12 MP image width ({@code 4000x3000}). */
    public static final int LARGE_WIDTH = 4000;
    /** Large 12 MP image height. */
    public static final int LARGE_HEIGHT = 3000;
    /** Shared JPEG compression quality matching both client and FFM paths. */
    public static final int JPEG_QUALITY = 85;
    /** Thumbnail target width. */
    public static final int THUMB_WIDTH = 300;
    /** Thumbnail target height. */
    public static final int THUMB_HEIGHT = 225;
    /** Medium target width. */
    public static final int MEDIUM_WIDTH = 800;
    /** Medium target height. */
    public static final int MEDIUM_HEIGHT = 600;
    /** Hero target width. */
    public static final int HERO_WIDTH = 1600;
    /** Hero target height. */
    public static final int HERO_HEIGHT = 1200;

    private static final float SOURCE_JPEG_QUALITY = 0.90f;
    /**
     * Threads that each engine can use for one operation ({@code -Dbenchmark.threadsPerOperation}). It sets
     * {@code OMP_NUM_THREADS} of {@code gm}, {@code ThreadsResource} of {@link GMFfm}, and the concurrency of libvips.
     */
    static final int THREADS_PER_OPERATION = Integer.getInteger("benchmark.threadsPerOperation", 1);

    /** The pool must not limit the number of benchmark threads. */
    private static final int WORKER_COUNT = Integer.getInteger("benchmark.workers", 16);
    private static final int NOISE_RANGE = 32;
    private static final int COLOR_MAX = 255;
    private static final int RED_SHIFT = 16;
    private static final int GREEN_SHIFT = 8;
    private static final int RECT_COUNT = 24;
    private static final int MIN_RECT_SIZE = 16;
    private static final int RECT_SIZE_DIVISOR = 5;
    private static final long SEED = 0x5EED_C0DEL;

    private BenchmarkFixtures() {
    }

    /**
     * Creates a {@link GMClient} configured for fair comparison with {@link GMFfm} defaults
     * ({@link #THREADS_PER_OPERATION}, {@code sniffInputs=true}).
     *
     * @return configured {@link GMClient}
     */
    public static GMClient createClient() {
        GMClientConfig config = GMClientConfig.builder()
                .openMpThreads(THREADS_PER_OPERATION)
                .fastLaneWorkers(WORKER_COUNT)
                .slowLaneWorkers(WORKER_COUNT)
                .sniffInputs(true)
                .build();
        GMClient client = GMClient.create(config);
        initializeFfm();
        return client;
    }

    /**
     * Initializes {@link GMFfm} with {@link #THREADS_PER_OPERATION}. OpenMP applies {@code ThreadsResource} only to the
     * thread that sets it. The environment variable applies to all the benchmark threads.
     */
    static void initializeFfm() {
        String threads = Integer.toString(THREADS_PER_OPERATION);
        if ("Linux".equals(System.getProperty("os.name")) && !threads.equals(System.getenv("OMP_NUM_THREADS"))) {
            throw new IllegalStateException("Set the environment variable OMP_NUM_THREADS=" + threads);
        }
        GMFfm.ensureInitialized();
        GMFfm.setResourceLimit(ResourceType.THREADS, THREADS_PER_OPERATION);
    }

    /**
     * Returns the source image of a {@code size} parameter.
     *
     * @param size
     *            {@code 800x600} or {@code 4000x3000}
     * @return JPEG-encoded image bytes
     * @throws IOException
     *             if encoding fails
     */
    static byte[] createSource(String size) throws IOException {
        return "4000x3000".equals(size)
                ? createRealisticJpeg(LARGE_WIDTH, LARGE_HEIGHT)
                : createRealisticJpeg(SMALL_WIDTH, SMALL_HEIGHT);
    }

    /**
     * Generates deterministic JPEG bytes of the requested dimensions.
     *
     * @param width
     *            image width in pixels
     * @param height
     *            image height in pixels
     * @return JPEG-encoded image bytes
     * @throws IOException
     *             if encoding fails
     */
    public static byte[] createRealisticJpeg(int width, int height) throws IOException {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Random random = new Random(SEED ^ ((long) width << RED_SHIFT) ^ height);
        int[] row = new int[width];
        for (int y = 0; y < height; y++) {
            int gBase = (y * COLOR_MAX) / Math.max(1, height - 1);
            for (int x = 0; x < width; x++) {
                int rBase = (x * COLOR_MAX) / Math.max(1, width - 1);
                int bBase = COLOR_MAX - ((rBase + gBase) / 2);
                int noise = random.nextInt(NOISE_RANGE) - (NOISE_RANGE / 2);
                int r = clamp(rBase + noise);
                int g = clamp(gBase + noise);
                int b = clamp(bBase - noise);
                row[x] = (r << RED_SHIFT) | (g << GREEN_SHIFT) | b;
            }
            image.setRGB(0, y, width, 1, row, 0, width);
        }
        Graphics2D g2 = image.createGraphics();
        for (int i = 0; i < RECT_COUNT; i++) {
            g2.setColor(new Color(
                    random.nextInt(COLOR_MAX),
                    random.nextInt(COLOR_MAX),
                    random.nextInt(COLOR_MAX)));
            int rx = random.nextInt(width);
            int ry = random.nextInt(height);
            int rw = Math.max(MIN_RECT_SIZE, random.nextInt(Math.max(MIN_RECT_SIZE + 1, width / RECT_SIZE_DIVISOR)));
            int rh = Math.max(MIN_RECT_SIZE, random.nextInt(Math.max(MIN_RECT_SIZE + 1, height / RECT_SIZE_DIVISOR)));
            g2.fillRect(rx, ry, rw, rh);
        }
        g2.dispose();
        return encodeJpeg(image, SOURCE_JPEG_QUALITY);
    }

    /**
     * Unwraps a {@link GMResult} or throws {@link IllegalStateException} if the operation failed.
     *
     * @param result
     *            result wrapper
     * @param <T>
     *            value type
     * @return unwrapped value
     */
    public static <T> T unwrap(GMResult<T> result) {
        return switch (result) {
            case GMResult.Ok<T>(T value) -> value;
            case GMResult.InvalidImage<T>(String msg, Throwable cause) ->
                    throw new IllegalStateException("InvalidImage: " + msg, cause);
            case GMResult.TimedOut<T>(var d, String msg) ->
                    throw new IllegalStateException("TimedOut after " + d + ": " + msg);
            case GMResult.ResourceLimitExceeded<T>(String msg) ->
                    throw new IllegalStateException("ResourceLimitExceeded: " + msg);
            case GMResult.Failed<T>(String msg, Throwable cause) ->
                    throw new IllegalStateException("Failed: " + msg, cause);
        };
    }

    /**
     * Reads all bytes from a file via {@link FileInputStream} rather than {@code Files.readAllBytes}
     * to avoid NIO {@code FileChannel}'s per-thread cached direct {@code ByteBuffer}.
     *
     * @param path
     *            file to read
     * @return file contents
     * @throws IOException
     *             if reading fails
     */
    public static byte[] readFileBytes(Path path) throws IOException {
        try (FileInputStream in = new FileInputStream(path.toFile())) {
            return in.readAllBytes();
        }
    }

    /**
     * Recursively deletes a temporary benchmark directory.
     *
     * @param dir
     *            directory to remove
     * @throws IOException
     *             if deletion fails
     */
    public static void deleteRecursively(Path dir) throws IOException {
        if (!Files.exists(dir)) {
            return;
        }
        try (Stream<Path> walk = Files.walk(dir)) {
            walk.sorted((a, b) -> b.compareTo(a)).forEach(p -> {
                try {
                    Files.deleteIfExists(p);
                } catch (IOException ignored) {
                    // Best-effort temp cleanup
                }
            });
        }
    }

    private static int clamp(int value) {
        return Math.max(0, Math.min(COLOR_MAX, value));
    }

    private static byte[] encodeJpeg(BufferedImage image, float quality) throws IOException {
        Iterator<ImageWriter> writers = ImageIO.getImageWritersByFormatName("jpeg");
        if (!writers.hasNext()) {
            throw new IllegalStateException("No JPEG ImageWriter available");
        }
        ImageWriter writer = writers.next();
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        try (ImageOutputStream ios = ImageIO.createImageOutputStream(baos)) {
            writer.setOutput(ios);
            ImageWriteParam params = writer.getDefaultWriteParam();
            params.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
            params.setCompressionQuality(quality);
            writer.write(null, new IIOImage(image, null, null), params);
        } finally {
            writer.dispose();
        }
        return baos.toByteArray();
    }
}
