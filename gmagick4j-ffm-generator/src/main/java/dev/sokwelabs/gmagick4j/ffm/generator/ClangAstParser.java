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
package dev.sokwelabs.gmagick4j.ffm.generator;

import dev.sokwelabs.gmagick4j.ffm.generator.CModel.CTypeKind;
import dev.sokwelabs.gmagick4j.ffm.generator.CModel.EnumConstant;
import dev.sokwelabs.gmagick4j.ffm.generator.CModel.EnumDef;
import dev.sokwelabs.gmagick4j.ffm.generator.CModel.ExcludedSymbol;
import dev.sokwelabs.gmagick4j.ffm.generator.CModel.FunctionDef;
import dev.sokwelabs.gmagick4j.ffm.generator.CModel.ParamDef;
import dev.sokwelabs.gmagick4j.ffm.generator.CModel.ParsedHeaderApi;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Parses Clang JSON AST output ({@code clang -Xclang -ast-dump=json -fsyntax-only}) for GraphicsMagick's
 * {@code wand/wand_api.h} header into a typed {@link ParsedHeaderApi}.
 */
public final class ClangAstParser {
    private static final Set<String> CORE_ALLOWLIST = Set.of(
            "InitializeMagickEx",
            "DestroyMagick",
            "SetMagickResourceLimit",
            "GetMagickResourceLimit",
            "GetMagickVersion",
            "CloneImageInfo",
            "DestroyImageInfo",
            "GetExceptionInfo",
            "DestroyExceptionInfo",
            "GetMagickFileFormat",
            "PingBlob",
            "TranslateText",
            "DestroyImageList");

    private static final Set<String> GUI_EXCLUSIONS = Set.of(
            "MagickDisplayImage",
            "MagickDisplayImages",
            "MagickAnimateImages");

    private static final Set<String> SIGNED_INT_TYPES = Set.of("int", "signed int");
    private static final Set<String> UNSIGNED_INT_TYPES = Set.of("unsigned int");
    private static final Set<String> SIGNED_LONG_TYPES = Set.of("long", "signed long");
    private static final Set<String> UNSIGNED_LONG_TYPES = Set.of("unsigned long");

    private ClangAstParser() {
    }

    /**
     * Parses the Clang AST JSON string.
     *
     * @param astJson
     *            JSON output from {@code clang -Xclang -ast-dump=json}
     * @return extracted enums, ABI-safe functions, and excluded symbols
     */
    public static ParsedHeaderApi parse(String astJson) {
        Map<String, @Nullable Object> root = MinimalJson.parseObject(astJson);
        List<Map<String, @Nullable Object>> topLevel = asObjectList(root.get("inner"));

        Map<String, Map<String, @Nullable Object>> enumNodesById = new LinkedHashMap<>();
        Map<String, EnumDef> enums = new LinkedHashMap<>();
        for (Map<String, @Nullable Object> node : topLevel) {
            String kind = asString(node.get("kind"));
            if ("EnumDecl".equals(kind)) {
                String id = asString(node.get("id"));
                if (id != null) {
                    enumNodesById.put(id, node);
                }
            } else if ("TypedefDecl".equals(kind)) {
                extractTypedefEnum(node, enumNodesById, enums);
            }
        }

        Map<String, FunctionDef> functions = new LinkedHashMap<>();
        List<ExcludedSymbol> excluded = new ArrayList<>();
        String currentFile = "";
        for (Map<String, @Nullable Object> node : topLevel) {
            currentFile = updateCurrentFile(node, currentFile);
            if (!"FunctionDecl".equals(asString(node.get("kind")))) {
                continue;
            }
            String cName = asString(node.get("name"));
            if (cName == null || cName.isEmpty()) {
                continue;
            }
            boolean isCore = CORE_ALLOWLIST.contains(cName);
            boolean isWand = currentFile.replace('\\', '/').contains("/wand/");
            if (!isCore && !isWand) {
                continue;
            }
            parseFunction(node, cName, isCore, enums, functions, excluded);
        }
        return new ParsedHeaderApi(enums, functions, excluded);
    }

