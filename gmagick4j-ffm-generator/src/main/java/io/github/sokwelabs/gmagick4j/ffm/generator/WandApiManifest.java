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

import io.github.sokwelabs.gmagick4j.ffm.generator.CModel.CTypeKind;
import io.github.sokwelabs.gmagick4j.ffm.generator.CModel.FunctionDef;
import io.github.sokwelabs.gmagick4j.ffm.generator.CModel.ParamDef;
import io.github.sokwelabs.gmagick4j.ffm.generator.CModel.ParsedHeaderApi;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Declarative manifest defining which GraphicsMagick C enums are generated and which Wand functions are promoted
 * into fluent safe wrapper base classes. Every entry is strictly validated against the parsed Clang AST.
 */
public final class WandApiManifest {
    private final List<EnumMapping> enums;
    private final List<MethodSpec> magickWandMethods;
    private final List<MethodSpec> pixelWandMethods;
    private final List<MethodSpec> drawingWandMethods;

    private WandApiManifest(
            List<EnumMapping> enums,
            List<MethodSpec> magickWandMethods,
            List<MethodSpec> pixelWandMethods,
            List<MethodSpec> drawingWandMethods) {
        this.enums = List.copyOf(enums);
        this.magickWandMethods = List.copyOf(magickWandMethods);
        this.pixelWandMethods = List.copyOf(pixelWandMethods);
        this.drawingWandMethods = List.copyOf(drawingWandMethods);
    }

    /**
     * Calling-convention template for generating safe wrapper methods over raw C functions.
     */
    public enum WrapperKind {
        /** Returns {@code unsigned int} ({@code MagickPassFail}): checks pass and throws on failure, returns {@code this}. */
        PASS_FAIL,
        /** Returns {@code void}: invokes raw function and returns {@code this}. */
        VOID_MUTATOR,
        /** Returns heap-allocated {@code char*}; copies to Java {@link String} and calls {@code MagickRelinquishMemory}. */
        OWNED_STRING,
        /** Returns static {@code const char*}; copies to Java {@link String} without freeing. */
        CONST_STRING,
        /** Returns a primitive numeric value ({@code int}, {@code long}, {@code double}). */
        PRIMITIVE_GETTER,
        /** Returns a mapped GraphicsMagick enum value. */
        ENUM_GETTER,
        /** Returns {@code unsigned int} boolean ({@code 0} = {@code false}, non-zero = {@code true}). */
        BOOL_GETTER
    }

    /**
     * Mapping from a C typedef enum name to its generated Java enum simple name.
     *
     * @param cName
     *            original C typedef name
     * @param javaName
     *            target Java enum name
     */
    public record EnumMapping(String cName, String javaName) {
    }

    /**
     * Manifest entry describing one generated wrapper method.
     *
     * @param cName
     *            C linker symbol name
     * @param javaName
     *            Java method name on the generated base class
     * @param kind
     *            calling-convention template
     * @param paramNames
     *            Java parameter names (excluding the leading wand handle parameter)
     * @param stringParams
     *            parameter names explicitly typed as UTF-8 C strings (e.g. {@code const unsigned char *})
     * @param boolParams
     *            parameter names explicitly typed as Java {@code boolean}
     * @param doc
     *            Javadoc summary sentence
     */
    public record MethodSpec(
            String cName,
            String javaName,
            WrapperKind kind,
            List<String> paramNames,
            Set<String> stringParams,
            Set<String> boolParams,
            String doc) {
    }

    /**
     * Parses a manifest JSON document.
     *
     * @param json
     *            manifest JSON text
     * @return parsed manifest
     */
    public static WandApiManifest parse(String json) {
        Map<String, @Nullable Object> root = MinimalJson.parseObject(json);
        List<EnumMapping> enums = parseEnums(root.get("enums"));
        List<MethodSpec> magick = parseMethods(root.get("magickWand"));
        List<MethodSpec> pixel = parseMethods(root.get("pixelWand"));
        List<MethodSpec> drawing = parseMethods(root.get("drawingWand"));
        return new WandApiManifest(enums, magick, pixel, drawing);
    }

