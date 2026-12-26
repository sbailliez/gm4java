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

import org.gm4java.engine.GMException;
import org.gm4java.engine.GMServiceException;
import org.jspecify.annotations.Nullable;

import java.io.IOException;
import java.util.List;
import java.util.Objects;

/**
 * Implementation of {@link org.gm4java.engine.GMConnection} that is used by {@link PooledGMService}.
 *
 * @author Kenneth Xu
 */
class PooledGMConnection extends BasicGMConnection {
    private final GMConnectionPool pool;
    private int count;
    private @Nullable Throwable exception;

    PooledGMConnection(GMConnectionPool pool) throws GMServiceException {
        super(Objects.requireNonNull(pool, "pool").createProcess(), pool.getCommandTimeout());
        this.pool = pool;
    }

    @Override
    protected String execute(@Nullable String command, List<String> arguments)
            throws IOException, GMException, GMServiceException {
        count++;
        try {
            return super.execute(command, arguments);
        } catch (IOException | GMException e) {
            throw e;
        } catch (GMServiceException | RuntimeException | Error e) {
            exception = e;
            throw e;
        }
    }

    /**
     * Checks whether the underlying GraphicsMagick process responds to a {@code ping} without counting against
     * {@code evictAfterNumberOfUse}.
     *
     * @return {@code true} if the process responded successfully
     */
    boolean ping() {
        try {
            super.execute("ping", List.of());
            return true;
        } catch (Exception e) {
            exception = e;
            return false;
        }
    }

    boolean isHealthy() {
        if (exception != null || !isAlive()) {
            return false;
        }
        int limit = pool.getEvictAfterNumberOfUse();
        return limit <= 0 || count <= limit;
    }

    void ensureHealthy() throws GMServiceException {
        if (exception != null) {
            throw new GMServiceException(exception.getMessage(), exception);
        }
        if (!isAlive()) {
            throw new GMServiceException("Underlying GraphicsMagick process is no longer alive.");
        }
        int limit = pool.getEvictAfterNumberOfUse();
        if (limit > 0 && count > limit) {
            throw new GMServiceException(String.format(
                    "Instance is stale, executed %d commands which exceeded the %d limit.", count, limit));
        }
    }
}
