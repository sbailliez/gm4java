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

import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Single-decode multi-output GraphicsMagick pipeline using {@code -write} to emit multiple image variants from one
 * source decode.
 * <p>
 * Example:
 * <pre>{@code
 * GMPipeline pipeline = GMPipeline.from(source)
 *     .autoOrient().strip()
 *     .resize(1600, 1600).write(ImageFormat.JPEG, large)
 *     .resize(800, 800).write(ImageFormat.WEBP, medium)
 *     .resize(300, 300).write(ImageFormat.WEBP, thumb)
 *     .build();
 * client.execute(pipeline);
 * }</pre>
 */
public final class GMPipeline {

    private static final int SHRINK_HINT_MULTIPLIER = 2;
    private static final double MAX_QUALITY = 100.0;

    private record Step(boolean isWrite, List<String> args, @Nullable ImageFormat format, @Nullable Path outputPath) {
    }

    private final Path source;
    private final List<Step> steps;
    private final List<Path> outputs;
    private final boolean autoSizeHint;
    private final boolean singleFrameOnly;
    private final int maxResizeWidth;
    private final int maxResizeHeight;
    private final @Nullable Duration timeout;

    private GMPipeline(Builder builder) {
        this.source = builder.source;
        this.steps = List.copyOf(builder.steps);
        this.outputs = List.copyOf(builder.outputs);
        this.autoSizeHint = builder.autoSizeHint;
        this.singleFrameOnly = builder.singleFrameOnly;
        this.maxResizeWidth = builder.maxResizeWidth;
        this.maxResizeHeight = builder.maxResizeHeight;
        this.timeout = builder.timeout;
    }

    /**
     * Starts building a single-decode multi-output pipeline for {@code source}.
     *
     * @param source
     *            source image path
     * @return a new pipeline {@link Builder}
     */
    public static Builder from(Path source) {
        return new Builder(Objects.requireNonNull(source, "source"), null);
    }

    static Builder forClient(GMClient client, Path source) {
        return new Builder(Objects.requireNonNull(source, "source"), Objects.requireNonNull(client, "client"));
    }

    public Path source() {
        return source;
    }

    public List<Path> outputs() {
        return outputs;
    }

    public Optional<Duration> timeout() {
        return Optional.ofNullable(timeout);
    }

    /**
     * Builds the GraphicsMagick {@code convert} command list for the given detected {@code inputFormat}.
     * All outputs except the final one are emitted via {@code -write}; the final output terminates the pipeline.
     *
     * @param inputFormat
     *            detected or declared input format
     * @return immutable command argument list
     */
    public List<String> toCommandList(ImageFormat inputFormat) {
        Objects.requireNonNull(inputFormat, "inputFormat");
        List<String> cmd = new ArrayList<>();
        cmd.add("convert");
        if (autoSizeHint && inputFormat == ImageFormat.JPEG && (maxResizeWidth > 0 || maxResizeHeight > 0)) {
            cmd.add("-size");
            if (maxResizeWidth > 0 && maxResizeHeight > 0) {
                long hintW = Math.min(Integer.MAX_VALUE, (long) maxResizeWidth * SHRINK_HINT_MULTIPLIER);
                long hintH = Math.min(Integer.MAX_VALUE, (long) maxResizeHeight * SHRINK_HINT_MULTIPLIER);
                cmd.add(hintW + "x" + hintH);
            } else if (maxResizeWidth > 0) {
                long hintW = Math.min(Integer.MAX_VALUE, (long) maxResizeWidth * SHRINK_HINT_MULTIPLIER);
                cmd.add(hintW + "x");
            } else {
                long hintH = Math.min(Integer.MAX_VALUE, (long) maxResizeHeight * SHRINK_HINT_MULTIPLIER);
                cmd.add("x" + hintH);
            }
        }
        cmd.add(GMRecipe.formatInputArg(inputFormat, source.toString(), singleFrameOnly));
        cmd.addAll(GMRecipe.inputNormalization(inputFormat));

        int writesSeen = 0;
        int totalWrites = outputs.size();
        for (Step step : steps) {
            if (step.isWrite()) {
                writesSeen++;
                Path out = Objects.requireNonNull(step.outputPath(), "outputPath");
                String formatted = GMRecipe.formatOutputArg(step.format(), out.toString());
                if (writesSeen < totalWrites) {
                    cmd.add("-write");
                }
                cmd.add(formatted);
            } else {
                cmd.addAll(step.args());
            }
        }
        return List.copyOf(cmd);
    }

    /**
     * Fluent builder for {@link GMPipeline}.
     */
    public static final class Builder {
        private final Path source;
        private final @Nullable GMClient boundClient;
        private final List<Step> steps = new ArrayList<>();
        private final List<Path> outputs = new ArrayList<>();
        private boolean autoSizeHint = true;
        private boolean singleFrameOnly = true;
        private int maxResizeWidth;
        private int maxResizeHeight;
        private @Nullable Duration timeout;

