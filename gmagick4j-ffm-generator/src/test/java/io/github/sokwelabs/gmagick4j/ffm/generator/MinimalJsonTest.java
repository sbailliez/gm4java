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

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MinimalJsonTest {
    @Test
    void parsesNestedObjectsArraysAndPrimitives() {
        String json = """
                {
                  "name": "gm\\n\\"ffm\\u0021\\t\\\\/\\b\\f\\r",
                  "int": -42,
                  "float": 3.5e+2,
                  "t": true,
                  "f": false,
                  "n": null,
                  "arr": [1, {}, []]
                }
                """;
        Map<String, Object> obj = MinimalJson.parseObject(json);
        assertThat(obj.get("name")).isEqualTo("gm\n\"ffm!\t\\/\b\f\r");
        assertThat(obj.get("int")).isEqualTo(-42L);
        assertThat(obj.get("float")).isEqualTo(350.0d);
        assertThat(obj.get("t")).isEqualTo(true);
        assertThat(obj.get("f")).isEqualTo(false);
        assertThat(obj.get("n")).isNull();
        assertThat((List<?>) obj.get("arr")).hasSize(3);
    }

    @Test
    void rejectsNonObjectRootInParseObject() {
        assertThatThrownBy(() -> MinimalJson.parseObject("[1, 2]"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Expected JSON object");
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "",
            "{",
            "{123: 1}",
            "{\"a\" 1}",
            "{\"a\": 1",
            "[1, 2",
            "\"unterminated",
            "\"bad\ncontrol\"",
            "\"\\x\"",
            "\"\\u12\"",
            "\"\\uZZZZ\"",
            "\"\\u+041\"",
            "\"\\u-001\"",
            "\"\\",
            "tru",
            "fals",
            "nul",
            "01",
            "-01",
            "123abc",
            "1.",
            "-",
            "@"
    })
    void rejectsMalformedJson(String invalid) {
        assertThatThrownBy(() -> MinimalJson.parse(invalid))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
