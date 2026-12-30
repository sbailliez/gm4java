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
import io.github.sokwelabs.gmagick4j.ffm.generator.CModel.EnumConstant;
import io.github.sokwelabs.gmagick4j.ffm.generator.CModel.EnumDef;
import io.github.sokwelabs.gmagick4j.ffm.generator.CModel.FunctionDef;
import io.github.sokwelabs.gmagick4j.ffm.generator.CModel.ParamDef;
import io.github.sokwelabs.gmagick4j.ffm.generator.CModel.ParsedHeaderApi;
import io.github.sokwelabs.gmagick4j.ffm.generator.WandApiManifest.EnumMapping;
import io.github.sokwelabs.gmagick4j.ffm.generator.WandApiManifest.MethodSpec;
import org.jspecify.annotations.Nullable;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.lang.model.SourceVersion;

/**
 * Generates Checkstyle-compliant, ErrorProne/NullAway-clean Java 25 sources for {@code gmagick4j-ffm}:
 * raw FFM downcalls, type-safe C enums, and fluent wrapper base classes.
 */
public final class CodeGenerator {
    private static final String LICENSE_HEADER = """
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
            """;

    private static final int MAX_LINE_LEN = 124;
    private static final int BASE_CLASS_COUNT = 3;
    private static final int DESC_INDENT_AND_PUNCT = 18;
    private static final int RESOLVE_CHUNK_SIZE = 100;

    private CodeGenerator() {
    }

    /**
     * Summary returned after generating all source files.
     *
     * @param enumCount
     *            number of enums emitted
     * @param rawFunctionCount
     *            number of raw C functions emitted
     * @param wrappedMethodCount
     *            number of high-level wrapper methods emitted
     * @param excludedCount
     *            number of excluded C symbols
     * @param filesWritten
     *            total Java source files written
     */
    public record GenerationReport(
            int enumCount, int rawFunctionCount, int wrappedMethodCount, int excludedCount, int filesWritten) {
    }

    /**
     * Validates the manifest against {@code api} and writes all generated Java sources into {@code outputDir}.
     *
     * @param api
     *            parsed C header API
     * @param manifest
     *            declarative API manifest
     * @param outputDir
     *            target Java source root (for example {@code gmagick4j-ffm/src/main/java})
     * @return summary report of generated artifacts
     * @throws IOException
     *             if writing files fails
     */
    public static GenerationReport generate(ParsedHeaderApi api, WandApiManifest manifest, Path outputDir)
            throws IOException {
        manifest.validateAgainst(api);

        Map<String, String> enumJavaNames = new LinkedHashMap<>();
        for (EnumMapping mapping : manifest.enums()) {
            enumJavaNames.put(mapping.cName(), mapping.javaName());
        }

        int filesWritten = 0;
        Path rawDir = outputDir.resolve("io/github/sokwelabs/gmagick4j/ffm/raw");
        Path enumsDir = outputDir.resolve("io/github/sokwelabs/gmagick4j/ffm/enums");
        Path wandDir = outputDir.resolve("io/github/sokwelabs/gmagick4j/ffm/wand");
        Files.createDirectories(rawDir);
        Files.createDirectories(enumsDir);
        Files.createDirectories(wandDir);

        write(rawDir.resolve("package-info.java"), rawPackageInfo());
        filesWritten++;

        Map<String, List<FunctionDef>> byTarget = groupFunctionsByTarget(api);
        int rawCount = 0;
        for (String target : List.of("MagickCoreRaw", "MagickWandRaw", "PixelWandRaw", "DrawingWandRaw")) {
            List<FunctionDef> fns = byTarget.getOrDefault(target, List.of());
            boolean isCore = "MagickCoreRaw".equals(target);
            write(rawDir.resolve(target + ".java"), generateRawClass(target, fns));
            write(rawDir.resolve(target + "Handles.java"), generateRawHandlesClass(target + "Handles", isCore, fns));
            rawCount += fns.size();
            filesWritten += 2;
        }

        write(enumsDir.resolve("package-info.java"), enumsPackageInfo());
        write(enumsDir.resolve("NativeEnum.java"), generateNativeEnumInterface());
        filesWritten += 2;
        for (EnumMapping mapping : manifest.enums()) {
            EnumDef def = api.enums().get(mapping.cName());
            if (def != null) {
                write(enumsDir.resolve(mapping.javaName() + ".java"), generateEnum(mapping.javaName(), def));
                filesWritten++;
            }
        }

        write(wandDir.resolve("MagickWandBase.java"), generateBaseClass(
                "MagickWandBase", "MagickWandRaw", "MagickWand", manifest.magickWandMethods(), api, enumJavaNames));
        write(wandDir.resolve("PixelWandBase.java"), generateBaseClass(
                "PixelWandBase", "PixelWandRaw", "PixelWand", manifest.pixelWandMethods(), api, enumJavaNames));
        write(wandDir.resolve("DrawingWandBase.java"), generateBaseClass(
                "DrawingWandBase", "DrawingWandRaw", "DrawingWand", manifest.drawingWandMethods(), api, enumJavaNames));
        filesWritten += BASE_CLASS_COUNT;

        int wrappedCount = manifest.magickWandMethods().size()
                + manifest.pixelWandMethods().size()
                + manifest.drawingWandMethods().size();
        return new GenerationReport(
                manifest.enums().size(), rawCount, wrappedCount, api.excluded().size(), filesWritten);
    }

