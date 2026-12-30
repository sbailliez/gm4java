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
package io.github.sokwelabs.gmagick4j.ffm.wand;

import io.github.sokwelabs.gmagick4j.ffm.GMFfm;
import io.github.sokwelabs.gmagick4j.ffm.GMFfmException;
import io.github.sokwelabs.gmagick4j.ffm.enums.ExceptionType;
import io.github.sokwelabs.gmagick4j.ffm.raw.DrawingWandRaw;
import io.github.sokwelabs.gmagick4j.ffm.raw.MagickWandRaw;
import org.jspecify.annotations.Nullable;

import java.lang.foreign.Arena;
import java.lang.foreign.MemorySegment;
import java.lang.foreign.ValueLayout;
import java.util.Objects;

/**
 * Safe, {@link Arena}-scoped wrapper around a native {@code DrawingWand*}.
 * Extends the generated {@link DrawingWandBase} with cloning, {@code MagickDrawGetException}, and deterministic native
 * cleanup via {@code MagickDestroyDrawingWand}.
 */
public final class DrawingWand extends DrawingWandBase {
    private final MemorySegment handle;
    private final Arena arena;

    private DrawingWand(MemorySegment rawPtr, Arena arena) {
        if (rawPtr.equals(MemorySegment.NULL)) {
            throw new GMFfmException(
                    ExceptionType.RESOURCE_LIMIT_ERROR,
                    "GraphicsMagick returned NULL DrawingWand*",
                    "MagickNewDrawingWand");
        }
        this.arena = Objects.requireNonNull(arena, "arena must not be null");
        try {
            this.handle = rawPtr.reinterpret(0, arena, DrawingWandRaw::magickDestroyDrawingWand);
        } catch (Throwable t) {
            DrawingWandRaw.magickDestroyDrawingWand(rawPtr);
            throw t;
        }
    }

    /**
     * Allocates a new {@link DrawingWand} bound to {@code arena}.
     *
     * @param arena
     *            confined owning arena
     * @return new drawing wand
     */
    public static DrawingWand create(Arena arena) {
        Objects.requireNonNull(arena, "arena must not be null");
        if (!arena.scope().isAlive()) {
            throw new IllegalStateException("Arena is already closed");
        }
        GMFfm.ensureInitialized();
        return new DrawingWand(GMFfm.allocateDrawingWand(), arena);
    }

    @Override
    protected MemorySegment handle() {
        return handle;
    }

    @Override
    protected Arena arena() {
        return arena;
    }

    @Override
    protected DrawingWand self() {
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
     * Clones this {@link DrawingWand} inside the same {@link Arena}.
     *
     * @return cloned drawing wand
     */
    public DrawingWand cloneWand() {
        MemorySegment cloned = DrawingWandRaw.magickCloneDrawingWand(handle);
        if (cloned.equals(MemorySegment.NULL)) {
            throw readAndClearException("MagickCloneDrawingWand");
        }
        return new DrawingWand(cloned, arena);
    }

    /**
     * Reads the current exception from this {@link DrawingWand} without clearing it.
     *
     * @return exception details
     */
    public GMFfmException getException() {
        return readException(null, false);
    }

    private GMFfmException readAndClearException(String operation) {
        return readException(operation, true);
    }

    private GMFfmException readException(@Nullable String operation, boolean clear) {
        try (Arena scratch = Arena.ofConfined()) {
            MemorySegment severityOut = scratch.allocate(ValueLayout.JAVA_INT);
            MemorySegment msgPtr = DrawingWandRaw.magickDrawGetException(handle, severityOut);
            ExceptionType severity = ExceptionType.fromNativeOrDefault(
                    severityOut.get(ValueLayout.JAVA_INT, 0), ExceptionType.UNDEFINED);
            String msg = readOwnedString(msgPtr);
            if (clear) {
                DrawingWandRaw.magickDrawClearException(handle);
            }
            return new GMFfmException(severity, msg, operation);
        }
    }
}
