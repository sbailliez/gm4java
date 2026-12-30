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

import org.jspecify.annotations.Nullable;

import java.util.Locale;

/**
 * EXIF orientation values reported for an image.
 */
public enum ImageOrientation {
    /** Orientation not specified or unrecognized. */
    UNDEFINED(0),
    /** Normal orientation (EXIF tag 1). */
    TOP_LEFT(1),
    /** Mirrored horizontally (EXIF tag 2). */
    TOP_RIGHT(2),
    /** Rotated 180 degrees (EXIF tag 3). */
    BOTTOM_RIGHT(3),
    /** Mirrored vertically (EXIF tag 4). */
    BOTTOM_LEFT(4),
    /** Mirrored horizontally and rotated 270 degrees clockwise (EXIF tag 5). */
    LEFT_TOP(5),
    /** Rotated 90 degrees clockwise (EXIF tag 6). */
    RIGHT_TOP(6),
    /** Mirrored horizontally and rotated 90 degrees clockwise (EXIF tag 7). */
    RIGHT_BOTTOM(7),
    /** Rotated 270 degrees clockwise (EXIF tag 8). */
    LEFT_BOTTOM(8);

    private static final int SWAP_CODE_MIN = 5;

    private final int exifCode;

    ImageOrientation(int exifCode) {
        this.exifCode = exifCode;
    }

    /**
     * Returns the numeric EXIF orientation code ({@code 1}–{@code 8}, or {@code 0} for {@link #UNDEFINED}).
     *
     * @return EXIF orientation code
     */
    public int exifCode() {
        return exifCode;
    }

    /**
     * Returns whether applying this orientation swaps width and height (EXIF codes {@code 5}–{@code 8}).
     *
     * @return {@code true} if oriented dimensions swap width and height
     */
    public boolean swapsDimensions() {
        return exifCode >= SWAP_CODE_MIN;
    }

    /**
     * Parses an EXIF orientation tag value (numeric {@code "1"}–{@code "8"} or named form such as {@code "RightTop"}).
     *
     * @param value
     *            raw orientation value from GraphicsMagick
     * @return matching {@link ImageOrientation}, or {@link #UNDEFINED}
     */
    public static ImageOrientation fromExifValue(@Nullable String value) {
        if (value == null || value.isBlank()) {
            return UNDEFINED;
        }
        return switch (value.trim().toLowerCase(Locale.ROOT)) {
            case "1", "topleft", "top_left" -> TOP_LEFT;
            case "2", "topright", "top_right" -> TOP_RIGHT;
            case "3", "bottomright", "bottom_right" -> BOTTOM_RIGHT;
            case "4", "bottomleft", "bottom_left" -> BOTTOM_LEFT;
            case "5", "lefttop", "left_top" -> LEFT_TOP;
            case "6", "righttop", "right_top" -> RIGHT_TOP;
            case "7", "rightbottom", "right_bottom" -> RIGHT_BOTTOM;
            case "8", "leftbottom", "left_bottom" -> LEFT_BOTTOM;
            default -> UNDEFINED;
        };
    }
}
