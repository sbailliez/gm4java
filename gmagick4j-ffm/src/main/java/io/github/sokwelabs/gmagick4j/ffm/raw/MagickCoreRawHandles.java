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

/** Package-private lazy downcall holders for {@code MagickCoreRawHandles}. */
final class MagickCoreRawHandles {
    static final List<String> SYMBOLS = List.of(
            "DestroyMagick",
            "GetMagickResourceLimit",
            "GetMagickVersion",
            "InitializeMagickEx",
            "SetMagickResourceLimit");

    private MagickCoreRawHandles() {
    }

    static MethodHandle resolve(String cName) {
        return switch (cName) {
            case "DestroyMagick" -> DestroyMagickHolder.MH;
            case "GetMagickResourceLimit" -> GetMagickResourceLimitHolder.MH;
            case "GetMagickVersion" -> GetMagickVersionHolder.MH;
            case "InitializeMagickEx" -> InitializeMagickExHolder.MH;
            case "SetMagickResourceLimit" -> SetMagickResourceLimitHolder.MH;
            default -> throw new IllegalArgumentException("Unknown symbol: " + cName);
        };
    }
    static final class DestroyMagickHolder {
        static final MethodHandle MH = NativeBindings.downcallCore("DestroyMagick", FunctionDescriptor.ofVoid());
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
    static final class SetMagickResourceLimitHolder {
        static final MethodHandle MH = NativeBindings.downcallCore(
                "SetMagickResourceLimit",
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.JAVA_INT, ValueLayout.JAVA_LONG));
    }
}
