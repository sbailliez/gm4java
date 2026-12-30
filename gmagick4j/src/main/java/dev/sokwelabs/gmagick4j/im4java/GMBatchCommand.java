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

import dev.sokwelabs.gmagick4j.engine.GMException;
import dev.sokwelabs.gmagick4j.engine.GMExecutor;
import org.im4java.core.ImageCommand;
import org.im4java.process.ErrorConsumer;
import org.im4java.process.OutputConsumer;
import org.jspecify.annotations.Nullable;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.LinkedList;
import java.util.Objects;

/**
 * This class wraps the GM command in interactive or batch mode.
 * <p>
 * Note: Does not support asynchronous mode; Does not support BufferedImage as output.
 *
 * @author Kenneth Xu
 */
public class GMBatchCommand extends ImageCommand {
    private final GMExecutor executor;
    private @Nullable OutputConsumer outputConsumer;
    private @Nullable ErrorConsumer errorConsumer;

    /**
     * Construct a new instance of {@link GMBatchCommand} that uses given executor to execute specified command.
     *
     * @param executor
     *            executor to execute the command
     * @param command
     *            command to be executed.
     */
    public GMBatchCommand(GMExecutor executor, String command) {
        super(Objects.requireNonNull(command, "command"));
        this.executor = Objects.requireNonNull(executor, "executor");
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void setOutputConsumer(@Nullable OutputConsumer pOutputConsumer) {
        super.setOutputConsumer(pOutputConsumer);
        this.outputConsumer = pOutputConsumer;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void setErrorConsumer(@Nullable ErrorConsumer pErrorConsumer) {
        super.setErrorConsumer(pErrorConsumer);
        this.errorConsumer = pErrorConsumer;
    }

    /**
     * {@inheritDoc}
     * <p>
     * This implementation uses {@link GMExecutor} to execute the command.
     */
    @Override
    @SuppressWarnings("NonApiType")
    protected int run(LinkedList<String> pArgs) throws Exception {
        int rc;
        try {
            String result = executor.execute(pArgs);
            if (outputConsumer != null && result != null) {
                outputConsumer.consumeOutput(stringToStream(result));
            }
            rc = 0;
        } catch (GMException e) {
            if (errorConsumer != null) {
                errorConsumer.consumeError(stringToStream(e.getMessage()));
            } else {
                throw e;
            }
            rc = 1;
        }
        finished(rc);
        return rc;
    }

    /**
     * Unlike other implementation of {@link ImageCommand}, {@link GMBatchCommand} uses {@link GMExecutor} instead of
     * starting a new GraphicsMagick process. This makes {@link #setSearchPath(String)} method useless. Calling this
     * method always result in {@link UnsupportedOperationException}.
     *
     * @param pSearchPath
     *            not used
     */
    @Override
    @Deprecated
    public void setSearchPath(@Nullable String pSearchPath) {
        throw new UnsupportedOperationException("GMBatchCommand does not support setSearchPath because it uses the"
                + " GMExecutor passed to the constructor instead of starting a GraphicsMagick process itself.");
    }

    private static InputStream stringToStream(@Nullable String s) {
        byte[] bytes = s == null ? new byte[0] : s.getBytes(StandardCharsets.UTF_8);
        return new ByteArrayInputStream(bytes);
    }
}