    /** Returns the configured C-to-Java enum mappings. @return enum mappings */
    public List<EnumMapping> enums() {
        return enums;
    }

    /** Returns the configured {@code MagickWandBase} methods. @return method specifications */
    public List<MethodSpec> magickWandMethods() {
        return magickWandMethods;
    }

    /** Returns the configured {@code PixelWandBase} methods. @return method specifications */
    public List<MethodSpec> pixelWandMethods() {
        return pixelWandMethods;
    }

    /** Returns the configured {@code DrawingWandBase} methods. @return method specifications */
    public List<MethodSpec> drawingWandMethods() {
        return drawingWandMethods;
    }

    /**
     * Validates that every enum and method in this manifest exists in the parsed C header AST with compatible types.
     *
     * @param api
     *            parsed C header API
     * @throws IllegalStateException
     *             if any entry is missing or incompatible
     */
    public void validateAgainst(ParsedHeaderApi api) {
        Map<String, String> enumJavaNames = new LinkedHashMap<>();
        for (EnumMapping mapping : enums) {
            if (!api.enums().containsKey(mapping.cName())) {
                throw new IllegalStateException("Manifest enum missing from headers: " + mapping.cName());
            }
            enumJavaNames.put(mapping.cName(), mapping.javaName());
        }
        validateGroup("magickWand", "MagickWand", magickWandMethods, api, enumJavaNames);
        validateGroup("pixelWand", "PixelWand", pixelWandMethods, api, enumJavaNames);
        validateGroup("drawingWand", "DrawingWand", drawingWandMethods, api, enumJavaNames);
    }

    private static void validateGroup(
            String group,
            String expectedWandType,
            List<MethodSpec> specs,
            ParsedHeaderApi api,
            Map<String, String> enumJavaNames) {
        for (MethodSpec spec : specs) {
            FunctionDef fn = api.functions().get(spec.cName());
            if (fn == null) {
                throw new IllegalStateException("Manifest method " + group + "." + spec.cName() + " missing from AST");
            }
            if (fn.params().isEmpty() || !isExpectedWandReceiver(fn.params().getFirst(), expectedWandType)) {
                String actual = fn.params().isEmpty() ? "<none>" : fn.params().getFirst().cType();
                throw new IllegalStateException("Manifest method " + spec.cName() + " expected receiver "
                        + expectedWandType + " *, found " + actual);
            }
            int expectedParams = fn.params().size() - 1;
            if (spec.paramNames().size() != expectedParams) {
                throw new IllegalStateException("Manifest method " + spec.cName() + " expected " + expectedParams
                        + " parameter names, found " + spec.paramNames().size());
            }
            validateReturnKind(spec, fn, enumJavaNames);
            validateParamTypes(spec, fn, enumJavaNames);
        }
    }

    private static boolean isExpectedWandReceiver(ParamDef param, String expectedWandType) {
        if (param.kind() != CTypeKind.POINTER) {
            return false;
        }
        String norm = normalizeCType(param.cType());
        return norm.equals(expectedWandType + " *")
                || norm.equals("const " + expectedWandType + " *")
                || norm.equals(expectedWandType + " const *");
    }

    private static void validateReturnKind(MethodSpec spec, FunctionDef fn, Map<String, String> enumJavaNames) {
        String normRet = normalizeCType(fn.returnCType());
        boolean valid = switch (spec.kind()) {
            case PASS_FAIL, BOOL_GETTER -> fn.returnKind() == CTypeKind.INT || fn.returnKind() == CTypeKind.UINT;
            case VOID_MUTATOR -> fn.returnKind() == CTypeKind.VOID;
            case OWNED_STRING -> fn.returnKind() == CTypeKind.POINTER && "char *".equals(normRet);
            case CONST_STRING -> fn.returnKind() == CTypeKind.POINTER
                    && ("const char *".equals(normRet) || "char const *".equals(normRet));
            case PRIMITIVE_GETTER -> fn.returnKind() == CTypeKind.INT
                    || fn.returnKind() == CTypeKind.UINT
                    || fn.returnKind().isLongCarrier()
                    || fn.returnKind() == CTypeKind.DOUBLE;
            case ENUM_GETTER -> fn.returnKind() == CTypeKind.ENUM
                    && fn.returnEnumName() != null
                    && enumJavaNames.containsKey(fn.returnEnumName());
        };
        if (!valid) {
            throw new IllegalStateException("Manifest method " + spec.cName() + " kind " + spec.kind()
                    + " incompatible with return type " + fn.returnCType());
        }
    }

