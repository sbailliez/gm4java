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

import io.github.sokwelabs.gmagick4j.ffm.raw.DrawingWandRaw;
import io.github.sokwelabs.gmagick4j.ffm.raw.MagickCoreRaw;
import io.github.sokwelabs.gmagick4j.ffm.raw.MagickWandRaw;
import io.github.sokwelabs.gmagick4j.ffm.raw.PixelWandRaw;
import org.junit.jupiter.api.Test;

import java.lang.invoke.MethodHandle;
import java.util.List;
import java.util.function.Function;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SymbolBindingSmokeTest {
    @Test
    void bindsEveryGeneratedSymbolAgainstLiveLibrary() {
        NativeTestSupport.requireOrAssumeNative();
        GMFfm.ensureInitialized();

        verifyAll(MagickCoreRaw.symbolNames(), MagickCoreRaw::resolveHandle);
        verifyAll(MagickWandRaw.symbolNames(), MagickWandRaw::resolveHandle);
        verifyAll(PixelWandRaw.symbolNames(), PixelWandRaw::resolveHandle);
        verifyAll(DrawingWandRaw.symbolNames(), DrawingWandRaw::resolveHandle);

        assertThatThrownBy(() -> MagickCoreRaw.resolveHandle("NoSuchSymbol"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> MagickWandRaw.resolveHandle("NoSuchSymbol"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> PixelWandRaw.resolveHandle("NoSuchSymbol"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> DrawingWandRaw.resolveHandle("NoSuchSymbol"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    private static void verifyAll(List<String> symbols, Function<String, MethodHandle> resolver) {
        assertThat(symbols).isNotEmpty();
        for (String symbol : symbols) {
            MethodHandle handle = resolver.apply(symbol);
            assertThat(handle).as("MethodHandle for %s", symbol).isNotNull();
        }
    }
}
