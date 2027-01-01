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
package dev.sokwelabs.gmagick4j.ffm.wand;

import dev.sokwelabs.gmagick4j.client.ImageFormat;
import dev.sokwelabs.gmagick4j.client.ImageMetadata;
import dev.sokwelabs.gmagick4j.client.ImageOrientation;
import dev.sokwelabs.gmagick4j.ffm.GMFfm;
import dev.sokwelabs.gmagick4j.ffm.GMFfmException;
import dev.sokwelabs.gmagick4j.ffm.enums.ExceptionType;
import dev.sokwelabs.gmagick4j.ffm.enums.OrientationType;
import dev.sokwelabs.gmagick4j.ffm.raw.MagickWandRaw;
import dev.sokwelabs.gmagick4j.ffm.raw.ResourceLimiter;
import dev.sokwelabs.gmagick4j.ffm.raw.NativeBindings;

import java.lang.foreign.Arena;
import java.lang.foreign.MemorySegment;
import java.lang.foreign.ValueLayout;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * Safe, {@link Arena}-scoped wrapper around a native {@code MagickWand*}.
 * Extends the generated {@link MagickWandBase} with blob I/O, validated file I/O, cloning/fan-out, profiles,
 * metadata extraction, and deterministic native cleanup via {@code DestroyMagickWand}.
 */
public final class MagickWand extends MagickWandBase {
    private static final int MAX_GM_PATH_BYTES = 2052;
    private static final Set<String> DANGEROUS_PREFIXES = Set.of(
            "tmp:", "mvg:", "msl:", "vid:", "label:", "caption:", "ephemeral:", "xc:", "pattern:", "info:");

    private final MemorySegment handle;
    private final Arena arena;

    private MagickWand(MemorySegment rawPtr, Arena arena) {
        if (rawPtr.equals(MemorySegment.NULL)) {
            throw new GMFfmException(
                    ExceptionType.RESOURCE_LIMIT_ERROR,
                    "GraphicsMagick returned NULL MagickWand*",
                    "NewMagickWand");
        }
        this.arena = Objects.requireNonNull(arena, "arena must not be null");
        try {
            this.handle = rawPtr.reinterpret(0, arena, MagickWandRaw::destroyMagickWand);
        } catch (Throwable t) {
            MagickWandRaw.destroyMagickWand(rawPtr);
            throw t;
        }
    }

    /**
     * Allocates a new {@link MagickWand} bound to {@code arena}, safely initializing GraphicsMagick first and
     * cloning the pre-initialized template wand to avoid MT-unsafe {@code setlocale(3)} calls.
     *
     * @param arena
     *            confined owning arena
     * @return new wand
     */
    public static MagickWand create(Arena arena) {
        Objects.requireNonNull(arena, "arena must not be null");
        if (!arena.scope().isAlive()) {
            throw new IllegalStateException("Arena is already closed");
        }
        GMFfm.ensureInitialized();
        MemorySegment rawPtr = GMFfm.allocateMagickWand();
        return new MagickWand(rawPtr, arena);
    }

    @Override
    protected MemorySegment handle() {
        ResourceLimiter.applyToCurrentThread();
        return handle;
    }

    @Override
    protected Arena arena() {
        return arena;
    }

    @Override
    protected MagickWand self() {
        return this;
    }

    @Override
    protected void checkPass(int status, String operation) {
        if (status == 0) {
            throw readAndClearException(operation);
        }
    }

    @Override
    protected String readOwnedString(MemorySegment ptr) {
        if (ptr.equals(MemorySegment.NULL)) {
            return "";
        }
        try {
            return ptr.reinterpret(Long.MAX_VALUE).getString(0);
        } finally {
            MagickWandRaw.magickRelinquishMemory(ptr);
        }
    }

    @Override
    protected String readConstString(MemorySegment ptr) {
        if (ptr.equals(MemorySegment.NULL)) {
            return "";
        }
        return ptr.reinterpret(Long.MAX_VALUE).getString(0);
    }

    /**
     * Sets a decode size hint (for example JPEG DCT shrink-on-load) before reading an image.
     *
     * @param width
     *            hint width in pixels
     * @param height
     *            hint height in pixels
     * @return this wand
     */
    public MagickWand setSizeHint(int width, int height) {
        if (width <= 0 || height <= 0) {
            throw new IllegalArgumentException("width and height must be positive");
        }
        return setSize(width, height);
    }

