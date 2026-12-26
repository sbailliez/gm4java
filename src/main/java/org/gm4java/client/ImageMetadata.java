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
package org.gm4java.client;

import java.util.List;
import java.util.Objects;

/**
 * Typed metadata returned by {@link GMClient#identify} operations.
 *
 * @param width
 *            image width in pixels
 * @param height
 *            image height in pixels
 * @param format
 *            parsed {@link ImageFormat}
 * @param rawFormat
 *            raw format string reported by GraphicsMagick (for example {@code "PNG"} or {@code "JPEG"})
 * @param frames
 *            number of frames/scenes in the image
 * @param imageClass
 *            GraphicsMagick image class description (for example {@code "DirectClassRGB"} or {@code "Grayscale"})
 */
public record ImageMetadata(
        int width,
        int height,
        ImageFormat format,
        String rawFormat,
        int frames,
        String imageClass) {

    static final String IDENTIFY_FORMAT = "%w\n%h\n%m\n%n\n%r\n";

    private static final int EXPECTED_LINES = 5;
    private static final int IDX_WIDTH = 0;
    private static final int IDX_HEIGHT = 1;
    private static final int IDX_FORMAT = 2;
    private static final int IDX_FRAMES = 3;
    private static final int IDX_CLASS = 4;

    /**
     * Validates non-negative dimensions/frames and non-null fields.
     */
    public ImageMetadata {
        if (width < 0 || height < 0 || frames < 0) {
            throw new IllegalArgumentException("width, height, and frames must not be negative");
        }
        Objects.requireNonNull(format, "format");
        Objects.requireNonNull(rawFormat, "rawFormat");
        Objects.requireNonNull(imageClass, "imageClass");
    }

    /**
     * Returns whether this image contains more than one frame/scene.
     *
     * @return {@code true} if {@code frames > 1}
     */
    public boolean isAnimated() {
        return frames > 1;
    }

    static ImageMetadata parse(String output) {
        Objects.requireNonNull(output, "output");
        List<String> lines = output.lines()
                .map(String::trim)
                .filter(line -> !line.isEmpty())
                .toList();
        if (lines.size() < EXPECTED_LINES) {
            throw new IllegalArgumentException(
                    "Unexpected GraphicsMagick identify output (expected 5 lines): " + output);
        }
        int width = Integer.parseInt(lines.get(IDX_WIDTH));
        int height = Integer.parseInt(lines.get(IDX_HEIGHT));
        String rawFormat = lines.get(IDX_FORMAT);
        int frames = Integer.parseInt(lines.get(IDX_FRAMES));
        String imageClass = lines.get(IDX_CLASS);
        return new ImageMetadata(width, height, ImageFormat.fromGmName(rawFormat), rawFormat, frames, imageClass);
    }
}
