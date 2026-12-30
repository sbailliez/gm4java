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

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;

/**
 * Pure-Java magic-byte sniffer for detecting safe raster image formats and rejecting disguised active/document
 * payloads (SVG, PDF, PostScript, HTML, XML, MVG) before invoking GraphicsMagick.
 */
public final class ImageSniffer {

    /**
     * Number of leading bytes inspected during sniffing.
     */
    public static final int HEADER_BYTES = 256;

    private static final int BYTE_MASK = 0xFF;
    private static final int JPEG_MIN = 3;
    private static final int JPEG_0 = 0xFF;
    private static final int JPEG_1 = 0xD8;
    private static final int JPEG_2 = 0xFF;

    private static final byte[] PNG_SIG = {
            (byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A
    };
    private static final byte[] GIF87A_SIG = "GIF87a".getBytes(StandardCharsets.US_ASCII);
    private static final byte[] GIF89A_SIG = "GIF89a".getBytes(StandardCharsets.US_ASCII);
    private static final byte[] RIFF_SIG = "RIFF".getBytes(StandardCharsets.US_ASCII);
    private static final byte[] WEBP_SIG = "WEBP".getBytes(StandardCharsets.US_ASCII);
    private static final int WEBP_OFFSET = 8;
    private static final int WEBP_MIN = 12;

    private static final byte[] TIFF_LE_SIG = { 'I', 'I', 0x2A, 0x00 };
    private static final byte[] TIFF_BE_SIG = { 'M', 'M', 0x00, 0x2A };
    private static final byte[] BMP_SIG = { 'B', 'M' };
    private static final byte[] MIFF_SIG = "id=ImageMagick".getBytes(StandardCharsets.US_ASCII);

    private static final byte[] FTYP_SIG = "ftyp".getBytes(StandardCharsets.US_ASCII);
    private static final int FTYP_OFFSET = 4;
    private static final int BRAND_OFFSET = 8;
    private static final int BRAND_LENGTH = 4;
    private static final int ISOBMFF_MIN = 12;
    private static final int COMPATIBLE_BRANDS_OFFSET = 16;
    private static final int BOX_SIZE_HIGH = 2;
    private static final int BOX_SIZE_LOW = 3;
    private static final Set<String> AVIF_BRANDS = Set.of("avif", "avis");
    private static final Set<String> HEIC_BRANDS =
            Set.of("heic", "heix", "heim", "heis", "hevc", "hevx", "hevm", "hevs");
    /** Brands of any HEIF container. An AVIF file can start with them and name {@code avif} after them. */
    private static final Set<String> CONTAINER_BRANDS = Set.of("mif1", "msf1");

    private static final int BOM_0 = 0xEF;
    private static final int BOM_1 = 0xBB;
    private static final int BOM_2 = 0xBF;
    private static final int BOM_LEN = 3;
    private static final int ASCII_SPACE = 0x20;

    private ImageSniffer() {
    }

    /**
     * Sniffs the format from the leading bytes of {@code header}.
     *
     * @param header
     *            leading bytes of the image payload
     * @return the detected {@link ImageFormat}, or {@link ImageFormat#UNKNOWN}
     */
    public static ImageFormat sniff(byte[] header) {
        Objects.requireNonNull(header, "header");
        return sniff(header, 0, header.length);
    }

    /**
     * Sniffs the format from a slice of {@code header}.
     *
     * @param header
     *            byte buffer containing the leading bytes
     * @param offset
     *            start offset in {@code header}
     * @param length
     *            number of valid bytes starting at {@code offset}
     * @return the detected {@link ImageFormat}, or {@link ImageFormat#UNKNOWN}
     */
    public static ImageFormat sniff(byte[] header, int offset, int length) {
        Objects.requireNonNull(header, "header");
        Objects.checkFromIndexSize(offset, length, header.length);
        int len = Math.min(length, HEADER_BYTES);
        if (len == 0) {
            return ImageFormat.UNKNOWN;
        }
        ImageFormat binary = sniffBinary(header, offset, len);
        if (binary != ImageFormat.UNKNOWN) {
            return binary;
        }
        return sniffText(header, offset, len);
    }

    /**
     * Reads up to {@link #HEADER_BYTES} bytes from {@code path} and detects its format.
     *
     * @param path
     *            file path to inspect
     * @return the detected {@link ImageFormat}, or {@link ImageFormat#UNKNOWN}
     * @throws IOException
     *             if reading the file fails
     */
    public static ImageFormat sniff(Path path) throws IOException {
        Objects.requireNonNull(path, "path");
        byte[] buffer = new byte[HEADER_BYTES];
        int totalRead = 0;
        try (InputStream in = Files.newInputStream(path)) {
            while (totalRead < HEADER_BYTES) {
                int n = in.read(buffer, totalRead, HEADER_BYTES - totalRead);
                if (n < 0) {
                    break;
                }
                totalRead += n;
            }
        }
        return sniff(buffer, 0, totalRead);
    }

    private static ImageFormat sniffBinary(byte[] data, int offset, int len) {
        if (len >= JPEG_MIN
                && (data[offset] & BYTE_MASK) == JPEG_0
                && (data[offset + 1] & BYTE_MASK) == JPEG_1
                && (data[offset + 2] & BYTE_MASK) == JPEG_2) {
            return ImageFormat.JPEG;
        }
        if (startsWith(data, offset, len, PNG_SIG)) {
            return ImageFormat.PNG;
        }
        if (startsWith(data, offset, len, GIF87A_SIG) || startsWith(data, offset, len, GIF89A_SIG)) {
            return ImageFormat.GIF;
        }
        if (len >= WEBP_MIN
                && startsWith(data, offset, len, RIFF_SIG)
                && matchesAt(data, offset + WEBP_OFFSET, len - WEBP_OFFSET, WEBP_SIG)) {
            return ImageFormat.WEBP;
        }
        if (startsWith(data, offset, len, TIFF_LE_SIG) || startsWith(data, offset, len, TIFF_BE_SIG)) {
            return ImageFormat.TIFF;
        }
        if (startsWith(data, offset, len, BMP_SIG)) {
            return ImageFormat.BMP;
        }
        if (startsWith(data, offset, len, MIFF_SIG)) {
            return ImageFormat.MIFF;
        }
        if (len >= ISOBMFF_MIN
                && data[offset] == 0
                && data[offset + 1] == 0
                && matchesAt(data, offset + FTYP_OFFSET, len - FTYP_OFFSET, FTYP_SIG)) {
            return sniffHeifFamily(data, offset, len);
        }
        return ImageFormat.UNKNOWN;
    }

    /** Returns AVIF, HEIF, or UNKNOWN, because MP4 and MOV videos use the same container. */
    private static ImageFormat sniffHeifFamily(byte[] data, int offset, int len) {
        String major = brandAt(data, offset + BRAND_OFFSET);
        if (AVIF_BRANDS.contains(major)) {
            return ImageFormat.AVIF;
        }
        if (HEIC_BRANDS.contains(major)) {
            return ImageFormat.HEIF;
        }
        if (!CONTAINER_BRANDS.contains(major)) {
            return ImageFormat.UNKNOWN;
        }
        int boxSize = ((data[offset + BOX_SIZE_HIGH] & BYTE_MASK) << Byte.SIZE)
                | (data[offset + BOX_SIZE_LOW] & BYTE_MASK);
        int end = Math.min(boxSize, len);
        for (int at = COMPATIBLE_BRANDS_OFFSET; at + BRAND_LENGTH <= end; at += BRAND_LENGTH) {
            if (AVIF_BRANDS.contains(brandAt(data, offset + at))) {
                return ImageFormat.AVIF;
            }
        }
        return ImageFormat.HEIF;
    }

    private static String brandAt(byte[] data, int at) {
        return new String(data, at, BRAND_LENGTH, StandardCharsets.US_ASCII).toLowerCase(Locale.ROOT);
    }

    private static ImageFormat sniffText(byte[] data, int offset, int len) {
        int start = offset;
        int end = offset + len;
        if (len >= BOM_LEN
                && (data[start] & BYTE_MASK) == BOM_0
                && (data[start + 1] & BYTE_MASK) == BOM_1
                && (data[start + 2] & BYTE_MASK) == BOM_2) {
            start += BOM_LEN;
        }
        while (start < end && (data[start] & BYTE_MASK) <= ASCII_SPACE) {
            start++;
        }
        if (start >= end) {
            return ImageFormat.UNKNOWN;
        }
        String text = new String(data, start, end - start, StandardCharsets.ISO_8859_1)
                .toLowerCase(Locale.ROOT);
        if (text.startsWith("%pdf-")) {
            return ImageFormat.PDF;
        }
        if (text.startsWith("%!ps")) {
            return ImageFormat.POSTSCRIPT;
        }
        if (text.startsWith("<svg")) {
            return ImageFormat.SVG;
        }
        if (text.startsWith("<!doctype html") || text.startsWith("<html")) {
            return ImageFormat.HTML;
        }
        boolean xml = text.startsWith("<?xml");
        if ((xml || text.startsWith("<!--") || text.startsWith("<!doctype svg")) && text.contains("<svg")) {
            return ImageFormat.SVG;
        }
        if (xml) {
            return ImageFormat.XML;
        }
        if (text.startsWith("push graphic-context")) {
            return ImageFormat.MVG;
        }
        return ImageFormat.UNKNOWN;
    }

    private static boolean startsWith(byte[] data, int offset, int len, byte[] prefix) {
        return matchesAt(data, offset, len, prefix);
    }

    private static boolean matchesAt(byte[] data, int offset, int available, byte[] pattern) {
        if (available < pattern.length) {
            return false;
        }
        for (int i = 0; i < pattern.length; i++) {
            if (data[offset + i] != pattern[i]) {
                return false;
            }
        }
        return true;
    }
}
