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

/**
 * Operational metrics snapshot for a {@link GMClient}.
 *
 * @param fastLaneActive
 *            active workers in the fast-lane bulkhead
 * @param fastLaneIdle
 *            idle workers in the fast-lane bulkhead
 * @param slowLaneActive
 *            active workers in the slow-lane bulkhead
 * @param slowLaneIdle
 *            idle workers in the slow-lane bulkhead
 * @param workersCreated
 *            total batch workers created across both lanes
 * @param workersRetiredForRss
 *            total workers retired because RSS exceeded {@code maxWorkerRssBytes}
 * @param workersRetiredForUseCount
 *            total workers retired because command count reached {@code maxWorkerUses}
 * @param workersRetiredForLifetime
 *            total workers retired because age reached {@code maxWorkerLifetime}
 * @param workersDestroyedOnError
 *            total workers destroyed after fatal protocol, timeout, or output errors
 * @param streamingExecutions
 *            total zero-temp-file streaming pipe executions
 */
public record ClientStats(
        int fastLaneActive,
        int fastLaneIdle,
        int slowLaneActive,
        int slowLaneIdle,
        long workersCreated,
        long workersRetiredForRss,
        long workersRetiredForUseCount,
        long workersRetiredForLifetime,
        long workersDestroyedOnError,
        long streamingExecutions) {
}