    private static Map<String, List<FunctionDef>> groupFunctionsByTarget(ParsedHeaderApi api) {
        Map<String, List<FunctionDef>> grouped = new LinkedHashMap<>();
        List<FunctionDef> sorted = new ArrayList<>(api.functions().values());
        sorted.sort(Comparator.comparing(FunctionDef::cName));
        for (FunctionDef fn : sorted) {
            grouped.computeIfAbsent(fn.targetClass(), _ -> new ArrayList<>()).add(fn);
        }
        return grouped;
    }

    private static String rawPackageInfo() {
        return LICENSE_HEADER + """
                /**
                 * Low-level generated FFM downcall bindings for {@code libGraphicsMagickWand} and the minimal core lifecycle
                 * API. Prefer the safe wrapper classes in {@code io.github.sokwelabs.gmagick4j.ffm} and
                 * {@code io.github.sokwelabs.gmagick4j.ffm.wand}.
                 */
                @NullMarked
                package io.github.sokwelabs.gmagick4j.ffm.raw;

                import org.jspecify.annotations.NullMarked;
                """;
    }

    private static String enumsPackageInfo() {
        return LICENSE_HEADER + """
                /**
                 * Type-safe Java enums generated directly from GraphicsMagick C header enumerations.
                 */
                @NullMarked
                package io.github.sokwelabs.gmagick4j.ffm.enums;

                import org.jspecify.annotations.NullMarked;
                """;
    }

    private static String generateNativeEnumInterface() {
        return LICENSE_HEADER + """
                package io.github.sokwelabs.gmagick4j.ffm.enums;

                /**
                 * Common interface implemented by all generated GraphicsMagick C enums.
                 */
                public interface NativeEnum {
                    /**
                     * Returns the underlying C integer constant value.
                     *
                     * @return native C enum value
                     */
                    int nativeValue();
                }
                """;
    }

    private static String generateRawClass(String className, List<FunctionDef> functions) {
        String handlesClass = className + "Handles";
        StringBuilder sb = new StringBuilder();
        sb.append(LICENSE_HEADER);
        sb.append("package io.github.sokwelabs.gmagick4j.ffm.raw;\n\n");
        sb.append("import java.lang.foreign.MemorySegment;\n");
        sb.append("import java.lang.invoke.MethodHandle;\n");
        sb.append("import java.util.List;\n\n");
        sb.append("/**\n");
        sb.append(" * Generated raw FFM downcall bindings for {@code ").append(className).append("}.\n");
        sb.append(" * Generated by {@code gmagick4j-ffm-generator}; do not edit by hand.\n");
        sb.append(" */\n");
        sb.append("public final class ").append(className).append(" {\n");
        sb.append("    private ").append(className).append("() {\n    }\n\n");
        sb.append("    /**\n     * Returns all C symbol names declared in this class.\n");
        sb.append("     *\n     * @return immutable symbol list\n     */\n");
        sb.append("    public static List<String> symbolNames() {\n");
        sb.append("        return ").append(handlesClass).append(".SYMBOLS;\n    }\n\n");
        sb.append("    /**\n     * Resolves the {@link MethodHandle} for {@code cName}.\n");
        sb.append("     *\n     * @param cName\n     *            symbol name\n     * @return downcall handle\n     */\n");
        sb.append("    public static MethodHandle resolveHandle(String cName) {\n");
        sb.append("        return ").append(handlesClass).append(".resolve(cName);\n    }\n");

        for (FunctionDef fn : functions) {
            appendRawMethod(sb, handlesClass, fn);
        }

        sb.append("}\n");
        return sb.toString();
    }

