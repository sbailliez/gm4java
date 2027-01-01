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

import java.lang.foreign.FunctionDescriptor;
import java.lang.foreign.ValueLayout;
import java.lang.invoke.MethodHandle;
import java.util.List;

/** Package-private lazy downcall holders for {@code MagickCoreRawHandles}. */
final class MagickCoreRawHandles {
    static final List<String> SYMBOLS = List.of(
            "CloneImageInfo",
            "DestroyExceptionInfo",
            "DestroyImageInfo",
            "DestroyImageList",
            "DestroyMagick",
            "GetExceptionInfo",
            "GetMagickFileFormat",
            "GetMagickResourceLimit",
            "GetMagickVersion",
            "InitializeMagickEx",
            "PingBlob",
            "SetMagickResourceLimit",
            "TranslateText");

    private MagickCoreRawHandles() {
    }

    static MethodHandle resolve(String cName) {
        return switch (cName) {
            case "CloneImageInfo" -> CloneImageInfoHolder.MH;
            case "DestroyExceptionInfo" -> DestroyExceptionInfoHolder.MH;
            case "DestroyImageInfo" -> DestroyImageInfoHolder.MH;
            case "DestroyImageList" -> DestroyImageListHolder.MH;
            case "DestroyMagick" -> DestroyMagickHolder.MH;
            case "GetExceptionInfo" -> GetExceptionInfoHolder.MH;
            case "GetMagickFileFormat" -> GetMagickFileFormatHolder.MH;
            case "GetMagickResourceLimit" -> GetMagickResourceLimitHolder.MH;
            case "GetMagickVersion" -> GetMagickVersionHolder.MH;
            case "InitializeMagickEx" -> InitializeMagickExHolder.MH;
            case "PingBlob" -> PingBlobHolder.MH;
            case "SetMagickResourceLimit" -> SetMagickResourceLimitHolder.MH;
            case "TranslateText" -> TranslateTextHolder.MH;
            default -> throw new IllegalArgumentException("Unknown symbol: " + cName);
        };
    }
    static final class CloneImageInfoHolder {
        static final MethodHandle MH = NativeBindings.downcallCore(
                "CloneImageInfo",
                FunctionDescriptor.of(ValueLayout.ADDRESS, ValueLayout.ADDRESS));
    }
    static final class DestroyExceptionInfoHolder {
        static final MethodHandle MH = NativeBindings.downcallCore(
                "DestroyExceptionInfo",
                FunctionDescriptor.ofVoid(ValueLayout.ADDRESS));
    }
    static final class DestroyImageInfoHolder {
        static final MethodHandle MH = NativeBindings.downcallCore(
                "DestroyImageInfo",
                FunctionDescriptor.ofVoid(ValueLayout.ADDRESS));
    }
    static final class DestroyImageListHolder {
        static final MethodHandle MH = NativeBindings.downcallCore(
                "DestroyImageList",
                FunctionDescriptor.ofVoid(ValueLayout.ADDRESS));
    }
    static final class DestroyMagickHolder {
        static final MethodHandle MH = NativeBindings.downcallCore("DestroyMagick", FunctionDescriptor.ofVoid());
    }
    static final class GetExceptionInfoHolder {
        static final MethodHandle MH = NativeBindings.downcallCore(
                "GetExceptionInfo",
                FunctionDescriptor.ofVoid(ValueLayout.ADDRESS));
    }
    static final class GetMagickFileFormatHolder {
        static final MethodHandle MH = NativeBindings.downcallCore(
                "GetMagickFileFormat",
                FunctionDescriptor.of(
                        ValueLayout.JAVA_INT,
                        ValueLayout.ADDRESS,
                        NativeBindings.C_SIZE_T,
                        ValueLayout.ADDRESS,
                        NativeBindings.C_SIZE_T,
                        ValueLayout.ADDRESS));
    }
    static final class GetMagickResourceLimitHolder {
        static final MethodHandle MH = NativeBindings.downcallCore(
                "GetMagickResourceLimit",
                FunctionDescriptor.of(ValueLayout.JAVA_LONG, ValueLayout.JAVA_INT));
    }
    static final class GetMagickVersionHolder {
        static final MethodHandle MH = NativeBindings.downcallCore(
                "GetMagickVersion",
                FunctionDescriptor.of(ValueLayout.ADDRESS, ValueLayout.ADDRESS));
    }
    static final class InitializeMagickExHolder {
        static final MethodHandle MH = NativeBindings.downcallCore(
                "InitializeMagickEx",
                FunctionDescriptor.of(
                        ValueLayout.JAVA_INT,
                        ValueLayout.ADDRESS,
                        ValueLayout.JAVA_INT,
                        ValueLayout.ADDRESS));
    }
    static final class PingBlobHolder {
        static final MethodHandle MH = NativeBindings.downcallCore(
                "PingBlob",
                FunctionDescriptor.of(
                        ValueLayout.ADDRESS,
                        ValueLayout.ADDRESS,
                        ValueLayout.ADDRESS,
                        NativeBindings.C_SIZE_T,
                        ValueLayout.ADDRESS));
    }
    static final class SetMagickResourceLimitHolder {
        static final MethodHandle MH = NativeBindings.downcallCore(
                "SetMagickResourceLimit",
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.JAVA_INT, ValueLayout.JAVA_LONG));
    }
    static final class TranslateTextHolder {
        static final MethodHandle MH = NativeBindings.downcallCore(
                "TranslateText",
                FunctionDescriptor.of(ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.ADDRESS));
    }
}
