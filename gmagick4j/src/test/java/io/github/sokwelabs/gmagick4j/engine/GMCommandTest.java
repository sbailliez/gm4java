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
package io.github.sokwelabs.gmagick4j.engine;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;

import java.io.File;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;

class GMCommandTest {

    @Test
    void builders_produceExpectedSubcommands() {
        assertThat(GMCommand.convert().toCommandList()).containsExactly("convert");
        assertThat(GMCommand.identify().toCommandList()).containsExactly("identify");
        assertThat(GMCommand.composite().toCommandList()).containsExactly("composite");
        assertThat(GMCommand.mogrify().toCommandList()).containsExactly("mogrify");
        assertThat(GMCommand.of("montage").toCommandList()).containsExactly("montage");
    }

    @Test
    void of_rejectsBlankSubcommand() {
        assertThatThrownBy(() -> GMCommand.of("   ")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void fluentMethods_buildImmutableCommandList() {
        Path inPath = Path.of("in.png");
        Path outPath = Path.of("out.jpg");
        List<String> command = GMCommand.convert()
                .limitThreads(2)
                .input(inPath)
                .resize(300, 200)
                .resize("150x150>")
                .quality(85.5)
                .stripProfiles()
                .args("-colorspace", "RGB")
                .output(outPath)
                .toCommandList();

        assertThat(command).containsExactly(
                "convert",
                "-limit", "threads", "2",
                "in.png",
                "-resize", "300x200",
                "-resize", "150x150>",
                "-quality", "85.5",
                "+profile", "*",
                "-colorspace", "RGB",
                "out.jpg");
        assertThatThrownBy(() -> command.add("x")).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void identify_supportsFilePingAndFormat() {
        File file = new File("sample.png");
        assertThat(GMCommand.identify().ping().format("%w %h %m").input(file).output(file).toCommandList())
                .containsExactly("identify", "-ping", "-format", "%w %h %m", "sample.png", "sample.png");
    }

    @Test
    void validation_rejectsNonPositiveDimensionsAndThreads() {
        assertThatThrownBy(() -> GMCommand.convert().resize(0, 10)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> GMCommand.convert().resize(10, -1)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> GMCommand.convert().sizeHint(0, 10)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> GMCommand.convert().sizeHint(10, -1)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> GMCommand.convert().inputFrame(Path.of("a.gif"), -1))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> GMCommand.convert().inputFrame(new File("a.gif"), -1))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> GMCommand.convert().limitThreads(0)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> GMCommand.convert().quality(-0.1)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> GMCommand.convert().quality(100.1)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> GMCommand.convert().quality(Double.NaN)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> GMCommand.convert().quality(Double.POSITIVE_INFINITY))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> GMCommand.convert().flag("   ")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> GMCommand.convert().option("   ", "v")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> GMCommand.convert().resize("   ")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void sizeHintAndFrameSelection_appendExpectedArgs() {
        Path path = Path.of("anim.gif");
        File file = new File("doc.tiff");
        assertThat(GMCommand.convert()
                .sizeHint(200, 200)
                .inputFirstFrame(path)
                .inputFrame(file, 2)
                .inputFirstFrame(file)
                .toCommandList())
                .containsExactly("convert", "-size", "200x200", "anim.gif[0]", "doc.tiff[2]", "doc.tiff[0]");
    }

    @Test
    void execute_delegatesToExecutor() throws Exception {
        GMExecutor executor = mock(GMExecutor.class);
        List<String> expected = List.of("identify", "-ping", "a.png");
        when(executor.execute(expected)).thenReturn("300 500 PNG");

        String result = GMCommand.identify().ping().input(Path.of("a.png")).execute(executor);

        assertThat(result).isEqualTo("300 500 PNG");
        verify(executor).execute(expected);
    }

    @Test
    void execute_usesConfiguredAndExplicitTimeout() throws Exception {
        GMExecutor executor = mock(GMExecutor.class);
        List<String> expected = List.of("identify", "-ping", "a.png");
        Duration twoSeconds = Duration.ofSeconds(2);
        Duration tenSeconds = Duration.ofSeconds(10);
        when(executor.execute(expected, twoSeconds)).thenReturn("ok-2");
        when(executor.execute(expected, tenSeconds)).thenReturn("ok-10");

        GMCommand command = GMCommand.identify().ping().input(Path.of("a.png")).timeout(twoSeconds);
        assertThat(command.execute(executor)).isEqualTo("ok-2");
        assertThat(command.execute(executor, tenSeconds)).isEqualTo("ok-10");
        verify(executor).execute(expected, twoSeconds);
        verify(executor).execute(expected, tenSeconds);
    }

    @Test
    void extendedHelpers_buildExpectedArgumentsAndValidateInputs() {
        Path inPath = Path.of("in.png");
        File inFile = new File("in.jpg");
        Path outPath = Path.of("out.png");
        File outFile = new File("out.jpg");

        List<String> command = GMCommand.convert()
                .input("png", inPath)
                .input("jpeg", inFile)
                .autoOrient()
                .strip()
                .resize(300, 200, "^")
                .resizeWidth(400)
                .resizeHeight(500)
                .thumbnail(120, 120)
                .crop(100, 80, 10, -5)
                .background("white")
                .gravity("center")
                .extent(150, 150)
                .extent(200, 200, -10, 5)
                .trim()
                .borderColor("transparent")
                .border(0, 10)
                .fuzz(5.5, true)
                .fuzz(2.0, false)
                .transparent("#FFFFFF")
                .noDither()
                .colors(256)
                .colorspace("RGB")
                .interlace("Plane")
                .compose("CopyOpacity")
                .geometry("100x100+10+20!")
                .coalesce()
                .deconstruct()
                .define("jpeg:preserve-settings", "")
                .output("png", outPath)
                .output("jpeg", outFile)
                .outputInfo()
                .toCommandList();

        assertThat(command).containsExactly(
                "convert",
                "png:in.png",
                "jpeg:in.jpg",
                "-auto-orient",
                "-strip",
                "-resize", "300x200^",
                "-resize", "400x",
                "-resize", "x500",
                "-thumbnail", "120x120",
                "-crop", "100x80+10-5",
                "-background", "white",
                "-gravity", "center",
                "-extent", "150x150",
                "-extent", "200x200-10+5",
                "-trim",
                "-bordercolor", "transparent",
                "-border", "0x10",
                "-fuzz", "5.5%",
                "-fuzz", "2.0",
                "-transparent", "#FFFFFF",
                "+dither",
                "-colors", "256",
                "-colorspace", "RGB",
                "-interlace", "Plane",
                "-compose", "CopyOpacity",
                "-geometry", "100x100+10+20!",
                "-coalesce",
                "-deconstruct",
                "-define", "jpeg:preserve-settings=",
                "png:out.png",
                "jpeg:out.jpg",
                "info:-");

        assertThatThrownBy(() -> GMCommand.convert().input("bad:fmt", inPath))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> GMCommand.convert().output("bad fmt", outPath))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> GMCommand.convert().output("   ", outPath))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> GMCommand.convert().resizeWidth(0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> GMCommand.convert().resizeHeight(-1))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> GMCommand.convert().thumbnail(0, 10))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> GMCommand.convert().crop(10, 0, 0, 0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> GMCommand.convert().extent(0, 10))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> GMCommand.convert().border(-1, 0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> GMCommand.convert().border(0, -1))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> GMCommand.convert().fuzz(-1.0, false))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> GMCommand.convert().fuzz(101.0, true))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> GMCommand.convert().fuzz(Double.NaN, false))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> GMCommand.convert().colors(0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> GMCommand.convert().define("bad key", "v"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> GMCommand.convert().background("  "))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> GMCommand.convert().gravity("  "))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void executorDefaultTimeoutOverload_delegatesToExecute() throws Exception {
        List<String> cmd = List.of("ping");
        GMExecutor executor = new GMExecutor() {
            @Override
            public String execute(String command, String... arguments) {
                return "";
            }

            @Override
            public String execute(List<String> command) {
                return "default-ok";
            }
        };
        assertThat(executor.execute(cmd, Duration.ofSeconds(1))).isEqualTo("default-ok");
        assertThatThrownBy(() -> executor.execute(cmd, null)).isInstanceOf(NullPointerException.class);
    }
}
