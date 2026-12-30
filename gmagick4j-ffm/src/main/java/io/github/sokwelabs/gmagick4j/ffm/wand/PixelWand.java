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
import io.github.sokwelabs.gmagick4j.ffm.raw.MagickWandRaw;
import io.github.sokwelabs.gmagick4j.ffm.raw.PixelWandRaw;
import org.jspecify.annotations.Nullable;

import java.lang.foreign.Arena;
import java.lang.foreign.MemorySegment;
import java.lang.foreign.ValueLayout;
import java.util.Objects;

/**
 * Safe, {@link Arena}-scoped wrapper around a native {@code PixelWand*}.
 * Extends the generated {@link PixelWandBase} with cloning, {@code PixelGetException}, and deterministic native
 * cleanup via {@code DestroyPixelWand}.
 */
public final class PixelWand extends PixelWandBase {
    private final MemorySegment handle;
    private final Arena arena;

    private PixelWand(MemorySegment rawPtr, Arena arena) {
        if (rawPtr.equals(MemorySegment.NULL)) {
            throw new GMFfmException(
                    ExceptionType.RESOURCE_LIMIT_ERROR,
                    "GraphicsMagick returned NULL PixelWand*",
                    "NewPixelWand");
        }
        this.arena = Objects.requireNonNull(arena, "arena must not be null");
        try {
            this.handle = rawPtr.reinterpret(0, arena, PixelWandRaw::destroyPixelWand);
        } catch (Throwable t) {
            PixelWandRaw.destroyPixelWand(rawPtr);
            throw t;
        }
    }

    /**
     * Allocates a new {@link PixelWand} bound to {@code arena}.
     *
     * @param arena
     *            confined owning arena
     * @return new pixel wand
     */
    public static PixelWand create(Arena arena) {
        Objects.requireNonNull(arena, "arena must not be null");
        if (!arena.scope().isAlive()) {
            throw new IllegalStateException("Arena is already closed");
        }
        GMFfm.ensureInitialized();
        return new PixelWand(GMFfm.allocatePixelWand(), arena);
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
    protected PixelWand self() {
        return this;
    }

    @Override
    protected void checkPass(int status, String operation) {
        if (status == 0) {
            throw readException(operation);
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
     * Clones this {@link PixelWand} inside the same {@link Arena}.
     *
     * @return cloned pixel wand
     */
    public PixelWand cloneWand() {
        MemorySegment cloned = PixelWandRaw.clonePixelWand(handle);
        if (cloned.equals(MemorySegment.NULL)) {
            throw readException("ClonePixelWand");
        }
        return new PixelWand(cloned, arena);
    }

    /**
     * Reads the current exception from this {@link PixelWand} via {@code PixelGetException(PixelWand*, char**)}.
     *
     * @return exception details
     */
    public GMFfmException getException() {
        return readException(null);
    }

    private GMFfmException readException(@Nullable String operation) {
        try (Arena scratch = Arena.ofConfined()) {
            MemorySegment descOut = scratch.allocate(ValueLayout.ADDRESS);
            int severityCode = PixelWandRaw.pixelGetException(handle, descOut);
            ExceptionType severity = ExceptionType.fromNativeOrDefault(severityCode, ExceptionType.UNDEFINED);
            MemorySegment descPtr = descOut.get(ValueLayout.ADDRESS, 0);
            String msg = readOwnedString(descPtr);
            return new GMFfmException(severity, msg, operation);
        }
    }
}
