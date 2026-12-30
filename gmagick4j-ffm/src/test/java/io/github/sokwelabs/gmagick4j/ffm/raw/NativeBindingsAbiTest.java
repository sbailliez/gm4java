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

import org.junit.jupiter.api.Test;

import java.lang.foreign.FunctionDescriptor;
import java.lang.foreign.MemorySegment;
import java.lang.foreign.SymbolLookup;
import java.lang.foreign.ValueLayout;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class NativeBindingsAbiTest {
    private static int echoInt(int value) {
        return value;
    }

    private static int echoMixed(MemorySegment ptr, int statusOrEnum, int cLongArg) {
        return statusOrEnum + cLongArg;
    }

    @Test
    void llp64AdaptationLeavesJavaIntUntouchedAndZeroExtendsCUlong() throws Throwable {
        MethodHandle intIdentity = MethodHandles.lookup().findStatic(
                NativeBindingsAbiTest.class, "echoInt", MethodType.methodType(int.class, int.class));

        // Plain JAVA_INT stays int even on 4-byte C_LONG LLP64
        FunctionDescriptor plainIntDesc = FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.JAVA_INT);
        MethodHandle plainInt = NativeBindings.adaptHandle(intIdentity, plainIntDesc, 4, 8);
        assertThat(plainInt.type()).isEqualTo(MethodType.methodType(int.class, int.class));
        assertThat((int) plainInt.invokeExact(-42)).isEqualTo(-42);

        // C_LONG widens signed: -1 -> -1L
        FunctionDescriptor signedLongDesc = FunctionDescriptor.of(NativeBindings.C_LONG, NativeBindings.C_LONG);
        MethodHandle signedLong = NativeBindings.adaptHandle(intIdentity, signedLongDesc, 4, 8);
        assertThat(signedLong.type()).isEqualTo(MethodType.methodType(long.class, long.class));
        assertThat((long) signedLong.invokeExact(-1L)).isEqualTo(-1L);

        // C_ULONG widens unsigned: 0x80000000 -> 2147483648L, 0xFFFFFFFF -> 4294967295L
        FunctionDescriptor unsignedLongDesc = FunctionDescriptor.of(NativeBindings.C_ULONG, NativeBindings.C_ULONG);
        MethodHandle unsignedLong = NativeBindings.adaptHandle(intIdentity, unsignedLongDesc, 4, 8);
        assertThat(unsignedLong.type()).isEqualTo(MethodType.methodType(long.class, long.class));
        assertThat((long) unsignedLong.invokeExact(0x8000_0000L)).isEqualTo(2_147_483_648L);
        assertThat((long) unsignedLong.invokeExact(0xFFFF_FFFFL)).isEqualTo(4_294_967_295L);

        // Mixed: JAVA_INT param stays int while C_LONG param becomes long, and JAVA_INT return stays int
        MethodHandle mixedTarget = MethodHandles.lookup().findStatic(
                NativeBindingsAbiTest.class, "echoMixed",
                MethodType.methodType(int.class, MemorySegment.class, int.class, int.class));
        FunctionDescriptor mixedDesc = FunctionDescriptor.of(
                ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.JAVA_INT, NativeBindings.C_LONG);
        MethodHandle mixed = NativeBindings.adaptHandle(mixedTarget, mixedDesc, 4, 8);
        assertThat(mixed.type()).isEqualTo(
                MethodType.methodType(int.class, MemorySegment.class, int.class, long.class));
        assertThat((int) mixed.invokeExact(MemorySegment.NULL, 10, 20L)).isEqualTo(30);

        // LP64 (8, 8) returns handle unchanged
        assertThat(NativeBindings.adaptHandle(plainInt, plainIntDesc, 8, 8)).isSameAs(plainInt);
    }

    @Test
    void rejectsLibrariesOlderThanTheBindings() {
        assertThatCode(() -> NativeBindings.requireSupportedVersion(0x302700L, "GraphicsMagick 1.3.47"))
                .doesNotThrowAnyException();
        assertThatCode(() -> NativeBindings.requireSupportedVersion(0x302703L, "GraphicsMagick 1.3.50"))
                .doesNotThrowAnyException();
        assertThatThrownBy(() -> NativeBindings.requireSupportedVersion(0x292600L, "GraphicsMagick 1.3.46"))
                .isInstanceOf(UnsatisfiedLinkError.class)
                .hasMessageContaining("1.3.47 or later")
                .hasMessageContaining("GraphicsMagick 1.3.46");
        // The version text is higher, but the library is older
        assertThatThrownBy(() ->
                NativeBindings.requireSupportedVersion(0x282502L, "GraphicsMagick 1.4 snapshot-20250331"))
                .isInstanceOf(UnsatisfiedLinkError.class);
    }

    @Test
    void detectsSymbolPrefixesAndRejectsMissingCoreOrWandSymbols() {
        SymbolLookup empty = _ -> Optional.empty();
        SymbolLookup plainWand = name -> "NewMagickWand".equals(name) ? Optional.of(MemorySegment.NULL) : Optional.empty();
        SymbolLookup plainCore = name -> "InitializeMagickEx".equals(name)
                ? Optional.of(MemorySegment.NULL) : Optional.empty();
        SymbolLookup gmWand = name -> "GmNewMagickWand".equals(name) ? Optional.of(MemorySegment.NULL) : Optional.empty();
        SymbolLookup gmCore = name -> "GmInitializeMagickEx".equals(name)
                ? Optional.of(MemorySegment.NULL) : Optional.empty();

        assertThat(NativeBindings.detectSymbolPrefix(plainCore, plainWand)).isFalse();
        assertThat(NativeBindings.detectSymbolPrefix(gmCore, gmWand)).isTrue();
        assertThatThrownBy(() -> NativeBindings.detectSymbolPrefix(plainCore, empty))
                .isInstanceOf(UnsatisfiedLinkError.class);
        assertThatThrownBy(() -> NativeBindings.detectSymbolPrefix(empty, plainWand))
                .isInstanceOf(UnsatisfiedLinkError.class);
    }

    @Test
    void providesPlatformCandidatesAndRethrowsUnchecked() {
        assertThat(NativeBindings.coreCandidates("Mac OS X")).anyMatch(s -> s.contains("dylib"));
        assertThat(NativeBindings.coreCandidates("Linux")).anyMatch(s -> s.contains(".so"));
        assertThat(NativeBindings.coreCandidates("Windows 11")).anyMatch(s -> s.contains(".dll"));

        assertThat(NativeBindings.wandCandidates("Mac OS X")).anyMatch(s -> s.contains("dylib"));
        assertThat(NativeBindings.wandCandidates("Linux")).anyMatch(s -> s.contains(".so"));
        assertThat(NativeBindings.wandCandidates("Windows 11")).anyMatch(s -> s.contains(".dll"));

        RuntimeException re = new IllegalArgumentException("boom");
        assertThatThrownBy(() -> NativeBindings.rethrowUnchecked(re)).isSameAs(re);
        Error err = new AssertionError("err");
        assertThatThrownBy(() -> NativeBindings.rethrowUnchecked(err)).isSameAs(err);
        assertThatThrownBy(() -> NativeBindings.rethrowUnchecked(new Exception("checked")))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void exposesDistinctCanonicalLayouts() {
        assertThat(NativeBindings.C_LONG.name()).contains("C_LONG");
        assertThat(NativeBindings.C_ULONG.name()).contains("C_ULONG");
        assertThat(NativeBindings.C_SIZE_T.name()).contains("C_SIZE_T");
        assertThat(NativeBindings.C_LONG).isNotEqualTo(ValueLayout.JAVA_INT);
        assertThat(NativeBindings.C_ULONG).isNotEqualTo(NativeBindings.C_LONG);
        assertThat(NativeBindings.C_SIZE_T).isNotEqualTo(NativeBindings.C_LONG);
    }
}