    private static String generateRawHandlesClass(String className, boolean isCore, List<FunctionDef> functions) {
        StringBuilder sb = new StringBuilder();
        sb.append(LICENSE_HEADER);
        sb.append("package io.github.sokwelabs.gmagick4j.ffm.raw;\n\n");
        sb.append("import java.lang.foreign.FunctionDescriptor;\n");
        sb.append("import java.lang.foreign.ValueLayout;\n");
        sb.append("import java.lang.invoke.MethodHandle;\n");
        sb.append("import java.util.List;\n");
        if (functions.size() > RESOLVE_CHUNK_SIZE) {
            sb.append("import org.jspecify.annotations.Nullable;\n");
        }
        sb.append('\n');
        sb.append("/** Package-private lazy downcall holders for {@code ").append(className).append("}. */\n");
        sb.append("final class ").append(className).append(" {\n");
        sb.append("    static final List<String> SYMBOLS = ");
        if (functions.isEmpty()) {
            sb.append("List.of();\n\n");
        } else {
            sb.append("List.of(\n");
            for (int i = 0; i < functions.size(); i++) {
                String suffix = i == functions.size() - 1 ? ");\n\n" : ",\n";
                sb.append("            \"").append(functions.get(i).cName()).append('"').append(suffix);
            }
        }
        sb.append("    private ").append(className).append("() {\n    }\n\n");
        int chunks = Math.max(1, (functions.size() + RESOLVE_CHUNK_SIZE - 1) / RESOLVE_CHUNK_SIZE);
        if (chunks == 1) {
            appendResolveSwitch(sb, "resolve", functions, true);
        } else {
            sb.append("    static MethodHandle resolve(String cName) {\n");
            for (int c = 0; c < chunks; c++) {
                sb.append("        MethodHandle h").append(c).append(" = resolvePart").append(c).append("(cName);\n");
                sb.append("        if (h").append(c).append(" != null) {\n");
                sb.append("            return h").append(c).append(";\n");
                sb.append("        }\n");
            }
            sb.append("        throw new IllegalArgumentException(\"Unknown symbol: \" + cName);\n");
            sb.append("    }\n");
            for (int c = 0; c < chunks; c++) {
                int from = c * RESOLVE_CHUNK_SIZE;
                int to = Math.min(functions.size(), from + RESOLVE_CHUNK_SIZE);
                sb.append('\n');
                appendResolveSwitch(sb, "resolvePart" + c, functions.subList(from, to), false);
            }
        }
        for (FunctionDef fn : functions) {
            appendRawHolder(sb, isCore, fn);
        }
        sb.append("}\n");
        return sb.toString();
    }

    private static void appendResolveSwitch(
            StringBuilder sb, String methodName, List<FunctionDef> functions, boolean throwOnDefault) {
        String retType = throwOnDefault ? "MethodHandle" : "@Nullable MethodHandle";
        sb.append("    static ").append(retType).append(' ').append(methodName).append("(String cName) {\n");
        sb.append("        return switch (cName) {\n");
        for (FunctionDef fn : functions) {
            String holder = holderClassName(fn.cName());
            String line = "            case \"" + fn.cName() + "\" -> " + holder + ".MH;";
            if (line.length() <= MAX_LINE_LEN) {
                sb.append(line).append('\n');
            } else {
                sb.append("            case \"").append(fn.cName()).append("\"\n");
                sb.append("                    -> ").append(holder).append(".MH;\n");
            }
        }
        if (throwOnDefault) {
            sb.append("            default -> throw new IllegalArgumentException(\"Unknown symbol: \" + cName);\n");
        } else {
            sb.append("            default -> null;\n");
        }
        sb.append("        };\n    }\n");
    }

    private static void appendRawMethod(StringBuilder sb, String handlesClass, FunctionDef fn) {
        String javaMethod = lowerCamel(fn.cName());
        String retType = rawJavaType(fn.returnKind());
        StringBuilder sig = new StringBuilder();
        sig.append("    public static ").append(retType).append(' ').append(javaMethod).append('(');
        List<String> argNames = new ArrayList<>();
        for (int i = 0; i < fn.params().size(); i++) {
            ParamDef p = fn.params().get(i);
            String pName = safeJavaIdent(p.name(), i);
            if (i > 0) {
                sig.append(", ");
            }
            sig.append(rawJavaType(p.kind())).append(' ').append(pName);
            argNames.add(pName);
        }
        String args = String.join(", ", argNames);
        sig.append(") {");

        sb.append('\n');
        sb.append("    /** Invokes {@code ").append(fn.cName()).append("}. */\n");
        if (sig.length() <= MAX_LINE_LEN) {
            sb.append(sig).append('\n');
        } else {
            sb.append("    public static ").append(retType).append(' ').append(javaMethod).append("(\n");
            for (int i = 0; i < fn.params().size(); i++) {
                ParamDef p = fn.params().get(i);
                String pName = safeJavaIdent(p.name(), i);
                String sep = i == fn.params().size() - 1 ? ") {\n" : ",\n";
                sb.append("            ").append(rawJavaType(p.kind())).append(' ').append(pName).append(sep);
            }
        }
        String holder = holderClassName(fn.cName());
        String invoke = handlesClass + "." + holder + ".MH.invokeExact(" + args + ")";
        String retPrefix = fn.returnKind() == CTypeKind.VOID ? "" : "return (" + retType + ") ";
        String bodyLine = "            " + retPrefix + invoke + ";";
        sb.append("        try {\n");
        if (bodyLine.length() <= MAX_LINE_LEN) {
            sb.append(bodyLine).append('\n');
        } else {
            sb.append("            ").append(retPrefix).append(handlesClass).append('.').append(holder)
                    .append(".MH.invokeExact(\n");
            for (int i = 0; i < argNames.size(); i++) {
                String sep = i == argNames.size() - 1 ? ");\n" : ",\n";
                sb.append("                    ").append(argNames.get(i)).append(sep);
            }
        }
        sb.append("        } catch (Throwable t) {\n");
        sb.append("            throw NativeBindings.rethrowUnchecked(t);\n");
        sb.append("        }\n");
        sb.append("    }\n");
    }

