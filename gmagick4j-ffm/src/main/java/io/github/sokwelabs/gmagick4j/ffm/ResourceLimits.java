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
package io.github.sokwelabs.gmagick4j.ffm;

import io.github.sokwelabs.gmagick4j.ffm.enums.ExceptionType;
import io.github.sokwelabs.gmagick4j.ffm.enums.ResourceType;
import io.github.sokwelabs.gmagick4j.ffm.raw.MagickCoreRaw;
import io.github.sokwelabs.gmagick4j.ffm.raw.NativeBindings;
import org.jspecify.annotations.Nullable;

import java.util.Objects;

/**
 * Immutable native resource limits passed to GraphicsMagick's {@code SetMagickResourceLimit}.
 * Memory and map limits are in bytes matching GraphicsMagick 1.3.x runtime semantics.
 *
 * @param threads
 *            maximum worker threads ({@link ResourceType#THREADS}, must be {@code >= 1})
 * @param memoryBytes
 *            maximum heap allocation in bytes ({@link ResourceType#MEMORY})
 * @param mapBytes
 *            maximum memory-mapped pixel cache in bytes ({@link ResourceType#MAP})
 * @param diskBytes
 *            maximum disk pixel cache limit ({@link ResourceType#DISK})
 * @param pixels
 *            maximum pixel count per image ({@link ResourceType#PIXELS})
 * @param width
 *            maximum image width in pixels ({@link ResourceType#WIDTH})
 * @param height
 *            maximum image height in pixels ({@link ResourceType#HEIGHT})
 * @param files
 *            maximum open pixel-cache files ({@link ResourceType#FILE})
 * @param images
 *            maximum discrete images ({@link ResourceType#IMAGES})
 * @param readBytes
 *            maximum uncompressed bytes read ({@link ResourceType#READ})
 * @param writeBytes
 *            maximum uncompressed bytes written ({@link ResourceType#WRITE})
 */
