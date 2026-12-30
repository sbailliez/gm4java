/*
 * Copyright (c) 2011 Original Authors
 * Modified in 2026 by the gmagick4j authors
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
package dev.sokwelabs.gmagick4j.im4java;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.sokwelabs.gmagick4j.im4java.GMOperation.GeometryAnnotation;
import dev.sokwelabs.gmagick4j.im4java.GMOperation.Gravity;
import dev.sokwelabs.gmagick4j.im4java.GMOperation.RotationAnnotation;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;

class GMOperationTest {

    @TempDir
    Path tempDir;

    private GMOperation sut;

    @BeforeEach
    void setup() {
        sut = new GMOperation();
    }

    private File createdFile() throws IOException {
        Path file = Files.createTempFile(tempDir, "gmagick4j-", ".png");
        return file.toFile();
    }

    @Test
    void source_throwsException_whenFileIsNull_withoutMutatingArgs() {
        assertThatThrownBy(() -> sut.source((File) null, 1, 1)).isInstanceOf(IllegalArgumentException.class);
        assertThat(sut.getCmdArgs()).isEmpty();
        assertThatThrownBy(() -> sut.source((Path) null, 1, 1)).isInstanceOf(IllegalArgumentException.class);
        assertThat(sut.getCmdArgs()).isEmpty();
    }

    @Test
    void source_throwsException_whenFileDoesNotExist() {
        File missing = tempDir.resolve("missing.png").toFile();
        assertThatThrownBy(() -> sut.source(missing, 1, 1)).isInstanceOf(IOException.class);
    }

    @Test
    void source_omitsSize_whenWidthIsNull() throws Exception {
        sut.source(createdFile(), null, 1);
        assertThat(sut.getCmdArgs()).doesNotContain("-size");
    }

    @Test
    void source_omitsSize_whenWidthIsNotPositive() throws Exception {
        sut.source(createdFile(), 0, 1);
        assertThat(sut.getCmdArgs()).doesNotContain("-size");
    }

    @Test
    void source_omitsSize_whenHeightIsNull() throws Exception {
        sut.source(createdFile(), 1, null);
        assertThat(sut.getCmdArgs()).doesNotContain("-size");
    }

    @Test
    void source_omitsSize_whenHeightIsNotPositive() throws Exception {
        sut.source(createdFile(), 1, 0);
        assertThat(sut.getCmdArgs()).doesNotContain("-size");
    }

    @Test
    void source_acceptsPathOverload() throws Exception {
        Path source = Files.createTempFile(tempDir, "src-", ".png");
        sut.source(source, 800, 600);
        assertThat(sut.getCmdArgs()).containsExactly("-size", "800x600", source.toString());
    }

    @Test
    void source_pathOverloadThrows_whenMissing() {
        Path missing = tempDir.resolve("missing-path.png");
        assertThatThrownBy(() -> sut.source(missing, 10, 10)).isInstanceOf(IOException.class);
    }

    @Test
    void scale_throwsException_whenWidthIsNotPositive() {
        assertThatThrownBy(() -> sut.scale(0, 1, EnumSet.of(GeometryAnnotation.FitUsingAspectRatio)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void scale_throwsException_whenHeightIsNotPositive() {
        assertThatThrownBy(() -> sut.scale(1, 0, EnumSet.of(GeometryAnnotation.FitUsingAspectRatio)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void resize_deduplicatesAnnotations_andValidatesNullAnnotations() {
        sut.resize(100, 100, List.of(GeometryAnnotation.ForceDimensions, GeometryAnnotation.ForceDimensions));
        assertThat(sut.getCmdArgs()).containsExactly("-resize", "100x100!");
        assertThatThrownBy(() -> sut.resize(10, 10, null)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rotateAndQuality_validateFiniteAndRange() {
        assertThatThrownBy(() -> sut.rotate(Double.NaN, RotationAnnotation.Always))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> sut.rotate(Double.POSITIVE_INFINITY, RotationAnnotation.Always))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> sut.quality(-1)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> sut.quality(101)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> sut.quality(Double.NaN)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> sut.addRawArg(null)).isInstanceOf(NullPointerException.class);
    }

    @Test
    void resize_forceDisallowUpsample() {
        sut.resize(1, 1, EnumSet.of(GeometryAnnotation.ForceDimensions, GeometryAnnotation.DownsizeOnly));
        assertThat(sut.getCmdArgs()).contains("1x1!>");
    }

    @Test
    void resize_ratioDisallowUpsample() {
        sut.resize(1, 1, EnumSet.of(GeometryAnnotation.FitUsingAspectRatio, GeometryAnnotation.DownsizeOnly));
        assertThat(sut.getCmdArgs()).contains("1x1>");
    }

    @Test
    void resize_forceAllowUpsample() {
        sut.resize(1, 1, EnumSet.of(GeometryAnnotation.ForceDimensions));
        assertThat(sut.getCmdArgs()).contains("1x1!");
    }

    @Test
    void resize_ratioAllowUpsample() {
        sut.resize(1, 1, EnumSet.of(GeometryAnnotation.FitUsingAspectRatio));
        assertThat(sut.getCmdArgs()).contains("1x1");
    }

    @Test
    void resize_throwsException_whenNoAnnotationsSpecified() {
        assertThatThrownBy(() -> sut.resize(1, 1, EnumSet.noneOf(GeometryAnnotation.class)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void resize_throwsException_whenNoResizeModeSpecified() {
        assertThatThrownBy(() -> sut.resize(1, 1, EnumSet.of(GeometryAnnotation.DownsizeOnly)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void resize_throwsException_whenDownsizeOnlyAndUpsizeOnly() {
        assertThatThrownBy(() -> sut.resize(1, 1,
                EnumSet.of(GeometryAnnotation.FitUsingAspectRatio, GeometryAnnotation.DownsizeOnly,
                        GeometryAnnotation.UpsizeOnly)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining(" and ")
                .hasMessageContaining(" are mutually exclusive");
    }

    @Test
    void resize_throwsException_whenFitAndForce() {
        assertThatThrownBy(() -> sut.resize(1, 1,
                EnumSet.of(GeometryAnnotation.FitUsingAspectRatio, GeometryAnnotation.ForceDimensions)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void resize_throwsException_whenFillAndForce() {
        assertThatThrownBy(() -> sut.resize(1, 1,
                EnumSet.of(GeometryAnnotation.FillUsingAspectRatio, GeometryAnnotation.ForceDimensions)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void resize_throwsException_whenFitAndFill() {
        assertThatThrownBy(() -> sut.resize(1, 1,
                EnumSet.of(GeometryAnnotation.FitUsingAspectRatio, GeometryAnnotation.FillUsingAspectRatio)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rotate_throwsException_noAnnotation() {
        assertThatThrownBy(() -> sut.rotate(0.0, null)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rotate_annotation_widthLargerThanHeight() {
        sut.rotate(-90.0, RotationAnnotation.WidthExceedsHeightOnly);
        assertThat(sut.getCmdArgs()).contains("-90.0>");
    }

    @Test
    void gravity_setsTheGravity() {
        sut.gravity(Gravity.NorthEast);
        assertThat(sut.getCmdArgs()).contains("NorthEast");
    }

    @Test
    void gravity_throwsException_whenGravityIsNotDefined() {
        assertThatThrownBy(() -> sut.gravity((Gravity) null)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rotate_annotation_heightLargerThanWidth() {
        sut.rotate(90.0, RotationAnnotation.HeightExceedsWidthOnly);
        assertThat(sut.getCmdArgs()).contains("90.0<");
    }

    @Test
    void rotate_gmUnderstandsEnglishLocaleOnly() {
        Locale original = Locale.getDefault();
        try {
            Locale.setDefault(Locale.FRENCH);
            sut.rotate(-90.0, RotationAnnotation.WidthExceedsHeightOnly);
            assertThat(sut.getCmdArgs()).contains("-90.0>");
        } finally {
            Locale.setDefault(original);
        }
    }

    @Test
    void font_throwsException_whenStyleIsBlankOrNull() {
        assertThatThrownBy(() -> sut.font(null, 1, "white")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> sut.font("   ", 1, "white")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void font_throwsException_whenColorIsBlankOrNull() {
        assertThatThrownBy(() -> sut.font("arial", 1, null)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> sut.font("arial", 1, "   ")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void font_setsTypeSizeColor() {
        sut.font("arial", 12, "red");
        assertThat(sut.getCmdArgs()).containsExactly("-font", "arial", "-pointsize", "12", "-fill", "red");
    }

    @Test
    void drawText_throwsException_whenTextIsBlankOrNull() {
        assertThatThrownBy(() -> sut.drawText(null, 0, 0)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> sut.drawText("   ", 0, 0)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void drawText_drawsTextAtGivenPosition() {
        sut.drawText("message", 12, 13);
        assertThat(sut.getCmdArgs()).containsExactly("-draw", "text 12 13 'message'");
    }

    @Test
    void drawText_escapesSingleQuotesAndBackslashes() {
        sut.drawText("it's a \\test", 1, 2);
        assertThat(sut.getCmdArgs()).containsExactly("-draw", "text 1 2 'it\\'s a \\\\test'");
    }

    @Test
    void addImage_throwsException_whenFileOrPathIsNull() {
        assertThatThrownBy(() -> sut.addImage((File) null)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> sut.addImage((Path) null)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void scale_addsScaleOptionWithSize() {
        sut.scale(1, 1, EnumSet.of(GeometryAnnotation.FitUsingAspectRatio));
        assertThat(sut.getCmdArgs()).containsExactly("-scale", "1x1");
    }

    @Test
    void resize_serializes_whenParametersValid() throws Exception {
        File source = createdFile();
        File target = tempDir.resolve("target.png").toFile();

        sut.addRawArg("convert")
                .limitThreads(42)
                .source(source, 1600, 1200)
                .shave(1, 2);
        sut.resize(640, 480, EnumSet.of(GeometryAnnotation.ForceDimensions, GeometryAnnotation.DownsizeOnly))
                .rotate(90.0, RotationAnnotation.WidthExceedsHeightOnly)
                .crop(320, 240, 10, 20)
                .colorspace("COLORSPACE");
        sut.grayscale(8)
                .quality(86.12)
                .stripProfiles()
                .addImage(target);

        assertThat(sut.getCmdArgs()).isEqualTo(List.of(
                "convert",
                "-limit", "threads", "42",
                "-size", "1600x1200", source.getPath(),
                "-shave", "1x2",
                "-resize", "640x480!>",
                "-rotate", "90.0>",
                "-crop", "320x240+10+20",
                "-colorspace", "COLORSPACE",
                "-type", "Grayscale", "-depth", "8",
                "-quality", "86.12",
                "+profile", "*",
                target.getPath()));
    }
}