    private static void appendRawHolder(StringBuilder sb, boolean isCore, FunctionDef fn) {
        String lookupMethod = isCore ? "downcallCore" : "downcallWand";
        StringBuilder desc = new StringBuilder();
        if (fn.returnKind() == CTypeKind.VOID) {
            desc.append("FunctionDescriptor.ofVoid(");
        } else {
            desc.append("FunctionDescriptor.of(").append(layoutExpr(fn.returnKind()));
            if (!fn.params().isEmpty()) {
                desc.append(", ");
            }
        }
        for (int i = 0; i < fn.params().size(); i++) {
            if (i > 0) {
                desc.append(", ");
            }
            desc.append(layoutExpr(fn.params().get(i).kind()));
        }
        desc.append(')');

        sb.append("    static final class ").append(holderClassName(fn.cName())).append(" {\n");
        String single = "        static final MethodHandle MH = NativeBindings." + lookupMethod + "(\""
                + fn.cName() + "\", " + desc + ");";
        if (single.length() <= MAX_LINE_LEN) {
            sb.append(single).append('\n');
        } else {
            sb.append("        static final MethodHandle MH = NativeBindings.").append(lookupMethod).append("(\n");
            sb.append("                \"").append(fn.cName()).append("\",\n");
            if (desc.length() + DESC_INDENT_AND_PUNCT <= MAX_LINE_LEN) {
                sb.append("                ").append(desc).append(");\n");
            } else {
                sb.append("                ").append(wrapDescriptor(fn)).append(");\n");
            }
        }
        sb.append("    }\n");
    }

    private static String wrapDescriptor(FunctionDef fn) {
        StringBuilder sb = new StringBuilder();
        if (fn.returnKind() == CTypeKind.VOID) {
            sb.append("FunctionDescriptor.ofVoid(");
            if (!fn.params().isEmpty()) {
                sb.append('\n');
            }
        } else {
            sb.append("FunctionDescriptor.of(\n                        ").append(layoutExpr(fn.returnKind()));
            if (!fn.params().isEmpty()) {
                sb.append(",\n");
            }
        }
        for (int i = 0; i < fn.params().size(); i++) {
            sb.append("                        ").append(layoutExpr(fn.params().get(i).kind()));
            if (i < fn.params().size() - 1) {
                sb.append(",\n");
            }
        }
        sb.append(')');
        return sb.toString();
    }

    private static String generateEnum(String javaName, EnumDef def) {
        StringBuilder sb = new StringBuilder();
        sb.append(LICENSE_HEADER);
        sb.append("package io.github.sokwelabs.gmagick4j.ffm.enums;\n\n");
        sb.append("import java.util.Optional;\n\n");
        sb.append("/**\n");
        sb.append(" * Java enum generated from GraphicsMagick C enum {@code ").append(def.cName()).append("}.\n");
        sb.append(" * Generated by {@code gmagick4j-ffm-generator}; do not edit by hand.\n");
        sb.append(" */\n");
        sb.append("public enum ").append(javaName).append(" implements NativeEnum {\n");

        Set<String> usedNames = new LinkedHashSet<>();
        List<EnumConstant> constants = def.constants();
        for (int i = 0; i < constants.size(); i++) {
            EnumConstant c = constants.get(i);
            String enumName = toEnumConstantName(c.cName(), def.cName(), usedNames);
            String sep = i == constants.size() - 1 ? ";" : ",";
            sb.append("    /** C constant {@code ").append(c.cName()).append(" = ").append(c.value()).append("}. */\n");
            sb.append("    ").append(enumName).append('(').append(c.value()).append(')').append(sep).append('\n');
        }
        sb.append('\n');
        sb.append("    private static final ").append(javaName).append("[] VALUES = values();\n\n");
        sb.append("    private final int nativeValue;\n\n");
        sb.append("    ").append(javaName).append("(int nativeValue) {\n");
        sb.append("        this.nativeValue = nativeValue;\n");
        sb.append("    }\n\n");
        sb.append("    @Override\n");
        sb.append("    public int nativeValue() {\n");
        sb.append("        return nativeValue;\n");
        sb.append("    }\n\n");
        sb.append("    /**\n");
        sb.append("     * Looks up the first matching enum constant for the given C integer value.\n");
        sb.append("     *\n");
        sb.append("     * @param value\n");
        sb.append("     *            native C enum value\n");
        sb.append("     * @return matching constant, or empty if unknown\n");
        sb.append("     */\n");
        sb.append("    public static Optional<").append(javaName).append("> fromNative(int value) {\n");
        sb.append("        for (").append(javaName).append(" candidate : VALUES) {\n");
        sb.append("            if (candidate.nativeValue == value) {\n");
        sb.append("                return Optional.of(candidate);\n");
        sb.append("            }\n");
        sb.append("        }\n");
        sb.append("        return Optional.empty();\n");
        sb.append("    }\n\n");
        sb.append("    /**\n");
        sb.append("     * Looks up the first matching enum constant or returns {@code fallback}.\n");
        sb.append("     *\n");
        sb.append("     * @param value\n");
        sb.append("     *            native C enum value\n");
        sb.append("     * @param fallback\n");
        sb.append("     *            default value when no constant matches\n");
        sb.append("     * @return matching constant or {@code fallback}\n");
        sb.append("     */\n");
        sb.append("    public static ").append(javaName).append(" fromNativeOrDefault(int value, ")
                .append(javaName).append(" fallback) {\n");
        sb.append("        return fromNative(value).orElse(fallback);\n");
        sb.append("    }\n");
        sb.append("}\n");
        return sb.toString();
    }

