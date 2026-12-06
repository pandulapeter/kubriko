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

import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.ActorTypeFamily
import com.pandulapeter.kubrikoCreator.actors.AudioFiles
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.ConditionDefinition
import com.pandulapeter.kubrikoCreator.actors.KotlinWord
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.customBlocks
import com.pandulapeter.kubrikoCreator.actors.fixedPath
import com.pandulapeter.kubrikoCreator.actors.otherStateChecks
import com.pandulapeter.kubrikoCreator.actors.stateNames

/**
 * Blocks, Events, placeholders, parents, and Scenes' music naming an Actor type, a Scene, a Property, a state, or an audio file
 * that doesn't exist: what is left of a thing deleted outside Kubriko Creator (a file deleted in a terminal, a git checkout), since
 * deleting it in Kubriko Creator cleans those up. Each finding is about the type holding the reference, at its place.
 */
internal object MissingReferenceChecks {

    /**
     * @param audioFiles The project's sounds and music, or null if they aren't known, which leaves the play Blocks and
     *   the Scenes' music out.
     * @param sceneMusic The music each Scene plays, by the Scene's name ([SceneCounts.music]).
     * @param sceneSavedAudio The sounds and music the Scenes save for sound and music Properties ([SceneCounts.savedAudio]),
     *   each checked against the files of its kind.
     */
    fun of(
        types: List<BlockTypeDefinition>,
        relations: ProjectRelations,
        sceneNames: Collection<String>,
        audioFiles: AudioFiles? = null,
        sceneMusic: Map<String, String> = emptyMap(),
        sceneSavedAudio: Map<String, SavedAudio> = emptyMap(),
    ): List<HealthFinding> {
        val typeNames = types.mapTo(HashSet()) { it.name }
        val declared = types.associate { type -> type.name to type.properties.mapTo(HashSet()) { it.name } }
        val customBlocks = types.associate { type -> type.name to type.customBlocks.mapNotNullTo(HashSet()) { it.name } }
        val scenes = sceneNames.toHashSet()
        val missingRelations = relations.all.filter { relation ->
            when (val subject = relation.subject) {
                is RelationSubject.Type -> relation.kind != RelationKind.PLACES && relation.kind != RelationKind.NAMES_IN_KOTLIN && subject.name !in typeNames
                is RelationSubject.Scene -> subject.name !in scenes
                is RelationSubject.Property -> declared[subject.owner]?.contains(subject.name) != true
                is RelationSubject.CustomBlock -> if (subject.owner == KotlinWord.OWNER) !relations.canCallWord(relation.place, subject.name) else customBlocks[subject.owner]?.contains(subject.name) != true
                is RelationSubject.CustomEvent -> !relations.canReceive(relation.place, subject.name)
                is RelationSubject.Page, is RelationSubject.Image, is RelationSubject.Resource, is RelationSubject.Timer, is RelationSubject.State, is RelationSubject.Folder -> false
            }
        }.map { finding(it.place, relations.missingNameOf(it.subject)) }
        val missingSceneMusic = audioFiles?.let { files ->
            sceneMusic.filterValues { it !in files.music }.map { (scene, music) -> finding(RelationPlace.Scene(scene), music) } +
                sceneSavedAudio.flatMap { (scene, saved) ->
                    (saved.sounds.filter { it !in files.sounds } + saved.music.filter { it !in files.music }).map { finding(RelationPlace.Scene(scene), it) }
                }
        }.orEmpty()
        return (missingRelations + missingStates(types) + audioFiles?.let { missingAudioFiles(types, relations, it) }.orEmpty() + missingSceneMusic).distinct()
    }

    /**
     * Events about or limited to a state, Blocks switching to or checking one, and Actors carried by one, that an Actor
     * type's family line doesn't have, which its generated code leaves out or never finds true, and checks of the other
     * Actor's state its type's line doesn't have, named with the type. An unchosen one is unfinished, not missing.
     */
    private fun missingStates(types: List<BlockTypeDefinition>) = buildList {
        val actorTypes = types.filterIsInstance<ActorTypeDefinition>()
        val family = ActorTypeFamily(actorTypes)
        actorTypes.forEach { type ->
            val states = family.statesOf(type.name).toSet()
            type.carriedActors.forEach { carried -> if (carried.state !in states) add(finding(RelationPlace.Type(type.name), carried.state)) }
            type.events.forEachIndexed { eventIndex, event ->
                event.trigger.state?.takeIf { it !in states }?.let { add(finding(RelationPlace.Type(type.name, eventIndex), it)) }
                event.blocks.forEachIndexed { blockIndex, block ->
                    val place = RelationPlace.Type(type.name, eventIndex, blockIndex)
                    block.stateNames.firstOrNull { it.isNotEmpty() && it !in states }?.let { add(finding(place, it)) }
                    block.otherStateChecks.firstOrNull { check -> isMissing(check, family) }?.let { add(finding(place, "${it.actorType}.${it.state}")) }
                }
            }
        }
    }

    /**
     * Whether [check] names a state the line of the Actor type it checks doesn't have, which is there.
     */
    private fun isMissing(check: ConditionDefinition.InState, family: ActorTypeFamily) = check.actorType?.let { actorType ->
        family.definitionOf(actorType) != null && check.state.isNotEmpty() && check.state !in family.statesOf(actorType)
    } == true

    private fun missingAudioFiles(types: List<BlockTypeDefinition>, relations: ProjectRelations, audioFiles: AudioFiles) = buildList {
        fun addMissing(place: RelationPlace, properties: List<PropertyDefinition>) = properties.forEach { property ->
            val missing = when (property) {
                is PropertyDefinition.Sound -> property.initialValue.takeIf { it.isNotEmpty() && it !in audioFiles.sounds }
                is PropertyDefinition.Music -> property.initialValue.takeIf { it.isNotEmpty() && it !in audioFiles.music }
                else -> null
            }
            if (missing != null) add(finding(place, missing))
        }
        relations.customEvents.forEach { event -> addMissing(RelationPlace.CustomEvent(event.name), event.parameters) }
        types.forEach { type ->
            addMissing(RelationPlace.Type(type.name), type.properties + type.customBlocks.flatMap { it.parameters })
            type.events.forEachIndexed { eventIndex, event ->
                event.blocks.forEachIndexed { blockIndex, block ->
                    val missing = when (block) {
                        is BlockDefinition.PlaySound -> block.sound.fixedPath?.takeIf { it !in audioFiles.sounds }
                        is BlockDefinition.PlayMusic -> block.music.fixedPath?.takeIf { it !in audioFiles.music }
                        else -> null
                    }
                    if (missing != null) add(finding(RelationPlace.Type(type.name, eventIndex, blockIndex), missing))
                }
            }
        }
    }

    private fun finding(place: RelationPlace, missing: String) = HealthFinding(HealthFinding.Kind.REFERENCE_MISSING, place.owner, detail = place.toString(), usage = missing)
}
