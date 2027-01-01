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
package dev.sokwelabs.gmagick4j.benchmarks;

import app.photofox.vipsffm.VImage;
import app.photofox.vipsffm.Vips;
import app.photofox.vipsffm.VipsLibLookup;
import app.photofox.vipsffm.VipsOption;
import dev.sokwelabs.gmagick4j.client.ImageFormat;
import dev.sokwelabs.gmagick4j.client.ImageMetadata;
import dev.sokwelabs.gmagick4j.client.ImageOrientation;

import java.lang.foreign.Arena;
import java.lang.foreign.FunctionDescriptor;
import java.lang.foreign.Linker;
import java.lang.foreign.MemorySegment;
import java.lang.foreign.SymbolLookup;
import java.lang.foreign.ValueLayout;
import java.lang.invoke.MethodHandle;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Initialization and helper utilities for apples-to-apples {@code vips-ffm} benchmark runs.
 * Disables the operation cache of libvips, because the benchmarks use the same image again and again.
 */
public final class VipsSupport {
    private static final int VIPS_FOREIGN_KEEP_NONE = 0;
    private static final List<String> MAC_LIB_DIRS = List.of("/opt/homebrew/lib", "/usr/local/lib");
    private static final AtomicBoolean INITIALIZED = new AtomicBoolean(false);

    private VipsSupport() {
    }

    /**
     * Initializes libvips once, disables its operation cache, and sets its concurrency to
     * {@link BenchmarkFixtures#THREADS_PER_OPERATION}.
     */
    public static synchronized void ensureInitialized() {
        if (INITIALIZED.get()) {
            return;
        }
        configureMacOsLibPathsIfNeeded();
        Vips.init();
        Vips.disableOperationCache();
        setConcurrency(BenchmarkFixtures.THREADS_PER_OPERATION);
        INITIALIZED.set(true);
    }

    private static void configureMacOsLibPathsIfNeeded() {
        String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        if (!os.contains("mac")) {
            return;
        }
        setOverrideIfPresent("vipsffm.libpath.vips.override", List.of("libvips.42.dylib", "libvips.dylib"));
        setOverrideIfPresent("vipsffm.libpath.glib.override", List.of("libglib-2.0.0.dylib", "libglib-2.0.dylib"));
        setOverrideIfPresent(
                "vipsffm.libpath.gobject.override", List.of("libgobject-2.0.0.dylib", "libgobject-2.0.dylib"));
    }

    private static void setOverrideIfPresent(String propertyName, List<String> candidateNames) {
        if (System.getProperty(propertyName) != null) {
            return;
        }
        for (String dir : MAC_LIB_DIRS) {
            for (String name : candidateNames) {
                Path candidate = Path.of(dir, name);
                if (Files.isRegularFile(candidate)) {
                    System.setProperty(propertyName, candidate.toString());
                    return;
                }
            }
        }
    }

    /**
     * Returns JPEG encode options that match GraphicsMagick: {@link BenchmarkFixtures#JPEG_QUALITY}, no metadata, and
     * optimized Huffman tables, which GraphicsMagick uses by default and libvips does not.
     *
     * @return {@code jpegsaveBuffer} options
     */
    public static VipsOption[] jpegSaveOptions() {
        return new VipsOption[] {
            VipsOption.Int("Q", BenchmarkFixtures.JPEG_QUALITY),
            VipsOption.Boolean("optimize-coding", true),
            VipsOption.Enum("keep", VIPS_FOREIGN_KEEP_NONE)
        };
    }

    /**
     * Extracts {@link ImageMetadata} from a lazily loaded {@link VImage}.
     *
     * @param image
     *            libvips image handle
     * @return typed {@link ImageMetadata}
     */
    public static ImageMetadata identifyMetadata(VImage image) {
        int width = image.getWidth();
        int height = image.getHeight();
        String loader = image.getString("vips-loader");
        String rawFormat = formatFromLoader(loader);
        ImageFormat format = ImageFormat.fromGmName(rawFormat);
        Integer nPages = image.getInt("n-pages");
        int frames = nPages != null ? nPages : 1;
        Integer orient = image.getInt("orientation");
        ImageOrientation orientation = ImageOrientation.fromExifValue(orient != null ? orient.toString() : null);
        return new ImageMetadata(width, height, format, rawFormat, frames, "", orientation);
    }

    private static String formatFromLoader(String loader) {
        if (loader == null) {
            return "";
        }
        if (loader.startsWith("jpegload")) {
            return "JPEG";
        }
        if (loader.startsWith("pngload")) {
            return "PNG";
        }
        if (loader.startsWith("gifload")) {
            return "GIF";
        }
        if (loader.startsWith("webpload")) {
            return "WEBP";
        }
        if (loader.startsWith("tiffload")) {
            return "TIFF";
        }
        return loader;
    }

    private static void setConcurrency(int concurrency) {
        SymbolLookup lookup = VipsLibLookup.buildSymbolLoader(Arena.global());
        Linker linker = Linker.nativeLinker();
        MemorySegment setAddr = lookup.find("vips_concurrency_set")
                .orElseThrow(() -> new IllegalStateException("Symbol not found: vips_concurrency_set"));
        MemorySegment getAddr = lookup.find("vips_concurrency_get")
                .orElseThrow(() -> new IllegalStateException("Symbol not found: vips_concurrency_get"));
        MethodHandle setHandle = linker.downcallHandle(
                setAddr, FunctionDescriptor.ofVoid(ValueLayout.JAVA_INT));
        MethodHandle getHandle = linker.downcallHandle(
                getAddr, FunctionDescriptor.of(ValueLayout.JAVA_INT));
        try {
            setHandle.invokeExact(concurrency);
            int actual = (int) getHandle.invokeExact();
            if (actual != concurrency) {
                throw new IllegalStateException(
                        "Expected libvips concurrency " + concurrency + " but got " + actual);
            }
        } catch (Throwable t) {
            throw new IllegalStateException("Failed to set libvips concurrency to " + concurrency, t);
        }
    }
}
