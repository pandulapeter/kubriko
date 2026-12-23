/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands

import com.pandulapeter.kubrikoCreator.actors.DefinitionKind
import com.pandulapeter.kubrikoCreator.actors.DefinitionKinds
import com.pandulapeter.kubrikoCreator.context.FileGuide
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.ExperimentalSerializationApi
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals

/**
 * Everywhere the commands and the AI's context have to know each [DefinitionKind], but which compiles without one of them.
 */
class DefinitionKindsTest {

    @Test
    fun aFileOfEachKindIsNamedAsTheCommandsNameIt() = runTest {
        val context = commandContext()
        DefinitionKinds.all.forEach { kind -> assertEquals(targetOf(kind, "A"), context.targetOfPath(kind.pathOf("A")), "$kind") }
    }

    @OptIn(ExperimentalSerializationApi::class)
    @Test
    fun theFilesOfEachKindAreDescribed() = DefinitionKinds.all.forEach { kind ->
        assertContains(FileGuide.pages.getValue("README.md"), "`${kind.directory}/")
        val title = "## ${kind.serializer.descriptor.serialName.substringAfterLast('.')}"
        assertEquals(1, FileGuide.pages.values.count { title in it.lines() }, title)
    }
}
