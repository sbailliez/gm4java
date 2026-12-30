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

import java.lang.foreign.FunctionDescriptor;
import java.lang.foreign.ValueLayout;
import java.lang.invoke.MethodHandle;
import java.util.List;

/** Package-private lazy downcall holders for {@code PixelWandRawHandles}. */
final class PixelWandRawHandles {
    static final List<String> SYMBOLS = List.of(
            "ClonePixelWand",
            "ClonePixelWands",
            "DestroyPixelWand",
            "NewPixelWand",
            "NewPixelWands",
            "PixelGetBlack",
            "PixelGetBlue",
            "PixelGetColorAsString",
            "PixelGetColorCount",
            "PixelGetCyan",
            "PixelGetException",
            "PixelGetGreen",
            "PixelGetMagenta",
            "PixelGetOpacity",
            "PixelGetQuantumColor",
            "PixelGetRed",
            "PixelGetYellow",
            "PixelSetBlack",
            "PixelSetBlue",
            "PixelSetColor",
            "PixelSetColorCount",
            "PixelSetCyan",
            "PixelSetGreen",
            "PixelSetMagenta",
            "PixelSetOpacity",
            "PixelSetQuantumColor",
            "PixelSetRed",
            "PixelSetYellow");

    private PixelWandRawHandles() {
    }