    /**
     * Reads an image file from disk into this wand after validating against dangerous path specs.
     *
     * @param path
     *            image path
     * @return this wand
     */
    public MagickWand readFile(Path path) {
        Objects.requireNonNull(path, "path must not be null");
        String validated = validatePath(path, false);
        try (Arena scratch = Arena.ofConfined()) {
            checkPass(MagickWandRaw.magickReadImage(handle(), scratch.allocateFrom(validated)), "MagickReadImage");
        }
        return normalizeHeifOrientation();
    }

    /**
     * Pings an image file header without decoding full pixel data.
     *
     * @param path
     *            image path
     * @return this wand
     */
    public MagickWand pingFile(Path path) {
        Objects.requireNonNull(path, "path must not be null");
        String validated = validatePath(path, false);
        try (Arena scratch = Arena.ofConfined()) {
            checkPass(MagickWandRaw.magickPingImage(handle(), scratch.allocateFrom(validated)), "MagickPingImage");
        }
        return normalizeHeifOrientation();
    }

    /**
     * Pings an image file header with an explicit format prefix ({@code <prefix>:<absPath>}) so GraphicsMagick
     * sets {@code image_info->affirm = 1} and skips extension/magic overrides.
     *
     * @param path
     *            normalized absolute file path
     * @param gmPrefix
     *            safe coder prefix (for example {@code "jpeg"} or {@code "png"})
     * @return this wand
     */
    public MagickWand pingFilePinned(Path path, String gmPrefix) {
        Objects.requireNonNull(path, "path must not be null");
        Objects.requireNonNull(gmPrefix, "gmPrefix must not be null");
        String pinned = gmPrefix + ":" + validatePath(path, false);
        checkPathLength(pinned);
        try (Arena scratch = Arena.ofConfined()) {
            checkPass(MagickWandRaw.magickPingImage(handle(), scratch.allocateFrom(pinned)), "MagickPingImage");
        }
        return normalizeHeifOrientation();
    }

    /**
     * Reads encoded image bytes into this wand.
     *
     * @param bytes
     *            encoded image bytes
     * @return this wand
     */
    public MagickWand readBytes(byte[] bytes) {
        return readBytes(bytes, ImageFormat.UNKNOWN);
    }

    /**
     * Reads encoded image bytes into this wand with an optional format hint.
     *
     * @param bytes
     *            encoded image bytes
     * @param format
     *            explicit format hint (or {@link ImageFormat#UNKNOWN})
     * @return this wand
     */
    public MagickWand readBytes(byte[] bytes, ImageFormat format) {
        Objects.requireNonNull(bytes, "bytes must not be null");
        Objects.requireNonNull(format, "format must not be null");
        Optional<String> prefix = format.gmPrefix();
        prefix.ifPresent(this::setFormat);
        try (Arena scratch = Arena.ofConfined()) {
            // Without a prefix in the file name, the content selects the decoder and overrides setFormat
            prefix.ifPresent(p -> setFilename(scratch, p + ":"));
            try {
                MemorySegment nativeBytes = scratch.allocateFrom(ValueLayout.JAVA_BYTE, bytes);
                checkPass(
                        MagickWandRaw.magickReadImageBlob(handle(), nativeBytes, bytes.length),
                        "MagickReadImageBlob");
            } finally {
                // A prefix that stays would also select the encoder
                prefix.ifPresent(_ -> setFilename(scratch, ""));
            }
        }
        return normalizeHeifOrientation();
    }

    private void setFilename(Arena scratch, String filename) {
        checkPass(MagickWandRaw.magickSetFilename(handle(), scratch.allocateFrom(filename)), "MagickSetFilename");
    }

    /**
     * Resets the orientation of a HEIF or AVIF image. Its pixels are upright after the decode, but GraphicsMagick keeps
     * the EXIF orientation that describes the rotation it already applied.
     */
    private MagickWand normalizeHeifOrientation() {
        if (ImageFormat.fromGmName(getImageFormat()).isHeifContainer()
                && getImageOrientation() != OrientationType.UNDEFINED) {
            setImageOrientation(OrientationType.TOP_LEFT);
        }
        return this;
    }

