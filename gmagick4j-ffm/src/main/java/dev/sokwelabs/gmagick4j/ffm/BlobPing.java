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
package dev.sokwelabs.gmagick4j.ffm;

import dev.sokwelabs.gmagick4j.client.ImageFormat;
import dev.sokwelabs.gmagick4j.client.ImageMetadata;
import dev.sokwelabs.gmagick4j.client.ImageOrientation;
import dev.sokwelabs.gmagick4j.ffm.raw.MagickCoreRaw;
import dev.sokwelabs.gmagick4j.ffm.raw.MagickWandRaw;

import java.lang.foreign.Arena;
import java.lang.foreign.MemorySegment;
import java.lang.foreign.ValueLayout;
import java.util.Optional;

/**
 * Reads the metadata of an encoded image from its header, without the pixels. The Wand API can do this for a file only,
 * so this class calls the core function {@code PingBlob}. {@code Image} and {@code ImageInfo} stay opaque pointers,
 * because their fields change between builds of GraphicsMagick.
 */
final class BlobPing {
    /** The number of bytes that GraphicsMagick reads to find the format ({@code 2 * MaxTextExtent}). */
    private static final int MAGIC_BYTES = 4106;
    private static final int FORMAT_NAME_BYTES = 64;
    /** More than the size of {@code ExceptionInfo}, which GraphicsMagick fills in. No field is read. */
    private static final int EXCEPTION_INFO_BYTES = 1024;
    private static final int EXCEPTION_INFO_ALIGNMENT = 16;

    private static final String TEMPLATE = "%w\n%h\n%n\n%m\n%[EXIF:Orientation]";
    private static final int IDX_WIDTH = 0;
    private static final int IDX_HEIGHT = 1;
    private static final int IDX_FRAMES = 2;
    private static final int IDX_FORMAT = 3;
    private static final int IDX_ORIENTATION = 4;

    private BlobPing() {
    }

    /**
     * Reads the metadata from the header.
     *
     * @param bytes
     *            encoded image bytes
     * @param format
     *            format that {@code ImageSniffer} found
     * @return the metadata, or empty if a full decode is necessary: the format has no useful ping, GraphicsMagick would
     *         select a different decoder, or the header is damaged
     */
    static Optional<ImageMetadata> ping(byte[] bytes, ImageFormat format) {
        if (!isSupported(format)) {
            return Optional.empty();
        }
        try (Arena scratch = Arena.ofConfined()) {
            MemorySegment blob = scratch.allocateFrom(ValueLayout.JAVA_BYTE, bytes);
            MemorySegment exception = scratch.allocate(EXCEPTION_INFO_BYTES, EXCEPTION_INFO_ALIGNMENT);
            MagickCoreRaw.getExceptionInfo(exception);
            try {
                return selectsDecoder(scratch, blob, format, exception)
                        ? ping(scratch, blob, format, exception)
                        : Optional.empty();
            } finally {
                MagickCoreRaw.destroyExceptionInfo(exception);
            }
        }
    }

    /** The orientation of these formats is in EXIF, where the template can read it. */
    private static boolean isSupported(ImageFormat format) {
        return format == ImageFormat.JPEG || format == ImageFormat.PNG || format.isHeifContainer();
    }

    /**
     * {@code PingBlob} selects the decoder from the content, and no function pins it. A JPEG with {@code DICM} at offset
     * 128 goes to the DICOM decoder. Thus the same search runs first, and its result must be the expected format.
     */
    private static boolean selectsDecoder(
            Arena scratch, MemorySegment blob, ImageFormat format, MemorySegment exception) {
        MemorySegment name = scratch.allocate(FORMAT_NAME_BYTES);
        int found = MagickCoreRaw.getMagickFileFormat(
                blob, Math.min(blob.byteSize(), MAGIC_BYTES), name, FORMAT_NAME_BYTES, exception);
        return found != 0 && ImageFormat.fromGmName(name.getString(0)) == format;
    }

    private static Optional<ImageMetadata> ping(
            Arena scratch, MemorySegment blob, ImageFormat format, MemorySegment exception) {
        MemorySegment info = MagickCoreRaw.cloneImageInfo(MemorySegment.NULL);
        try {
            MemorySegment images = MagickCoreRaw.pingBlob(info, blob, blob.byteSize(), exception);
            if (images.equals(MemorySegment.NULL)) {
                return Optional.empty();
            }
            try {
                MemorySegment text = MagickCoreRaw.translateText(info, images, scratch.allocateFrom(TEMPLATE));
                if (text.equals(MemorySegment.NULL)) {
                    return Optional.empty();
                }
                try {
                    return Optional.of(parse(text.reinterpret(Long.MAX_VALUE).getString(0), format));
                } finally {
                    MagickWandRaw.magickRelinquishMemory(text);
                }
            } finally {
                MagickCoreRaw.destroyImageList(images);
            }
        } finally {
            MagickCoreRaw.destroyImageInfo(info);
        }
    }

    private static ImageMetadata parse(String text, ImageFormat format) {
        String[] lines = text.split("\n", -1);
        ImageOrientation orientation = ImageOrientation.fromExifValue(lines[IDX_ORIENTATION]);
        if (format.isHeifContainer() && orientation != ImageOrientation.UNDEFINED) {
            // The dimensions already include the rotation of the container
            orientation = ImageOrientation.TOP_LEFT;
        }
        return new ImageMetadata(
                Integer.parseInt(lines[IDX_WIDTH]),
                Integer.parseInt(lines[IDX_HEIGHT]),
                format,
                lines[IDX_FORMAT],
                Integer.parseInt(lines[IDX_FRAMES]),
                "",
                orientation);
    }
}
