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
package io.github.sokwelabs.gmagick4j.engine.support;

import io.github.sokwelabs.gmagick4j.engine.GMException;
import io.github.sokwelabs.gmagick4j.engine.GMExecutionListener;
import io.github.sokwelabs.gmagick4j.engine.GMExecutionListener.ExecutionEvent;
import io.github.sokwelabs.gmagick4j.engine.GMExecutionListener.Outcome;
import io.github.sokwelabs.gmagick4j.engine.GMOutputLimitExceededException;
import io.github.sokwelabs.gmagick4j.engine.GMTimeoutException;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.time.Duration;
import java.util.List;

/**
 * Shared helpers for classifying outcomes and safely notifying {@link GMExecutionListener}.
 */
final class ExecutionSupport {
    private static final Logger LOGGER = LoggerFactory.getLogger(ExecutionSupport.class);

    private ExecutionSupport() {
    }

    static String extractSubcommand(@Nullable String command) {
        if (command == null) {
            return "";
        }
        String trimmed = command.trim();
        if (trimmed.isEmpty()) {
            return "";
        }
        int end = 0;
        while (end < trimmed.length() && !Character.isWhitespace(trimmed.charAt(end))) {
            end++;
        }
        return trimmed.substring(0, end);
    }

    static String extractSubcommand(@Nullable List<String> command) {
        if (command == null || command.isEmpty()) {
            return "";
        }
        String first = command.getFirst();
        return first == null ? "" : first.trim();
    }

    static Outcome classify(Throwable throwable) {
        if (throwable instanceof GMTimeoutException) {
            return Outcome.TIMEOUT;
        }
        if (throwable instanceof GMOutputLimitExceededException) {
            return Outcome.OUTPUT_LIMIT_EXCEEDED;
        }
        if (throwable instanceof IOException) {
            return Outcome.IO_ERROR;
        }
        if (throwable instanceof GMException) {
            return Outcome.GM_ERROR;
        }
        return Outcome.SERVICE_ERROR;
    }

    static void notify(
            GMExecutionListener listener,
            String command,
            Duration borrowWait,
            Duration executionDuration,
            Outcome outcome) {
        if (GMExecutionListener.NOOP.equals(listener)) {
            return;
        }
        try {
            listener.onExecution(new ExecutionEvent(command, borrowWait, executionDuration, outcome));
        } catch (RuntimeException e) {
            LOGGER.debug("GMExecutionListener threw an exception: {}", e.getMessage(), e);
        }
    }
}