    private static String generateBaseClass(
            String baseName,
            String rawClass,
            String concreteReturnType,
            List<MethodSpec> methods,
            ParsedHeaderApi api,
            Map<String, String> enumJavaNames) {
        StringBuilder sb = new StringBuilder();
        sb.append(LICENSE_HEADER);
        sb.append("package io.github.sokwelabs.gmagick4j.ffm.wand;\n\n");
        Set<String> imports = new LinkedHashSet<>();
        imports.add("java.lang.foreign.Arena");
        imports.add("java.lang.foreign.MemorySegment");
        imports.add("java.util.Objects");
        imports.add("io.github.sokwelabs.gmagick4j.ffm.raw." + rawClass);
        for (MethodSpec spec : methods) {
            FunctionDef fn = api.functions().get(spec.cName());
            if (fn == null) {
                continue;
            }
            if (fn.returnEnumName() != null) {
                imports.add("io.github.sokwelabs.gmagick4j.ffm.enums." + enumJavaNames.get(fn.returnEnumName()));
            }
            for (int i = 1; i < fn.params().size(); i++) {
                ParamDef p = fn.params().get(i);
                if (p.enumName() != null) {
                    imports.add("io.github.sokwelabs.gmagick4j.ffm.enums." + enumJavaNames.get(p.enumName()));
                }
            }
        }
        List<String> sortedImports = new ArrayList<>(imports);
        sortedImports.sort(Comparator.naturalOrder());
        for (String imp : sortedImports) {
            sb.append("import ").append(imp).append(";\n");
        }
        sb.append('\n');
        sb.append("/**\n");
        sb.append(" * Generated fluent base class for {@link ").append(concreteReturnType)
                .append("} backed by {@link ").append(rawClass).append("}.\n");
        sb.append(" * Generated by {@code gmagick4j-ffm-generator}; do not edit by hand.\n");
        sb.append(" */\n");
        sb.append("public abstract class ").append(baseName).append(" {\n");
        sb.append("    /** Creates a new base wand wrapper. */\n");
        sb.append("    protected ").append(baseName).append("() {\n    }\n\n");
        sb.append("    /**\n     * Returns the underlying native wand pointer.\n");
        sb.append("     *\n     * @return native wand handle\n     */\n");
        sb.append("    protected abstract MemorySegment handle();\n\n");
        sb.append("    /**\n     * Returns the confined {@link Arena} owning this wand.\n");
        sb.append("     *\n     * @return owning arena\n     */\n");
        sb.append("    protected abstract Arena arena();\n\n");
        sb.append("    /**\n     * Returns {@code this} typed as {@link ").append(concreteReturnType).append("}.\n");
        sb.append("     *\n     * @return concrete wand instance\n     */\n");
        sb.append("    protected abstract ").append(concreteReturnType).append(" self();\n\n");
        sb.append("    /**\n     * Checks a {@code MagickPassFail} return code.\n");
        sb.append("     *\n     * @param status\n     *            C status code\n");
        sb.append("     * @param op\n     *            operation name\n     */\n");
        sb.append("    protected abstract void checkPass(int status, String op);\n\n");
        sb.append("    /**\n     * Reads a heap-allocated C string and relinquishes it.\n");
        sb.append("     *\n     * @param ptr\n     *            C string pointer\n     * @return Java string\n     */\n");
        sb.append("    protected abstract String readOwnedString(MemorySegment ptr);\n\n");
        sb.append("    /**\n     * Reads a static C string without freeing it.\n");
        sb.append("     *\n     * @param ptr\n     *            C string pointer\n     * @return Java string\n     */\n");
        sb.append("    protected abstract String readConstString(MemorySegment ptr);\n");

        for (MethodSpec spec : methods) {
            FunctionDef fn = api.functions().get(spec.cName());
            if (fn != null) {
                appendWrapperMethod(sb, rawClass, concreteReturnType, spec, fn, api, enumJavaNames);
            }
        }
        sb.append("}\n");
        return sb.toString();
    }

