/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.runConfigurations

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class GradleParametersTest {
    private fun propertiesIn(parameters: String) = GradleParameters.propertiesIn(parameters, projectPath = "/projects/My game")

    @Test
    fun propertiesAreSplitAsIntelliJSplitsThem() {
        assertEquals(emptyList(), propertiesIn("  "))
        assertEquals(listOf("-Pcheats=true", "-Dlanguage=de"), propertiesIn("-Pcheats=true   -Dlanguage=de"))
        assertEquals(listOf("-Ptitle=Two words", "-Pempty="), propertiesIn("\"-Ptitle=Two words\" -Pempty=\"\""))
        assertEquals(listOf("-Ptitle=A \"big\" game"), propertiesIn("-Ptitle=\"A \\\"big\\\" game\""))
        assertEquals(listOf("-Pcheats=true"), propertiesIn("-P cheats=true"))
        assertEquals(listOf("-Pfolder=C:\\games"), propertiesIn("-Pfolder=C:\\games"))
    }

    @Test
    fun theProjectsFolderIsPutInAndAnyOtherMacroIsNotGuessed() {
        assertEquals(listOf("-Plevels=/projects/My game/levels"), propertiesIn("\"-Plevels=\$PROJECT_DIR\$/levels\""))
        assertNull(propertiesIn("-Plevels=\$USER_HOME\$/levels"))
        assertNull(propertiesIn("-Pname=\$Prompt\$"))
    }

    @Test
    fun whatOnlyChangesTheOutputIsLeftOutAndAnythingElseCanNotBePassedOn() {
        assertEquals(listOf("-Pcheats=true"), propertiesIn("--info --console=plain -Pcheats=true -s"))
        listOf("--args=boss", "check", "-x test", "--init-script other.gradle", "-P", "--offline").forEach { assertNull(propertiesIn(it), it) }
    }
}
