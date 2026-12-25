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
 * Template version 17: Kubriko Creator plays the story from any beat. Every platform's entry point sets
 * `KubrikoWiring.firstBeatOverride` right after `firstSceneOverride`, reading it from the same place. Since playing only starts
 * at the story's beginning without it, a file that doesn't set `firstSceneOverride` once counts as done rather than left to do
 * by hand.
 */
internal object FirstBeatOverrideUpgrade : TemplateStep {
    private const val FIRST_BEAT_SWITCH = "${ManagerTypeCodeGenerator.WIRING_NAME}.${ManagerTypeCodeGenerator.FIRST_BEAT_FLAG}"
    private const val FIRST_SCENE_SWITCH = "${ManagerTypeCodeGenerator.WIRING_NAME}.${ManagerTypeCodeGenerator.FIRST_SCENE_FLAG}"
    override val version = 17

    /**
     * What it sets has to be there, or the game would no longer compile.
     */
    override fun isPossible(context: TemplateContext) = context.read(context.wiringPath)?.let(ManagerTypeCodeGenerator::overridesFirstBeat) != false

    override fun isDone(text: String, context: TemplateContext) = isDone(text)

    override fun change(text: String, context: TemplateContext) = change(text)

    /**
     * Whether [text] (an entry point) sets the beat the story starts at, however it does.
     */
    fun setsBeat(text: String) = FIRST_BEAT_SWITCH in text

    fun isDone(text: String) = setsBeat(text) || sceneLineOf(text.lines()) == null

    /**
     * [text] (an entry point) setting the beat the story starts at after the Scene the game starts with, or [text] itself if there
     * is nothing to do.
     */
    fun change(text: String): String {
        if (isDone(text)) return text
        val lines = text.lines().toMutableList()
        val line = checkNotNull(sceneLineOf(lines))
        lines.add(
            line + 1,
            lines[line].replace(FIRST_SCENE_SWITCH, FIRST_BEAT_SWITCH).replace("\"${ManagerTypeCodeGenerator.FIRST_SCENE_PROPERTY}\"", "\"${ManagerTypeCodeGenerator.FIRST_BEAT_PROPERTY}\""),
        )
        return lines.joinToString("\n")
    }

    private fun sceneLineOf(lines: List<String>) =
        lines.indices.filter { FIRST_SCENE_SWITCH in lines[it] }.singleOrNull()
            ?.takeIf { lines[it].trimEnd().endsWith("\"${ManagerTypeCodeGenerator.FIRST_SCENE_PROPERTY}\")") && !lines.isContinuedAfter(it) }
}
