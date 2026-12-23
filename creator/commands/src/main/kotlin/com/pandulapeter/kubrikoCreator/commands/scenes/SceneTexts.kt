/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands.scenes

import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.project.withLineBreaksOf
import com.pandulapeter.kubrikoCreator.scenes.SceneActorEntry
import com.pandulapeter.kubrikoCreator.scenes.SceneDocument

/**
 * The text of the Scene [name] holding [actors], with the line breaks its file has. Blocks.
 */
internal fun CommandContext.sceneTextOf(name: String, actors: List<SceneActorEntry>): String = SceneDocument.format(actors).withLineBreaksOf(scenes.read(name).orEmpty())

/**
 * The text of each Scene with an Actor that [change] changes, as it makes it, by the Scene's name; one that can't be read
 * is left out. Blocks.
 */
internal fun CommandContext.scenesChangedBy(change: (SceneActorEntry) -> SceneActorEntry): Map<String, String> = scenes.scanNames().mapNotNull { name ->
    val actors = scenes.actors(name) ?: return@mapNotNull null
    val changed = actors.map(change)
    if (changed == actors) null else name to sceneTextOf(name, changed)
}.toMap()
