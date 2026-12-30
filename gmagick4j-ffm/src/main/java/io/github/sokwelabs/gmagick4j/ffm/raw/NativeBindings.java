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
package io.github.sokwelabs.gmagick4j.ffm.raw;

import org.jspecify.annotations.Nullable;

import java.lang.foreign.Arena;
import java.lang.foreign.FunctionDescriptor;
import java.lang.foreign.Linker;
import java.lang.foreign.MemoryLayout;
import java.lang.foreign.MemorySegment;
import java.lang.foreign.SymbolLookup;
import java.lang.foreign.ValueLayout;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

/**
 * Shared native library lookup and downcall linker for {@code libGraphicsMagick} and {@code libGraphicsMagickWand}.
 * Automatically detects GraphicsMagick builds compiled with {@code --enable-symbol-prefix} ({@code Gm*} prefix)
 * and uses distinct named canonical layouts ({@link #C_LONG}, {@link #C_ULONG}, {@link #C_SIZE_T}) so LLP64
 * (Windows x64) adaptation never corrupts ordinary C {@code int}, enum, {@code size_t}, or {@code int64_t} slots.
 */
public final class NativeBindings {
    /** System property override for {@code libGraphicsMagick}. */
    public static final String CORE_LIB_PROPERTY = "gmagick4j.ffm.libpath.core";
    /** System property override for {@code libGraphicsMagickWand}. */
    public static final String WAND_LIB_PROPERTY = "gmagick4j.ffm.libpath.wand";
    /** Environment variable override for {@code libGraphicsMagick}. */
    public static final String CORE_LIB_ENV = "GMAGICK4J_CORE_LIB";
    /** Environment variable override for {@code libGraphicsMagickWand}. */
    public static final String WAND_LIB_ENV = "GMAGICK4J_WAND_LIB";

    private static final Linker LINKER = Linker.nativeLinker();

    /** Canonical platform layout for signed C {@code long}, distinctly named so it never equals {@code JAVA_INT}. */
    public static final ValueLayout C_LONG = ((ValueLayout) Objects.requireNonNull(
            LINKER.canonicalLayouts().get("long"),
            "Platform canonical layout for C 'long' is unavailable")).withName("C_LONG");

    /** Canonical platform layout for unsigned C {@code unsigned long}, zero-extended on LLP64 returns. */
    public static final ValueLayout C_ULONG = C_LONG.withName("C_ULONG");

    /** Canonical platform layout for C {@code size_t} / {@code ssize_t} (8 bytes on all 64-bit platforms). */
    public static final ValueLayout C_SIZE_T = ((ValueLayout) Objects.requireNonNull(
            LINKER.canonicalLayouts().get("size_t"),
            "Platform canonical layout for C 'size_t' is unavailable")).withName("C_SIZE_T");

    /** Oldest GraphicsMagick release that has every function and resource type of the bindings. */
    private static final String MIN_VERSION = "1.3.47";
    /**
     * {@code MagickLibVersion} of {@link #MIN_VERSION}. It increases with each interface change, but the version text
     * does not: distributions ship {@code 1.4 snapshot} builds that are older than 1.3.47.
     */
    private static final long MIN_LIB_VERSION = 0x302700L;

    private static final int INT_BYTE_SIZE = 4;
    private static final String SYMBOL_PREFIX = "Gm";
    private static final MethodHandle UNSIGNED_INT_TO_LONG;

    private static final @Nullable State STATE;
    private static final @Nullable Throwable LOAD_ERROR;

    static {
        try {
            UNSIGNED_INT_TO_LONG = MethodHandles.lookup().findStatic(
                    Integer.class, "toUnsignedLong", MethodType.methodType(long.class, int.class));
        } catch (ReflectiveOperationException e) {
            throw new ExceptionInInitializerError(e);
        }

        State loaded = null;
        Throwable error = null;
        try {
            SymbolLookup core = loadLibrary(
                    CORE_LIB_PROPERTY,
                    CORE_LIB_ENV,
                    coreCandidates(System.getProperty("os.name", "")),
                    "GraphicsMagick");
            SymbolLookup wand = loadLibrary(
                    WAND_LIB_PROPERTY,
                    WAND_LIB_ENV,
                    wandCandidates(System.getProperty("os.name", "")),
                    "GraphicsMagickWand");
            boolean prefixed = detectSymbolPrefix(core, wand);
            checkVersion(core, prefixed);
            loaded = new State(core, wand, prefixed);
        } catch (Throwable t) {
            error = t;
        }
        STATE = loaded;
        LOAD_ERROR = error;
    }