    private static void extractTypedefEnum(
            Map<String, @Nullable Object> typedefNode,
            Map<String, Map<String, @Nullable Object>> enumNodesById,
            Map<String, EnumDef> enums) {
        String name = asString(typedefNode.get("name"));
        if (name == null || name.isEmpty()) {
            return;
        }
        List<Map<String, @Nullable Object>> inner = asObjectList(typedefNode.get("inner"));
        if (inner.isEmpty()) {
            return;
        }
        Map<String, @Nullable Object> first = inner.getFirst();
        if (!"ElaboratedType".equals(asString(first.get("kind")))) {
            return;
        }
        Map<String, @Nullable Object> ownedTag = asObject(first.get("ownedTagDecl"));
        if (ownedTag == null || !"EnumDecl".equals(asString(ownedTag.get("kind")))) {
            return;
        }
        String id = asString(ownedTag.get("id"));
        Map<String, @Nullable Object> enumNode = id != null ? enumNodesById.get(id) : null;
        if (enumNode == null) {
            return;
        }
        List<EnumConstant> constants = parseEnumConstants(enumNode);
        if (!constants.isEmpty()) {
            enums.put(name, new EnumDef(name, constants));
        }
    }

    private static List<EnumConstant> parseEnumConstants(Map<String, @Nullable Object> enumNode) {
        List<EnumConstant> constants = new ArrayList<>();
        int nextValue = 0;
        for (Map<String, @Nullable Object> child : asObjectList(enumNode.get("inner"))) {
            if (!"EnumConstantDecl".equals(asString(child.get("kind")))) {
                continue;
            }
            String cName = asString(child.get("name"));
            if (cName == null || cName.isEmpty()) {
                continue;
            }
            Integer explicit = findConstantExprValue(child);
            int value = explicit != null ? explicit : nextValue;
            constants.add(new EnumConstant(cName, value));
            nextValue = value + 1;
        }
        return constants;
    }

    private static @Nullable Integer findConstantExprValue(Map<String, @Nullable Object> node) {
        for (Map<String, @Nullable Object> child : asObjectList(node.get("inner"))) {
            if ("ConstantExpr".equals(asString(child.get("kind")))) {
                String val = asString(child.get("value"));
                if (val != null) {
                    return (int) Long.parseLong(val);
                }
            }
        }
        return null;
    }

    private static void parseFunction(
            Map<String, @Nullable Object> node,
            String cName,
            boolean isCore,
            Map<String, EnumDef> enums,
            Map<String, FunctionDef> functions,
            List<ExcludedSymbol> excluded) {
        String qualType = typeQualType(node);
        if (qualType == null) {
            excluded.add(new ExcludedSymbol(cName, "missing type signature"));
            return;
        }
        if (cName.startsWith("GMPrivate")) {
            excluded.add(new ExcludedSymbol(cName, "internal private symbol"));
            return;
        }
        if (GUI_EXCLUSIONS.contains(cName)) {
            excluded.add(new ExcludedSymbol(cName, "X11 GUI display/animate call"));
            return;
        }
        if (qualType.contains("...")) {
            excluded.add(new ExcludedSymbol(cName, "variadic signature"));
            return;
        }
        if (qualType.contains("FILE") || qualType.contains("va_list")) {
            excluded.add(new ExcludedSymbol(cName, "FILE* or va_list parameter"));
            return;
        }

        int openParen = qualType.indexOf('(');
        if (openParen < 0) {
            excluded.add(new ExcludedSymbol(cName, "unparseable signature: " + qualType));
            return;
        }
        String returnCType = qualType.substring(0, openParen).trim();
        MappedType returnType = mapType(returnCType, enums);
        if (returnType == null) {
            excluded.add(new ExcludedSymbol(cName, "unsupported/ABI-fragile return type: " + returnCType));
            return;
        }

        List<ParamDef> params = new ArrayList<>();
        int index = 0;
        for (Map<String, @Nullable Object> child : asObjectList(node.get("inner"))) {
            if (!"ParmVarDecl".equals(asString(child.get("kind")))) {
                continue;
            }
            String pType = typeQualType(child);
            if (pType == null) {
                excluded.add(new ExcludedSymbol(cName, "missing parameter type"));
                return;
            }
            MappedType mapped = mapType(pType, enums);
            if (mapped == null) {
                excluded.add(new ExcludedSymbol(cName, "unsupported/ABI-fragile parameter type: " + pType));
                return;
            }
            String rawName = asString(child.get("name"));
            String paramName = (rawName == null || rawName.isEmpty()) ? "arg" + index : rawName;
            params.add(new ParamDef(paramName, pType, mapped.kind(), mapped.enumName()));
            index++;
        }

        String targetClass = classifyTarget(cName, isCore);
        functions.put(cName, new FunctionDef(
                targetClass, cName, returnCType, returnType.kind(), returnType.enumName(), List.copyOf(params)));
    }

