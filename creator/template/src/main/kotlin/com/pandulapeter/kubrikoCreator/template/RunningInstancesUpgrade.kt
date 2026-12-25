/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.template

import com.pandulapeter.kubrikoCreator.actors.codegen.ManagerTypeCodeGenerator

/**
 * Template version 8: `Game.kt` adds its Kubriko instance to the generated `KubrikoWiring.runningInstances` while it is
 * shown, and `GameEntryPoint` reports them to Kubriko Creator, so that `start_game` can wait until the game has drawn
 * its Actors. Since `start_game` only skips the wait without it, a file that doesn't look like the template's counts as
 * done rather than left to do by hand.
 */
internal object RunningInstancesUpgrade {
    private const val VERSION = 8
    private const val FIELD = "${ManagerTypeCodeGenerator.WIRING_NAME}.${ManagerTypeCodeGenerator.RUNNING_INSTANCES}"
    private const val ENTRY_POINT_FUNCTION = "getRunningInstances"
    private const val DISPOSAL = "onDispose { kubriko.dispose() }"

    fun isGameDone(text: String) = FIELD in text || disposalOf(text.lines()) == null

    /**
     * [text] (a `Game.kt`) adding its instance while it is shown, or [text] itself if it does already or its
     * `DisposableEffect` doesn't look like the template's.
     */
    fun game(text: String): String {
        val lines = text.lines()
        if (FIELD in text) return text
        val disposal = disposalOf(lines) ?: return text
        val indent = lines[disposal].takeWhile { it == ' ' }
        val replacement = listOf("$indent$FIELD += kubriko", "${indent}onDispose {", "$indent    $FIELD -= kubriko", "$indent    kubriko.dispose()", "$indent}")
        return (lines.take(disposal) + replacement + lines.drop(disposal + 1)).joinToString("\n")
    }

    /**
     * Whether [text] (a `GameEntryPoint.kt`) reports the running instances, however it does.
     */
    fun reportsInstances(text: String) = ENTRY_POINT_FUNCTION in text

    /**
     * Whether [line] of [lines] (a `GameEntryPoint.kt`) is all of the function reporting them, as the template has it, with or
     * without its type.
     */
    fun isEntryPointFunction(lines: List<String>, line: Int) =
        lines[line].trim().let { it.startsWith("override fun $ENTRY_POINT_FUNCTION()") && it.endsWith(" = $FIELD") } && !lines.isContinuedAfter(line)

    fun isEntryPointDone(text: String) = reportsInstances(text) || managersLineOf(text.lines()) == null

    /**
     * [text] (a `GameEntryPoint.kt`) reporting the running instances, or [text] itself if it does already or doesn't hand
     * the Scene editor its Managers in one line, as the template does.
     */
    fun entryPoint(text: String): String {
        val lines = text.lines()
        if (reportsInstances(text)) return text
        val line = managersLineOf(lines) ?: return text
        val indent = lines[line].takeWhile { it == ' ' }
        return (lines.take(line + 1) + listOf("", "${indent}override fun $ENTRY_POINT_FUNCTION() = $FIELD") + lines.drop(line + 1)).joinToString("\n")
    }

    /**
     * This version's step of `Game.kt`.
     */
    object GameStep : TemplateStep {
        override val version = VERSION

        override fun isDone(text: String, context: TemplateContext) = isGameDone(text)

        override fun change(text: String, context: TemplateContext) = game(text)
    }

    /**
     * This version's step of `GameEntryPoint.kt`.
     */
    object EntryPointStep : TemplateStep {
        override val version = VERSION

        override fun isDone(text: String, context: TemplateContext) = isEntryPointDone(text)

        override fun change(text: String, context: TemplateContext) = entryPoint(text)
    }

    private fun disposalOf(lines: List<String>) = lines.indices.filter { lines[it].trim() == DISPOSAL }.singleOrNull()

    private fun managersLineOf(lines: List<String>) =
        lines.indices.filter { lines[it].trimStart().startsWith("override fun createCustomManagers()") && lines[it].trimEnd().endsWith(")") }.singleOrNull()?.takeUnless(lines::isContinuedAfter)
}