    static MethodHandle resolve(String cName) {
        return switch (cName) {
            case "ClonePixelWand" -> ClonePixelWandHolder.MH;
            case "ClonePixelWands" -> ClonePixelWandsHolder.MH;
            case "DestroyPixelWand" -> DestroyPixelWandHolder.MH;
            case "NewPixelWand" -> NewPixelWandHolder.MH;
            case "NewPixelWands" -> NewPixelWandsHolder.MH;
            case "PixelGetBlack" -> PixelGetBlackHolder.MH;
            case "PixelGetBlue" -> PixelGetBlueHolder.MH;
            case "PixelGetColorAsString" -> PixelGetColorAsStringHolder.MH;
            case "PixelGetColorCount" -> PixelGetColorCountHolder.MH;
            case "PixelGetCyan" -> PixelGetCyanHolder.MH;
            case "PixelGetException" -> PixelGetExceptionHolder.MH;
            case "PixelGetGreen" -> PixelGetGreenHolder.MH;
            case "PixelGetMagenta" -> PixelGetMagentaHolder.MH;
            case "PixelGetOpacity" -> PixelGetOpacityHolder.MH;
            case "PixelGetQuantumColor" -> PixelGetQuantumColorHolder.MH;
            case "PixelGetRed" -> PixelGetRedHolder.MH;
            case "PixelGetYellow" -> PixelGetYellowHolder.MH;
            case "PixelSetBlack" -> PixelSetBlackHolder.MH;
            case "PixelSetBlue" -> PixelSetBlueHolder.MH;
            case "PixelSetColor" -> PixelSetColorHolder.MH;
            case "PixelSetColorCount" -> PixelSetColorCountHolder.MH;
            case "PixelSetCyan" -> PixelSetCyanHolder.MH;
            case "PixelSetGreen" -> PixelSetGreenHolder.MH;
            case "PixelSetMagenta" -> PixelSetMagentaHolder.MH;
            case "PixelSetOpacity" -> PixelSetOpacityHolder.MH;
            case "PixelSetQuantumColor" -> PixelSetQuantumColorHolder.MH;
            case "PixelSetRed" -> PixelSetRedHolder.MH;
            case "PixelSetYellow" -> PixelSetYellowHolder.MH;
            default -> throw new IllegalArgumentException("Unknown symbol: " + cName);
        };
    }
    static final class ClonePixelWandHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "ClonePixelWand",
                FunctionDescriptor.of(ValueLayout.ADDRESS, ValueLayout.ADDRESS));
    }
    static final class ClonePixelWandsHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "ClonePixelWands",
                FunctionDescriptor.of(ValueLayout.ADDRESS, ValueLayout.ADDRESS, NativeBindings.C_ULONG));
    }
    static final class DestroyPixelWandHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "DestroyPixelWand",
                FunctionDescriptor.ofVoid(ValueLayout.ADDRESS));
    }
    static final class NewPixelWandHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "NewPixelWand",
                FunctionDescriptor.of(ValueLayout.ADDRESS));
    }
    static final class NewPixelWandsHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "NewPixelWands",
                FunctionDescriptor.of(ValueLayout.ADDRESS, NativeBindings.C_ULONG));
    }
    static final class PixelGetBlackHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "PixelGetBlack",
                FunctionDescriptor.of(ValueLayout.JAVA_DOUBLE, ValueLayout.ADDRESS));
    }
    static final class PixelGetBlueHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "PixelGetBlue",
                FunctionDescriptor.of(ValueLayout.JAVA_DOUBLE, ValueLayout.ADDRESS));
    }
    static final class PixelGetColorAsStringHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "PixelGetColorAsString",
                FunctionDescriptor.of(ValueLayout.ADDRESS, ValueLayout.ADDRESS));
    }
    static final class PixelGetColorCountHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "PixelGetColorCount",
                FunctionDescriptor.of(NativeBindings.C_ULONG, ValueLayout.ADDRESS));
    }
    static final class PixelGetCyanHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "PixelGetCyan",
                FunctionDescriptor.of(ValueLayout.JAVA_DOUBLE, ValueLayout.ADDRESS));
    }
    static final class PixelGetExceptionHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "PixelGetException",
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.ADDRESS));
    }
    static final class PixelGetGreenHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "PixelGetGreen",
                FunctionDescriptor.of(ValueLayout.JAVA_DOUBLE, ValueLayout.ADDRESS));
    }
    static final class PixelGetMagentaHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "PixelGetMagenta",
                FunctionDescriptor.of(ValueLayout.JAVA_DOUBLE, ValueLayout.ADDRESS));
    }
    static final class PixelGetOpacityHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "PixelGetOpacity",
                FunctionDescriptor.of(ValueLayout.JAVA_DOUBLE, ValueLayout.ADDRESS));
    }
    static final class PixelGetQuantumColorHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "PixelGetQuantumColor",
                FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.ADDRESS));
    }
    static final class PixelGetRedHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "PixelGetRed",
                FunctionDescriptor.of(ValueLayout.JAVA_DOUBLE, ValueLayout.ADDRESS));
    }
    static final class PixelGetYellowHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "PixelGetYellow",
                FunctionDescriptor.of(ValueLayout.JAVA_DOUBLE, ValueLayout.ADDRESS));
    }
    static final class PixelSetBlackHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "PixelSetBlack",
                FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.JAVA_DOUBLE));
    }
    static final class PixelSetBlueHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "PixelSetBlue",
                FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.JAVA_DOUBLE));
    }
    static final class PixelSetColorHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "PixelSetColor",
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.ADDRESS));
    }
    static final class PixelSetColorCountHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "PixelSetColorCount",
                FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, NativeBindings.C_ULONG));
    }
    static final class PixelSetCyanHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "PixelSetCyan",
                FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.JAVA_DOUBLE));
    }
    static final class PixelSetGreenHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "PixelSetGreen",
                FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.JAVA_DOUBLE));
    }
    static final class PixelSetMagentaHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "PixelSetMagenta",
                FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.JAVA_DOUBLE));
    }
    static final class PixelSetOpacityHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "PixelSetOpacity",
                FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.JAVA_DOUBLE));
    }
    static final class PixelSetQuantumColorHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "PixelSetQuantumColor",
                FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.ADDRESS));
    }
    static final class PixelSetRedHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "PixelSetRed",
                FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.JAVA_DOUBLE));
    }
    static final class PixelSetYellowHolder {
        static final MethodHandle MH = NativeBindings.downcallWand(
                "PixelSetYellow",
                FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.JAVA_DOUBLE));
    }
}
