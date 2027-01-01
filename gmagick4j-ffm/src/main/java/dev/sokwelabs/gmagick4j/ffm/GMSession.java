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
import dev.sokwelabs.gmagick4j.client.ImageSniffer;
import dev.sokwelabs.gmagick4j.ffm.enums.ExceptionType;
import dev.sokwelabs.gmagick4j.ffm.wand.DrawingWand;
import dev.sokwelabs.gmagick4j.ffm.wand.MagickWand;
import dev.sokwelabs.gmagick4j.ffm.wand.PixelWand;

import java.io.FileInputStream;
import java.io.IOException;
import java.lang.foreign.Arena;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Thread-confined native scope owning a {@link Arena#ofConfined()} instance.
 * <p>
 * Every {@link MagickWand}, {@link PixelWand}, and {@link DrawingWand} created or cloned inside a session is
 * automatically destroyed when {@link #close()} runs on the owning thread. By default, {@link #readBytes},
 * {@link #readFile}, and {@link #pingFile} enforce {@link ImageSniffer} magic-byte checks to reject
 * unsafe/disguised payloads (SVG, MVG, PDF, PostScript, HTML, XML) before GraphicsMagick decodes them; call
 * {@link #allowUntrustedInput()} to explicitly opt out.
 */
public final class GMSession implements AutoCloseable {
    /** A JPEG decodes at 2 times the output size or more, so the resize filter has sufficient pixels. */
    private static final int SHRINK_HINT_MULTIPLIER = 2;

    private final Arena arena;
    private final Runnable onClose;
    private final AtomicBoolean closed = new AtomicBoolean();
    private boolean allowUntrusted;

    GMSession(Arena arena, Runnable onClose) {
        this.arena = arena;
        this.onClose = onClose;
    }

    /**
     * Returns the underlying confined {@link Arena}.
     *
     * @return session arena
     */
    public Arena arena() {
        return arena;
    }

    /**
     * Disables default {@link ImageSniffer} pre-flight filtering for this session.
     *
     * @return this session
     */
    public GMSession allowUntrustedInput() {
        checkOpen();
        this.allowUntrusted = true;
        return this;
    }

    /**
     * Creates a new empty {@link MagickWand} owned by this session.
     *
     * @return new wand
     */
    public MagickWand newWand() {
        checkOpen();
        return MagickWand.create(arena);
    }

    /**
     * Creates a new {@link PixelWand} owned by this session.
     *
     * @return new pixel wand
     */
    public PixelWand newPixelWand() {
        checkOpen();
        return PixelWand.create(arena);
    }

    /**
     * Creates a new {@link PixelWand} initialized to the given color string.
     *
     * @param color
     *            CSS/X11 color specification (for example {@code "#ff0000"} or {@code "white"})
     * @return initialized pixel wand
     */
    public PixelWand newPixelWand(String color) {
        Objects.requireNonNull(color, "color must not be null");
        checkOpen();
        return PixelWand.create(arena).setColor(color);
    }

    /**
     * Creates a new {@link DrawingWand} owned by this session.
     *
     * @return new drawing wand
     */
    public DrawingWand newDrawingWand() {
        checkOpen();
        return DrawingWand.create(arena);
    }

    /**
     * Reads an image file from disk into a new {@link MagickWand}.
     * When input filtering is enabled (the default), the file is read into memory and decoded via
     * {@link #readBytes(byte[])} so the exact sniffed bytes are passed to GraphicsMagick with no TOCTOU window
     * or {@code _SetImageInfo} extension/magic override.
     *
     * @param path
     *            image file path
     * @return loaded wand
     */
    public MagickWand readFile(Path path) {
        Objects.requireNonNull(path, "path must not be null");
        checkOpen();
        if (allowUntrusted) {
            return newWand().readFile(path);
        }
        Path absPath = path.toAbsolutePath().normalize();
        if (!Files.isRegularFile(absPath)) {
            throw new GMFfmException(
                    ExceptionType.FILE_OPEN_ERROR,
                    "Not a regular file: " + absPath,
                    "ImageSniffer");
        }
        byte[] bytes;
        // Use FileInputStream rather than Files.readAllBytes: NIO FileChannel caches an unchunked
        // image-sized direct ByteBuffer per thread for the thread's lifetime.
        try (FileInputStream in = new FileInputStream(absPath.toFile())) {
            bytes = in.readAllBytes();
        } catch (IOException e) {
            throw new GMFfmException(
                    ExceptionType.FILE_OPEN_ERROR,
                    "Failed to read file: " + absPath,
                    "ImageSniffer",
                    e);
        }
        return readBytes(bytes);
    }

    /**
     * Reads an encoded image from {@code bytes} into a new {@link MagickWand}, sniffing the format by default.
     *
     * @param bytes
     *            encoded image bytes
     * @return loaded wand
     */
    public MagickWand readBytes(byte[] bytes) {
        return readBytes(bytes, ImageFormat.UNKNOWN);
    }

    /**
     * Reads an encoded image that the caller will make smaller. A JPEG decodes at a reduced size, which is much faster
     * for a large image. The result has at least 2 times the output size, or the full size if the image is smaller, so
     * the caller must still resize it. Other formats decode at full size.
     *
     * @param bytes
     *            encoded image bytes
     * @param maxOutputWidth
     *            width of the largest output, in the pixel order of the file (before {@code autoOrient})
     * @param maxOutputHeight
     *            height of the largest output, in the pixel order of the file (before {@code autoOrient})
     * @return loaded wand
     */
    public MagickWand readBytesForResize(byte[] bytes, int maxOutputWidth, int maxOutputHeight) {
        Objects.requireNonNull(bytes, "bytes must not be null");
        if (maxOutputWidth <= 0 || maxOutputHeight <= 0) {
            throw new IllegalArgumentException("maxOutputWidth and maxOutputHeight must be positive");
        }
        checkOpen();
        ImageFormat format = allowUntrusted ? ImageSniffer.sniff(bytes) : sniffBytesOrThrow(bytes);
        MagickWand wand = newWand();
        int hintWidth = shrinkHint(maxOutputWidth);
        int hintHeight = shrinkHint(maxOutputHeight);
        // A hint that is larger than the image makes the JPEG decoder enlarge the image
        if (format == ImageFormat.JPEG && BlobPing.ping(bytes, format)
                .filter(meta -> meta.width() >= hintWidth && meta.height() >= hintHeight)
                .isPresent()) {
            wand.setSizeHint(hintWidth, hintHeight);
        }
        return wand.readBytes(bytes, format.isSafeRaster() ? format : ImageFormat.UNKNOWN);
    }

    private static int shrinkHint(int size) {
        return (int) Math.min(Integer.MAX_VALUE, (long) size * SHRINK_HINT_MULTIPLIER);
    }

    /**
     * Reads an encoded image from {@code bytes} into a new {@link MagickWand} with an optional format hint.
     * When input filtering is enabled (the default), {@code bytes} are always sniffed regardless of {@code format},
     * non-safe/unknown content is rejected, and any explicit hint must match the sniffed format.
     *
     * @param bytes
     *            encoded image bytes
     * @param format
     *            explicit image format hint (may be {@link ImageFormat#UNKNOWN})
     * @return loaded wand
     */
    public MagickWand readBytes(byte[] bytes, ImageFormat format) {
        Objects.requireNonNull(bytes, "bytes must not be null");
        Objects.requireNonNull(format, "format must not be null");
        checkOpen();
        ImageFormat effectiveFormat = format;
        if (!allowUntrusted) {
            ImageFormat detected = sniffBytesOrThrow(bytes);
            if (format != ImageFormat.UNKNOWN) {
                if (!format.isSafeRaster()) {
                    throw new GMFfmException(
                            ExceptionType.CODER_ERROR,
                            "Disallowed image format: " + format,
                            "ImageSniffer");
                }
                if (format != detected) {
                    throw new GMFfmException(
                            ExceptionType.CODER_ERROR,
                            "Format hint " + format + " does not match detected format " + detected,
                            "ImageSniffer");
                }
            }
            effectiveFormat = detected;
        }
        return newWand().readBytes(bytes, effectiveFormat);
    }

    /**
     * Pings an image file header without decoding full pixel data.
     * When input filtering is enabled (the default), pins the decoder using {@code <prefix>:<absPath>} so
     * GraphicsMagick sets {@code affirm=1} and cannot switch coders via filename extension or magic fallback.
     *
     * @param path
     *            image file path
     * @return pinged wand containing header metadata
     */
    public MagickWand pingFile(Path path) {
        Objects.requireNonNull(path, "path must not be null");
        checkOpen();
        if (allowUntrusted) {
            return newWand().pingFile(path);
        }
        Path absPath = path.toAbsolutePath().normalize();
        if (!Files.isRegularFile(absPath)) {
            throw new GMFfmException(
                    ExceptionType.FILE_OPEN_ERROR,
                    "Not a regular file: " + absPath,
                    "ImageSniffer");
        }
        ImageFormat sniffed = sniffFileOrThrow(absPath);
        String prefix = sniffed.gmPrefix().orElseThrow(() -> new GMFfmException(
                ExceptionType.CODER_ERROR,
                "No safe coder prefix for format: " + sniffed,
                "ImageSniffer"));
        return newWand().pingFilePinned(absPath, prefix);
    }

    /**
     * Identifies an image file using header-only ping.
     *
     * @param path
     *            image file path
     * @return typed {@link ImageMetadata}
     */
    public ImageMetadata identify(Path path) {
        return pingFile(path).identifyMetadata();
    }

    /**
     * Identifies an encoded image from memory bytes. For JPEG, PNG, HEIF, and AVIF this reads only the header. Other
     * formats, and all images after {@link #allowUntrustedInput()}, are decoded.
     *
     * @param bytes
     *            encoded image bytes
     * @return typed {@link ImageMetadata}
     */
    public ImageMetadata identify(byte[] bytes) {
        Objects.requireNonNull(bytes, "bytes must not be null");
        checkOpen();
        if (!allowUntrusted) {
            Optional<ImageMetadata> header = BlobPing.ping(bytes, sniffBytesOrThrow(bytes));
            if (header.isPresent()) {
                return header.get();
            }
        }
        return readBytes(bytes).identifyMetadata();
    }

    @Override
    public void close() {
        if (closed.get()) {
            return;
        }
        try {
            arena.close();
        } catch (IllegalStateException alreadyClosed) {
            markClosedOnce();
            return;
        }
        // Only reached when owner thread successfully closed the arena;
        // WrongThreadException propagates without mutating closed or active session count.
        markClosedOnce();
    }

    private void markClosedOnce() {
        if (closed.compareAndSet(false, true)) {
            onClose.run();
        }
    }

    private void checkOpen() {
        if (closed.get() || !arena.scope().isAlive()) {
            throw new IllegalStateException("GMSession is already closed");
        }
    }

    private static ImageFormat sniffBytesOrThrow(byte[] bytes) {
        ImageFormat detected = ImageSniffer.sniff(bytes);
        if (!detected.isSafeRaster()) {
            throw new GMFfmException(
                    ExceptionType.CODER_ERROR,
                    "Disallowed or unrecognized image format: " + detected,
                    "ImageSniffer");
        }
        return detected;
    }

    private static ImageFormat sniffFileOrThrow(Path path) {
        ImageFormat detected;
        try {
            detected = ImageSniffer.sniff(path);
        } catch (IOException e) {
            throw new GMFfmException(
                    ExceptionType.FILE_OPEN_ERROR,
                    "Failed to inspect file header: " + path,
                    "ImageSniffer",
                    e);
        }
        if (!detected.isSafeRaster()) {
            throw new GMFfmException(
                    ExceptionType.CODER_ERROR,
                    "Disallowed or unrecognized image format: " + detected,
                    "ImageSniffer");
        }
        return detected;
    }
}
