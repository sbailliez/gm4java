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
package dev.sokwelabs.gmagick4j.engine.support;

/**
 * Defines the behavior of the {@link PooledGMService#getConnection()} method when the pool is exhausted.
 *
 * @see GMConnectionPoolConfig#getWhenExhaustedAction()
 */
public enum WhenExhaustedAction {
    /**
     * Throw a {@link java.util.NoSuchElementException}.
     */
    FAIL,

    /**
     * Blocks until a new or idle connection is available. Or fail if maxWait is positive and passed.
     */
    BLOCK,

    /**
     * Create a new connection and return it (essentially making maxActive meaningless).
     *
     * @deprecated Apache Commons Pool 2 removed {@code WHEN_EXHAUSTED_GROW}. When selected, this maps to an unlimited
     *             pool ({@code maxTotal = -1}) with {@code blockWhenExhausted = false}.
     */
    @Deprecated
    GROW
}
