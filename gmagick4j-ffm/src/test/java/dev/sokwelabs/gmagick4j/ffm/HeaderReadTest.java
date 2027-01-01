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
package dev.sokwelabs.gmagick4j.ffm;

import dev.sokwelabs.gmagick4j.client.ImageFormat;
import dev.sokwelabs.gmagick4j.client.ImageMetadata;
import dev.sokwelabs.gmagick4j.ffm.enums.FilterType;
import dev.sokwelabs.gmagick4j.ffm.wand.MagickWand;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** The header-only {@code identify(byte[])} and the reduced JPEG decode must agree with the full decode. */
class HeaderReadTest {
    private static final int DICOM_MAGIC_OFFSET = 128;

    @BeforeAll
    static void checkNativeAvailable() {
        NativeTestSupport.requireOrAssumeNative();
    }

    private static ImageMetadata decoded(byte[] bytes) {
        return GMFfm.run(session -> session.readBytes(bytes).identifyMetadata());
    }

    private static Optional<ImageMetadata> ping(byte[] bytes, ImageFormat format) {
        GMFfm.ensureInitialized();
        return BlobPing.ping(bytes, format);
    }

    private static byte[] jpeg(int width, int height) {
        return MagickWandIntegrationTest.createJpegBytes(width, height, new Color(40, 120, 40));
    }

