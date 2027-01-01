/*
 * Copyright (c) 2026 the gmagick4j authors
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
package dev.sokwelabs.gmagick4j.ffm.raw;

import dev.sokwelabs.gmagick4j.ffm.enums.ResourceType;

/**
 * Sets the GraphicsMagick resource limits. GraphicsMagick keeps all of them for the process, but OpenMP keeps its number
 * of threads for each OS thread. Thus {@link ResourceType#THREADS} must be set again in each thread that calls
 * GraphicsMagick. Without this, the other threads use all the CPUs.
 */
public final class ResourceLimiter {
    private static final Object LOCK = new Object();
    private static final long NOT_SET = -1;
    private static final ThreadLocal<Long> APPLIED = ThreadLocal.withInitial(() -> NOT_SET);
    private static volatile long threads = NOT_SET;

    private ResourceLimiter() {
    }

    /**
     * Sets a limit for the process.
     *
     * @param type
     *            resource category
     * @param limit
     *            limit value
     * @return {@code false} if GraphicsMagick refuses the value
     */
    public static boolean set(ResourceType type, long limit) {
        synchronized (LOCK) {
            boolean accepted = MagickCoreRaw.setMagickResourceLimit(type.nativeValue(), limit) != 0;
            if (accepted && type == ResourceType.THREADS) {
                threads = limit;
            }
            return accepted;
        }
    }

    /**
     * Gives the limit of {@link ResourceType#THREADS} to OpenMP for the current thread. Call it immediately before a
     * native call. A virtual thread can continue on a different OS thread, so it sets the limit each time.
     */
    public static void applyToCurrentThread() {
        boolean virtual = Thread.currentThread().isVirtual();
        if (!virtual && APPLIED.get() == threads) {
            return;
        }
        synchronized (LOCK) {
            long limit = threads;
            if (limit == NOT_SET) {
                return;
            }
            MagickCoreRaw.setMagickResourceLimit(ResourceType.THREADS.nativeValue(), limit);
            if (!virtual) {
                APPLIED.set(limit);
            }
        }
    }
}