    private NativeBindings() {
    }

    /**
     * Returns whether both {@code libGraphicsMagick} and {@code libGraphicsMagickWand} were loaded and are
     * recent enough for the bindings.
     *
     * @return {@code true} if native libraries are available
     */
    public static boolean isAvailable() {
        return STATE != null;
    }

    /**
     * Returns whether the loaded library uses the {@code Gm} symbol prefix ({@code --enable-symbol-prefix}).
     *
     * @return {@code true} if symbols are prefixed with {@code Gm}
     */
    public static boolean isSymbolPrefixed() {
        return requireState().symbolPrefixed();
    }

    /**
     * Returns the library load failure, if any.
     *
     * @return load error, or {@code null} when available
     */
    public static @Nullable Throwable availabilityError() {
        return LOAD_ERROR;
    }

    /**
     * Creates a downcall handle against {@code libGraphicsMagick}.
     *
     * @param cName
     *            unprefixed C symbol name
     * @param descriptor
     *            native function descriptor
     * @return linked method handle adapted to Java {@code long} carriers for C long/{@code size_t} slots
     */
    public static MethodHandle downcallCore(String cName, FunctionDescriptor descriptor) {
        return link(requireState().coreLookup(), cName, descriptor, requireState().symbolPrefixed());
    }

    /**
     * Creates a downcall handle against {@code libGraphicsMagickWand}.
     *
     * @param cName
     *            unprefixed C symbol name
     * @param descriptor
     *            native function descriptor
     * @return linked method handle adapted to Java {@code long} carriers for C long/{@code size_t} slots
     */
    public static MethodHandle downcallWand(String cName, FunctionDescriptor descriptor) {
        return link(requireState().wandLookup(), cName, descriptor, requireState().symbolPrefixed());
    }

    /**
     * Adapts a raw downcall {@link MethodHandle} so only slots explicitly marked {@link #C_LONG}, {@link #C_ULONG},
     * or {@link #C_SIZE_T} are widened to Java {@code long} when the native platform width is 4 bytes (LLP64).
     * Plain {@link ValueLayout#JAVA_INT} slots are never widened.
     *
     * @param handle
     *            raw downcall handle matching {@code descriptor}
     * @param descriptor
     *            function descriptor containing named canonical layouts
     * @param cLongByteSize
     *            byte size of C {@code long} (4 on LLP64, 8 on LP64)
     * @param cSizeTByteSize
     *            byte size of C {@code size_t} (8 on 64-bit platforms)
     * @return adapted method handle
     */
    public static MethodHandle adaptHandle(
            MethodHandle handle, FunctionDescriptor descriptor, long cLongByteSize, long cSizeTByteSize) {
        if (cLongByteSize != INT_BYTE_SIZE && cSizeTByteSize != INT_BYTE_SIZE) {
            return handle;
        }
        MethodType type = handle.type();
        boolean widenUnsignedReturn = false;
        if (descriptor.returnLayout().isPresent()) {
            MemoryLayout retLayout = descriptor.returnLayout().get();
            if (cLongByteSize == INT_BYTE_SIZE && C_ULONG.equals(retLayout)) {
                widenUnsignedReturn = true;
            } else if ((cLongByteSize == INT_BYTE_SIZE && C_LONG.equals(retLayout))
                    || (cSizeTByteSize == INT_BYTE_SIZE && C_SIZE_T.equals(retLayout))) {
                type = type.changeReturnType(long.class);
            }
        }
        List<MemoryLayout> argLayouts = descriptor.argumentLayouts();
        for (int i = 0; i < argLayouts.size(); i++) {
            MemoryLayout layout = argLayouts.get(i);
            boolean isFourByteLong = cLongByteSize == INT_BYTE_SIZE && (C_LONG.equals(layout) || C_ULONG.equals(layout));
            boolean isFourByteSizeT = cSizeTByteSize == INT_BYTE_SIZE && C_SIZE_T.equals(layout);
            if (isFourByteLong || isFourByteSizeT) {
                type = type.changeParameterType(i, long.class);
            }
        }
        MethodHandle adapted = type.equals(handle.type()) ? handle : MethodHandles.explicitCastArguments(handle, type);
        if (widenUnsignedReturn) {
            adapted = MethodHandles.filterReturnValue(adapted, UNSIGNED_INT_TO_LONG);
        }
        return adapted;
    }

