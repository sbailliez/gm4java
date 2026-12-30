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

import io.github.sokwelabs.gmagick4j.ffm.enums.ChannelType;
import io.github.sokwelabs.gmagick4j.ffm.enums.ClipPathUnits;
import io.github.sokwelabs.gmagick4j.ffm.enums.ColorspaceType;
import io.github.sokwelabs.gmagick4j.ffm.enums.CompositeOperator;
import io.github.sokwelabs.gmagick4j.ffm.enums.CompressionType;
import io.github.sokwelabs.gmagick4j.ffm.enums.DecorationType;
import io.github.sokwelabs.gmagick4j.ffm.enums.DisposeType;
import io.github.sokwelabs.gmagick4j.ffm.enums.ExceptionType;
import io.github.sokwelabs.gmagick4j.ffm.enums.FillRule;
import io.github.sokwelabs.gmagick4j.ffm.enums.FilterType;
import io.github.sokwelabs.gmagick4j.ffm.enums.GravityType;
import io.github.sokwelabs.gmagick4j.ffm.enums.ImageType;
import io.github.sokwelabs.gmagick4j.ffm.enums.InterlaceType;
import io.github.sokwelabs.gmagick4j.ffm.enums.LineCap;
import io.github.sokwelabs.gmagick4j.ffm.enums.LineJoin;
import io.github.sokwelabs.gmagick4j.ffm.enums.MetricType;
import io.github.sokwelabs.gmagick4j.ffm.enums.MontageMode;
import io.github.sokwelabs.gmagick4j.ffm.enums.NativeEnum;
import io.github.sokwelabs.gmagick4j.ffm.enums.NoiseType;
import io.github.sokwelabs.gmagick4j.ffm.enums.OrientationType;
import io.github.sokwelabs.gmagick4j.ffm.enums.PaintMethod;
import io.github.sokwelabs.gmagick4j.ffm.enums.PreviewType;
import io.github.sokwelabs.gmagick4j.ffm.enums.QuantumOperator;
import io.github.sokwelabs.gmagick4j.ffm.enums.RenderingIntent;
import io.github.sokwelabs.gmagick4j.ffm.enums.ResolutionType;
import io.github.sokwelabs.gmagick4j.ffm.enums.ResourceType;
import io.github.sokwelabs.gmagick4j.ffm.enums.StorageType;
import io.github.sokwelabs.gmagick4j.ffm.enums.StretchType;
import io.github.sokwelabs.gmagick4j.ffm.enums.StyleType;
import io.github.sokwelabs.gmagick4j.ffm.enums.VirtualPixelMethod;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

class NativeEnumsTest {
    private static final List<Class<? extends NativeEnum>> ALL_ENUMS = List.of(
            ChannelType.class,
            ClipPathUnits.class,
            ColorspaceType.class,
            CompositeOperator.class,
            CompressionType.class,
            DecorationType.class,
            DisposeType.class,
            ExceptionType.class,
            FillRule.class,
            FilterType.class,
            GravityType.class,
            ImageType.class,
            InterlaceType.class,
            LineCap.class,
            LineJoin.class,
            MetricType.class,
            MontageMode.class,
            NoiseType.class,
            OrientationType.class,
            PaintMethod.class,
            PreviewType.class,
            QuantumOperator.class,
            RenderingIntent.class,
            ResolutionType.class,
            ResourceType.class,
            StorageType.class,
            StretchType.class,
            StyleType.class,
            VirtualPixelMethod.class);

    @Test
    @SuppressWarnings("unchecked")
    void roundTripsAllGeneratedNativeEnums() throws Exception {
        for (Class<? extends NativeEnum> enumType : ALL_ENUMS) {
            NativeEnum[] constants = enumType.getEnumConstants();
            assertThat(constants).isNotEmpty();

            Method fromNative = enumType.getMethod("fromNative", int.class);
            Method fromNativeOrDefault = enumType.getMethod("fromNativeOrDefault", int.class, enumType);

            NativeEnum first = constants[0];
            NativeEnum last = constants[constants.length - 1];

            Optional<NativeEnum> foundFirst = (Optional<NativeEnum>) fromNative.invoke(null, first.nativeValue());
            assertThat(foundFirst).isPresent();
            assertThat(foundFirst.get().nativeValue()).isEqualTo(first.nativeValue());

            Optional<NativeEnum> foundLast = (Optional<NativeEnum>) fromNative.invoke(null, last.nativeValue());
            assertThat(foundLast).isPresent();
            assertThat(foundLast.get().nativeValue()).isEqualTo(last.nativeValue());

            Optional<NativeEnum> missing = (Optional<NativeEnum>) fromNative.invoke(null, -999999);
            assertThat(missing).isEmpty();

            Object defaulted = fromNativeOrDefault.invoke(null, -999999, first);
            assertThat(defaulted).isSameAs(first);
        }
    }
}
