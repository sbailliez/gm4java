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
package io.github.sokwelabs.gmagick4j.engine.support;

import java.util.Comparator;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Lightweight parsed representation of a GraphicsMagick version number.
 */
record GMVersion(int major, int minor, int patch) implements Comparable<GMVersion> {
    private static final int MAJOR_GROUP = 1;
    private static final int MINOR_GROUP = 2;
    private static final int PATCH_GROUP = 3;
    private static final Pattern VERSION_PATTERN = Pattern.compile("^(\\d+)(?:\\.(\\d+))?(?:\\.(\\d+))?.*$");
    private static final Comparator<GMVersion> COMPARATOR = Comparator
            .comparingInt(GMVersion::major)
            .thenComparingInt(GMVersion::minor)
            .thenComparingInt(GMVersion::patch);

    static GMVersion parse(String version) {
        if (version == null || version.isBlank()) {
            throw new IllegalArgumentException("Version must not be null or blank");
        }
        Matcher matcher = VERSION_PATTERN.matcher(version.trim());
        if (!matcher.matches()) {
            throw new IllegalArgumentException("Invalid GraphicsMagick version: " + version);
        }
        int major = Integer.parseInt(matcher.group(MAJOR_GROUP));
        int minor = matcher.group(MINOR_GROUP) != null ? Integer.parseInt(matcher.group(MINOR_GROUP)) : 0;
        int patch = matcher.group(PATCH_GROUP) != null ? Integer.parseInt(matcher.group(PATCH_GROUP)) : 0;
        return new GMVersion(major, minor, patch);
    }

    @Override
    public int compareTo(GMVersion other) {
        return COMPARATOR.compare(this, other);
    }

    @Override
    public String toString() {
        return major + "." + minor + "." + patch;
    }
}
