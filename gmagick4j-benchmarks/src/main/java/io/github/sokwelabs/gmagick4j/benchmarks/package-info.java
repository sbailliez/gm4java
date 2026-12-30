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
/**
 * On-demand JMH benchmark suite comparing {@code gmagick4j-client} (batch and streaming subprocesses)
 * against {@code gmagick4j-ffm} (in-process {@code libGraphicsMagickWand} FFM bindings).
 */
@NullMarked
package io.github.sokwelabs.gmagick4j.benchmarks;

import org.jspecify.annotations.NullMarked;
