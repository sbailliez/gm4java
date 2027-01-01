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

import java.util.Optional;

/**
 * The {@code -size} hint that makes the JPEG decoder reduce the image. It is 2 times the largest resize target, so the
 * resize filter has sufficient pixels.
 *
 * @param width
 *            width in pixels, or 0 if no resize operation sets it
 * @param height
 *            height in pixels, or 0 if no resize operation sets it
 */
record ShrinkHint(int width, int height) {
    private static final int MULTIPLIER = 2;

    static Optional<ShrinkHint> of(boolean enabled, ImageFormat format, int maxResizeWidth, int maxResizeHeight) {
        return enabled && format == ImageFormat.JPEG && (maxResizeWidth > 0 || maxResizeHeight > 0)
                ? Optional.of(new ShrinkHint(multiply(maxResizeWidth), multiply(maxResizeHeight)))
                : Optional.empty();
    }

    /**
     * Tells if the image size is necessary to use this hint. GraphicsMagick ignores a hint with only one dimension.
     */
    boolean needsImageSize() {
        return width > 0 && height > 0;
    }

    /** With a hint that is larger than the image, the JPEG decoder enlarges the image. */
    boolean fits(JpegSize image) {
        return image.width() >= width && image.height() >= height;
    }

    String argument() {
        return (width > 0 ? width : "") + "x" + (height > 0 ? height : "");
    }

    private static int multiply(int size) {
        return (int) Math.min(Integer.MAX_VALUE, (long) size * MULTIPLIER);
    }
}