    private static void appendWrapperMethod(
            StringBuilder sb,
            String rawClass,
            String selfType,
            MethodSpec spec,
            FunctionDef fn,
            ParsedHeaderApi api,
            Map<String, String> enumJavaNames) {
        String rawCall = rawClass + "." + lowerCamel(fn.cName());
        String retType = switch (spec.kind()) {
            case PASS_FAIL, VOID_MUTATOR -> selfType;
            case OWNED_STRING, CONST_STRING -> "String";
            case BOOL_GETTER -> "boolean";
            case PRIMITIVE_GETTER -> rawJavaType(fn.returnKind());
            case ENUM_GETTER -> nonNull(enumJavaNames.get(fn.returnEnumName()));
        };

        List<String> paramDecls = new ArrayList<>();
        List<String> callArgs = new ArrayList<>();
        callArgs.add("handle()");
        List<String> preconditions = new ArrayList<>();
        boolean needsScratchArena = false;
        for (int i = 1; i < fn.params().size(); i++) {
            ParamDef p = fn.params().get(i);
            String pName = spec.paramNames().get(i - 1);
            boolean isStr = isStringParam(p, pName, spec);
            boolean isBool = isBoolParam(p, pName, spec);
            String javaType = wrapperParamType(p, isStr, isBool, enumJavaNames);
            paramDecls.add(javaType + " " + pName);
            if (isStr) {
                needsScratchArena = true;
                preconditions.add("Objects.requireNonNull(" + pName + ", \"" + pName + " must not be null\");");
                callArgs.add("scratch.allocateFrom(" + pName + ")");
            } else if (p.kind() == CTypeKind.ENUM) {
                preconditions.add("Objects.requireNonNull(" + pName + ", \"" + pName + " must not be null\");");
                callArgs.add(pName + ".nativeValue()");
            } else if (isWandParam(p)) {
                preconditions.add("Objects.requireNonNull(" + pName + ", \"" + pName + " must not be null\");");
                callArgs.add(pName + ".handle()");
            } else if (isBool) {
                callArgs.add(pName + " ? 1 : 0");
            } else {
                if (p.kind().isUnsignedLongOrSize()) {
                    preconditions.add("if (" + pName + " < 0) {\n            throw new IllegalArgumentException(\""
                            + pName + " must not be negative: \" + " + pName + ");\n        }");
                }
                callArgs.add(pName);
            }
        }

        sb.append('\n');
        sb.append("    /**\n");
        sb.append("     * ").append(spec.doc()).append('\n');
        sb.append("     *\n");
        for (int i = 1; i < fn.params().size(); i++) {
            sb.append("     * @param ").append(spec.paramNames().get(i - 1)).append(" parameter value\n");
        }
        sb.append("     * @return ").append(spec.kind() == WandApiManifest.WrapperKind.PASS_FAIL
                || spec.kind() == WandApiManifest.WrapperKind.VOID_MUTATOR ? "this wand" : "operation result").append('\n');
        sb.append("     */\n");
        String sig = "    public " + retType + " " + spec.javaName() + "(" + String.join(", ", paramDecls) + ") {";
        if (sig.length() <= MAX_LINE_LEN) {
            sb.append(sig).append('\n');
        } else {
            sb.append("    public ").append(retType).append(' ').append(spec.javaName()).append("(\n");
            for (int i = 0; i < paramDecls.size(); i++) {
                String sep = i == paramDecls.size() - 1 ? ") {\n" : ",\n";
                sb.append("            ").append(paramDecls.get(i)).append(sep);
            }
        }
        for (String check : preconditions) {
            sb.append("        ").append(check).append('\n');
        }
        String indent = needsScratchArena ? "            " : "        ";
        if (needsScratchArena) {
            sb.append("        try (Arena scratch = Arena.ofConfined()) {\n");
        }
        String expr = rawCall + "(" + String.join(", ", callArgs) + ")";
        switch (spec.kind()) {
            case PASS_FAIL -> {
                String line = indent + "checkPass(" + expr + ", \"" + spec.cName() + "\");";
                if (line.length() <= MAX_LINE_LEN) {
                    sb.append(line).append('\n');
                } else {
                    sb.append(indent).append("checkPass(\n").append(indent).append("        ").append(rawCall).append("(\n");
                    for (int i = 0; i < callArgs.size(); i++) {
                        String sep = i == callArgs.size() - 1 ? "),\n" : ",\n";
                        sb.append(indent).append("                ").append(callArgs.get(i)).append(sep);
                    }
                    sb.append(indent).append("        \"").append(spec.cName()).append("\");\n");
                }
                if (needsScratchArena) {
                    sb.append("        }\n");
                }
                sb.append("        return self();\n");
            }
            case VOID_MUTATOR -> {
                sb.append(indent).append(expr).append(";\n");
                if (needsScratchArena) {
                    sb.append("        }\n");
                }
                sb.append("        return self();\n");
            }
            case OWNED_STRING -> {
                sb.append(indent).append("return readOwnedString(").append(expr).append(");\n");
                if (needsScratchArena) {
                    sb.append("        }\n");
                }
            }
            case CONST_STRING -> {
                sb.append(indent).append("return readConstString(").append(expr).append(");\n");
                if (needsScratchArena) {
                    sb.append("        }\n");
                }
            }
            case BOOL_GETTER -> {
                sb.append(indent).append("return ").append(expr).append(" != 0;\n");
                if (needsScratchArena) {
                    sb.append("        }\n");
                }
            }
            case PRIMITIVE_GETTER -> {
                sb.append(indent).append("return ").append(expr).append(";\n");
                if (needsScratchArena) {
                    sb.append("        }\n");
                }
            }
            case ENUM_GETTER -> {
                String enumType = nonNull(enumJavaNames.get(fn.returnEnumName()));
                String defaultConst = defaultEnumConstant(nonNull(fn.returnEnumName()), api);
                String fallback = enumType + "." + defaultConst;
                String line = indent + "return " + enumType + ".fromNativeOrDefault(" + expr + ", " + fallback + ");";
                if (line.length() <= MAX_LINE_LEN) {
                    sb.append(line).append('\n');
                } else {
                    sb.append(indent).append("return ").append(enumType).append(".fromNativeOrDefault(\n");
                    sb.append(indent).append("        ").append(expr).append(",\n");
                    sb.append(indent).append("        ").append(fallback).append(");\n");
                }
                if (needsScratchArena) {
                    sb.append("        }\n");
                }
            }
            default -> throw new IllegalStateException("Unhandled wrapper kind: " + spec.kind());
        }
        sb.append("    }\n");
    }