    private static String classifyTarget(String cName, boolean isCore) {
        if (isCore) {
            return "MagickCoreRaw";
        }
        if ("MagickNewDrawingWand".equals(cName)
                || "MagickDestroyDrawingWand".equals(cName)
                || "MagickCloneDrawingWand".equals(cName)
                || (cName.startsWith("MagickDraw") && !"MagickDrawImage".equals(cName))) {
            return "DrawingWandRaw";
        }
        if (cName.startsWith("Pixel")
                || cName.startsWith("NewPixel")
                || cName.startsWith("ClonePixel")
                || cName.startsWith("DestroyPixel")) {
            return "PixelWandRaw";
        }
        return "MagickWandRaw";
    }

    private static @Nullable MappedType mapType(String rawType, Map<String, EnumDef> enums) {
        String normalized = rawType.replaceAll("\\s+", " ").trim();
        if (normalized.endsWith("*")) {
            return new MappedType(CTypeKind.POINTER, null);
        }
        String base = normalized.startsWith("const ") ? normalized.substring("const ".length()).trim() : normalized;
        if ("void".equals(base)) {
            return new MappedType(CTypeKind.VOID, null);
        }
        if (SIGNED_INT_TYPES.contains(base)) {
            return new MappedType(CTypeKind.INT, null);
        }
        if (UNSIGNED_INT_TYPES.contains(base)) {
            return new MappedType(CTypeKind.UINT, null);
        }
        if (SIGNED_LONG_TYPES.contains(base)) {
            return new MappedType(CTypeKind.LONG, null);
        }
        if (UNSIGNED_LONG_TYPES.contains(base)) {
            return new MappedType(CTypeKind.ULONG, null);
        }
        if ("size_t".equals(base)) {
            return new MappedType(CTypeKind.SIZE_T, null);
        }
        if ("ssize_t".equals(base)) {
            return new MappedType(CTypeKind.SSIZE_T, null);
        }
        if ("magick_int64_t".equals(base)) {
            return new MappedType(CTypeKind.INT64, null);
        }
        if ("magick_uint64_t".equals(base)) {
            return new MappedType(CTypeKind.UINT64, null);
        }
        if ("double".equals(base)) {
            return new MappedType(CTypeKind.DOUBLE, null);
        }
        if (enums.containsKey(base)) {
            return new MappedType(CTypeKind.ENUM, base);
        }
        return null;
    }

    private static String updateCurrentFile(Map<String, @Nullable Object> node, String fallback) {
        Map<String, @Nullable Object> loc = asObject(node.get("loc"));
        if (loc == null) {
            return fallback;
        }
        String file = asString(loc.get("file"));
        if (file != null) {
            return file;
        }
        Map<String, @Nullable Object> expansionLoc = asObject(loc.get("expansionLoc"));
        if (expansionLoc != null) {
            String expFile = asString(expansionLoc.get("file"));
            if (expFile != null) {
                return expFile;
            }
        }
        return fallback;
    }

    private static @Nullable String typeQualType(Map<String, @Nullable Object> node) {
        Map<String, @Nullable Object> type = asObject(node.get("type"));
        return type != null ? asString(type.get("qualType")) : null;
    }

    @SuppressWarnings("unchecked")
    private static @Nullable Map<String, @Nullable Object> asObject(@Nullable Object value) {
        if (value instanceof Map<?, ?> map) {
            return (Map<String, @Nullable Object>) map;
        }
        return null;
    }

    @SuppressWarnings("unchecked")
    private static List<Map<String, @Nullable Object>> asObjectList(@Nullable Object value) {
        if (!(value instanceof List<?> list)) {
            return List.of();
        }
        List<Map<String, @Nullable Object>> result = new ArrayList<>(list.size());
        for (Object item : list) {
            if (item instanceof Map<?, ?> map) {
                result.add((Map<String, @Nullable Object>) map);
            }
        }
        return Collections.unmodifiableList(result);
    }

    private static @Nullable String asString(@Nullable Object value) {
        return value instanceof String s ? s : null;
    }

    private record MappedType(CTypeKind kind, @Nullable String enumName) {
    }
}
