/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.actors.codegen

import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.ActorTypeFamily
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.CustomEventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.FULL_VOLUME
import com.pandulapeter.kubrikoCreator.actors.NumberValue
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.SpriteFiles
import com.pandulapeter.kubrikoCreator.actors.audioFile
import com.pandulapeter.kubrikoCreator.actors.customBlocks
import com.pandulapeter.kubrikoCreator.actors.fixedPath
import com.pandulapeter.kubrikoCreator.actors.values
import com.pandulapeter.kubrikoCreator.project.KubrikoArtifact

/**
 * What the generated code needs from Kubriko's plugins, decided from every type of the project at once ([PluginUse]), so
 * that a game only depends on the plugins it uses.
 *
 * @param collidableActorTypeNames The Actor types that take part in a collision Event, on either side of it: only these
 *   get a collision mask.
 * @param usesKeyboard Whether any type has an Event reacting to a key or checks whether a key is held.
 * @param usesAudio Whether any type plays a sound or music, or stops the music, or any Scene has music.
 * @param sounds The sound files the Blocks play, by their path from `composeResources`.
 * @param usesSoundVolume Whether a Block plays a sound at less than full volume ([AudioCodeGenerator.generate]).
 * @param music The music files the Blocks and the Scenes play, by their path from `composeResources`.
 * @param sprites The resource accessors of the sprites the Actor types are drawn as ([SpritesCodeGenerator]); the game uses
 *   the sprites plugin when there are any.
 */
internal data class PluginManagers(
    val collidableActorTypeNames: Set<String> = emptySet(),
    val usesKeyboard: Boolean = false,
    val usesAudio: Boolean = false,
    val sounds: Set<String> = emptySet(),
    val usesSoundVolume: Boolean = false,
    val music: Set<String> = emptySet(),
    val sprites: Set<String> = emptySet(),
) {
    val usesCollisions get() = collidableActorTypeNames.isNotEmpty()
    val usesSprites get() = sprites.isNotEmpty()

    /**
     * The plugins' Managers the game creates with `newInstance`, other than the one that draws sprites.
     */
    val managerNames
        get() = listOfNotNull(
            "CollisionManager".takeIf { usesCollisions },
            "KeyboardInputManager".takeIf { usesKeyboard },
            "MusicManager".takeIf { usesAudio },
            "SoundManager".takeIf { usesAudio },
        )

    companion object {
        /**
         * @param sceneMusic The music of every Scene that has some, by its path from `composeResources`.
         * @param family The families of the Actor types among [definitions], passed in when the caller has them already.
         * @param customEvents The project's custom Events, whose parameters the Blocks receiving them may play.
         */
        fun of(
            definitions: List<BlockTypeDefinition>,
            sceneMusic: Set<String> = emptySet(),
            family: ActorTypeFamily = ActorTypeFamily(definitions.filterIsInstance<ActorTypeDefinition>()),
            customEvents: List<CustomEventDefinition> = emptyList(),
        ): PluginManagers {
            val actorTypes = definitions.filterIsInstance<ActorTypeDefinition>()
            val actorTypeNames = actorTypes.mapTo(mutableSetOf()) { it.name }
            // A parent stands for its children, and children inherit their parent's Events.
            val collidableActorTypeNames = actorTypes.flatMapTo(mutableSetOf()) { definition ->
                family.eventsOf(definition.name)
                    .filter { it.type == EventType.COLLISION && it.otherActorType in actorTypeNames }
                    .flatMap { listOf(definition.name) + family.familyOf(it.otherActorType!!) }
            }
            val pluginsInUse = PluginUse.of(definitions, family = family, customEvents = customEvents).mapTo(HashSet()) { it.artifact }
            val properties = definitions.flatMap { definition -> definition.properties + definition.customBlocks.flatMap { it.parameters } }
            val blocks = definitions.flatMap { definition ->
                definition.events.filter { GeneratedCode.isGenerated(it, definition.kind, actorTypeNames) }
                    .flatMap { event -> event.blocks.filter { GeneratedCode.isGenerated(it, event.type, definition.kind) } }
            }
            return PluginManagers(
                collidableActorTypeNames = collidableActorTypeNames,
                usesKeyboard = KubrikoArtifact.KEYBOARD_INPUT in pluginsInUse,
                usesAudio = sceneMusic.isNotEmpty() || KubrikoArtifact.AUDIO_PLAYBACK in pluginsInUse,
                // A Property's and a parameter's starting file is preloaded too; one set later loads as it first plays.
                sounds = blocks.flatMapTo(sortedSetOf()) { block -> block.values.sounds.mapNotNull { it.fixedPath } } +
                    properties.mapNotNull { (it as? PropertyDefinition.Sound)?.initialValue?.ifEmpty { null } },
                usesSoundVolume = blocks.any { it is BlockDefinition.PlaySound && it.volume != NumberValue.Fixed(FULL_VOLUME) },
                music = blocks.flatMapTo(sortedSetOf()) { block -> block.values.music.mapNotNull { it.fixedPath } } + sceneMusic +
                    properties.mapNotNull { (it as? PropertyDefinition.Music)?.initialValue?.ifEmpty { null } },
                sprites = actorTypes.mapNotNullTo(sortedSetOf()) { type -> type.sprite?.let(SpriteFiles::accessorOf) },
            )
        }
    }
}
