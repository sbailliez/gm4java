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
package org.gm4java.engine.support;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.gm4java.engine.GMConnection;
import org.gm4java.engine.GMServiceException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.time.Duration;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/**
 * Test cases for {@link BasicGMConnection}.
 *
 * @author Kenneth Xu
 */
class BasicGMConnectionTest extends AbstractGMConnectionTest {
    private BasicGMConnection sut;

    @Override
    @BeforeEach
    void setup() throws Exception {
        super.setup();
        sut = new BasicGMConnection(process);
    }

    @Test
    void constructor_chokes_onNullProcess() {
        assertThatThrownBy(() -> new BasicGMConnection(null))
                .isInstanceOf(NullPointerException.class)
                .hasMessageContaining("process");
    }

    @Test
    void execute_timesOutAndDestroysProcess_whenCommandExceedsTimeout() throws Exception {
        BasicGMConnection timed = new BasicGMConnection(process, Duration.ofMillis(50));
        CountDownLatch destroyed = new CountDownLatch(1);
        doAnswer(invocation -> {
            destroyed.countDown();
            return null;
        }).when(process).destroy();
        when(reader.readLine()).thenAnswer(invocation -> {
            if (!destroyed.await(2, TimeUnit.SECONDS)) {
                throw new AssertionError("Process was not destroyed by timeout");
            }
            throw new IOException("Stream closed");
        });

        assertThatThrownBy(() -> timed.execute("convert"))
                .isInstanceOf(GMServiceException.class)
                .hasMessageContaining("timed out");
        verify(process).destroy();
    }

    @Test
    void execute_timesOut_whenReaderReturnsNullAfterDestroy() throws Exception {
        BasicGMConnection timed = new BasicGMConnection(process, Duration.ofMillis(50));
        CountDownLatch destroyed = new CountDownLatch(1);
        doAnswer(invocation -> {
            destroyed.countDown();
            return null;
        }).when(process).destroy();
        when(reader.readLine()).thenAnswer(invocation -> {
            destroyed.await(2, TimeUnit.SECONDS);
            return null;
        });

        assertThatThrownBy(() -> timed.execute("convert"))
                .isInstanceOf(GMServiceException.class)
                .hasMessageContaining("timed out");
        verify(process).destroy();
    }

    @Override
    protected GMConnection sut() {
        return sut;
    }
}
