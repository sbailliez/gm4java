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

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Immutable, thread-safe, reusable image transformation recipe.
 * <p>
 * Build once at startup and reuse across concurrent requests via {@link GMClient#transform}.
 */
public final class GMRecipe {

    private static final double MIN_QUALITY = 0.0;
    private static final double MAX_QUALITY = 100.0;
    private static final int SHRINK_HINT_MULTIPLIER = 2;

    private final List<String> operations;
    private final @Nullable String explicitSizeHint;
    private final boolean autoSizeHint;
    private final int maxResizeWidth;
    private final int maxResizeHeight;
    private final boolean singleFrameOnly;
    private final @Nullable ImageFormat outputFormat;
    private final @Nullable Duration timeout;

    private GMRecipe(Builder builder) {
        this.operations = List.copyOf(builder.operations);
        this.explicitSizeHint = builder.explicitSizeHint;
        this.autoSizeHint = builder.autoSizeHint;
        this.maxResizeWidth = builder.maxResizeWidth;
        this.maxResizeHeight = builder.maxResizeHeight;
        this.singleFrameOnly = builder.singleFrameExplicit != null
                ? builder.singleFrameExplicit
                : !builder.hasCoalesce;
        this.outputFormat = builder.outputFormat;
        this.timeout = builder.timeout;
    }

    /**
     * Returns a new {@link Builder}.
     *
     * @return a fresh recipe builder
     */
    public static Builder builder() {
        return new Builder();
    }

    public List<String> operations() {
        return operations;
    }

    public Optional<ImageFormat> outputFormat() {
        return Optional.ofNullable(outputFormat);
    }

    public Optional<Duration> timeout() {
        return Optional.ofNullable(timeout);
    }

    public boolean singleFrameOnly() {
        return singleFrameOnly;
    }

    int maxResizeWidth() {
        return maxResizeWidth;
    }

    int maxResizeHeight() {
        return maxResizeHeight;
    }

    /**
     * Resolves the {@code -size} decode hint for the given {@code inputFormat}.
     * When no explicit hint is configured and {@code autoSizeHint} is enabled, JPEG inputs with positive resize
     * targets automatically receive a {@code 2x} shrink-on-load hint.
     *
     * @param inputFormat
     *            the input image format
     * @return the {@code WxH} size hint argument, or empty if none applies
     */
    public Optional<String> resolveSizeHint(ImageFormat inputFormat) {
        if (explicitSizeHint != null) {
            return Optional.of(explicitSizeHint);
        }
        if (autoSizeHint && inputFormat == ImageFormat.JPEG && (maxResizeWidth > 0 || maxResizeHeight > 0)) {
            if (maxResizeWidth > 0 && maxResizeHeight > 0) {
                long hintW = Math.min(Integer.MAX_VALUE, (long) maxResizeWidth * SHRINK_HINT_MULTIPLIER);
                long hintH = Math.min(Integer.MAX_VALUE, (long) maxResizeHeight * SHRINK_HINT_MULTIPLIER);
                return Optional.of(hintW + "x" + hintH);
            }
            if (maxResizeWidth > 0) {
                long hintW = Math.min(Integer.MAX_VALUE, (long) maxResizeWidth * SHRINK_HINT_MULTIPLIER);
                return Optional.of(hintW + "x");
            }
            long hintH = Math.min(Integer.MAX_VALUE, (long) maxResizeHeight * SHRINK_HINT_MULTIPLIER);
            return Optional.of("x" + hintH);
        }
        return Optional.empty();
    }

    static String formatInputArg(ImageFormat format, String path, boolean singleFrameOnly) {
        String prefix = format.gmPrefix().map(p -> p + ":").orElse("");
        return singleFrameOnly ? prefix + path + "[0]" : prefix + path;
    }

    /**
     * Returns the operations to put directly after the input. The pixels of a HEIF container are upright after the
     * decode, so its EXIF orientation is reset. Otherwise {@code -auto-orient}, or a viewer of the output, turns the
     * image a second time.
     */
    static List<String> inputNormalization(ImageFormat inputFormat) {
        return inputFormat.isHeifContainer() ? List.of("-orient", "TopLeft") : List.of();
    }

    static String formatOutputArg(@Nullable ImageFormat format, String path) {
        if (format == null) {
            return path;
        }
        return format.gmPrefix().map(p -> p + ":" + path).orElse(path);
    }

    /**
     * Builder for {@link GMRecipe}.
     */
    public static final class Builder {
        private final List<String> operations = new ArrayList<>();
        private @Nullable String explicitSizeHint;
        private boolean autoSizeHint = true;
        private int maxResizeWidth;
        private int maxResizeHeight;
        private @Nullable Boolean singleFrameExplicit;
        private boolean hasCoalesce;
        private @Nullable ImageFormat outputFormat;
        private @Nullable Duration timeout;

        private Builder() {
        }

        public Builder resize(int width, int height) {
            return resize(width, height, "");
        }

        public Builder resize(int width, int height, String modifier) {
            requirePositive(width, height);
            Objects.requireNonNull(modifier, "modifier");
            recordResizeTarget(width, height);
            return option("-resize", width + "x" + height + modifier);
        }

        public Builder resizeWidth(int width) {
            if (width <= 0) {
                throw new IllegalArgumentException("width must be positive");
            }
            maxResizeWidth = Math.max(maxResizeWidth, width);
            return option("-resize", width + "x");
        }

        public Builder resizeHeight(int height) {
            if (height <= 0) {
                throw new IllegalArgumentException("height must be positive");
            }
            maxResizeHeight = Math.max(maxResizeHeight, height);
            return option("-resize", "x" + height);
        }

        public Builder thumbnail(int width, int height) {
            requirePositive(width, height);
            recordResizeTarget(width, height);
            return option("-thumbnail", width + "x" + height);
        }

        public Builder autoOrient() {
            return flag("-auto-orient");
        }

        public Builder strip() {
            return flag("-strip");
        }

        public Builder stripProfiles() {
            return option("+profile", "*");
        }

        public Builder crop(int width, int height, int x, int y) {
            requirePositive(width, height);
            return option("-crop", width + "x" + height + signedOffset(x) + signedOffset(y));
        }

        public Builder background(String color) {
            return option("-background", requireNonBlank(color, "color"));
        }

        public Builder gravity(String gravity) {
            return option("-gravity", requireNonBlank(gravity, "gravity"));
        }

        public Builder extent(int width, int height) {
            requirePositive(width, height);
            return option("-extent", width + "x" + height);
        }

        public Builder extent(int width, int height, int x, int y) {
            requirePositive(width, height);
            return option("-extent", width + "x" + height + signedOffset(x) + signedOffset(y));
        }

        public Builder trim() {
            return flag("-trim");
        }

        public Builder borderColor(String color) {
            return option("-bordercolor", requireNonBlank(color, "color"));
        }

        public Builder border(int width, int height) {
            if (width < 0 || height < 0) {
                throw new IllegalArgumentException("border width and height must not be negative");
            }
            return option("-border", width + "x" + height);
        }

        public Builder quality(double quality) {
            if (!Double.isFinite(quality) || quality < MIN_QUALITY || quality > MAX_QUALITY) {
                throw new IllegalArgumentException("quality must be a finite number between 0 and 100");
            }
            return option("-quality", Double.toString(quality));
        }

        public Builder fuzz(double value, boolean percent) {
            if (!Double.isFinite(value) || value < 0.0 || (percent && value > MAX_QUALITY)) {
                throw new IllegalArgumentException("Invalid fuzz value: " + value);
            }
            return option("-fuzz", percent ? value + "%" : Double.toString(value));
        }

        public Builder transparent(String color) {
            return option("-transparent", requireNonBlank(color, "color"));
        }

        public Builder noDither() {
            return flag("+dither");
        }

        public Builder colors(int count) {
            if (count <= 0) {
                throw new IllegalArgumentException("colors count must be positive");
            }
            return option("-colors", Integer.toString(count));
        }

        public Builder colorspace(String colorspace) {
            return option("-colorspace", requireNonBlank(colorspace, "colorspace"));
        }

        public Builder interlace(String type) {
            return option("-interlace", requireNonBlank(type, "type"));
        }

        public Builder coalesce() {
            hasCoalesce = true;
            return flag("-coalesce");
        }

        public Builder deconstruct() {
            return flag("-deconstruct");
        }

        public Builder define(String key, String value) {
            requireNonBlank(key, "key");
            Objects.requireNonNull(value, "value");
            return option("-define", key + "=" + value);
        }

        public Builder flag(String flag) {
            operations.add(requireNonBlank(flag, "flag"));
            return this;
        }

        public Builder option(String option, String value) {
            operations.add(requireNonBlank(option, "option"));
            operations.add(Objects.requireNonNull(value, "value"));
            return this;
        }

        public Builder arg(String argument) {
            operations.add(Objects.requireNonNull(argument, "argument"));
            return this;
        }

        public Builder sizeHint(int width, int height) {
            requirePositive(width, height);
            this.explicitSizeHint = width + "x" + height;
            return this;
        }

        public Builder autoSizeHint(boolean enabled) {
            this.autoSizeHint = enabled;
            return this;
        }

        public Builder singleFrameOnly(boolean enabled) {
            this.singleFrameExplicit = enabled;
            return this;
        }

        public Builder outputFormat(ImageFormat format) {
            Objects.requireNonNull(format, "format");
            if (!format.isSafeRaster()) {
                throw new IllegalArgumentException("outputFormat must be a safe raster format: " + format);
            }
            this.outputFormat = format;
            return this;
        }

        public Builder timeout(Duration timeout) {
            this.timeout = Objects.requireNonNull(timeout, "timeout");
            return this;
        }

        public GMRecipe build() {
            return new GMRecipe(this);
        }

        private void recordResizeTarget(int width, int height) {
            maxResizeWidth = Math.max(maxResizeWidth, width);
            maxResizeHeight = Math.max(maxResizeHeight, height);
        }
    }

    private static void requirePositive(int width, int height) {
        if (width <= 0 || height <= 0) {
            throw new IllegalArgumentException("width and height must be positive");
        }
    }

    private static String signedOffset(int offset) {
        return offset >= 0 ? "+" + offset : Integer.toString(offset);
    }

    private static String requireNonBlank(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isBlank()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
        return value;
    }
}
