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
package io.github.sokwelabs.gmagick4j.ffm;

import io.github.sokwelabs.gmagick4j.client.ImageFormat;
import io.github.sokwelabs.gmagick4j.client.ImageMetadata;
import io.github.sokwelabs.gmagick4j.client.ImageOrientation;
import io.github.sokwelabs.gmagick4j.ffm.enums.ColorspaceType;
import io.github.sokwelabs.gmagick4j.ffm.enums.CompositeOperator;
import io.github.sokwelabs.gmagick4j.ffm.enums.CompressionType;
import io.github.sokwelabs.gmagick4j.ffm.enums.DisposeType;
import io.github.sokwelabs.gmagick4j.ffm.enums.ExceptionType;
import io.github.sokwelabs.gmagick4j.ffm.enums.FilterType;
import io.github.sokwelabs.gmagick4j.ffm.enums.GravityType;
import io.github.sokwelabs.gmagick4j.ffm.enums.InterlaceType;
import io.github.sokwelabs.gmagick4j.ffm.enums.OrientationType;
import io.github.sokwelabs.gmagick4j.ffm.enums.ResolutionType;
import io.github.sokwelabs.gmagick4j.ffm.enums.ResourceType;
import io.github.sokwelabs.gmagick4j.ffm.wand.DrawingWand;
import io.github.sokwelabs.gmagick4j.ffm.wand.MagickWand;
import io.github.sokwelabs.gmagick4j.ffm.wand.PixelWand;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.lang.foreign.Arena;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import javax.imageio.ImageIO;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MagickWandIntegrationTest {
    @BeforeAll
    static void checkNativeAvailable() {
        NativeTestSupport.requireOrAssumeNative();
    }

    static byte[] createPng(GMSession ignored, int width, int height, String hexColor) {
        return createPngBytes(width, height, Color.decode(hexColor));
    }

    static byte[] createPngBytes(int width, int height, Color color) {
        BufferedImage img = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setColor(color);
        g.fillRect(0, 0, width, height);
        g.setColor(Color.WHITE);
        g.fillRect(width / 4, height / 4, width / 2, height / 2);
        g.dispose();
        try (ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            ImageIO.write(img, "png", baos);
            return baos.toByteArray();
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    static byte[] createJpegBytes(int width, int height, Color color) {
        BufferedImage img = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setColor(color);
        g.fillRect(0, 0, width, height);
        g.dispose();
        try (ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            ImageIO.write(img, "jpg", baos);
            return baos.toByteArray();
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    @Test
    void reportsVersionQuantumDepthAndActiveSessions() {
        assertThat(GMFfm.version()).contains("GraphicsMagick");
        assertThat(GMFfm.quantumDepth()).isIn(8L, 16L, 32L);
        assertThat(GMFfm.activeSessionCount()).isEqualTo(0);

        GMFfm.runVoid(session -> {
            assertThat(GMFfm.activeSessionCount()).isEqualTo(1);
            assertThat(session.arena().scope().isAlive()).isTrue();
        });
        assertThat(GMFfm.activeSessionCount()).isEqualTo(0);
    }

    /** The fixtures store a rotation in the container and EXIF orientation 6. Upright, they are 64x96. */
    @ParameterizedTest
    @ValueSource(strings = {"rotated.avif", "rotated.heic"})
    void heifPixelsAreUprightAndSaySo(String name, @TempDir Path tempDir) throws IOException {
        byte[] bytes;
        try (InputStream in = getClass().getResourceAsStream("/" + name)) {
            assertThat(in).isNotNull();
            bytes = in.readAllBytes();
        }
        Path file = Files.write(tempDir.resolve(name), bytes);
        GMFfm.runVoid(session -> {
            MagickWand wand;
            try {
                wand = session.readBytes(bytes);
            } catch (GMFfmException e) {
                Assumptions.abort("GraphicsMagick cannot decode " + name + ": " + e.getMessage());
                return;
            }
            for (ImageMetadata meta : List.of(
                    wand.identifyMetadata(), session.identify(bytes), session.identify(file),
                    session.readFile(file).identifyMetadata())) {
                assertThat(meta.orientedWidth()).isEqualTo(64);
                assertThat(meta.orientedHeight()).isEqualTo(96);
            }
            ImageMetadata jpeg = session.identify(
                    wand.autoOrient(wand.getImageOrientation()).writeBytes("JPEG"));
            assertThat(jpeg.width()).isEqualTo(64);
            assertThat(jpeg.height()).isEqualTo(96);
            assertThat(jpeg.orientation()).isIn(ImageOrientation.TOP_LEFT, ImageOrientation.UNDEFINED);
            ImageMetadata plain = session.identify(session.readBytes(bytes).writeBytes("JPEG"));
            assertThat(plain.orientation()).isIn(ImageOrientation.TOP_LEFT, ImageOrientation.UNDEFINED);
        });
    }

    @Test
    void performsSingleDecodeMultiVariantFanOutAndTransforms() {
        byte[] sourcePng = createPngBytes(200, 120, new Color(20, 80, 160));
        GMFfm.runVoid(session -> {
            MagickWand root = session.readBytes(sourcePng)
                    .strip()
                    .autoOrient(OrientationType.TOP_LEFT);

            byte[] large = root.cloneWand()
                    .resize(160, 96, FilterType.LANCZOS, 1.0)
                    .setCompressionQuality(85)
                    .setImageColorspace(ColorspaceType.RGB)
                    .setImageInterlaceScheme(InterlaceType.LINE)
                    .setImageCompression(CompressionType.JPEG)
                    .writeBytes("JPEG");

            byte[] medium = root.cloneWand()
                    .scale(100, 60)
                    .blur(0.0, 1.0)
                    .sharpen(0.0, 1.0)
                    .modulate(105.0, 100.0, 100.0)
                    .gamma(1.1)
                    .writeBytes("PNG");

            byte[] thumb = root.cloneWand()
                    .sample(40, 24)
                    .crop(32, 20, 4, 2)
                    .flip()
                    .flop()
                    .writeBytes("PNG");

            ImageMetadata largeMeta = session.identify(large);
            assertThat(largeMeta.format()).isEqualTo(ImageFormat.JPEG);
            assertThat(largeMeta.width()).isEqualTo(160);
            assertThat(largeMeta.height()).isEqualTo(96);

            ImageMetadata medMeta = session.identify(medium);
            assertThat(medMeta.format()).isEqualTo(ImageFormat.PNG);
            assertThat(medMeta.width()).isEqualTo(100);
            assertThat(medMeta.height()).isEqualTo(60);

            ImageMetadata thumbMeta = session.identify(thumb);
            assertThat(thumbMeta.width()).isEqualTo(32);
            assertThat(thumbMeta.height()).isEqualTo(20);
        });
    }

    @Test
    void exercisesWandMutatorsGettersAndSequenceOperations() {
        byte[] frame1 = createPngBytes(64, 48, Color.RED);
        byte[] frame2 = createPngBytes(64, 48, Color.BLUE);

        GMFfm.runVoid(session -> {
            PixelWand bg = session.newPixelWand("#112233");
            MagickWand wand = session.readBytes(frame1)
                    .setBackgroundColor(bg)
                    .setImageBackgroundColor(bg)
                    .setImageGravity(GravityType.CENTER)
                    .setImageOrientation(OrientationType.RIGHT_TOP)
                    .setImageDepth(8)
                    .setDepth(8)
                    .setImageCompose(CompositeOperator.OVER)
                    .setImageFuzz(2.0)
                    .setImageDelay(10)
                    .setImageIterations(0)
                    .setImageUnits(ResolutionType.PIXELS_PER_INCH)
                    .setResolution(72.0, 72.0)
                    .setResolutionUnits(ResolutionType.PIXELS_PER_INCH)
                    .setImageOption("png", "compression-level", "6")
                    .removeImageOption("png", "compression-level")
                    .setImageAttribute("comment", "hello-ffm")
                    .extent(80, 60, 0, 0)
                    .shave(2, 2)
                    .chop(4, 4, 0, 0)
                    .border(bg, 2, 2)
                    .rotate(bg, 90.0)
                    .unsharpMask(0.0, 1.0, 0.5, 0.05)
                    .motionBlur(0.0, 1.0, 15.0)
                    .charcoal(0.0, 1.0)
                    .edge(1.0)
                    .emboss(0.0, 1.0)
                    .enhance()
                    .equalize()
                    .negate(false)
                    .normalize()
                    .despeckle()
                    .contrast(true)
                    .medianFilter(1.0)
                    .reduceNoise(1.0)
                    .trim(0.0)
                    .comment("test");

            assertThat(wand.getImageDepth()).isPositive();
            assertThat(wand.getImageColors()).isGreaterThanOrEqualTo(0);
            assertThat(wand.getImageDelay()).isEqualTo(10);
            assertThat(wand.getImageIterations()).isEqualTo(0);
            assertThat(wand.getImageScene()).isGreaterThanOrEqualTo(0);
            assertThat(wand.getImageColorspace()).isNotNull();
            assertThat(wand.getImageCompression()).isNotNull();
            assertThat(wand.getImageGravity()).isEqualTo(GravityType.CENTER);
            assertThat(wand.getImageInterlaceScheme()).isNotNull();
            assertThat(wand.getImageType()).isNotNull();
            assertThat(wand.getImageCompose()).isEqualTo(CompositeOperator.OVER);
            assertThat(wand.getImageDispose()).isNotNull();
            assertThat(wand.getImageUnits()).isEqualTo(ResolutionType.PIXELS_PER_INCH);
            assertThat(wand.setImageFuzz(2.0).getImageFuzz()).isEqualTo(2.0);
            assertThat(wand.getImageGamma()).isGreaterThanOrEqualTo(0.0);
            assertThat(wand.getImageAttribute("comment")).isNotNull();
            assertThat(wand.getImageSignature()).isNotBlank();
            assertThat(wand.describeImage()).isNotBlank();
            assertThat(wand.identifyMetadata().orientation()).isIn(
                    ImageOrientation.RIGHT_TOP, ImageOrientation.UNDEFINED);

            // GraphicsMagick 1.3.x stubs MagickRadialBlurImage as WAND_ERROR
            assertThatThrownBy(() -> wand.radialBlur(5.0))
                    .isInstanceOf(GMFfmException.class)
                    .satisfies(e -> assertThat(((GMFfmException) e).severity()).isEqualTo(ExceptionType.WAND_ERROR));

            // Reset & clear exception
            wand.clearException();
            assertThat(wand.getException()).isInstanceOf(GMFfmException.class);

            // Multi-frame sequence + coalesce/flatten/getImage/composite
            MagickWand seq = session.readBytes(frame1).readBytes(frame2);
            MagickWand second = session.readBytes(frame2);
            seq.composite(second, CompositeOperator.OVER, 0, 0);
            assertThat(seq.getNumberImages()).isEqualTo(2);
            seq.resetIterator();
            assertThat(seq.getImageIndex()).isEqualTo(0);
            assertThat(seq.nextImage()).isTrue();
            assertThat(seq.hasNextImage()).isTrue();
            assertThat(seq.nextImage()).isTrue();
            assertThat(seq.hasPreviousImage()).isTrue();
            assertThat(seq.previousImage()).isTrue();
            seq.setImageIndex(0);
            seq.addImage(second);
            seq.resetIterator();
            seq.setImageIndex(0);

            MagickWand coalesced = seq.coalesceImages();
            assertThat(coalesced.getNumberImages()).isGreaterThanOrEqualTo(2);
            MagickWand flattened = seq.flattenImages();
            assertThat(flattened.getNumberImages()).isEqualTo(1);
            MagickWand single = seq.getImage();
            assertThat(single.getNumberImages()).isEqualTo(1);

            seq.removeImage();
            assertThat(seq.getNumberImages()).isGreaterThanOrEqualTo(1);

            // Verify DisposeType enum constant used
            assertThat(DisposeType.NONE.nativeValue()).isEqualTo(1);
        });
    }

    @Test
    void supportsFileIoProfilesAndSizeHint(@TempDir Path tempDir) throws Exception {
        byte[] jpeg = createJpegBytes(128, 96, new Color(40, 120, 40));
        Path input = tempDir.resolve("input.jpg");
        Path output = tempDir.resolve("output.png");
        Path multi = tempDir.resolve("multi.gif");
        Files.write(input, jpeg);

        GMFfm.runVoid(session -> {
            ImageMetadata pinged = session.identify(input);
            assertThat(pinged.width()).isEqualTo(128);
            assertThat(pinged.height()).isEqualTo(96);
            assertThat(pinged.format()).isEqualTo(ImageFormat.JPEG);

            MagickWand wand = session.newWand().setSizeHint(64, 48).readFile(input);
            assertThat(wand.getImageWidth()).isPositive();

            byte[] dummyProfile = "test-profile-bytes".getBytes(StandardCharsets.UTF_8);
            wand.setProfile("APP1", dummyProfile);
            Optional<byte[]> fetched = wand.getProfile("APP1");
            assertThat(fetched).isPresent().contains(dummyProfile);
            Optional<byte[]> removed = wand.removeProfile("APP1");
            assertThat(removed).isPresent().contains(dummyProfile);
            assertThat(wand.getProfile("APP1")).isEmpty();

            wand.writeFile(output);
            wand.writeImages(multi, true);
        });

        assertThat(Files.size(output)).isPositive();
        assertThat(Files.size(multi)).isPositive();
    }

    @Test
    void exercisesPixelWandAndDrawingWand() {
        byte[] base = createPngBytes(120, 80, Color.WHITE);
        GMFfm.runVoid(session -> {
            PixelWand pixel = session.newPixelWand()
                    .setColor("#ff0000")
                    .setRed(0.5)
                    .setGreen(0.25)
                    .setBlue(0.75)
                    .setOpacity(0.1)
                    .setCyan(0.2)
                    .setMagenta(0.3)
                    .setYellow(0.4)
                    .setBlack(0.5)
                    .setColorCount(42);
            assertThat(pixel.colorAsString()).isNotBlank();
            assertThat(pixel.red()).isBetween(0.0, 1.0);
            assertThat(pixel.green()).isBetween(0.0, 1.0);
            assertThat(pixel.blue()).isBetween(0.0, 1.0);
            assertThat(pixel.opacity()).isBetween(0.0, 1.0);
            assertThat(pixel.cyan()).isBetween(0.0, 1.0);
            assertThat(pixel.magenta()).isBetween(0.0, 1.0);
            assertThat(pixel.yellow()).isBetween(0.0, 1.0);
            assertThat(pixel.black()).isBetween(0.0, 1.0);
            assertThat(pixel.colorCount()).isEqualTo(42);
            assertThat(pixel.cloneWand().colorCount()).isEqualTo(42);
            assertThat(pixel.getException()).isInstanceOf(GMFfmException.class);

            DrawingWand draw = session.newDrawingWand()
                    .pushGraphicContext()
                    .setFillColor(session.newPixelWand("#00aa55"))
                    .setFillOpacity(0.9)
                    .setStrokeColor(session.newPixelWand("#000000"))
                    .setStrokeOpacity(1.0)
                    .setStrokeWidth(2.0)
                    .setStrokeAntialias(true)
                    .setFontSize(12.0)
                    .setFontWeight(400)
                    .setGravity(GravityType.NORTH_WEST)
                    .setTextAntialias(true)
                    .rectangle(5, 5, 60, 40)
                    .roundRectangle(10, 10, 50, 35, 4, 4)
                    .circle(80, 40, 95, 40)
                    .ellipse(60, 40, 20, 10, 0, 360)
                    .arc(10, 10, 50, 50, 0, 180)
                    .line(0, 0, 120, 80)
                    .point(10, 10)
                    .translate(1.0, 1.0)
                    .rotate(0.0)
                    .scale(1.0, 1.0)
                    .popGraphicContext();
            assertThatThrownBy(() -> draw.annotation(10, 20, null))
                    .isInstanceOf(NullPointerException.class);
            DrawingWand cloned = draw.cloneWand();
            // Exercise String annotation binding on clone so vector draw() does not depend on host Ghostscript fonts
            cloned.annotation(10, 20, "hi");
            assertThat(cloned.clearException()).isTrue();
            assertThat(cloned.getException()).isInstanceOf(GMFfmException.class);

            byte[] rendered = session.readBytes(base).draw(draw).writeBytes("PNG");
            assertThat(rendered).isNotEmpty();
        });
    }

    @Test
    void blocksUnsafeFormatsByDefaultAndThrowsTypedExceptions(@TempDir Path tempDir) throws Exception {
        byte[] svg = "<svg xmlns=\"http://www.w3.org/2000/svg\"></svg>".getBytes(StandardCharsets.UTF_8);
        Path svgPath = tempDir.resolve("evil.svg");
        Files.write(svgPath, svg);

        GMFfm.runVoid(session -> {
            assertThatThrownBy(() -> session.readBytes(svg))
                    .isInstanceOf(GMFfmException.class)
                    .hasMessageContaining("Disallowed or unrecognized");
            assertThatThrownBy(() -> session.readBytes(svg, ImageFormat.SVG))
                    .isInstanceOf(GMFfmException.class)
                    .hasMessageContaining("Disallowed or unrecognized");
            assertThatThrownBy(() -> session.readBytes(svg, ImageFormat.UNKNOWN))
                    .isInstanceOf(GMFfmException.class)
                    .hasMessageContaining("Disallowed or unrecognized");
            assertThatThrownBy(() -> session.readBytes(svg, ImageFormat.JPEG))
                    .isInstanceOf(GMFfmException.class)
                    .hasMessageContaining("Disallowed or unrecognized");
            byte[] png = createPngBytes(16, 16, Color.GREEN);
            assertThatThrownBy(() -> session.readBytes(png, ImageFormat.SVG))
                    .isInstanceOf(GMFfmException.class)
                    .hasMessageContaining("Disallowed image format");
            assertThatThrownBy(() -> session.readBytes(png, ImageFormat.JPEG))
                    .isInstanceOf(GMFfmException.class)
                    .hasMessageContaining("does not match detected format");
            assertThatThrownBy(() -> session.readFile(svgPath))
                    .isInstanceOf(GMFfmException.class)
                    .hasMessageContaining("Disallowed or unrecognized");
            assertThatThrownBy(() -> session.newPixelWand("not-a-real-color-xyz"))
                    .isInstanceOf(GMFfmException.class)
                    .satisfies(e -> assertThat(((GMFfmException) e).operation()).isEqualTo("PixelSetColor"));
            assertThatThrownBy(() -> session.allowUntrustedInput().readBytes(new byte[] { 1, 2, 3, 4 }))
                    .isInstanceOf(GMFfmException.class)
                    .satisfies(e -> {
                        GMFfmException ge = (GMFfmException) e;
                        assertThat(ge.operation()).isEqualTo("MagickReadImageBlob");
                        assertThat(ge.severity()).isNotEqualTo(ExceptionType.UNDEFINED);
                    });
        });

        GMFfm.runVoid(session -> {
            assertThatThrownBy(() -> session.readFile(tempDir.resolve("missing.png")))
                    .isInstanceOf(GMFfmException.class)
                    .satisfies(e -> assertThat(((GMFfmException) e).severity()).isEqualTo(ExceptionType.FILE_OPEN_ERROR));
        });
    }

    @Test
    void configuresAndValidatesResourceLimits() {
        long origThreads = GMFfm.getResourceLimit(ResourceType.THREADS);
        long origWidth = GMFfm.getResourceLimit(ResourceType.WIDTH);
        long origHeight = GMFfm.getResourceLimit(ResourceType.HEIGHT);
        try {
            ResourceLimits custom = ResourceLimits.builder()
                    .threads(1L)
                    .width(65535L)
                    .height(65535L)
                    .readBytes(Long.MAX_VALUE)
                    .writeBytes(Long.MAX_VALUE)
                    .build();
            GMFfm.configure(custom);
            assertThat(GMFfm.getResourceLimit(ResourceType.THREADS)).isEqualTo(1L);
            assertThat(GMFfm.getResourceLimit(ResourceType.WIDTH)).isEqualTo(65535L);
            assertThat(GMFfm.getResourceLimit(ResourceType.HEIGHT)).isEqualTo(65535L);

            assertThatThrownBy(() -> GMFfm.setResourceLimit(ResourceType.THREADS, -1))
                    .isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> GMFfm.setResourceLimit(ResourceType.THREADS, 0))
                    .isInstanceOf(GMFfmException.class);
            assertThatThrownBy(() -> ResourceLimits.builder().threads(0))
                    .isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> new ResourceLimits(0L, null, null, null, null, null, null, null, null, null, null))
                    .isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> new ResourceLimits(null, -1L, null, null, null, null, null, null, null, null, null))
                    .isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> ResourceLimits.builder().memoryBytes(-5))
                    .isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> ResourceLimits.builder().mapBytes(-1))
                    .isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> ResourceLimits.builder().diskBytes(-1))
                    .isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> ResourceLimits.builder().pixels(-1))
                    .isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> ResourceLimits.builder().files(-1))
                    .isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> ResourceLimits.builder().images(-1))
                    .isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> ResourceLimits.builder().readBytes(-1))
                    .isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> ResourceLimits.builder().writeBytes(-1))
                    .isInstanceOf(IllegalArgumentException.class);
        } finally {
            GMFfm.setResourceLimit(ResourceType.THREADS, origThreads);
            GMFfm.setResourceLimit(ResourceType.WIDTH, origWidth);
            GMFfm.setResourceLimit(ResourceType.HEIGHT, origHeight);
        }
    }

    @Test
    void preventsEmptyWandAbortForeignCloseLeakClosedArenaLeakAndPathInjection(@TempDir Path tempDir) throws Exception {
        // Empty wand guards (writeImages must NOT SIGABRT; identifyMetadata must throw WAND_ERROR)
        GMFfm.runVoid(session -> {
            MagickWand empty = session.newWand();
            assertThatThrownBy(() -> empty.writeImages(tempDir.resolve("empty.gif"), true))
                    .isInstanceOf(GMFfmException.class)
                    .satisfies(e -> assertThat(((GMFfmException) e).severity()).isEqualTo(ExceptionType.WAND_ERROR));
            assertThatThrownBy(empty::identifyMetadata)
                    .isInstanceOf(GMFfmException.class)
                    .satisfies(e -> assertThat(((GMFfmException) e).severity()).isEqualTo(ExceptionType.WAND_ERROR));
            // Negative unsigned parameters rejected before native call
            assertThatThrownBy(() -> empty.resize(-1, 10, FilterType.LANCZOS, 1.0))
                    .isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> empty.crop(-1, 10, 0, 0))
                    .isInstanceOf(IllegalArgumentException.class);
            PixelWand px = session.newPixelWand();
            assertThatThrownBy(() -> px.setColorCount(-1))
                    .isInstanceOf(IllegalArgumentException.class);

            // Dangerous path specs rejected
            assertThatThrownBy(() -> empty.readFile(Path.of("tmp:/etc/passwd")))
                    .isInstanceOf(GMFfmException.class);
            assertThatThrownBy(() -> empty.readFile(Path.of("-")))
                    .isInstanceOf(GMFfmException.class);
            assertThatThrownBy(() -> empty.readFile(Path.of("@/etc/passwd")))
                    .isInstanceOf(GMFfmException.class);
            assertThatThrownBy(() -> empty.readFile(Path.of("/tmp/foo.png[0]")))
                    .isInstanceOf(GMFfmException.class);
            assertThatThrownBy(() -> empty.writeFile(Path.of("mvg:/tmp/out")))
                    .isInstanceOf(GMFfmException.class);
            String tooLong = "a".repeat(2100);
            assertThatThrownBy(() -> empty.readFile(Path.of(tooLong)))
                    .isInstanceOf(GMFfmException.class);
        });

        // Foreign-thread close must NOT disable owner cleanup or decrement activeSessionCount
        int before = GMFfm.activeSessionCount();
        GMSession session = GMFfm.open();
        try {
            assertThat(GMFfm.activeSessionCount()).isEqualTo(before + 1);
            AtomicReference<Throwable> foreignError = new AtomicReference<>();
            Thread other = Thread.ofPlatform().start(() -> {
                try {
                    session.close();
                } catch (Throwable t) {
                    foreignError.set(t);
                }
            });
            other.join();
            assertThat(foreignError.get()).isInstanceOf(WrongThreadException.class);
            assertThat(GMFfm.activeSessionCount()).isEqualTo(before + 1);
        } finally {
            session.close();
        }
        assertThat(GMFfm.activeSessionCount()).isEqualTo(before);

        // Closed arena & closed session throw cleanly without allocating native wands
        assertThatThrownBy(session::newWand).isInstanceOf(IllegalStateException.class);
        Arena closedArena = Arena.ofConfined();
        closedArena.close();
        assertThatThrownBy(() -> MagickWand.create(closedArena)).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> PixelWand.create(closedArena)).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> DrawingWand.create(closedArena)).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void handlesSessionDoubleCloseAndExceptionTypes() {
        try (GMSession session = GMFfm.open()) {
            session.close();
            session.close();
        }
        GMFfmUnavailableException unavail = new GMFfmUnavailableException("missing", null);
        assertThat(unavail.severity()).isEqualTo(ExceptionType.MISSING_DELEGATE_ERROR);
        assertThat(unavail.operation()).isNull();
        assertThat(unavail.getMessage()).contains("missing");
    }
}