        private Builder(Path source, @Nullable GMClient boundClient) {
            this.source = source;
            this.boundClient = boundClient;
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

        public Builder resize(int width, int height) {
            return resize(width, height, "");
        }

        public Builder resize(int width, int height, String modifier) {
            if (width <= 0 || height <= 0) {
                throw new IllegalArgumentException("width and height must be positive");
            }
            Objects.requireNonNull(modifier, "modifier");
            maxResizeWidth = Math.max(maxResizeWidth, width);
            maxResizeHeight = Math.max(maxResizeHeight, height);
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
            if (width <= 0 || height <= 0) {
                throw new IllegalArgumentException("width and height must be positive");
            }
            maxResizeWidth = Math.max(maxResizeWidth, width);
            maxResizeHeight = Math.max(maxResizeHeight, height);
            return option("-thumbnail", width + "x" + height);
        }

        public Builder crop(int width, int height, int x, int y) {
            if (width <= 0 || height <= 0) {
                throw new IllegalArgumentException("width and height must be positive");
            }
            String xStr = x >= 0 ? "+" + x : Integer.toString(x);
            String yStr = y >= 0 ? "+" + y : Integer.toString(y);
            return option("-crop", width + "x" + height + xStr + yStr);
        }

        public Builder background(String color) {
            return option("-background", requireNonBlank(color, "color"));
        }

        public Builder gravity(String gravity) {
            return option("-gravity", requireNonBlank(gravity, "gravity"));
        }

        public Builder extent(int width, int height) {
            if (width <= 0 || height <= 0) {
                throw new IllegalArgumentException("width and height must be positive");
            }
            return option("-extent", width + "x" + height);
        }

        public Builder trim() {
            return flag("-trim");
        }

        public Builder quality(double quality) {
            if (!Double.isFinite(quality) || quality < 0.0 || quality > MAX_QUALITY) {
                throw new IllegalArgumentException("quality must be a finite number between 0 and 100");
            }
            return option("-quality", Double.toString(quality));
        }

        public Builder colorspace(String colorspace) {
            return option("-colorspace", requireNonBlank(colorspace, "colorspace"));
        }

        public Builder interlace(String type) {
            return option("-interlace", requireNonBlank(type, "type"));
        }

        public Builder apply(GMRecipe recipe) {
            Objects.requireNonNull(recipe, "recipe");
            if (!recipe.operations().isEmpty()) {
                steps.add(new Step(false, recipe.operations(), null, null));
            }
            maxResizeWidth = Math.max(maxResizeWidth, recipe.maxResizeWidth());
            maxResizeHeight = Math.max(maxResizeHeight, recipe.maxResizeHeight());
            return this;
        }

        public Builder flag(String flag) {
            steps.add(new Step(false, List.of(requireNonBlank(flag, "flag")), null, null));
            return this;
        }

        public Builder option(String option, String value) {
            steps.add(new Step(false,
                    List.of(requireNonBlank(option, "option"), Objects.requireNonNull(value, "value")),
                    null, null));
            return this;
        }

        public Builder write(Path output) {
            Objects.requireNonNull(output, "output");
            outputs.add(output);
            steps.add(new Step(true, List.of(), null, output));
            return this;
        }

        public Builder write(ImageFormat format, Path output) {
            Objects.requireNonNull(format, "format");
            Objects.requireNonNull(output, "output");
            if (!format.isSafeRaster()) {
                throw new IllegalArgumentException("output format must be a safe raster format: " + format);
            }
            outputs.add(output);
            steps.add(new Step(true, List.of(), format, output));
            return this;
        }

        public Builder autoSizeHint(boolean enabled) {
            this.autoSizeHint = enabled;
            return this;
        }

        public Builder singleFrameOnly(boolean enabled) {
            this.singleFrameOnly = enabled;
            return this;
        }

        public Builder timeout(Duration timeout) {
            this.timeout = Objects.requireNonNull(timeout, "timeout");
            return this;
        }

        public GMPipeline build() {
            if (outputs.isEmpty()) {
                throw new IllegalStateException("GMPipeline requires at least one write(...) output");
            }
            return new GMPipeline(this);
        }

        /**
         * Builds and immediately executes this pipeline on the {@link GMClient} that created it via
         * {@link GMClient#pipeline(Path)}.
         *
         * @return list of output paths wrapped in {@link GMResult}
         * @throws IllegalStateException
         *             if this builder was not created via {@link GMClient#pipeline(Path)}
         */
        public GMResult<List<Path>> execute() {
            if (boundClient == null) {
                throw new IllegalStateException(
                        "Cannot call execute() on a detached GMPipeline.Builder; use GMClient.pipeline(path)");
            }
            return boundClient.execute(build());
        }

        private static String requireNonBlank(String value, String name) {
            Objects.requireNonNull(value, name);
            if (value.isBlank()) {
                throw new IllegalArgumentException(name + " must not be blank");
            }
            return value;
        }
    }
}
