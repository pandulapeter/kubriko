/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator

import com.pandulapeter.kubrikoCreator.testing.creatorSourceRoots
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Keeps the project from being handed around in pieces, which may be of two moments: what needs its types with what they share
 * takes a `ProjectModel`, and only the files in [callers] put one of those calls together from its parts. A new one takes the
 * model instead of being added here, unless it has no model to take.
 */
class ProjectInPiecesTest {

    /**
     * The files that may make each call, by the call: `PluginUse` looks at types as their code is generated, and the type editor
     * keeps what it reads for as long as the types' outlines stay the same.
     */
    private val callers = mapOf(
        "BlockScope.of(" to setOf("actors/ProjectModel.kt", "actors/codegen/PluginUse.kt", "ui/actorTypes/TypeEditorContext.kt"),
        "ProjectRelations(" to setOf("context/ProjectRelations.kt"),
        "HealthChecks.of(" to setOf("context/HealthFindings.kt"),
    )

    @Test
    fun onlyTheModelsOwnFilesPutTheProjectTogetherFromItsParts() {
        val sources = creatorSourceRoots().flatMap { root ->
            val base = File(root, "com/pandulapeter/kubrikoCreator")
            root.walkTopDown().filter { it.extension == "kt" }.map { it.relativeTo(base).invariantSeparatorsPath to it.readText() }
        }
        callers.forEach { (call, allowed) ->
            val pattern = Regex("\\b${Regex.escape(call)}")
            assertEquals(allowed, sources.filter { (_, text) -> pattern.containsMatchIn(text) }.mapTo(HashSet()) { (path, _) -> path }, "The files calling $call")
        }
    }
}