    /**
     * Writes the current image to disk after validating against dangerous path specs.
     *
     * @param path
     *            destination file path
     * @return this wand
     */
    public MagickWand writeFile(Path path) {
        Objects.requireNonNull(path, "path must not be null");
        String validated = validatePath(path, true);
        try (Arena scratch = Arena.ofConfined()) {
            checkPass(MagickWandRaw.magickWriteImage(handle(), scratch.allocateFrom(validated)), "MagickWriteImage");
        }
        return this;
    }

    /**
     * Writes an image or multi-frame sequence to disk. Guards against empty wands because GraphicsMagick's
     * {@code WriteImages()} aborts the process ({@code SIGABRT}) on a {@code NULL} image list.
     *
     * @param path
     *            destination file path
     * @param adjoin
     *            {@code true} to join frames into a single file when supported
     * @return this wand
     */
    public MagickWand writeImages(Path path, boolean adjoin) {
        Objects.requireNonNull(path, "path must not be null");
        if (getNumberImages() == 0) {
            throw new GMFfmException(
                    ExceptionType.WAND_ERROR, "Wand contains no images", "MagickWriteImages");
        }
        String validated = validatePath(path, true);
        try (Arena scratch = Arena.ofConfined()) {
            checkPass(
                    MagickWandRaw.magickWriteImages(handle(), scratch.allocateFrom(validated), adjoin ? 1 : 0),
                    "MagickWriteImages");
        }
        return this;
    }

    /**
     * Encodes the current image to an in-memory byte array using the wand's current format.
     *
     * @return encoded image bytes
     */
    public byte[] writeBytes() {
        try (Arena scratch = Arena.ofConfined()) {
            MemorySegment lengthOut = scratch.allocate(NativeBindings.C_SIZE_T);
            MemorySegment blob = MagickWandRaw.magickWriteImageBlob(handle(), lengthOut);
            if (blob.equals(MemorySegment.NULL)) {
                throw readAndClearException("MagickWriteImageBlob");
            }
            try {
                long size = readCSizeT(lengthOut);
                if (size == 0) {
                    return new byte[0];
                }
                if (size < 0 || size > Integer.MAX_VALUE) {
                    throw new GMFfmException(
                            ExceptionType.RESOURCE_LIMIT_ERROR,
                            "Encoded image blob exceeds Java array limit: " + size,
                            "MagickWriteImageBlob");
                }
                return blob.reinterpret(size).toArray(ValueLayout.JAVA_BYTE);
            } finally {
                MagickWandRaw.magickRelinquishMemory(blob);
            }
        }
    }

    /**
     * Sets the output format and encodes the current image to an in-memory byte array.
     *
     * @param format
     *            target format name (for example {@code "JPEG"}, {@code "PNG"}, {@code "WEBP"})
     * @return encoded image bytes
     */
    public byte[] writeBytes(String format) {
        Objects.requireNonNull(format, "format must not be null");
        setImageFormat(format);
        return writeBytes();
    }

    /**
     * Clones this wand (enabling single-decode multi-output fan-out) inside the same {@link Arena}.
     *
     * @return cloned wand
     */
    public MagickWand cloneWand() {
        return newDerived(MagickWandRaw.cloneMagickWand(handle()), "CloneMagickWand");
    }

    /**
     * Composites a sequence of images into fully rendered frames.
     *
     * @return new coalesced wand
     */
    public MagickWand coalesceImages() {
        return newDerived(MagickWandRaw.magickCoalesceImages(handle()), "MagickCoalesceImages");
    }

    /**
     * Flattens all images in the sequence onto a single canvas.
     *
     * @return new flattened wand
     */
    public MagickWand flattenImages() {
        return newDerived(MagickWandRaw.magickFlattenImages(handle()), "MagickFlattenImages");
    }

    /**
     * Extracts the current image as a new single-image wand.
     *
     * @return new single-image wand
     */
    public MagickWand getImage() {
        return newDerived(MagickWandRaw.magickGetImage(handle()), "MagickGetImage");
    }

