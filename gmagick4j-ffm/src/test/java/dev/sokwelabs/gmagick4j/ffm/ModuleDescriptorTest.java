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
package dev.sokwelabs.gmagick4j.ffm;

import static org.assertj.core.api.Assertions.assertThat;

import dev.sokwelabs.gmagick4j.client.GMClient;
import org.junit.jupiter.api.Test;

import java.lang.module.Configuration;
import java.lang.module.ModuleFinder;
import java.net.URISyntaxException;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;

/** The other tests run on the class path, so this test loads the classes as modules. */
class ModuleDescriptorTest {

    private static final String MODULE = "dev.sokwelabs.gmagick4j.ffm";

    @Test
    void loadsAsAModuleThatHidesTheRawPackage() throws Exception {
        Configuration configuration = ModuleLayer.boot().configuration().resolve(
                ModuleFinder.of(location(GMFfm.class), location(GMClient.class)), ModuleFinder.of(), Set.of(MODULE));
        ModuleLayer.Controller controller = ModuleLayer.defineModulesWithOneLoader(
                configuration, List.of(ModuleLayer.boot()), ClassLoader.getPlatformClassLoader());
        Module module = controller.layer().findModule(MODULE).orElseThrow();
        controller.enableNativeAccess(module);

        Class<?> ffm = module.getClassLoader().loadClass(GMFfm.class.getName());
        assertThat(ffm.getModule()).isSameAs(module);
        assertThat(ffm.getMethod("isAvailable").invoke(null)).isEqualTo(GMFfm.isAvailable());
        assertThat(module.isExported(MODULE)).isTrue();
        assertThat(module.isExported(MODULE + ".enums")).isTrue();
        assertThat(module.isExported(MODULE + ".wand")).isTrue();
        assertThat(module.isExported(MODULE + ".raw")).isFalse();
    }

    private static Path location(Class<?> type) throws URISyntaxException {
        return Path.of(type.getProtectionDomain().getCodeSource().getLocation().toURI());
    }
}