public record ResourceLimits(
        @Nullable Long threads,
        @Nullable Long memoryBytes,
        @Nullable Long mapBytes,
        @Nullable Long diskBytes,
        @Nullable Long pixels,
        @Nullable Long width,
        @Nullable Long height,
        @Nullable Long files,
        @Nullable Long images,
        @Nullable Long readBytes,
        @Nullable Long writeBytes) {

    private static final ResourceLimits SERVER_DEFAULTS = new Builder().threads(1L).build();

    /**
     * Validates that all non-null limits are within GraphicsMagick's valid bounds.
     */
    public ResourceLimits {
        if (threads != null && threads < 1L) {
            throw new IllegalArgumentException("threads must be >= 1: " + threads);
        }
        checkNonNegative(memoryBytes, "memoryBytes");
        checkNonNegative(mapBytes, "mapBytes");
        checkNonNegative(diskBytes, "diskBytes");
        checkNonNegative(pixels, "pixels");
        checkNonNegative(width, "width");
        checkNonNegative(height, "height");
        checkNonNegative(files, "files");
        checkNonNegative(images, "images");
        checkNonNegative(readBytes, "readBytes");
        checkNonNegative(writeBytes, "writeBytes");
    }

    /**
     * Returns recommended JVM-server defaults ({@code threads = 1} to prevent OpenMP thread oversubscription).
     *
     * @return default server limits
     */
    public static ResourceLimits serverDefaults() {
        return SERVER_DEFAULTS;
    }

    /**
     * Creates a new mutable builder with all limits initially unset.
     *
     * @return new builder
     */
    public static Builder builder() {
        return new Builder();
    }

    /**
     * Applies all non-null limits to the currently loaded GraphicsMagick runtime, throwing if any call fails.
     */
    void apply() {
        applyIfSet(ResourceType.THREADS, threads);
        applyIfSet(ResourceType.MEMORY, memoryBytes);
        applyIfSet(ResourceType.MAP, mapBytes);
        applyIfSet(ResourceType.DISK, diskBytes);
        applyIfSet(ResourceType.PIXELS, pixels);
        applyIfSet(ResourceType.WIDTH, width);
        applyIfSet(ResourceType.HEIGHT, height);
        applyIfSet(ResourceType.FILE, files);
        applyIfSet(ResourceType.IMAGES, images);
        applyIfSet(ResourceType.READ, readBytes);
        applyIfSet(ResourceType.WRITE, writeBytes);
    }

    private static void applyIfSet(ResourceType type, @Nullable Long value) {
        if (value == null) {
            return;
        }
        Objects.requireNonNull(NativeBindings.C_LONG);
        int status = MagickCoreRaw.setMagickResourceLimit(type.nativeValue(), value);
        if (status == 0) {
            throw new GMFfmException(
                    ExceptionType.RESOURCE_LIMIT_ERROR,
                    "Failed to set resource limit " + type + " to " + value,
                    "SetMagickResourceLimit");
        }
    }

    private static void checkNonNegative(@Nullable Long value, String name) {
        if (value != null && value < 0L) {
            throw new IllegalArgumentException(name + " must not be negative: " + value);
        }
    }

    /**
     * Builder for {@link ResourceLimits}.
     */
    public static final class Builder {
        private @Nullable Long threads;
        private @Nullable Long memoryBytes;
        private @Nullable Long mapBytes;
        private @Nullable Long diskBytes;
        private @Nullable Long pixels;
        private @Nullable Long width;
        private @Nullable Long height;
        private @Nullable Long files;
        private @Nullable Long images;
        private @Nullable Long readBytes;
        private @Nullable Long writeBytes;

        /** Creates an empty builder. */
        public Builder() {
        }

        /**
         * Sets {@link ResourceType#THREADS} (must be {@code >= 1}).
         *
         * @param value
         *            limit
         * @return this builder
         */
        public Builder threads(long value) {
            if (value < 1L) {
                throw new IllegalArgumentException("threads must be >= 1: " + value);
            }
            this.threads = value;
            return this;
        }

        /**
         * Sets {@link ResourceType#MEMORY} in bytes.
         *
         * @param value
         *            limit in bytes
         * @return this builder
         */
        public Builder memoryBytes(long value) {
            this.memoryBytes = requireNonNegative(value, "memoryBytes");
            return this;
        }

        /**
         * Sets {@link ResourceType#MAP} in bytes.
         *
         * @param value
         *            limit in bytes
         * @return this builder
         */
        public Builder mapBytes(long value) {
            this.mapBytes = requireNonNegative(value, "mapBytes");
            return this;
        }

        /**
         * Sets {@link ResourceType#DISK}.
         *
         * @param value
         *            limit
         * @return this builder
         */
        public Builder diskBytes(long value) {
            this.diskBytes = requireNonNegative(value, "diskBytes");
            return this;
        }

        /**
         * Sets {@link ResourceType#PIXELS}.
         *
         * @param value
         *            limit
         * @return this builder
         */
        public Builder pixels(long value) {
            this.pixels = requireNonNegative(value, "pixels");
            return this;
        }

        /**
         * Sets {@link ResourceType#WIDTH}.
         *
         * @param value
         *            limit in pixels
         * @return this builder
         */
        public Builder width(long value) {
            this.width = requireNonNegative(value, "width");
            return this;
        }

        /**
         * Sets {@link ResourceType#HEIGHT}.
         *
         * @param value
         *            limit in pixels
         * @return this builder
         */
        public Builder height(long value) {
            this.height = requireNonNegative(value, "height");
            return this;
        }

        /**
         * Sets {@link ResourceType#FILE}.
         *
         * @param value
         *            limit
         * @return this builder
         */
        public Builder files(long value) {
            this.files = requireNonNegative(value, "files");
            return this;
        }

        /**
         * Sets {@link ResourceType#IMAGES}.
         *
         * @param value
         *            limit
         * @return this builder
         */
        public Builder images(long value) {
            this.images = requireNonNegative(value, "images");
            return this;
        }

        /**
         * Sets {@link ResourceType#READ}.
         *
         * @param value
         *            limit
         * @return this builder
         */
        public Builder readBytes(long value) {
            this.readBytes = requireNonNegative(value, "readBytes");
            return this;
        }

        /**
         * Sets {@link ResourceType#WRITE}.
         *
         * @param value
         *            limit
         * @return this builder
         */
        public Builder writeBytes(long value) {
            this.writeBytes = requireNonNegative(value, "writeBytes");
            return this;
        }

        /**
         * Builds an immutable {@link ResourceLimits}.
         *
         * @return limits instance
         */
        public ResourceLimits build() {
            return new ResourceLimits(
                    threads, memoryBytes, mapBytes, diskBytes, pixels, width, height, files, images,
                    readBytes, writeBytes);
        }

        private static long requireNonNegative(long value, String name) {
            if (value < 0L) {
                throw new IllegalArgumentException(name + " must not be negative: " + value);
            }
            return value;
        }
    }
}
