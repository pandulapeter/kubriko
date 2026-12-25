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
import kotlin.test.assertTrue

/**
 * Keeps the project from being handed around in pieces, which may be of two moments: what needs its types with what they share
 * takes a `ProjectModel`, and only the files in [callers] put one of those calls together from its parts. A new one takes the
 * model instead of being added here, unless it has no model to take. What runs off the main thread reads no part's own flow either.
 */
class ProjectInPiecesTest {

    /**
     * The files that may make each call, by the call: `PluginUse` and `ConversationsCode` look at types as their code is generated, and the type
     * editor keeps what it reads for as long as the types' outlines stay the same.
     */
    private val callers = mapOf(
        "BlockScope.of(" to setOf("actors/ProjectModel.kt", "actors/codegen/ConversationsCode.kt", "actors/codegen/PluginUse.kt", "ui/actorTypes/TypeEditorContext.kt"),
        "ProjectRelations(" to setOf("context/ProjectRelations.kt"),
        "HealthChecks.of(" to setOf("context/HealthFindings.kt"),
    )

    /**
     * Every main source file's text, by its path from the root package's folder.
     */
    private val sources = creatorSourceRoots().flatMap { root ->
        val base = File(root, "com/pandulapeter/kubrikoCreator")
        root.walkTopDown().filter { it.extension == "kt" }.map { it.relativeTo(base).invariantSeparatorsPath to it.readText() }
    }

    @Test
    fun onlyTheModelsOwnFilesPutTheProjectTogetherFromItsParts() {
        callers.forEach { (call, allowed) ->
            val pattern = Regex("\\b${Regex.escape(call)}")
            assertEquals(allowed, sources.filter { (_, text) -> pattern.containsMatchIn(text) }.mapTo(HashSet()) { (path, _) -> path }, "The files calling $call")
        }
    }

    /**
     * What `context` works out, the rules of the project, and the validators those call run off the main thread, where two of the
     * flows may be of two moments.
     */
    @Test
    fun whatRunsOffTheMainThreadReadsTheModelAndNoneOfItsPartsFlows() {
        val validators = validatorsOfTheRules()
        assertTrue("commands/actorTypes/ActorTypeValidation.kt" in validators, "$validators")
        val piecewise = sources.filter { (path, _) -> path.startsWith("context/") || path in validators }.flatMap { (path, text) -> partRead.findAll(text).map { "$path: ${it.value}" } }
        assertEquals(emptyList(), piecewise, "Take CommandContext.model once, and pass it down.")
    }

    /**
     * The files declaring the functions of `commands` the rules import.
     */
    private fun validatorsOfTheRules(): Set<String> {
        val imported = sources.filter { (path, _) -> path.startsWith("context/rules/") }.flatMap { (_, text) -> commandImport.findAll(text).map { it.groupValues[1] to it.groupValues[2] } }.toSet()
        return imported.flatMapTo(HashSet()) { (name, function) ->
            val declaration = Regex("\\bfun (\\w+\\.)?$function\\(")
            sources.filter { (path, text) -> path.substringBeforeLast('/') == name.replace('.', '/') && declaration.containsMatchIn(text) }.map { (path, _) -> path }
        }
    }

    private companion object {
        val commandImport = Regex("import com\\.pandulapeter\\.kubrikoCreator\\.(commands\\.[\\w.]+)\\.(\\w+)")

        /**
         * A part of the project read off its types, or the types handed to a block that could read one under another name.
         */
        val partRead = Regex(
            """\w*[bB]lockTypes(!!|\?)?(\[|\.(types|actorTypes|managerTypes|definitions|projectBlocks|customEvents|words|wordHistory|kotlinParents|actorType|managerType|projectBlock|customEvent|get|let|run|also|apply)\b)""",
        )
    }
}
