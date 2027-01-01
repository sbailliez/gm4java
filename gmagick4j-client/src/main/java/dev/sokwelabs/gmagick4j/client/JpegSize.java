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

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

/**
 * The pixel size in the frame header of a JPEG.
 *
 * @param width
 *            width in pixels, before the EXIF rotation
 * @param height
 *            height in pixels, before the EXIF rotation
 */
record JpegSize(int width, int height) {
    /** {@link #read(InputStream)} reads a maximum of this number of bytes. Metadata comes before the frame header. */
    static final int MAX_HEADER_BYTES = 8 * 1024 * 1024;

    private static final int START_OF_IMAGE = 0xFFD8;
    private static final int MARKER_PREFIX = 0xFF;
    private static final int TEMPORARY = 0x01;
    private static final int FIRST_FRAME = 0xC0;
    private static final int LAST_FRAME = 0xCF;
    private static final int HUFFMAN_TABLES = 0xC4;
    private static final int EXTENSION = 0xC8;
    private static final int ARITHMETIC_TABLES = 0xCC;
    private static final int FIRST_RESTART = 0xD0;
    private static final int LAST_RESTART = 0xD7;
    private static final int END_OF_IMAGE = 0xD9;
    private static final int START_OF_SCAN = 0xDA;
    private static final int LENGTH_BYTES = 2;
    /** Segment length, precision, height, and width. */
    private static final int FRAME_HEADER_BYTES = 7;

    static Optional<JpegSize> read(Path path) throws IOException {
        try (InputStream in = new BufferedInputStream(Files.newInputStream(path))) {
            return read(in);
        }
    }

    /**
     * Reads the size.
     *
     * @return the size, or empty if the header is damaged or longer than {@link #MAX_HEADER_BYTES}
     */
    static Optional<JpegSize> read(InputStream input) throws IOException {
        DataInputStream in = new DataInputStream(input);
        try {
            if (in.readUnsignedShort() != START_OF_IMAGE) {
                return Optional.empty();
            }
            int remaining = MAX_HEADER_BYTES - LENGTH_BYTES;
            boolean prefix = false;
            while (remaining > FRAME_HEADER_BYTES) {
                int marker = in.readUnsignedByte();
                remaining--;
                if (!prefix || marker == MARKER_PREFIX) {
                    prefix = marker == MARKER_PREFIX;
                    continue;
                }
                prefix = false;
                if (isFrame(marker)) {
                    in.skipNBytes(LENGTH_BYTES + 1L);
                    int height = in.readUnsignedShort();
                    return Optional.of(new JpegSize(in.readUnsignedShort(), height));
                }
                if (marker == START_OF_SCAN || marker == END_OF_IMAGE) {
                    return Optional.empty();
                }
                if (hasNoSegment(marker)) {
                    continue;
                }
                int length = in.readUnsignedShort();
                remaining -= Math.max(length, LENGTH_BYTES);
                if (length < LENGTH_BYTES || remaining < 0) {
                    return Optional.empty();
                }
                in.skipNBytes(length - LENGTH_BYTES);
            }
            return Optional.empty();
        } catch (EOFException e) {
            return Optional.empty();
        }
    }

    private static boolean isFrame(int marker) {
        return marker >= FIRST_FRAME && marker <= LAST_FRAME
                && marker != HUFFMAN_TABLES && marker != EXTENSION && marker != ARITHMETIC_TABLES;
    }

    private static boolean hasNoSegment(int marker) {
        return marker <= TEMPORARY || (marker >= FIRST_RESTART && marker <= LAST_RESTART);
    }
}
