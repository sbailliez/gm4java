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
package org.gm4java.engine;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;

import java.io.File;
import java.nio.file.Path;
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
}