    /**
     * Attaches or replaces a named metadata profile (for example {@code "ICC"} or {@code "EXIF"}).
     *
     * @param name
     *            profile name
     * @param data
     *            profile payload bytes
     * @return this wand
     */
    public MagickWand setProfile(String name, byte[] data) {
        Objects.requireNonNull(name, "name must not be null");
        Objects.requireNonNull(data, "data must not be null");
        try (Arena scratch = Arena.ofConfined()) {
            MemorySegment nativeData = scratch.allocateFrom(ValueLayout.JAVA_BYTE, data);
            checkPass(
                    MagickWandRaw.magickSetImageProfile(handle(), scratch.allocateFrom(name), nativeData, data.length),
                    "MagickSetImageProfile");
        }
        return this;
    }

    /**
     * Returns the named metadata profile bytes, if present.
     *
     * @param name
     *            profile name
     * @return profile bytes or empty
     */
    public Optional<byte[]> getProfile(String name) {
        Objects.requireNonNull(name, "name must not be null");
        try (Arena scratch = Arena.ofConfined()) {
            MemorySegment lengthOut = scratch.allocate(NativeBindings.C_ULONG);
            MemorySegment ptr = MagickWandRaw.magickGetImageProfile(handle(), scratch.allocateFrom(name), lengthOut);
            return copyAndRelinquishBytes(ptr, lengthOut);
        }
    }

    /**
     * Removes and returns the named metadata profile bytes, if present.
     *
     * @param name
     *            profile name
     * @return removed profile bytes or empty
     */
    public Optional<byte[]> removeProfile(String name) {
        Objects.requireNonNull(name, "name must not be null");
        try (Arena scratch = Arena.ofConfined()) {
            MemorySegment lengthOut = scratch.allocate(NativeBindings.C_ULONG);
            MemorySegment ptr = MagickWandRaw.magickRemoveImageProfile(handle(), scratch.allocateFrom(name), lengthOut);
            return copyAndRelinquishBytes(ptr, lengthOut);
        }
    }

    /**
     * Returns structured metadata matching {@code gmagick4j-client}'s {@link ImageMetadata} record.
     *
     * @return typed image metadata
     */
    public ImageMetadata identifyMetadata() {
        long count = getNumberImages();
        if (count == 0) {
            throw new GMFfmException(
                    ExceptionType.WAND_ERROR, "Wand contains no images", "identifyMetadata");
        }
        int width = Math.toIntExact(getImageWidth());
        int height = Math.toIntExact(getImageHeight());
        String rawFormat = getImageFormat();
        if (rawFormat.isEmpty()) {
            GMFfmException ex = getException();
            if (ex.severity() != ExceptionType.UNDEFINED) {
                clearException();
                throw ex;
            }
        }
        ImageFormat format = ImageFormat.fromGmName(rawFormat);
        int frames = Math.toIntExact(count);
        OrientationType orient = getImageOrientation();
        ImageOrientation clientOrient = mapOrientation(orient);
        return new ImageMetadata(width, height, format, rawFormat, frames, "", clientOrient);
    }

    /**
     * Reads the current wand exception without clearing it.
     *
     * @return exception details
     */
    public GMFfmException getException() {
        try (Arena scratch = Arena.ofConfined()) {
            MemorySegment severityOut = scratch.allocate(ValueLayout.JAVA_INT);
            MemorySegment msgPtr = MagickWandRaw.magickGetException(handle(), severityOut);
            ExceptionType severity = ExceptionType.fromNativeOrDefault(
                    severityOut.get(ValueLayout.JAVA_INT, 0), ExceptionType.UNDEFINED);
            String msg = readOwnedString(msgPtr);
            return new GMFfmException(severity, msg, null);
        }
    }

    private GMFfmException readAndClearException(String operation) {
        try (Arena scratch = Arena.ofConfined()) {
            MemorySegment severityOut = scratch.allocate(ValueLayout.JAVA_INT);
            MemorySegment msgPtr = MagickWandRaw.magickGetException(handle(), severityOut);
            ExceptionType severity = ExceptionType.fromNativeOrDefault(
                    severityOut.get(ValueLayout.JAVA_INT, 0), ExceptionType.UNDEFINED);
            String msg = readOwnedString(msgPtr);
            MagickWandRaw.magickClearException(handle());
            return new GMFfmException(severity, msg, operation);
        }
    }

