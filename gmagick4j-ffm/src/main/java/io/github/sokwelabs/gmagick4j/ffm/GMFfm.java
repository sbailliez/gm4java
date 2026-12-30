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
import io.github.sokwelabs.gmagick4j.ffm.raw.DrawingWandRaw;
import io.github.sokwelabs.gmagick4j.ffm.raw.MagickCoreRaw;
import io.github.sokwelabs.gmagick4j.ffm.raw.MagickWandRaw;
import io.github.sokwelabs.gmagick4j.ffm.raw.NativeBindings;
import io.github.sokwelabs.gmagick4j.ffm.raw.PixelWandRaw;

import java.lang.foreign.Arena;
import java.lang.foreign.MemorySegment;
import java.lang.foreign.ValueLayout;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Entry point for Java 25 FFM access to {@code libGraphicsMagickWand}.
 * <p>
 * Initialization runs once per JVM using {@code InitializeMagickEx(NULL, MAGICK_OPT_NO_SIGNAL_HANDER, NULL)} so
 * GraphicsMagick never installs POSIX {@code SIGSEGV}/{@code SIGABRT} signal handlers that would conflict with HotSpot.
 * By default, {@link ResourceType#THREADS} is capped at {@code 1} to prevent OpenMP thread oversubscription on JVM
 * servers. One empty template wand of each kind is allocated once under lock and cloned per request so
 * {@code New*Wand()}'s MT-unsafe {@code setlocale(3)} calls never race across concurrent threads.
 */
public final class GMFfm {
    /**
     * GraphicsMagick option flag disabling ANSI/POSIX signal handler installation (spelled {@code HANDER} upstream in
     * {@code magick/magick.h}).
     */
    static final int MAGICK_OPT_NO_SIGNAL_HANDER = 0x0001;

    private static final Object INIT_LOCK = new Object();
    private static final AtomicInteger ACTIVE_SESSIONS = new AtomicInteger();
    private static volatile boolean initialized;
    private static MemorySegment templateMagickWand = MemorySegment.NULL;
    private static MemorySegment templatePixelWand = MemorySegment.NULL;
    private static MemorySegment templateDrawingWand = MemorySegment.NULL;

    private GMFfm() {
    }

    /**
     * Returns whether native {@code libGraphicsMagick} and {@code libGraphicsMagickWand} libraries were loaded and are
     * recent enough (GraphicsMagick 1.3.47 or later).
     *
     * @return {@code true} if FFM bindings are usable on this host
     */
    public static boolean isAvailable() {
        return NativeBindings.isAvailable();
    }

    /**
     * Opens a new confined {@link GMSession} backed by {@link Arena#ofConfined()}.
     * Always use inside a try-with-resources block.
     *
     * @return new session bound to the calling thread
     */
    @SuppressWarnings("MustBeClosedChecker")
    public static GMSession open() {
        ensureInitialized();
        Arena arena = Arena.ofConfined();
        try {
            GMSession session = new GMSession(arena, ACTIVE_SESSIONS::decrementAndGet);
            ACTIVE_SESSIONS.incrementAndGet();
            return session;
        } catch (Throwable t) {
            arena.close();
            throw t;
        }
    }

    /**
     * Executes {@code action} inside a confined {@link GMSession}, deterministically freeing all native wands and
     * buffers when the lambda returns or throws.
     *
     * @param action
     *            work to perform using the session
     * @param <T>
     *            result type
     * @return value returned by {@code action}
     */
    public static <T> T run(Function<GMSession, T> action) {
        Objects.requireNonNull(action, "action must not be null");
        try (GMSession session = open()) {
            return action.apply(session);
        }
    }

    /**
     * Executes {@code action} inside a confined {@link GMSession} with no return value.
     *
     * @param action
     *            work to perform using the session
     */
    public static void runVoid(Consumer<GMSession> action) {
        Objects.requireNonNull(action, "action must not be null");
        try (GMSession session = open()) {
            action.accept(session);
        }
    }

    /**
     * Applies native {@link ResourceLimits} after ensuring GraphicsMagick is initialized.
     *
     * @param limits
     *            resource limits to apply
     */
    public static void configure(ResourceLimits limits) {
        Objects.requireNonNull(limits, "limits must not be null");
        ensureInitialized();
        limits.apply();
    }

    /**
     * Sets a single GraphicsMagick resource limit.
     *
     * @param type
     *            resource category
     * @param limit
     *            limit value (bytes for {@link ResourceType#MEMORY} and {@link ResourceType#MAP})
     */
    public static void setResourceLimit(ResourceType type, long limit) {
        Objects.requireNonNull(type, "type must not be null");
        if (limit < 0) {
            throw new IllegalArgumentException("limit must not be negative: " + limit);
        }
        ensureInitialized();
        int status = MagickCoreRaw.setMagickResourceLimit(type.nativeValue(), limit);
        if (status == 0) {
            throw new GMFfmException(
                    ExceptionType.RESOURCE_LIMIT_ERROR,
                    "Failed to set resource limit " + type + " to " + limit,
                    "SetMagickResourceLimit");
        }
    }

    /**
     * Returns the current GraphicsMagick resource limit for {@code type}.
     *
     * @param type
     *            resource category
     * @return configured limit
     */
    public static long getResourceLimit(ResourceType type) {
        Objects.requireNonNull(type, "type must not be null");
        ensureInitialized();
        return MagickCoreRaw.getMagickResourceLimit(type.nativeValue());
    }

    /**
     * Returns the GraphicsMagick library version string (for example {@code "GraphicsMagick 1.3.49 ..."}).
     *
     * @return version string
     */
    public static String version() {
        ensureInitialized();
        MemorySegment ptr = MagickWandRaw.magickGetVersion(MemorySegment.NULL);
        return ptr.equals(MemorySegment.NULL) ? "" : ptr.reinterpret(Long.MAX_VALUE).getString(0);
    }

    /**
     * Returns the GraphicsMagick compile-time quantum depth (for example {@code 8}, {@code 16}, or {@code 32}).
     *
     * @return quantum depth bits per channel
     */
    public static long quantumDepth() {
        ensureInitialized();
        try (Arena arena = Arena.ofConfined()) {
            MemorySegment depthOut = arena.allocate(NativeBindings.C_ULONG);
            MagickWandRaw.magickGetQuantumDepth(depthOut);
            return readCUnsignedLong(depthOut);
        }
    }

    /**
     * Returns the count of currently open {@link GMSession} instances.
     *
     * @return active session count
     */
    public static int activeSessionCount() {
        return ACTIVE_SESSIONS.get();
    }

    /**
     * Allocates a fresh empty {@code MagickWand*} by cloning the pre-initialized template wand (avoiding
     * {@code NewMagickWand()}'s MT-unsafe {@code setlocale(3)} calls).
     *
     * @return newly cloned native {@code MagickWand*}
     */
    public static MemorySegment allocateMagickWand() {
        ensureInitialized();
        synchronized (INIT_LOCK) {
            return MagickWandRaw.cloneMagickWand(templateMagickWand);
        }
    }

    /**
     * Allocates a fresh empty {@code PixelWand*} by cloning the pre-initialized template wand.
     *
     * @return newly cloned native {@code PixelWand*}
     */
    public static MemorySegment allocatePixelWand() {
        ensureInitialized();
        synchronized (INIT_LOCK) {
            return PixelWandRaw.clonePixelWand(templatePixelWand);
        }
    }

    /**
     * Allocates a fresh empty {@code DrawingWand*} by cloning the pre-initialized template wand.
     *
     * @return newly cloned native {@code DrawingWand*}
     */
    public static MemorySegment allocateDrawingWand() {
        ensureInitialized();
        synchronized (INIT_LOCK) {
            return DrawingWandRaw.magickCloneDrawingWand(templateDrawingWand);
        }
    }

    /**
     * Ensures {@code InitializeMagickEx} has been executed exactly once with signal handlers disabled and empty
     * template wands initialized under lock.
     */
    public static void ensureInitialized() {
        if (!NativeBindings.isAvailable()) {
            Throwable cause = NativeBindings.availabilityError();
            throw new GMFfmUnavailableException(
                    "Native GraphicsMagick libraries are unavailable"
                            + (cause == null ? "" : ": " + cause.getMessage()),
                    cause);
        }
        if (initialized) {
            return;
        }
        synchronized (INIT_LOCK) {
            if (initialized) {
                return;
            }
            int ok = MagickCoreRaw.initializeMagickEx(
                    MemorySegment.NULL, MAGICK_OPT_NO_SIGNAL_HANDER, MemorySegment.NULL);
            if (ok == 0) {
                throw new GMFfmException(
                        ExceptionType.ERROR,
                        "InitializeMagickEx returned failure",
                        "InitializeMagickEx");
            }
            ResourceLimits.serverDefaults().apply();
            MemorySegment mWand = MagickWandRaw.newMagickWand();
            MemorySegment pWand = PixelWandRaw.newPixelWand();
            MemorySegment dWand = DrawingWandRaw.magickNewDrawingWand();
            if (mWand.equals(MemorySegment.NULL)
                    || pWand.equals(MemorySegment.NULL)
                    || dWand.equals(MemorySegment.NULL)) {
                if (!mWand.equals(MemorySegment.NULL)) {
                    MagickWandRaw.destroyMagickWand(mWand);
                }
                if (!pWand.equals(MemorySegment.NULL)) {
                    PixelWandRaw.destroyPixelWand(pWand);
                }
                if (!dWand.equals(MemorySegment.NULL)) {
                    DrawingWandRaw.magickDestroyDrawingWand(dWand);
                }
                throw new GMFfmException(
                        ExceptionType.RESOURCE_LIMIT_ERROR,
                        "Failed to allocate initial template wands",
                        "InitializeMagickEx");
            }
            templateMagickWand = mWand;
            templatePixelWand = pWand;
            templateDrawingWand = dWand;
            initialized = true;
        }
    }

    private static long readCUnsignedLong(MemorySegment segment) {
        if (NativeBindings.C_ULONG.byteSize() == Integer.BYTES) {
            return Integer.toUnsignedLong(segment.get(ValueLayout.JAVA_INT, 0));
        }
        return segment.get(ValueLayout.JAVA_LONG, 0);
    }
}