    /**
     * Rethrows a {@link Throwable} caught around {@code MethodHandle.invokeExact} as an unchecked exception.
     *
     * @param throwable
     *            caught throwable
     * @return never returns normally
     */
    public static RuntimeException rethrowUnchecked(Throwable throwable) {
        if (throwable instanceof RuntimeException re) {
            throw re;
        }
        if (throwable instanceof Error err) {
            throw err;
        }
        throw new IllegalStateException("Unexpected FFM downcall failure", throwable);
    }

    private static State requireState() {
        if (STATE == null) {
            throw new IllegalStateException(
                    "Native GraphicsMagick libraries are unavailable"
                            + (LOAD_ERROR != null ? ": " + LOAD_ERROR.getMessage() : ""),
                    LOAD_ERROR);
        }
        return STATE;
    }

    private static MethodHandle link(
            SymbolLookup lookup, String cName, FunctionDescriptor descriptor, boolean prefixed) {
        String lookupName = prefixed ? SYMBOL_PREFIX + cName : cName;
        MemorySegment address = lookup.find(lookupName)
                .or(() -> lookup.find(cName))
                .orElseThrow(() -> new UnsatisfiedLinkError(
                        "Symbol not found in GraphicsMagick library: " + lookupName + " (or " + cName + ")"));
        MethodHandle handle = LINKER.downcallHandle(address, descriptor);
        return adaptHandle(handle, descriptor, C_LONG.byteSize(), C_SIZE_T.byteSize());
    }

    static boolean detectSymbolPrefix(SymbolLookup core, SymbolLookup wand) {
        boolean wandPlain = wand.find("NewMagickWand").isPresent();
        boolean wandPrefixed = !wandPlain && wand.find("GmNewMagickWand").isPresent();
        if (!wandPlain && !wandPrefixed) {
            throw new UnsatisfiedLinkError(
                    "Loaded GraphicsMagickWand library exports neither NewMagickWand nor GmNewMagickWand");
        }
        String initSym = wandPrefixed ? "GmInitializeMagickEx" : "InitializeMagickEx";
        if (core.find(initSym).isEmpty() && core.find("InitializeMagickEx").isEmpty()) {
            throw new UnsatisfiedLinkError(
                    "Loaded GraphicsMagick library does not export " + initSym);
        }
        return wandPrefixed;
    }

    private static void checkVersion(SymbolLookup core, boolean prefixed) throws Throwable {
        MethodHandle getVersion = link(
                core, "GetMagickVersion", FunctionDescriptor.of(ValueLayout.ADDRESS, ValueLayout.ADDRESS), prefixed);
        try (Arena arena = Arena.ofConfined()) {
            MemorySegment number = arena.allocate(C_ULONG);
            MemorySegment text = (MemorySegment) getVersion.invokeExact(number);
            long libVersion = C_ULONG.byteSize() == INT_BYTE_SIZE
                    ? Integer.toUnsignedLong(number.get(ValueLayout.JAVA_INT, 0))
                    : number.get(ValueLayout.JAVA_LONG, 0);
            requireSupportedVersion(libVersion, text.reinterpret(Long.MAX_VALUE).getString(0));
        }
    }