    private static String defaultEnumConstant(String cEnumName, ParsedHeaderApi api) {
        EnumDef def = api.enums().get(cEnumName);
        if (def == null || def.constants().isEmpty()) {
            throw new IllegalStateException("Missing enum definition: " + cEnumName);
        }
        Set<String> used = new LinkedHashSet<>();
        String firstJava = null;
        for (EnumConstant c : def.constants()) {
            String javaConst = toEnumConstantName(c.cName(), cEnumName, used);
            if (firstJava == null) {
                firstJava = javaConst;
            }
            if (c.value() == 0) {
                return javaConst;
            }
        }
        return nonNull(firstJava);
    }

    private static String wrapperParamType(
            ParamDef p, boolean isStr, boolean isBool, Map<String, String> enumJavaNames) {
        if (isStr) {
            return "String";
        }
        if (p.kind() == CTypeKind.ENUM && p.enumName() != null) {
            return nonNull(enumJavaNames.get(p.enumName()));
        }
        if (isWandParam(p)) {
            return p.cType().replace("const ", "").replace("*", "").trim();
        }
        if (isBool) {
            return "boolean";
        }
        return rawJavaType(p.kind());
    }

    private static boolean isStringParam(ParamDef p, String pName, MethodSpec spec) {
        if (p.kind() != CTypeKind.POINTER) {
            return false;
        }
        String norm = WandApiManifest.normalizeCType(p.cType());
        if ("const char *".equals(norm) || "char const *".equals(norm)) {
            return true;
        }
        return spec.stringParams().contains(pName)
                && ("const unsigned char *".equals(norm) || "unsigned char const *".equals(norm));
    }

    private static boolean isBoolParam(ParamDef p, String pName, MethodSpec spec) {
        return (p.kind() == CTypeKind.INT || p.kind() == CTypeKind.UINT) && spec.boolParams().contains(pName);
    }

    private static boolean isWandParam(ParamDef p) {
        if (p.kind() != CTypeKind.POINTER) {
            return false;
        }
        return WandApiManifest.isKnownWandPointer(WandApiManifest.normalizeCType(p.cType()));
    }

    private static String rawJavaType(CTypeKind kind) {
        return switch (kind) {
            case VOID -> "void";
            case INT, UINT, ENUM -> "int";
            case LONG, ULONG, SIZE_T, SSIZE_T, INT64, UINT64 -> "long";
            case DOUBLE -> "double";
            case POINTER -> "MemorySegment";
        };
    }

    private static String layoutExpr(CTypeKind kind) {
        return switch (kind) {
            case INT, UINT, ENUM -> "ValueLayout.JAVA_INT";
            case LONG -> "NativeBindings.C_LONG";
            case ULONG -> "NativeBindings.C_ULONG";
            case SIZE_T, SSIZE_T -> "NativeBindings.C_SIZE_T";
            case INT64, UINT64 -> "ValueLayout.JAVA_LONG";
            case DOUBLE -> "ValueLayout.JAVA_DOUBLE";
            case POINTER -> "ValueLayout.ADDRESS";
            case VOID -> throw new IllegalArgumentException("void has no ValueLayout");
        };
    }

    static String toEnumConstantName(String cConstName, String cEnumName, Set<String> usedNames) {
        String name = cConstName;
        for (String suffix : candidateSuffixes(cEnumName)) {
            if (name.length() > suffix.length() && name.endsWith(suffix)) {
                name = name.substring(0, name.length() - suffix.length());
                break;
            }
        }
        String upper = camelToUpperSnake(name);
        if (upper.isEmpty() || Character.isDigit(upper.charAt(0))) {
            upper = "V_" + upper;
        }
        String candidate = upper;
        int counter = 2;
        while (!usedNames.add(candidate)) {
            candidate = upper + "_" + counter;
            counter++;
        }
        return candidate;
    }