    private MagickWand newDerived(MemorySegment ptr, String operation) {
        if (ptr.equals(MemorySegment.NULL)) {
            throw readAndClearException(operation);
        }
        return new MagickWand(ptr, arena);
    }

    private Optional<byte[]> copyAndRelinquishBytes(MemorySegment ptr, MemorySegment lengthOut) {
        if (ptr.equals(MemorySegment.NULL)) {
            return Optional.empty();
        }
        try {
            long size = readCUnsignedLong(lengthOut);
            if (size == 0) {
                return Optional.of(new byte[0]);
            }
            if (size < 0 || size > Integer.MAX_VALUE) {
                throw new GMFfmException(
                        ExceptionType.RESOURCE_LIMIT_ERROR,
                        "Profile payload exceeds Java array limit: " + size,
                        "MagickGetImageProfile");
            }
            return Optional.of(ptr.reinterpret(size).toArray(ValueLayout.JAVA_BYTE));
        } finally {
            MagickWandRaw.magickRelinquishMemory(ptr);
        }
    }

    private static String validatePath(Path path, boolean checkOutputMeta) {
        String raw = path.toString();
        String lower = raw.toLowerCase(Locale.ROOT);
        if ("-".equals(raw) || raw.startsWith("@")) {
            throw new GMFfmException(
                    ExceptionType.FILE_OPEN_ERROR, "Disallowed GraphicsMagick path spec: " + raw, "PathValidation");
        }
        for (String prefix : DANGEROUS_PREFIXES) {
            if (lower.startsWith(prefix)) {
                throw new GMFfmException(
                        ExceptionType.FILE_OPEN_ERROR,
                        "Disallowed GraphicsMagick coder prefix in path: " + raw,
                        "PathValidation");
            }
        }
        if (raw.indexOf('[') >= 0 || (checkOutputMeta && raw.indexOf(':') >= 0)) {
            throw new GMFfmException(
                    ExceptionType.FILE_OPEN_ERROR,
                    "Disallowed GraphicsMagick metacharacter in path: " + raw,
                    "PathValidation");
        }
        checkPathLength(raw);
        return raw;
    }

    private static void checkPathLength(String path) {
        int byteLen = path.getBytes(StandardCharsets.UTF_8).length;
        if (byteLen > MAX_GM_PATH_BYTES) {
            throw new GMFfmException(
                    ExceptionType.FILE_OPEN_ERROR,
                    "Path exceeds GraphicsMagick maximum length (" + MAX_GM_PATH_BYTES + " bytes): " + byteLen,
                    "PathValidation");
        }
    }

    private static long readCSizeT(MemorySegment segment) {
        if (NativeBindings.C_SIZE_T.byteSize() == Integer.BYTES) {
            return Integer.toUnsignedLong(segment.get(ValueLayout.JAVA_INT, 0));
        }
        return segment.get(ValueLayout.JAVA_LONG, 0);
    }

    private static long readCUnsignedLong(MemorySegment segment) {
        if (NativeBindings.C_ULONG.byteSize() == Integer.BYTES) {
            return Integer.toUnsignedLong(segment.get(ValueLayout.JAVA_INT, 0));
        }
        return segment.get(ValueLayout.JAVA_LONG, 0);
    }

    private static ImageOrientation mapOrientation(OrientationType type) {
        return switch (type) {
            case TOP_LEFT -> ImageOrientation.TOP_LEFT;
            case TOP_RIGHT -> ImageOrientation.TOP_RIGHT;
            case BOTTOM_RIGHT -> ImageOrientation.BOTTOM_RIGHT;
            case BOTTOM_LEFT -> ImageOrientation.BOTTOM_LEFT;
            case LEFT_TOP -> ImageOrientation.LEFT_TOP;
            case RIGHT_TOP -> ImageOrientation.RIGHT_TOP;
            case RIGHT_BOTTOM -> ImageOrientation.RIGHT_BOTTOM;
            case LEFT_BOTTOM -> ImageOrientation.LEFT_BOTTOM;
            case UNDEFINED -> ImageOrientation.UNDEFINED;
        };
    }
}