    static void requireSupportedVersion(long libVersion, String versionText) {
        if (libVersion < MIN_LIB_VERSION) {
            throw new UnsatisfiedLinkError(String.format(
                    Locale.ROOT,
                    "GraphicsMagick %s or later is required (library version 0x%x), but found 0x%x: %s",
                    MIN_VERSION, MIN_LIB_VERSION, libVersion, versionText));
        }
    }

    private static SymbolLookup loadLibrary(
            String sysProp, String envVar, List<String> candidates, String fallbackName) {
        Arena global = Arena.global();
        String propPath = System.getProperty(sysProp);
        if (propPath != null && !propPath.isBlank()) {
            return SymbolLookup.libraryLookup(Path.of(propPath), global);
        }
        String envPath = System.getenv(envVar);
        if (envPath != null && !envPath.isBlank()) {
            return SymbolLookup.libraryLookup(Path.of(envPath), global);
        }
        List<Throwable> failures = new ArrayList<>();
        for (String candidate : candidates) {
            Path path = Path.of(candidate);
            if (!Files.exists(path)) {
                continue;
            }
            try {
                return SymbolLookup.libraryLookup(path, global);
            } catch (IllegalArgumentException e) {
                failures.add(e);
            }
        }
        Optional<SymbolLookup> mapped = tryLoadByName(fallbackName, global);
        if (mapped.isPresent()) {
            return mapped.get();
        }
        UnsatisfiedLinkError error = new UnsatisfiedLinkError(
                "Could not locate " + fallbackName + " library. Override with -D" + sysProp + "=/path/to/lib");
        for (Throwable failure : failures) {
            error.addSuppressed(failure);
        }
        throw error;
    }

    private static Optional<SymbolLookup> tryLoadByName(String name, Arena arena) {
        try {
            return Optional.of(SymbolLookup.libraryLookup(System.mapLibraryName(name), arena));
        } catch (IllegalArgumentException ignored) {
            return Optional.empty();
        }
    }

    static List<String> coreCandidates(String osName) {
        List<String> list = new ArrayList<>();
        String os = osName.toLowerCase(Locale.ROOT);
        if (os.contains("mac")) {
            list.add("/opt/homebrew/lib/libGraphicsMagick.dylib");
            list.add("/usr/local/lib/libGraphicsMagick.dylib");
            list.add("/opt/local/lib/libGraphicsMagick.dylib");
        } else if (os.contains("win")) {
            list.add("CORE_RL_magick_.dll");
            list.add("GraphicsMagick.dll");
        } else {
            for (String dir : linuxLibDirs()) {
                list.add(dir + "/libGraphicsMagick-Q16.so.3");
                list.add(dir + "/libGraphicsMagick-Q8.so.3");
                list.add(dir + "/libGraphicsMagick.so.3");
                list.add(dir + "/libGraphicsMagick.so");
            }
        }
        return list;
    }

    static List<String> wandCandidates(String osName) {
        List<String> list = new ArrayList<>();
        String os = osName.toLowerCase(Locale.ROOT);
        if (os.contains("mac")) {
            list.add("/opt/homebrew/lib/libGraphicsMagickWand.dylib");
            list.add("/usr/local/lib/libGraphicsMagickWand.dylib");
            list.add("/opt/local/lib/libGraphicsMagickWand.dylib");
        } else if (os.contains("win")) {
            list.add("CORE_RL_wand_.dll");
            list.add("GraphicsMagickWand.dll");
        } else {
            for (String dir : linuxLibDirs()) {
                list.add(dir + "/libGraphicsMagickWand-Q16.so.2");
                list.add(dir + "/libGraphicsMagickWand-Q8.so.2");
                list.add(dir + "/libGraphicsMagickWand.so.2");
                list.add(dir + "/libGraphicsMagickWand.so");
            }
        }
        return list;
    }

    private static List<String> linuxLibDirs() {
        return List.of(
                "/usr/lib/x86_64-linux-gnu",
                "/usr/lib/aarch64-linux-gnu",
                "/usr/lib64",
                "/usr/lib",
                "/usr/local/lib");
    }

    private record State(SymbolLookup coreLookup, SymbolLookup wandLookup, boolean symbolPrefixed) {
    }
}
