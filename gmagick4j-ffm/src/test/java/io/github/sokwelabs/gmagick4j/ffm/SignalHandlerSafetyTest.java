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

import io.github.sokwelabs.gmagick4j.ffm.enums.FilterType;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class SignalHandlerSafetyTest {
    private static final int C2_WARMUP_ITERATIONS = 25_000;
    private static final int NPE_ITERATIONS = 1_000;

    @Test
    void preservesHotSpotImplicitNullCheckSignalHandling() {
        NativeTestSupport.requireOrAssumeNative();

        byte[] png = GMFfm.run(session -> {
            var wand = session.newWand();
            wand.setSizeHint(32, 32)
                    .setBackgroundColor(session.newPixelWand("#336699"))
                    .readBytes(MagickWandIntegrationTest.createPng(session, 32, 32, "#336699"))
                    .resize(16, 16, FilterType.LANCZOS, 1.0);
            return wand.writeBytes("PNG");
        });
        assertThat(png).isNotEmpty();

        // Warm up a separate helper with non-null arguments so C2 compiles an implicit SIGSEGV null check
        int sum = 0;
        for (int i = 0; i < C2_WARMUP_ITERATIONS; i++) {
            sum += dereferenceLength("warmup");
        }
        assertThat(sum).isEqualTo(C2_WARMUP_ITERATIONS * "warmup".length());

        int npeCount = 0;
        for (int i = 0; i < NPE_ITERATIONS; i++) {
            try {
                dereferenceLength(null);
                throw new AssertionError("Should have thrown NullPointerException");
            } catch (NullPointerException expected) {
                npeCount++;
            }
        }
        assertThat(npeCount).isEqualTo(NPE_ITERATIONS);
    }

    private static int dereferenceLength(String value) {
        return value.length();
    }
}
