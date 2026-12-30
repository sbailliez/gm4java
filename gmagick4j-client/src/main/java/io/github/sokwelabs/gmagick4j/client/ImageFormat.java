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
import java.util.Optional;

/**
 * Recognized image and document formats used by {@link ImageSniffer}, {@link GMRecipe}, {@link GMPipeline}, and
 * {@link GMClient}.
 */
public enum ImageFormat {
    /** JPEG raster image. */
    JPEG("jpeg", true),
    /** PNG raster image. */
    PNG("png", true),
    /** GIF raster image (single or animated). */
    GIF("gif", true),
    /** WebP raster image. */
    WEBP("webp", true),
    /** TIFF raster image (single or multi-page). */
    TIFF("tiff", true),
    /** BMP raster image. */
    BMP("bmp", true),
    /** AVIF raster image. */
    AVIF("avif", true),
    /** HEIF/HEIC raster image. */
    HEIF("heif", true),
    /** Magick Image File Format. */
    MIFF("miff", true),
    /** Scalable Vector Graphics (disallowed by default safe-raster sniffing). */
    SVG(null, false),
    /** PDF document (disallowed by default safe-raster sniffing). */
    PDF(null, false),
    /** PostScript document (disallowed by default safe-raster sniffing). */
    POSTSCRIPT(null, false),
    /** HTML document (disallowed by default safe-raster sniffing). */
    HTML(null, false),
    /** XML document (disallowed by default safe-raster sniffing). */
    XML(null, false),
    /** Magick Vector Graphics (disallowed by default safe-raster sniffing). */
    MVG(null, false),
    /** Unknown or unrecognized format. */
    UNKNOWN(null, false);

    private final @Nullable String gmPrefix;
    private final boolean safeRaster;

    ImageFormat(@Nullable String gmPrefix, boolean safeRaster) {
        this.gmPrefix = gmPrefix;
        this.safeRaster = safeRaster;
    }

    /**
     * Returns whether this format is a safe raster format accepted by default input sniffing.
     *
     * @return {@code true} if safe raster
     */
    public boolean isSafeRaster() {
        return safeRaster;
    }

    /**
     * Returns whether this format is stored in a HEIF container ({@link #HEIF} or {@link #AVIF}). GraphicsMagick
     * applies the rotation of the container when it decodes these files, but keeps the EXIF orientation that
     * describes the same rotation. It also cannot read them from standard input in some versions.
     *
     * @return {@code true} for {@link #HEIF} and {@link #AVIF}
     */
    public boolean isHeifContainer() {
        return this == HEIF || this == AVIF;
    }

    /**
     * Returns the GraphicsMagick format specifier prefix (for example {@code "jpeg"} or {@code "png"}).
     *
     * @return the prefix, or {@link Optional#empty()} for non-raster or unknown formats
     */
    public Optional<String> gmPrefix() {
        return Optional.ofNullable(gmPrefix);
    }

    /**
     * Maps a GraphicsMagick format name (for example {@code "JPEG"}, {@code "JPG"}, {@code "PNG"}) to an
     * {@link ImageFormat}.
     *
     * @param name
     *            the format name returned by GraphicsMagick
     * @return the matching {@link ImageFormat}, or {@link #UNKNOWN}
     */
    public static ImageFormat fromGmName(@Nullable String name) {
        if (name == null || name.isBlank()) {
            return UNKNOWN;
        }
        return switch (name.trim().toUpperCase(Locale.ROOT)) {
            case "JPG", "JPEG", "PJPEG" -> JPEG;
            case "PNG", "PNG8", "PNG24", "PNG32" -> PNG;
            case "GIF", "GIF87" -> GIF;
            case "WEBP" -> WEBP;
            case "TIF", "TIFF" -> TIFF;
            case "BMP", "BMP2", "BMP3" -> BMP;
            case "AVIF" -> AVIF;
            case "HEIF", "HEIC" -> HEIF;
            case "MIFF" -> MIFF;
            case "SVG", "SVGZ" -> SVG;
            case "PDF" -> PDF;
            case "PS", "PS2", "PS3", "EPS", "EPSF", "EPSI" -> POSTSCRIPT;
            case "HTML", "HTM" -> HTML;
            case "XML" -> XML;
            case "MVG" -> MVG;
            default -> UNKNOWN;
        };
    }
}