    private static List<String> candidateSuffixes(String cEnumName) {
        List<String> suffixes = new ArrayList<>();
        suffixes.add(cEnumName);
        if (cEnumName.endsWith("Types")) {
            suffixes.add(cEnumName.substring(0, cEnumName.length() - 1));
        }
        if (cEnumName.equals("FilterTypes")) {
            suffixes.add("Filter");
        }
        if (cEnumName.endsWith("Operator")) {
            suffixes.add("CompositeOp");
            suffixes.add("QuantumOp");
        }
        if (cEnumName.equals("ExceptionType")) {
            suffixes.add("Exception");
        }
        if (cEnumName.equals("ResolutionType")) {
            suffixes.add("Resolution");
        }
        if (cEnumName.equals("ColorspaceType")) {
            suffixes.add("Colorspace");
        }
        if (cEnumName.equals("CompressionType")) {
            suffixes.add("Compression");
        }
        if (cEnumName.equals("GravityType")) {
            suffixes.add("Gravity");
        }
        if (cEnumName.equals("InterlaceType")) {
            suffixes.add("Interlace");
        }
        if (cEnumName.equals("NoiseType")) {
            suffixes.add("Noise");
        }
        if (cEnumName.equals("ChannelType")) {
            suffixes.add("Channel");
        }
        if (cEnumName.equals("OrientationType")) {
            suffixes.add("Orientation");
        }
        if (cEnumName.equals("ResourceType")) {
            suffixes.add("Resource");
        }
        if (cEnumName.equals("DisposeType")) {
            suffixes.add("Dispose");
        }
        if (cEnumName.equals("MetricType")) {
            suffixes.add("Metric");
        }
        if (cEnumName.equals("RenderingIntent")) {
            suffixes.add("Intent");
        }
        if (cEnumName.equals("VirtualPixelMethod")) {
            suffixes.add("VirtualPixelMethod");
        }
        if (cEnumName.equals("StorageType")) {
            suffixes.add("Pixel");
        }
        if (cEnumName.equals("PreviewType")) {
            suffixes.add("Preview");
        }
        if (cEnumName.equals("DecorationType")) {
            suffixes.add("Decoration");
        }
        if (cEnumName.equals("StretchType")) {
            suffixes.add("Stretch");
        }
        if (cEnumName.equals("StyleType")) {
            suffixes.add("Style");
        }
        if (cEnumName.equals("PaintMethod")) {
            suffixes.add("Method");
        }
        if (cEnumName.equals("MontageMode")) {
            suffixes.add("Mode");
        }
        return suffixes;
    }

    static String camelToUpperSnake(String input) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < input.length(); i++) {
            char ch = input.charAt(i);
            if (ch == '_') {
                if (!sb.isEmpty() && sb.charAt(sb.length() - 1) != '_') {
                    sb.append('_');
                }
                continue;
            }
            if (Character.isUpperCase(ch) && i > 0) {
                char prev = input.charAt(i - 1);
                boolean nextLower = i + 1 < input.length() && Character.isLowerCase(input.charAt(i + 1));
                if ((Character.isLowerCase(prev) || Character.isDigit(prev) || (Character.isUpperCase(prev) && nextLower))
                        && sb.charAt(sb.length() - 1) != '_') {
                    sb.append('_');
                }
            }
            sb.append(Character.toUpperCase(ch));
        }
        return sb.toString();
    }

    private static String lowerCamel(String name) {
        if (name.isEmpty()) {
            return name;
        }
        return Character.toLowerCase(name.charAt(0)) + name.substring(1);
    }

    private static String holderClassName(String cName) {
        return cName + "Holder";
    }

    private static String snakeToCamel(String raw) {
        if (!raw.contains("_")) {
            return raw;
        }
        StringBuilder sb = new StringBuilder();
        boolean upperNext = false;
        for (int i = 0; i < raw.length(); i++) {
            char ch = raw.charAt(i);
            if (ch == '_') {
                upperNext = !sb.isEmpty();
            } else if (upperNext) {
                sb.append(Character.toUpperCase(ch));
                upperNext = false;
            } else {
                sb.append(ch);
            }
        }
        return sb.toString();
    }

    private static String safeJavaIdent(String raw, int index) {
        String camel = snakeToCamel(raw);
        if (camel.isEmpty() || "_".equals(camel)) {
            return "arg" + index;
        }
        return SourceVersion.isKeyword(camel) ? camel + "Val" : camel;
    }

    private static String nonNull(@Nullable String value) {
        if (value == null) {
            throw new IllegalStateException("Unexpected null enum mapping");
        }
        return value;
    }

    private static void write(Path path, String content) throws IOException {
        Files.writeString(path, content, StandardCharsets.UTF_8);
    }
}