    /** Puts an APP segment directly after the start marker of a JPEG. */
    static byte[] withSegment(byte[] jpeg, int marker, byte[] payload) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        out.write(jpeg, 0, 2);
        out.write(0xFF);
        out.write(marker);
        out.write((payload.length + 2) >> 8);
        out.write(payload.length + 2);
        out.writeBytes(payload);
        out.write(jpeg, 2, jpeg.length - 2);
        return out.toByteArray();
    }

    static byte[] exif(int orientation) {
        return new byte[] {
                'E', 'x', 'i', 'f', 0, 0, 'I', 'I', 0x2A, 0, 8, 0, 0, 0,
                1, 0, 0x12, 0x01, 3, 0, 1, 0, 0, 0, (byte) orientation, 0, 0, 0, 0, 0, 0, 0 };
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 2, 3, 4, 5, 6, 7, 8})
    void identify_readsTheOrientationOfAJpegHeader(int orientation) {
        byte[] bytes = withSegment(jpeg(120, 80), 0xE1, exif(orientation));
        ImageMetadata expected = decoded(bytes);
        assertThat(expected.orientation().exifCode()).isEqualTo(orientation);
        assertThat(ping(bytes, ImageFormat.JPEG)).contains(expected);
        assertThat(GMFfm.<ImageMetadata>run(session -> session.identify(bytes))).isEqualTo(expected);
    }

    @ParameterizedTest
    @ValueSource(strings = {"JPEG", "PNG"})
    void identify_givesTheResultOfTheDecode(String format) {
        byte[] bytes = GMFfm.run(session -> session.readBytes(jpeg(123, 45)).writeBytes(format));
        assertThat(ping(bytes, ImageFormat.valueOf(format))).contains(decoded(bytes));
    }

    @ParameterizedTest
    @ValueSource(strings = {"rotated.heic", "rotated.avif"})
    void identify_readsTheHeaderOfAHeifContainer(String name) throws IOException {
        byte[] bytes;
        try (InputStream in = getClass().getResourceAsStream("/" + name)) {
            assertThat(in).isNotNull();
            bytes = in.readAllBytes();
        }
        ImageMetadata expected;
        try {
            expected = decoded(bytes);
        } catch (GMFfmException e) {
            Assumptions.abort("GraphicsMagick cannot decode " + name + ": " + e.getMessage());
            return;
        }
        assertThat(ping(bytes, expected.format())).contains(expected);
    }

    @ParameterizedTest
    @ValueSource(strings = {"GIF", "TIFF", "BMP"})
    void identify_decodesOtherFormats(String format) {
        byte[] bytes = GMFfm.run(session -> session.readBytes(jpeg(40, 30)).writeBytes(format));
        assertThat(ping(bytes, ImageFormat.valueOf(format))).isEmpty();
        ImageMetadata meta = GMFfm.run(session -> session.identify(bytes));
        assertThat(meta).isEqualTo(decoded(bytes));
        assertThat(meta.width()).isEqualTo(40);
    }

    /** GraphicsMagick selects its DICOM decoder for this JPEG, and only a full read can pin the JPEG decoder. */
    @Test
    void identify_neverLetsTheContentSelectADifferentDecoder() {
        byte[] comment = new byte[200];
        Arrays.fill(comment, (byte) ' ');
        byte[] magic = "DICM".getBytes(StandardCharsets.US_ASCII);
        System.arraycopy(magic, 0, comment, DICOM_MAGIC_OFFSET - 6, magic.length);
        byte[] bytes = withSegment(jpeg(40, 30), 0xFE, comment);
        assertThat(new String(bytes, DICOM_MAGIC_OFFSET, 4, StandardCharsets.US_ASCII)).isEqualTo("DICM");

        assertThat(ping(bytes, ImageFormat.JPEG)).isEmpty();
        ImageMetadata meta = GMFfm.run(session -> session.identify(bytes));
        assertThat(meta.format()).isEqualTo(ImageFormat.JPEG);
        assertThat(meta.width()).isEqualTo(40);
        byte[] png = GMFfm.run(session -> session.readBytes(bytes).writeBytes("PNG"));
        assertThat(GMFfm.<ImageMetadata>run(session -> session.identify(png)).format()).isEqualTo(ImageFormat.PNG);
    }

    @Test
    void identify_keepsTheErrorsOfTheDecode() {
        byte[] damaged = Arrays.copyOf(jpeg(40, 30), 12);
        assertThat(ping(damaged, ImageFormat.JPEG)).isEmpty();
        GMFfm.runVoid(session -> {
            assertThatThrownBy(() -> session.identify(damaged))
                    .isInstanceOfSatisfying(GMFfmException.class,
                            e -> assertThat(e.operation()).isEqualTo("MagickReadImageBlob"));
            assertThatThrownBy(() -> session.identify("<svg/>".getBytes(StandardCharsets.US_ASCII)))
                    .isInstanceOfSatisfying(GMFfmException.class,
                            e -> assertThat(e.operation()).isEqualTo("ImageSniffer"));
            assertThat(session.allowUntrustedInput().identify(jpeg(40, 30)).width()).isEqualTo(40);
        });
        GMSession closed = GMFfm.open();
        closed.close();
        assertThatThrownBy(() -> closed.identify(jpeg(4, 4))).isInstanceOf(IllegalStateException.class);
    }

    @ParameterizedTest
    @CsvSource({"100, 75, 200, 150", "100, 10, 200, 150", "150, 100, 400, 300", "400, 300, 800, 600", "900, 900, 800, 600", "300, 400, 800, 600"})
    void readBytesForResize_decodesAJpegAtAReducedSize(int width, int height, int decodedWidth, int decodedHeight) {
        GMFfm.runVoid(session -> {
            MagickWand wand = session.readBytesForResize(jpeg(800, 600), width, height);
            assertThat(wand.getImageWidth()).isEqualTo(decodedWidth);
            assertThat(wand.getImageHeight()).isEqualTo(decodedHeight);
            byte[] out = wand.resize(64, 48, FilterType.LANCZOS, 1.0).writeBytes("JPEG");
            assertThat(session.identify(out).width()).isEqualTo(64);
        });
    }

    @Test
    void readBytesForResize_checksItsInput() {
        byte[] png = MagickWandIntegrationTest.createPngBytes(80, 60, Color.RED);
        byte[] svg = "<svg/>".getBytes(StandardCharsets.US_ASCII);
        GMFfm.runVoid(session -> {
            assertThat(session.readBytesForResize(png, 10, 10).getImageWidth()).isEqualTo(80);
            assertThatThrownBy(() -> session.readBytesForResize(svg, 10, 10)).isInstanceOf(GMFfmException.class)
                    .hasMessageContaining("Disallowed or unrecognized");
            assertThatThrownBy(() -> session.readBytesForResize(png, 0, 10)).isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> session.readBytesForResize(png, 10, -1)).isInstanceOf(IllegalArgumentException.class);
            session.allowUntrustedInput();
            assertThat(session.readBytesForResize(jpeg(800, 600), 100, 75).getImageWidth()).isEqualTo(200);
            assertThatThrownBy(() -> session.readBytesForResize(new byte[] {1, 2, 3}, 10, 10))
                    .isInstanceOf(GMFfmException.class);
        });
    }
}