    private static void validateParamTypes(MethodSpec spec, FunctionDef fn, Map<String, String> enumJavaNames) {
        for (int i = 1; i < fn.params().size(); i++) {
            ParamDef p = fn.params().get(i);
            String pName = spec.paramNames().get(i - 1);
            if (p.kind() == CTypeKind.ENUM && (p.enumName() == null || !enumJavaNames.containsKey(p.enumName()))) {
                throw new IllegalStateException("Manifest method " + spec.cName() + " references unmapped enum "
                        + p.enumName());
            }
            if (spec.boolParams().contains(pName) && p.kind() != CTypeKind.INT && p.kind() != CTypeKind.UINT) {
                throw new IllegalStateException("Manifest method " + spec.cName() + " boolParam '" + pName
                        + "' must have C int/unsigned int type, found " + p.cType());
            }
            if (p.kind() == CTypeKind.POINTER) {
                String norm = normalizeCType(p.cType());
                boolean isCharString = "const char *".equals(norm) || "char const *".equals(norm);
                boolean isExplicitString = spec.stringParams().contains(pName)
                        && (isCharString || "const unsigned char *".equals(norm)
                        || "unsigned char const *".equals(norm));
                boolean isWand = isKnownWandPointer(norm);
                if (!isCharString && !isExplicitString && !isWand) {
                    throw new IllegalStateException("Manifest method " + spec.cName()
                            + " has unhandled raw pointer parameter '" + pName + "' (" + p.cType() + ")");
                }
            }
        }
    }

    static boolean isKnownWandPointer(String normalizedCType) {
        String base = normalizedCType
                .replace("const ", "")
                .replace(" const", "")
                .trim();
        return "MagickWand *".equals(base) || "PixelWand *".equals(base) || "DrawingWand *".equals(base);
    }

    static String normalizeCType(String raw) {
        return raw.replaceAll("\\s+", " ").trim();
    }

    @SuppressWarnings("unchecked")
    private static List<EnumMapping> parseEnums(@Nullable Object raw) {
        List<EnumMapping> result = new ArrayList<>();
        if (raw instanceof List<?> list) {
            for (Object item : list) {
                Map<String, @Nullable Object> obj = (Map<String, @Nullable Object>) item;
                result.add(new EnumMapping(requireString(obj, "cName"), requireString(obj, "javaName")));
            }
        }
        return result;
    }

    @SuppressWarnings("unchecked")
    private static List<MethodSpec> parseMethods(@Nullable Object raw) {
        List<MethodSpec> result = new ArrayList<>();
        if (raw instanceof List<?> list) {
            for (Object item : list) {
                Map<String, @Nullable Object> obj = (Map<String, @Nullable Object>) item;
                String cName = requireString(obj, "cName");
                String javaName = requireString(obj, "javaName");
                WrapperKind kind = WrapperKind.valueOf(requireString(obj, "kind"));
                String doc = requireString(obj, "doc");
                List<String> paramNames = parseStringList(obj.get("params"));
                Set<String> stringParams = Set.copyOf(parseStringList(obj.get("stringParams")));
                Set<String> boolParams = Set.copyOf(parseStringList(obj.get("boolParams")));
                result.add(new MethodSpec(
                        cName, javaName, kind, List.copyOf(paramNames), stringParams, boolParams, doc));
            }
        }
        return result;
    }

    private static List<String> parseStringList(@Nullable Object raw) {
        List<String> result = new ArrayList<>();
        if (raw instanceof List<?> list) {
            for (Object item : list) {
                result.add(String.valueOf(item));
            }
        }
        return result;
    }

    private static String requireString(Map<String, @Nullable Object> map, String key) {
        Object value = map.get(key);
        if (value instanceof String s && !s.isEmpty()) {
            return s;
        }
        throw new IllegalArgumentException("Missing required string field '" + key + "' in manifest");
    }
}
