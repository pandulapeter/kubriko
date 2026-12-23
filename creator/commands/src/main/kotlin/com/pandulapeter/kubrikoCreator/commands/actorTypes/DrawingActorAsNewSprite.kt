/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands.actorTypes

import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.RescanFiles
import com.pandulapeter.kubrikoCreator.commands.asOneStep
import com.pandulapeter.kubrikoCreator.commands.resources.AddResource
import com.pandulapeter.kubrikoCreator.commands.resources.newResourcePathsOf
import com.pandulapeter.kubrikoCreator.console.ConsoleEntry
import java.io.File

/**
 * [making], which make sprites, and drawing [actorType] as the one of them at [sprite], as one step to undo.
 */
public fun drawingActorAsNewSprite(actorType: String, sprite: String, making: List<Invocation<*>>): Invocation<*> =
    asOneStep(making + Invocation(RescanFiles, Unit) + Invocation(SetAppearance, SetAppearance.Input(actorType, sprite = sprite)))

/**
 * Adding the image [files] to the project under their own names, and drawing [actorType] as the first, as one step to undo, or
 * null if none can be added. Those the game couldn't read are left out and reported, each with why, so that they don't keep
 * the others from being added.
 */
public suspend fun CommandContext.drawingActorAsAddedSprites(actorType: String, files: List<File>): Invocation<*>? {
    val problems = files.associateWith { AddResource.problemOf(this, it) }
    problems.values.filterNotNull().forEach { report(ConsoleEntry.Status(it.reason, isError = true, arguments = it.arguments)) }
    val readable = files.filter { problems[it] == null }
    val adding = readable.zip(newResourcePathsOf(readable.map { it.name })).mapNotNull { (file, path) -> path?.let { AddResource.Input(file.path, it) } }
    return adding.firstOrNull()?.let { first -> drawingActorAsNewSprite(actorType, first.path, adding.map { Invocation(AddResource, it) }) }
}
