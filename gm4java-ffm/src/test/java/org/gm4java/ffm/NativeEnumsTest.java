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
package org.gm4java.ffm;

import org.gm4java.ffm.enums.ChannelType;
import org.gm4java.ffm.enums.ClipPathUnits;
import org.gm4java.ffm.enums.ColorspaceType;
import org.gm4java.ffm.enums.CompositeOperator;
import org.gm4java.ffm.enums.CompressionType;
import org.gm4java.ffm.enums.DecorationType;
import org.gm4java.ffm.enums.DisposeType;
import org.gm4java.ffm.enums.ExceptionType;
import org.gm4java.ffm.enums.FillRule;
import org.gm4java.ffm.enums.FilterType;
import org.gm4java.ffm.enums.GravityType;
import org.gm4java.ffm.enums.ImageType;
import org.gm4java.ffm.enums.InterlaceType;
import org.gm4java.ffm.enums.LineCap;
import org.gm4java.ffm.enums.LineJoin;
import org.gm4java.ffm.enums.MetricType;
import org.gm4java.ffm.enums.MontageMode;
import org.gm4java.ffm.enums.NativeEnum;
import org.gm4java.ffm.enums.NoiseType;
import org.gm4java.ffm.enums.OrientationType;
import org.gm4java.ffm.enums.PaintMethod;
import org.gm4java.ffm.enums.PreviewType;
import org.gm4java.ffm.enums.QuantumOperator;
import org.gm4java.ffm.enums.RenderingIntent;
import org.gm4java.ffm.enums.ResolutionType;
import org.gm4java.ffm.enums.ResourceType;
import org.gm4java.ffm.enums.StorageType;
import org.gm4java.ffm.enums.StretchType;
import org.gm4java.ffm.enums.StyleType;
import org.gm4java.ffm.enums.VirtualPixelMethod;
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
