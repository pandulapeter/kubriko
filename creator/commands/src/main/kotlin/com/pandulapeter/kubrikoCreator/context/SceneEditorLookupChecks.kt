/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.context

import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.codegen.KotlinBodies

/**
 * Which Actors written in Kotlin look up a Manager type that extends a hand-written Manager in the Scene editor, which doesn't
 * have it: those converted before it got its parent, for example.
 */
internal object SceneEditorLookupChecks {

    /**
     * @param kotlinFiles Reads the Kotlin that isn't generated any more, by its path, which is only needed for such Manager types.
     */
    fun of(types: List<BlockTypeDefinition>, kotlinFiles: () -> Map<String, String>): List<HealthFinding> {
        val managers = types.filter { it is ManagerTypeDefinition && it.kotlinParent != null }.map { it.name }.ifEmpty { return emptyList() }
        // Only Actors that can be placed are in the Scene editor.
        val files = kotlinFiles().mapValues { KotlinBodies.codeOf(it.value) }.filterValues { "Editable" in it }.toSortedMap()
        return managers.flatMap { manager ->
            files.filterValues { isLookedUpAnywhere(manager, it) }.keys.map { HealthFinding(HealthFinding.Kind.MANAGER_NOT_IN_SCENE_EDITOR, RelationSubject.Type(manager), it) }
        }
    }

    /**
     * Whether a function in [code] looks [manager] up without having looked at whether it is in the Scene editor.
     */
    private fun isLookedUpAnywhere(manager: String, code: String): Boolean {
        val fields = Regex("\\blateinit\\s+var\\s+(\\w+)\\s*:\\s*(?:[\\w.]+\\.)?$manager\\b").findAll(code).map { it.groupValues[1] }
        val lookups = listOf("\\bget\\s*<\\s*(?:[\\w.]+\\.)?$manager\\s*>", "\\bget\\s*\\(\\s*(?:[\\w.]+\\.)?$manager\\s*::") + fields.map { "\\b$it\\s*=\\s*[\\w.]+\\.get\\s*\\(\\s*\\)" }
        return lookups.any { lookup ->
            Regex(lookup).findAll(code).any { "isInSceneEditor" !in code.substring(code.lastIndexOf("fun ", it.range.first).coerceAtLeast(0), it.range.first) }
        }
    }
}
