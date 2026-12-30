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
package io.github.sokwelabs.gmagick4j.client;

import java.util.List;
import java.util.Objects;

/**
 * Typed metadata returned by {@link GMClient#identify} operations.
 *
 * @param width
 *            raw image width in pixels
 * @param height
 *            raw image height in pixels
 * @param format
 *            parsed {@link ImageFormat}
 * @param rawFormat
 *            raw format string reported by GraphicsMagick (for example {@code "PNG"} or {@code "JPEG"})
 * @param frames
 *            number of frames/scenes in the image
 * @param imageClass
 *            optional GraphicsMagick image class/type description (empty string {@code ""} for header-only
 *            {@code -ping} identifies where pixel data is not decoded, matching {@code gmagick4j-ffm})
 * @param orientation
 *            EXIF orientation (or {@link ImageOrientation#UNDEFINED} if absent)
 */
public record ImageMetadata(
        int width,
        int height,
        ImageFormat format,
        String rawFormat,
        int frames,
        String imageClass,
        ImageOrientation orientation) {

    static final String IDENTIFY_FORMAT = "%w\n%h\n%m\n%n\nORIENT=%[EXIF:Orientation]\n";

    private static final String ORIENT_PREFIX = "ORIENT=";
    private static final int EXPECTED_LINES = 4;
    private static final int IDX_WIDTH = 0;
    private static final int IDX_HEIGHT = 1;
    private static final int IDX_FORMAT = 2;
    private static final int IDX_FRAMES = 3;
    private static final int IDX_CLASS = 4;
    private static final int IDX_ORIENT = 5;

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
        Objects.requireNonNull(orientation, "orientation");
    }

    /**
     * Convenience constructor defaulting {@code orientation} to {@link ImageOrientation#UNDEFINED}.
     *
     * @param width
     *            raw image width in pixels
     * @param height
     *            raw image height in pixels
     * @param format
     *            parsed {@link ImageFormat}
     * @param rawFormat
     *            raw format string
     * @param frames
     *            frame count
     * @param imageClass
     *            image class description
     */
    public ImageMetadata(
            int width,
            int height,
            ImageFormat format,
            String rawFormat,
            int frames,
            String imageClass) {
        this(width, height, format, rawFormat, frames, imageClass, ImageOrientation.UNDEFINED);
    }

    /**
     * Returns whether this image contains more than one frame/scene.
     *
     * @return {@code true} if {@code frames > 1}
     */
    public boolean isAnimated() {
        return frames > 1;
    }

    /**
     * Returns the display width after applying EXIF {@link #orientation()}.
     *
     * @return oriented width in pixels
     */
    public int orientedWidth() {
        return orientation.swapsDimensions() ? height : width;
    }

    /**
     * Returns the display height after applying EXIF {@link #orientation()}.
     *
     * @return oriented height in pixels
     */
    public int orientedHeight() {
        return orientation.swapsDimensions() ? width : height;
    }

    static ImageMetadata parse(String output) {
        Objects.requireNonNull(output, "output");
        List<String> lines = output.lines()
                .map(String::trim)
                .filter(line -> !line.isEmpty())
                .toList();
        if (lines.size() < EXPECTED_LINES) {
            throw new IllegalArgumentException(
                    "Unexpected GraphicsMagick identify output (expected at least 4 lines): " + output);
        }
        int width = Integer.parseInt(lines.get(IDX_WIDTH));
        int height = Integer.parseInt(lines.get(IDX_HEIGHT));
        String rawFormat = lines.get(IDX_FORMAT);
        int frames = Integer.parseInt(lines.get(IDX_FRAMES));
        String imageClass = "";
        ImageOrientation orientation = ImageOrientation.UNDEFINED;
        if (lines.size() > IDX_CLASS) {
            String fifth = lines.get(IDX_CLASS);
            if (fifth.startsWith(ORIENT_PREFIX)) {
                orientation = ImageOrientation.fromExifValue(fifth.substring(ORIENT_PREFIX.length()));
            } else {
                imageClass = fifth;
                if (lines.size() > IDX_ORIENT && lines.get(IDX_ORIENT).startsWith(ORIENT_PREFIX)) {
                    orientation = ImageOrientation.fromExifValue(
                            lines.get(IDX_ORIENT).substring(ORIENT_PREFIX.length()));
                }
            }
        }
        ImageFormat format = ImageFormat.fromGmName(rawFormat);
        if (format.isHeifContainer() && orientation != ImageOrientation.UNDEFINED) {
            // The dimensions already include the rotation. Some versions still report the EXIF orientation.
            orientation = ImageOrientation.TOP_LEFT;
        }
        return new ImageMetadata(width, height, format, rawFormat, frames, imageClass, orientation);
    }
}
