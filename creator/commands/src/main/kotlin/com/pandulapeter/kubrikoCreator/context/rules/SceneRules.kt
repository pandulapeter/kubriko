/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.context.rules

import com.pandulapeter.kubrikoCreator.commands.actorTypes.validateSize
import com.pandulapeter.kubrikoCreator.commands.scenes.validateMemberInScene
import com.pandulapeter.kubrikoCreator.commands.scenes.validateNewActorId
import com.pandulapeter.kubrikoCreator.commands.scenes.validateNotOnlyParent
import com.pandulapeter.kubrikoCreator.scenes.SceneDocument
import com.pandulapeter.kubrikoCreator.scenes.SceneSettingsState

/**
 * The Actors of the Scenes that can be read. Reading one gives an Actor without an ID, or with another's, one of its own, so
 * neither is a mistake, and a type or a file one names that is gone is the health checks' to find.
 */
internal object SceneRules : ProjectRule {
    override fun brokenIn(project: RuleProject): Sequence<Broken> {
        val scenes = project.surroundings.scenes
        return project.surroundings.sceneNames.asSequence().filter(scenes::isValid).flatMap { name -> brokenIn(project, name) }
    }

    private fun brokenIn(project: RuleProject, scene: String): List<Broken> {
        val actors = project.surroundings.scenes.actors(scene).orEmpty()
        val path = project.surroundings.pathOfScene(scene)
        val settingsIndex = SceneSettingsState.indexIn(actors)
        val typesSaid = HashSet<String>()
        val membersSaid = HashSet<String>()
        return actors.mapIndexedNotNull { index, actor ->
            val rejection = validateNewActorId(actor.id) { false }
                ?: project.model.family.definitionOf(actor.typeId)?.let(::validateNotOnlyParent)?.takeIf { typesSaid.add(actor.typeId) }
                ?: SceneDocument.castMemberOf(actor.state)?.let { project.model.validateMemberInScene(it, actor.typeId, isTaken = !membersSaid.add(it)) }
                ?: if (index == settingsIndex) SceneSettingsState.read(actor.state).let { validateSize(it.width, it.height) } else null
            rejection?.let { Broken(path, " [$index]", it) }
        }
    }
}
