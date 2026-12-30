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
package io.github.sokwelabs.gmagick4j.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Map;

class GMRecipeAndPipelineTest {

    @Test
    void recipe_autoSizeHintAndCoalesceBehavior() {
        GMRecipe thumb = GMRecipe.builder()
                .autoOrient()
                .strip()
                .stripProfiles()
                .resize(300, 200)
                .resize(150, 150, ">")
                .resizeWidth(400)
                .resizeHeight(500)
                .thumbnail(120, 120)
                .crop(80, 60, 10, -5)
                .background("white")
                .gravity("center")
                .extent(100, 100)
                .extent(110, 110, -2, 3)
                .trim()
                .borderColor("transparent")
                .border(2, 4)
                .quality(85)
                .fuzz(5.0, true)
                .transparent("white")
                .noDither()
                .colors(64)
                .colorspace("RGB")
                .interlace("Plane")
                .define("jpeg:preserve-settings", "")
                .flag("-normalize")
                .option("-depth", "8")
                .arg("+repage")
                .outputFormat(ImageFormat.WEBP)
                .timeout(Duration.ofSeconds(5))
                .build();

        assertThat(thumb.resolveSizeHint(ImageFormat.JPEG)).contains("800x1000");
        assertThat(thumb.resolveSizeHint(ImageFormat.PNG)).isEmpty();
        assertThat(thumb.singleFrameOnly()).isTrue();
        assertThat(thumb.outputFormat()).contains(ImageFormat.WEBP);
        assertThat(thumb.timeout()).contains(Duration.ofSeconds(5));
        assertThat(thumb.operations()).contains("-auto-orient", "-strip", "-resize", "300x200", "+repage");

        GMRecipe explicitHint = GMRecipe.builder()
                .resize(300, 300)
                .sizeHint(1000, 1000)
                .autoSizeHint(false)
                .build();
        assertThat(explicitHint.resolveSizeHint(ImageFormat.PNG)).contains("1000x1000");

        GMRecipe disabledHint = GMRecipe.builder()
                .resize(300, 300)
                .autoSizeHint(false)
                .build();
        assertThat(disabledHint.resolveSizeHint(ImageFormat.JPEG)).isEmpty();

        GMRecipe animated = GMRecipe.builder()
                .coalesce()
                .resize(100, 100)
                .deconstruct()
                .build();
        assertThat(animated.singleFrameOnly()).isFalse();

        GMRecipe forcedSingle = GMRecipe.builder()
                .coalesce()
                .singleFrameOnly(true)
                .build();
        assertThat(forcedSingle.singleFrameOnly()).isTrue();

        assertThatThrownBy(() -> GMRecipe.builder().outputFormat(ImageFormat.SVG))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> GMRecipe.builder().resize(0, 10))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> GMRecipe.builder().quality(101))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> GMRecipe.builder().fuzz(101, true))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> GMRecipe.builder().colors(0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> GMRecipe.builder().border(-1, 0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> GMRecipe.builder().resizeWidth(0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> GMRecipe.builder().resizeHeight(0))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void pipeline_buildsSingleDecodeMultiOutputCommandWithLargestSizeHint() {
        Path src = Path.of("in.jpg");
        Path large = Path.of("large.jpg");
        Path med = Path.of("med.webp");
        Path thumb = Path.of("thumb.png");

        GMRecipe normalize = GMRecipe.builder().autoOrient().strip().build();
        GMPipeline pipeline = GMPipeline.from(src)
                .apply(normalize)
                .stripProfiles()
                .resize(800, 600)
                .quality(85)
                .write(ImageFormat.JPEG, large)
                .resize(1200, 900, ">")
                .write(ImageFormat.WEBP, med)
                .thumbnail(200, 200)
                .write(thumb)
                .resizeWidth(100)
                .resizeHeight(100)
                .crop(50, 50, 1, -2)
                .background("white")
                .gravity("center")
                .extent(60, 60)
                .trim()
                .colorspace("RGB")
                .interlace("None")
                .flag("-normalize")
                .option("-depth", "8")
                .timeout(Duration.ofSeconds(15))
                .build();

        assertThat(pipeline.source()).isEqualTo(src);
        assertThat(pipeline.outputs()).containsExactly(large, med, thumb);
        assertThat(pipeline.timeout()).contains(Duration.ofSeconds(15));

        List<String> cmd = pipeline.toCommandList(ImageFormat.JPEG);
        assertThat(cmd).startsWith("convert", "-size", "2400x1800", "jpeg:in.jpg[0]", "-auto-orient", "-strip");
        assertThat(cmd).containsSequence("-write", "jpeg:large.jpg");
        assertThat(cmd).containsSequence("-write", "webp:med.webp");
        assertThat(cmd).containsSequence("thumb.png");

        assertThatThrownBy(() -> GMPipeline.from(src).build())
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> GMPipeline.from(src).write(ImageFormat.PDF, large))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> GMPipeline.from(src).resize(0, 10))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> GMPipeline.from(src).resizeWidth(0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> GMPipeline.from(src).resizeHeight(0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> GMPipeline.from(src).thumbnail(0, 10))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> GMPipeline.from(src).crop(0, 10, 0, 0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> GMPipeline.from(src).extent(0, 10))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> GMPipeline.from(src).quality(101))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> GMPipeline.from(src).background("   "))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> GMPipeline.from(src).write(thumb).execute())
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("detached");

        // Single-dimension JPEG shrink-on-load hints
        assertThat(GMRecipe.builder().resizeWidth(300).build().resolveSizeHint(ImageFormat.JPEG)).contains("600x");
        assertThat(GMRecipe.builder().resizeHeight(250).build().resolveSizeHint(ImageFormat.JPEG)).contains("x500");
        assertThat(GMPipeline.from(src).resizeWidth(300).write(thumb).build().toCommandList(ImageFormat.JPEG))
                .containsSequence("-size", "600x");
        assertThat(GMPipeline.from(src).resizeHeight(250).write(thumb).build().toCommandList(ImageFormat.JPEG))
                .containsSequence("-size", "x500");
    }

    @Test
    void imageOrientation_parsesCodesNamesAndSwapsDimensions() {
        assertThat(ImageOrientation.fromExifValue("1")).isEqualTo(ImageOrientation.TOP_LEFT);
        assertThat(ImageOrientation.fromExifValue("2")).isEqualTo(ImageOrientation.TOP_RIGHT);
        assertThat(ImageOrientation.fromExifValue("3")).isEqualTo(ImageOrientation.BOTTOM_RIGHT);
        assertThat(ImageOrientation.fromExifValue("4")).isEqualTo(ImageOrientation.BOTTOM_LEFT);
        assertThat(ImageOrientation.fromExifValue("5")).isEqualTo(ImageOrientation.LEFT_TOP);
        assertThat(ImageOrientation.fromExifValue("6")).isEqualTo(ImageOrientation.RIGHT_TOP);
        assertThat(ImageOrientation.fromExifValue("7")).isEqualTo(ImageOrientation.RIGHT_BOTTOM);
        assertThat(ImageOrientation.fromExifValue("8")).isEqualTo(ImageOrientation.LEFT_BOTTOM);
        assertThat(ImageOrientation.fromExifValue("RightTop")).isEqualTo(ImageOrientation.RIGHT_TOP);
        assertThat(ImageOrientation.fromExifValue("")).isEqualTo(ImageOrientation.UNDEFINED);
        assertThat(ImageOrientation.fromExifValue(null)).isEqualTo(ImageOrientation.UNDEFINED);
        assertThat(ImageOrientation.fromExifValue("99")).isEqualTo(ImageOrientation.UNDEFINED);

        assertThat(ImageOrientation.RIGHT_TOP.exifCode()).isEqualTo(6);
        assertThat(ImageOrientation.RIGHT_TOP.swapsDimensions()).isTrue();
        assertThat(ImageOrientation.TOP_LEFT.swapsDimensions()).isFalse();

        ImageMetadata rotated = ImageMetadata.parse("300\n500\nJPEG\n1\nDirectClass\nORIENT=6\n");
        assertThat(rotated.orientation()).isEqualTo(ImageOrientation.RIGHT_TOP);
        assertThat(rotated.orientedWidth()).isEqualTo(500);
        assertThat(rotated.orientedHeight()).isEqualTo(300);

        ImageMetadata normal = ImageMetadata.parse("300\n500\nPNG\n1\nGrayscale\nORIENT=\n");
        assertThat(normal.orientation()).isEqualTo(ImageOrientation.UNDEFINED);
        assertThat(normal.orientedWidth()).isEqualTo(300);
        assertThat(normal.orientedHeight()).isEqualTo(500);
    }

    @Test
    void imageMetadata_parsesValidAndRejectsInvalid() {
        ImageMetadata meta = ImageMetadata.parse("300\n500\nPNG\n1\nGrayscale\n");
        assertThat(meta.width()).isEqualTo(300);
        assertThat(meta.height()).isEqualTo(500);
        assertThat(meta.format()).isEqualTo(ImageFormat.PNG);
        assertThat(meta.rawFormat()).isEqualTo("PNG");
        assertThat(meta.frames()).isEqualTo(1);
        assertThat(meta.imageClass()).isEqualTo("Grayscale");
        assertThat(meta.isAnimated()).isFalse();

        ImageMetadata anim = new ImageMetadata(10, 10, ImageFormat.GIF, "GIF", 3, "PseudoClass");
        assertThat(anim.isAnimated()).isTrue();

        ImageMetadata pingRotated = ImageMetadata.parse("4000\n3000\nJPEG\n1\nORIENT=6\n");
        assertThat(pingRotated.width()).isEqualTo(4000);
        assertThat(pingRotated.height()).isEqualTo(3000);
        assertThat(pingRotated.format()).isEqualTo(ImageFormat.JPEG);
        assertThat(pingRotated.frames()).isEqualTo(1);
        assertThat(pingRotated.imageClass()).isEmpty();
        assertThat(pingRotated.orientation()).isEqualTo(ImageOrientation.RIGHT_TOP);
        assertThat(pingRotated.orientedWidth()).isEqualTo(3000);
        assertThat(pingRotated.orientedHeight()).isEqualTo(4000);

        ImageMetadata pingHeif = ImageMetadata.parse("3000\n4000\nHEIC\n1\nORIENT=6\n");
        assertThat(pingHeif.orientation()).isEqualTo(ImageOrientation.TOP_LEFT);
        assertThat(pingHeif.orientedWidth()).isEqualTo(3000);

        ImageMetadata pingNormal = ImageMetadata.parse("4000\n3000\nPNG\n1\nORIENT=\n");
        assertThat(pingNormal.imageClass()).isEmpty();
        assertThat(pingNormal.orientation()).isEqualTo(ImageOrientation.UNDEFINED);

        ImageMetadata pingMultiFrame = ImageMetadata.parse("200\n200\nGIF\n3\nORIENT=\n200\n200\nGIF\n3\nORIENT=\n");
        assertThat(pingMultiFrame.frames()).isEqualTo(3);
        assertThat(pingMultiFrame.isAnimated()).isTrue();
        assertThat(pingMultiFrame.imageClass()).isEmpty();

        assertThatThrownBy(() -> ImageMetadata.parse("300\n500\nPNG"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new ImageMetadata(-1, 10, ImageFormat.PNG, "PNG", 1, "x"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void gmResult_supportsPatternMatchingAndOrElseThrow() {
        GMResult<String> ok = new GMResult.Ok<>("done");
        assertThat(ok.isOk()).isTrue();
        assertThat(ok.valueOpt()).contains("done");
        assertThat(ok.orElseThrow()).isEqualTo("done");

        GMResult<String> invalid = new GMResult.InvalidImage<>("bad", new IllegalArgumentException("x"));
        GMResult<String> timedOut = new GMResult.TimedOut<>(Duration.ofSeconds(1), "timeout");
        GMResult<String> limit = new GMResult.ResourceLimitExceeded<>("limit");
        GMResult<String> failed = new GMResult.Failed<>("boom", null);

        for (GMResult<String> failure : List.of(invalid, timedOut, limit, failed)) {
            assertThat(failure.isOk()).isFalse();
            assertThat(failure.valueOpt()).isEmpty();
            assertThatThrownBy(failure::orElseThrow)
                    .isInstanceOf(GMClientException.class)
                    .satisfies(ex -> assertThat(((GMClientException) ex).result()).isSameAs(failure));
        }
    }

    @Test
    void config_validatesAndAppliesDefaults() {
        GMClientConfig defaults = GMClientConfig.defaults();
        assertThat(defaults.gmPath()).isEqualTo("gm");
        assertThat(defaults.environment()).containsEntry("OMP_NUM_THREADS", "1");
        assertThat(defaults.sniffInputs()).isTrue();
        assertThat(defaults.asyncReplacement()).isTrue();

        ClientExecutionListener listener = event -> {
        };
        GMClientConfig custom = GMClientConfig.builder()
                .gmPath(Path.of("/opt/gm"))
                .fastLaneWorkers(3)
                .slowLaneWorkers(5)
                .borrowTimeout(Duration.ofSeconds(2))
                .fastLaneTimeout(Duration.ofSeconds(3))
                .slowLaneTimeout(Duration.ofSeconds(15))
                .maxWorkerUses(50)
                .maxWorkerLifetime(Duration.ofMinutes(10))
                .maxWorkerRssBytes(128L * 1024L * 1024L)
                .maxOutputChars(8192)
                .maxStreamingOutputBytes(1024L * 1024L)
                .sniffInputs(false)
                .asyncReplacement(false)
                .executionListener(listener)
                .openMpThreads(2)
                .tempDirectory(Path.of("/tmp"))
                .memoryLimit("256MiB")
                .mapLimit("512MiB")
                .diskLimit("1GiB")
                .pixelsLimit("100MP")
                .widthLimit("10KP")
                .heightLimit("10KP")
                .environment(Map.of("FOO", "BAR"))
                .build();

        assertThat(custom.gmPath()).isEqualTo("/opt/gm");
        assertThat(custom.executionListener()).isSameAs(listener);
        assertThat(custom.fastLaneWorkers()).isEqualTo(3);
        assertThat(custom.slowLaneWorkers()).isEqualTo(5);
        assertThat(custom.environment())
                .containsEntry("OMP_NUM_THREADS", "2")
                .containsEntry("MAGICK_TMPDIR", "/tmp")
                .containsEntry("MAGICK_LIMIT_MEMORY", "256MiB")
                .containsEntry("MAGICK_LIMIT_MAP", "512MiB")
                .containsEntry("MAGICK_LIMIT_DISK", "1GiB")
                .containsEntry("MAGICK_LIMIT_PIXELS", "100MP")
                .containsEntry("MAGICK_LIMIT_WIDTH", "10KP")
                .containsEntry("MAGICK_LIMIT_HEIGHT", "10KP")
                .containsEntry("FOO", "BAR");

        assertThatThrownBy(() -> GMClientConfig.builder().fastLaneWorkers(0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> GMClientConfig.builder().slowLaneWorkers(0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> GMClientConfig.builder().maxWorkerUses(-1))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> GMClientConfig.builder().maxWorkerRssBytes(-1))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> GMClientConfig.builder().maxOutputChars(-1))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> GMClientConfig.builder().maxStreamingOutputBytes(0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> GMClientConfig.builder().openMpThreads(0))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void gmClient_needsSafeModeMatchesSemverRules() {
        assertThat(GMClient.needsSafeMode("1.3.21")).isTrue();
        assertThat(GMClient.needsSafeMode("1.2.99")).isTrue();
        assertThat(GMClient.needsSafeMode("0.9.0")).isTrue();
        assertThat(GMClient.needsSafeMode("1.3.22")).isFalse();
        assertThat(GMClient.needsSafeMode("1.3.49")).isFalse();
        assertThat(GMClient.needsSafeMode("1.4.0")).isFalse();
        assertThat(GMClient.needsSafeMode("2.0.0")).isFalse();
        assertThat(GMClient.needsSafeMode("unknown")).isFalse();
    }
}
