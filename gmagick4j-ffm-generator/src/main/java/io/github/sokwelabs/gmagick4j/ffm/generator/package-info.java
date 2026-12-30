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
 * Build-time code generator that parses the Clang JSON AST of GraphicsMagick's {@code wand/wand_api.h} header,
 * validates a declarative API manifest, and emits Checkstyle-compliant Java 25 FFM raw bindings, type-safe C enums,
 * and safe wand wrapper base classes.
 */
@NullMarked
package io.github.sokwelabs.gmagick4j.ffm.generator;

import org.jspecify.annotations.NullMarked;
