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
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.sokwelabs.gmagick4j.engine.GMException;
import dev.sokwelabs.gmagick4j.engine.GMService;
import org.im4java.core.CommandException;
import org.im4java.core.IMOperation;
import org.im4java.process.ArrayListOutputConsumer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.awt.image.BufferedImage;
import java.util.Arrays;
import java.util.List;

import javax.imageio.ImageIO;

/**
 * Test cases for {@link GMBatchCommand}.
 *
 * @author Kenneth Xu
 */
@ExtendWith(MockitoExtension.class)
class GMBatchCommandTest {
    private static final String TARGET_IMAGE = "myimage_small.jpg";
    private static final String SOURCE_IMAGE = "myimage.jpg";

    @Mock
    private GMService service;

    @Test
    void constructor_rejectsNullArguments() {
        assertThatThrownBy(() -> new GMBatchCommand(null, "convert")).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new GMBatchCommand(service, null)).isInstanceOf(NullPointerException.class);
    }

    @Test
    void run_chokes_whenServiceChokes() throws Exception {
        GMBatchCommand sut = new GMBatchCommand(service, "bad");
        IMOperation op = new IMOperation();
        op.addImage(SOURCE_IMAGE);
        op.resize(800, 600);
        op.addImage(TARGET_IMAGE);
        String message = "bad command";
        when(service.execute(anyList())).thenThrow(new GMException(message));

        assertThatThrownBy(() -> sut.run(op))
                .isInstanceOf(CommandException.class)
                .hasMessageContaining(message);
    }

    @Test
    void run_handlesGMExceptionWithNullMessage_andCustomErrorConsumer() throws Exception {
        GMBatchCommand sut = new GMBatchCommand(service, "bad");
        IMOperation op = new IMOperation();
        op.addImage(SOURCE_IMAGE);
        when(service.execute(anyList())).thenThrow(new GMException(null, new RuntimeException("root")));
        assertThatThrownBy(() -> sut.run(op)).isInstanceOf(CommandException.class);
    }

    @Test
    void run_chokes_whenErrorConsumerIsNull() throws Exception {
        GMBatchCommand sut = new GMBatchCommand(service, "bad");
        IMOperation op = new IMOperation();
        op.addImage(SOURCE_IMAGE);
        op.resize(800, 600);
        op.addImage(TARGET_IMAGE);
        String message = "bad command";
        when(service.execute(anyList())).thenThrow(new GMException(message));
        sut.setErrorConsumer(null);

        assertThatThrownBy(() -> sut.run(op))
                .isInstanceOf(CommandException.class)
                .hasMessageContaining(message);
    }

    @Test
    void run_sendsCommandToService() throws Exception {
        String command = "convert";
        GMBatchCommand sut = new GMBatchCommand(service, command);
        IMOperation op = new IMOperation();
        op.addImage(SOURCE_IMAGE);
        op.resize(800, 600);
        op.addImage(TARGET_IMAGE);

        sut.run(op);

        verify(service).execute(List.of(command, SOURCE_IMAGE, "-resize", "800x600", TARGET_IMAGE));
    }

    @Test
    void run_works_whenOutputConsumerIsNull() throws Exception {
        String command = "convert";
        GMBatchCommand sut = new GMBatchCommand(service, command);
        IMOperation op = new IMOperation();
        op.addImage(SOURCE_IMAGE);
        op.resize(800, 600);
        op.addImage(TARGET_IMAGE);
        sut.setOutputConsumer(null);

        sut.run(op);

        verify(service).execute(List.of(command, SOURCE_IMAGE, "-resize", "800x600", TARGET_IMAGE));
    }

    @Test
    void run_returnsResultBack() throws Exception {
        String command = "identify";
        GMBatchCommand sut = new GMBatchCommand(service, command);
        IMOperation op = new IMOperation();
        op.ping();
        String format = "%m\n%W\n%H\n%g\n%z";
        op.format(format);
        op.addImage();
        ArrayListOutputConsumer output = new ArrayListOutputConsumer();
        sut.setOutputConsumer(output);
        when(service.execute(anyList())).thenReturn("JPEG\n800\n600\n800x600\n0\n");

        sut.run(op, SOURCE_IMAGE);

        verify(service).execute(List.of(command, "-ping", "-format", format, SOURCE_IMAGE));
        assertThat(output.getOutput()).containsExactly("JPEG", "800", "600", "800x600", "0");
    }

    @Test
    void run_handlesBufferedImageAsInput() throws Exception {
        String command = "convert";
        GMBatchCommand sut = new GMBatchCommand(service, command);
        BufferedImage image = ImageIO.read(getClass().getResourceAsStream("/a.png"));
        IMOperation op = new IMOperation();
        op.addImage();
        op.resize(80, 60);
        op.addImage();

        sut.run(op, image, TARGET_IMAGE);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<String>> captor = ArgumentCaptor.forClass(List.class);
        verify(service).execute(captor.capture());
        List<String> captured = captor.getValue();
        assertThat(captured).hasSize(5);
        assertThat(captured.get(0)).isEqualTo(command);
        assertThat(captured.get(1)).isNotBlank().isNotEqualTo(TARGET_IMAGE);
        assertThat(captured.subList(2, 5)).containsExactly("-resize", "80x60", TARGET_IMAGE);
    }

    @Test
    @SuppressWarnings("deprecation")
    void setSearchPath_throwsUnsupportedOperationException() {
        GMBatchCommand sut = new GMBatchCommand(service, "convert");
        assertThatThrownBy(() -> sut.setSearchPath("/usr/bin"))
                .isInstanceOf(UnsupportedOperationException.class);
    }
}
