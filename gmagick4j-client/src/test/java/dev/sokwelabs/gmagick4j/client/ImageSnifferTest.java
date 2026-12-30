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
package dev.sokwelabs.gmagick4j.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

class ImageSnifferTest {

    @TempDir
    Path tempDir;

    @Test
    void sniff_detectsSafeRasterFormats() throws Exception {
        assertThat(ImageSniffer.sniff(new byte[] { (byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0 }))
                .isEqualTo(ImageFormat.JPEG);
        assertThat(ImageSniffer.sniff(new byte[] {
                (byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0x00 }))
                .isEqualTo(ImageFormat.PNG);
        assertThat(ImageSniffer.sniff("GIF87a......".getBytes(StandardCharsets.US_ASCII)))
                .isEqualTo(ImageFormat.GIF);
        assertThat(ImageSniffer.sniff("GIF89a......".getBytes(StandardCharsets.US_ASCII)))
                .isEqualTo(ImageFormat.GIF);
        assertThat(ImageSniffer.sniff("RIFF\0\0\0\0WEBP".getBytes(StandardCharsets.US_ASCII)))
                .isEqualTo(ImageFormat.WEBP);
        assertThat(ImageSniffer.sniff(new byte[] { 'I', 'I', 0x2A, 0x00, 0x08 }))
                .isEqualTo(ImageFormat.TIFF);
        assertThat(ImageSniffer.sniff(new byte[] { 'M', 'M', 0x00, 0x2A, 0x00 }))
                .isEqualTo(ImageFormat.TIFF);
        assertThat(ImageSniffer.sniff(new byte[] { 'B', 'M', 0x00, 0x00 }))
                .isEqualTo(ImageFormat.BMP);
        assertThat(ImageSniffer.sniff("id=ImageMagick\nversion=1.0".getBytes(StandardCharsets.US_ASCII)))
                .isEqualTo(ImageFormat.MIFF);
        assertThat(ImageSniffer.sniff("\0\0\0\0ftypavif".getBytes(StandardCharsets.US_ASCII)))
                .isEqualTo(ImageFormat.AVIF);
        assertThat(ImageSniffer.sniff("\0\0\0\0ftypavis".getBytes(StandardCharsets.US_ASCII)))
                .isEqualTo(ImageFormat.AVIF);
        assertThat(ImageSniffer.sniff("\0\0\0\0ftypheic".getBytes(StandardCharsets.US_ASCII)))
                .isEqualTo(ImageFormat.HEIF);
        assertThat(ImageSniffer.sniff("\0\0\0\0ftypmif1".getBytes(StandardCharsets.US_ASCII)))
                .isEqualTo(ImageFormat.HEIF);
        assertThat(ImageSniffer.sniff("\0\0\0\0ftypmp42".getBytes(StandardCharsets.US_ASCII)))
                .isEqualTo(ImageFormat.UNKNOWN);
        // Reject EPT / FIG polyglots carrying ftypheic at offset 4
        assertThat(ImageSniffer.sniff(new byte[] {
                (byte) 0xC5, (byte) 0xD0, (byte) 0xD3, (byte) 0xC6,
                'f', 't', 'y', 'p', 'h', 'e', 'i', 'c'
        })).isEqualTo(ImageFormat.UNKNOWN);
        assertThat(ImageSniffer.sniff("#FIGftypheic".getBytes(StandardCharsets.US_ASCII)))
                .isEqualTo(ImageFormat.UNKNOWN);

        // Slice offset/length works
        byte[] padded = new byte[] { 1, 2, 3, (byte) 0xFF, (byte) 0xD8, (byte) 0xFF };
        assertThat(ImageSniffer.sniff(padded, 3, 3)).isEqualTo(ImageFormat.JPEG);

        // File sniffing works
        Path disguised = tempDir.resolve("fake.jpg");
        Files.writeString(disguised, "<svg xmlns=\"http://www.w3.org/2000/svg\"></svg>");
        assertThat(ImageSniffer.sniff(disguised)).isEqualTo(ImageFormat.SVG);
    }

    @Test
    void sniff_rejectsActiveAndDocumentFormats() {
        byte[] bomSvg = new byte[] { (byte) 0xEF, (byte) 0xBB, (byte) 0xBF, ' ', '\n', '<', 's', 'v', 'g', '>' };
        assertThat(ImageSniffer.sniff(bomSvg)).isEqualTo(ImageFormat.SVG);
        assertThat(ImageSniffer.sniff("  <?xml version=\"1.0\"?><svg></svg>".getBytes(StandardCharsets.UTF_8)))
                .isEqualTo(ImageFormat.SVG);
        assertThat(ImageSniffer.sniff("<?xml version=\"1.0\"?><root/>".getBytes(StandardCharsets.UTF_8)))
                .isEqualTo(ImageFormat.XML);
        assertThat(ImageSniffer.sniff("%PDF-1.7\n...".getBytes(StandardCharsets.US_ASCII)))
                .isEqualTo(ImageFormat.PDF);
        assertThat(ImageSniffer.sniff("%!PS-Adobe-3.0".getBytes(StandardCharsets.US_ASCII)))
                .isEqualTo(ImageFormat.POSTSCRIPT);
        assertThat(ImageSniffer.sniff("<!DOCTYPE html><html>".getBytes(StandardCharsets.US_ASCII)))
                .isEqualTo(ImageFormat.HTML);
        assertThat(ImageSniffer.sniff("<HTML><body></body></HTML>".getBytes(StandardCharsets.US_ASCII)))
                .isEqualTo(ImageFormat.HTML);
        assertThat(ImageSniffer.sniff("push graphic-context\nviewbox 0 0 10 10".getBytes(StandardCharsets.US_ASCII)))
                .isEqualTo(ImageFormat.MVG);

        assertThat(ImageFormat.SVG.isSafeRaster()).isFalse();
        assertThat(ImageFormat.PDF.isSafeRaster()).isFalse();
        assertThat(ImageFormat.POSTSCRIPT.isSafeRaster()).isFalse();
        assertThat(ImageFormat.HTML.isSafeRaster()).isFalse();
        assertThat(ImageFormat.XML.isSafeRaster()).isFalse();
        assertThat(ImageFormat.MVG.isSafeRaster()).isFalse();
        assertThat(ImageFormat.UNKNOWN.isSafeRaster()).isFalse();
    }

    @Test
    void sniff_handlesEmptyWhitespaceAndBoundsErrors() {
        assertThat(ImageSniffer.sniff(new byte[0])).isEqualTo(ImageFormat.UNKNOWN);
        assertThat(ImageSniffer.sniff("   \t\r\n".getBytes(StandardCharsets.US_ASCII)))
                .isEqualTo(ImageFormat.UNKNOWN);
        assertThat(ImageSniffer.sniff("random binary".getBytes(StandardCharsets.US_ASCII)))
                .isEqualTo(ImageFormat.UNKNOWN);
        assertThatThrownBy(() -> ImageSniffer.sniff(new byte[4], 3, 4))
                .isInstanceOf(IndexOutOfBoundsException.class);
    }

    @ParameterizedTest
    @ValueSource(strings = {"heic", "heix", "heim", "heis", "hevc", "hevx", "hevm", "hevs", "mif1", "msf1"})
    void sniff_detectsEachHeifBrand(String brand) {
        assertThat(ImageSniffer.sniff(ftyp(brand, "mif1", "heic"))).isEqualTo(ImageFormat.HEIF);
    }

    @Test
    void sniff_readsCompatibleBrandsOfGenericHeifContainer() {
        byte[] avif = ftyp("mif1", "miaf", "avif");
        assertThat(ImageSniffer.sniff(avif)).isEqualTo(ImageFormat.AVIF);
        assertThat(ImageSniffer.sniff(ftyp("msf1", "avis"))).isEqualTo(ImageFormat.AVIF);

        // Offsets are relative to the slice
        byte[] padded = new byte[avif.length + 3];
        System.arraycopy(avif, 0, padded, 3, avif.length);
        assertThat(ImageSniffer.sniff(padded, 3, avif.length)).isEqualTo(ImageFormat.AVIF);

        // A brand after the end of the box, or cut off, does not count
        assertThat(ImageSniffer.sniff(avif, 0, 23)).isEqualTo(ImageFormat.HEIF);
        avif[3] = 20;
        assertThat(ImageSniffer.sniff(avif)).isEqualTo(ImageFormat.HEIF);
    }

    /** The size of a box has more than one byte. */
    @Test
    void sniff_readsTheFullBoxSize() {
        byte[] avif = ftyp("mif1", "miaf", "avif");
        avif[2] = 1;
        avif[3] = 0;
        assertThat(ImageSniffer.sniff(avif)).isEqualTo(ImageFormat.AVIF);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "<!-- made by a tool -->\n<svg>",
            "<!DOCTYPE svg PUBLIC \"x\">\n<svg>",
            "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"no\"?>\n<!-- made by a tool -->\n<svg>"
    })
    void sniff_detectsSvgAfterPrologue(String svg) {
        assertThat(ImageSniffer.sniff(svg.getBytes(StandardCharsets.UTF_8))).isEqualTo(ImageFormat.SVG);
    }

    /** An ftyp box: size, major brand, version, compatible brands. */
    private static byte[] ftyp(String major, String... compatible) {
        String brands = String.join("", compatible);
        return ("\0\0\0" + (char) (16 + brands.length()) + "ftyp" + major + "\0\0\0\0" + brands)
                .getBytes(StandardCharsets.ISO_8859_1);
    }

    @ParameterizedTest
    @CsvSource({
            "JPEG, JPEG",
            "jpg, JPEG",
            "PNG, PNG",
            "png24, PNG",
            "GIF, GIF",
            "WEBP, WEBP",
            "tif, TIFF",
            "BMP3, BMP",
            "AVIF, AVIF",
            "HEIC, HEIF",
            "MIFF, MIFF",
            "SVG, SVG",
            "PDF, PDF",
            "EPS, POSTSCRIPT",
            "HTML, HTML",
            "XML, XML",
            "MVG, MVG",
            "NOPE, UNKNOWN"
    })
    void imageFormat_fromGmName(String input, ImageFormat expected) {
        assertThat(ImageFormat.fromGmName(input)).isEqualTo(expected);
        assertThat(ImageFormat.fromGmName(null)).isEqualTo(ImageFormat.UNKNOWN);
        assertThat(ImageFormat.fromGmName("   ")).isEqualTo(ImageFormat.UNKNOWN);
    }
}
