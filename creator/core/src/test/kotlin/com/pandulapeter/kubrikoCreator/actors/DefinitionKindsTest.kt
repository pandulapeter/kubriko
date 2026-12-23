/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.actors

import com.pandulapeter.kubrikoCreator.project.ProjectChange
import com.pandulapeter.kubrikoCreator.project.ProjectWatcher
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * What each project-wide kind of definition says of itself, and what a new one has to be part of: see the store's own
 * `DefinitionKindFilesTest` and the commands' `DefinitionKindsTest` for the rest.
 */
class DefinitionKindsTest {

    @Test
    fun everyKindIsListed() {
        val declared = DefinitionKinds::class.java.declaredFields.filter { it.type == DefinitionKind::class.java }.map { field ->
            field.isAccessible = true
            field.get(DefinitionKinds)
        }
        assertEquals(declared.toSet<Any?>(), DefinitionKinds.all.toSet<Any?>())
        assertEquals(DefinitionKinds.all.distinct(), DefinitionKinds.all)
    }

    @Test
    fun noTwoKindsShareAnIdOrAFolder() {
        assertEquals(emptyList(), DefinitionKinds.all.groupBy { it.id }.filterValues { it.size > 1 }.keys.toList())
        val folders = BlockTypeKind.entries.map { DefinitionPaths.folderPath(it, "") } + DefinitionPaths.CONVERTED_DIRECTORY + DefinitionKinds.all.map { it.directory }
        folders.forEachIndexed { index, folder ->
            assertEquals(emptyList(), folders.filterIndexed { other, path -> other != index && "$path/".startsWith("$folder/") }, "These are in $folder.")
        }
    }

    @Test
    fun aChangeOfAFileOfEachKindIsOneOfTheDefinitions() = DefinitionKinds.all.forEach { kind ->
        assertEquals(ProjectChange.BLOCK_TYPE_DEFINITIONS, ProjectWatcher.areaOf(kind.pathOf("A")), "$kind")
    }
}
