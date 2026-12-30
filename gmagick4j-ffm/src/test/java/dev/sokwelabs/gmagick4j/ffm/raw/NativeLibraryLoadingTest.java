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
package dev.sokwelabs.gmagick4j.ffm.raw;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.lang.reflect.InvocationTargetException;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

class NativeLibraryLoadingTest {

    private static final String PROPERTY = "gmagick4j.ffm.libpath.test";
    private static final String NO_ENV = "GMAGICK4J_TEST_LIB_NOT_SET";
    private static final String NO_LIBRARY = "gmagick4j-no-such-library";

    @TempDir
    Path tempDir;

    @Test
    void aMissingLibraryNamesThePropertyToSet() {
        assertThatThrownBy(() -> NativeBindings.loadLibrary(
                PROPERTY, NO_ENV, List.of(tempDir.resolve("missing.so").toString()), NO_LIBRARY))
                .isInstanceOf(UnsatisfiedLinkError.class)
                .hasMessageContaining(NO_LIBRARY)
                .hasMessageContaining("-D" + PROPERTY)
                .hasNoSuppressedExceptions();
    }

    @Test
    void aFileThatIsNotALibraryIsReported() throws Exception {
        Path text = Files.writeString(tempDir.resolve("text.so"), "not a library");
        assertThatThrownBy(() -> NativeBindings.loadLibrary(PROPERTY, NO_ENV, List.of(text.toString()), NO_LIBRARY))
                .isInstanceOf(UnsatisfiedLinkError.class)
                .satisfies(error -> assertThat(error.getSuppressed()).hasSize(1));
    }

    @Test
    void thePropertyHasNoFallback() {
        System.setProperty(PROPERTY, tempDir.resolve("missing.so").toString());
        try {
            assertThatThrownBy(() -> NativeBindings.loadLibrary(
                    PROPERTY, NO_ENV, NativeBindings.coreCandidates(System.getProperty("os.name")), "GraphicsMagick"))
                    .isInstanceOf(IllegalArgumentException.class);
        } finally {
            System.clearProperty(PROPERTY);
        }
    }

    /** The libraries load one time for each class loader, so a new loader gives a new start. */
    @Test
    void withoutTheLibraryTheApiReportsTheCause() throws Exception {
        String property = NativeBindings.CORE_LIB_PROPERTY;
        String before = System.getProperty(property);
        Path missing = tempDir.resolve("missing.so");
        URL classes = NativeBindings.class.getProtectionDomain().getCodeSource().getLocation();
        System.setProperty(property, missing.toString());
        try (URLClassLoader loader = new URLClassLoader(new URL[] {classes}, ClassLoader.getPlatformClassLoader())) {
            Class<?> ffm = loader.loadClass("dev.sokwelabs.gmagick4j.ffm.GMFfm");
            assertThat(ffm.getMethod("isAvailable").invoke(null)).isEqualTo(false);
            assertThatThrownBy(() -> ffm.getMethod("version").invoke(null))
                    .isInstanceOf(InvocationTargetException.class)
                    .cause()
                    .satisfies(error -> assertThat(error.getClass().getSimpleName())
                            .isEqualTo("GMFfmUnavailableException"))
                    .hasMessageContaining(missing.toString());

            Class<?> bindings = loader.loadClass(NativeBindings.class.getName());
            assertThat(bindings.getMethod("availabilityError").invoke(null)).isNotNull();
            assertThatThrownBy(() -> bindings.getMethod("isSymbolPrefixed").invoke(null))
                    .cause()
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining(missing.toString());
        } finally {
            if (before == null) {
                System.clearProperty(property);
            } else {
                System.setProperty(property, before);
            }
        }
    }
}
