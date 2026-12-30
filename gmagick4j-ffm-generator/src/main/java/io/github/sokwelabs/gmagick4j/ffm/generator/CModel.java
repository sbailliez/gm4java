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
package io.github.sokwelabs.gmagick4j.ffm.generator;

import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Map;

/**
 * Immutable data model representing C enums, functions, and exclusions extracted from GraphicsMagick headers.
 */
public final class CModel {
    private CModel() {
    }

    /**
     * Categorized C ABI type kind supported by the generated FFM bindings.
     */
    public enum CTypeKind {
        /** C {@code void}. */
        VOID,
        /** C signed 32-bit integer ({@code int}, {@code signed int}). */
        INT,
        /** C unsigned 32-bit integer ({@code unsigned int}). */
        UINT,
        /** C signed platform {@code long} (8 bytes on LP64, 4 bytes on LLP64). */
        LONG,
        /** C unsigned platform {@code unsigned long} (8 bytes on LP64, 4 bytes on LLP64). */
        ULONG,
        /** C unsigned pointer-sized {@code size_t} (8 bytes on all 64-bit platforms). */
        SIZE_T,
        /** C signed pointer-sized {@code ssize_t} (8 bytes on all 64-bit platforms). */
        SSIZE_T,
        /** Fixed-width signed 64-bit integer ({@code magick_int64_t}). */
        INT64,
        /** Fixed-width unsigned 64-bit integer ({@code magick_uint64_t}). */
        UINT64,
        /** C {@code double}. */
        DOUBLE,
        /** Any C pointer type. */
        POINTER,
        /** A known GraphicsMagick typedef enum (32-bit C {@code int}). */
        ENUM;

        /**
         * Returns whether this type is mapped to Java {@code long} (64-bit carrier).
         *
         * @return {@code true} for {@code long}, {@code unsigned long}, {@code size_t}, {@code ssize_t},
         *         {@code magick_int64_t}, and {@code magick_uint64_t}
         */
        public boolean isLongCarrier() {
            return switch (this) {
                case LONG, ULONG, SIZE_T, SSIZE_T, INT64, UINT64 -> true;
                case VOID, INT, UINT, DOUBLE, POINTER, ENUM -> false;
            };
        }

        /**
         * Returns whether this type is an unsigned integer mapped to Java {@code long}.
         *
         * @return {@code true} for {@code unsigned long}, {@code size_t}, and {@code magick_uint64_t}
         */
        public boolean isUnsignedLongOrSize() {
            return this == ULONG || this == SIZE_T || this == UINT64;
        }

        /**
         * Returns whether this type uses the platform C {@code long} width (4 bytes on Windows LLP64).
         *
         * @return {@code true} for {@code long} and {@code unsigned long}
         */
        public boolean isPlatformCLong() {
            return this == LONG || this == ULONG;
        }

        /**
         * Returns whether this type is unsigned platform C {@code unsigned long}.
         *
         * @return {@code true} for {@code unsigned long}
         */
        public boolean isUnsignedPlatformCLong() {
            return this == ULONG;
        }
    }

    /**
     * A single C enumerator name and evaluated integer value.
     *
     * @param cName
     *            original C enumerator identifier
     * @param value
     *            evaluated integer value
     */
    public record EnumConstant(String cName, int value) {
    }

    /**
     * A C typedef enum definition.
     *
     * @param cName
     *            original C typedef name
     * @param constants
     *            ordered list of enumerators
     */
    public record EnumDef(String cName, List<EnumConstant> constants) {
    }

    /**
     * A C function parameter.
     *
     * @param name
     *            parameter name (synthesized when unnamed in the header)
     * @param cType
     *            raw C qualified type string
     * @param kind
     *            mapped FFM type kind
     * @param enumName
     *            original C enum typedef name when {@link #kind()} is {@link CTypeKind#ENUM}
     */
    public record ParamDef(String name, String cType, CTypeKind kind, @Nullable String enumName) {
    }

    /**
     * A C function declaration targeting a generated raw binding class.
     *
     * @param targetClass
     *            generated raw binding group ({@code MagickCoreRaw}, {@code MagickWandRaw}, {@code PixelWandRaw},
     *            or {@code DrawingWandRaw})
     * @param cName
     *            exact C linker symbol name
     * @param returnCType
     *            raw C return type string
     * @param returnKind
     *            mapped FFM return type kind
     * @param returnEnumName
     *            original C enum typedef name when {@link #returnKind()} is {@link CTypeKind#ENUM}
     * @param params
     *            ordered parameter list
     */
    public record FunctionDef(
            String targetClass,
            String cName,
            String returnCType,
            CTypeKind returnKind,
            @Nullable String returnEnumName,
            List<ParamDef> params) {
    }

    /**
     * A header symbol intentionally excluded from generated FFM bindings.
     *
     * @param cName
     *            C symbol name
     * @param reason
     *            human-readable exclusion reason
     */
    public record ExcludedSymbol(String cName, String reason) {
    }

    /**
     * Parsed subset of GraphicsMagick headers ready for manifest validation and code generation.
     *
     * @param enums
     *            map of C enum typedef name to {@link EnumDef}
     * @param functions
     *            map of C linker symbol name to {@link FunctionDef}
     * @param excluded
     *            symbols skipped for ABI safety or server-suitability reasons
     */
    public record ParsedHeaderApi(
            Map<String, EnumDef> enums,
            Map<String, FunctionDef> functions,
            List<ExcludedSymbol> excluded) {
    }
}
