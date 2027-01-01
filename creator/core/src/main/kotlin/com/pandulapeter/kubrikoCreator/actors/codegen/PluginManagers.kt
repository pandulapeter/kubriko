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
import com.pandulapeter.kubrikoCreator.actors.BlockTypeKind
import com.pandulapeter.kubrikoCreator.actors.CustomEventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.FULL_VOLUME
import com.pandulapeter.kubrikoCreator.actors.KotlinParent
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
 * @param collidableActorTypeNames The Actor types that are solid or take part in a collision Event, on either side of it:
 *   only these get a collision mask.
 * @param usesSolids Whether any Actor type is solid, so the game has [SolidCode]'s file.
 * @param navigatingActorTypeNames The Actor types with a Block walking solid Actors to a place around the others
 *   ([NavigationCode]), which makes every solid Actor of the game one they go around.
 * @param usesKeyboard Whether any type has an Event reacting to a key, checks whether a key is held, or has a hand-written parent
 *   hearing keys.
 * @param usesPointer Whether any type has a hand-written parent hearing the pointer.
 * @param usesGamepad Whether the Actor type that interacts does so by a gamepad button too, or any type has a hand-written
 *   parent hearing gamepads.
 * @param usesAudio Whether any type plays a sound or music, or stops the music, or any Scene has music.
 * @param sounds The sound files the Blocks play, by their path from `composeResources`.
 * @param usesSoundVolume Whether a Block plays a sound at less than full volume ([AudioCodeGenerator.generate]).
 * @param music The music files the Blocks and the Scenes play, by their path from `composeResources`.
 * @param hasStaying Whether Actors of any type stay when the Scene changes ([SceneStayingCode]).
 * @param hasCollidingStaying Whether any of those or of their families is in [collidableActorTypeNames], or has a hand-written parent with a collision mask.
 * @param usesSaving Whether the game saves its progress ([SavingCode]).
 * @param savesBeats Whether it saves by itself as a beat is over ([SavingCode.savesBeats]).
 * @param createdByGame The names of those the game's own Kotlin creates, which another one would replace.
 * @param sprites The resource accessors of the sprites the Actor types are drawn as ([SpritesCodeGenerator]); the game uses
 *   the sprites plugin when there are any.
 */
internal data class PluginManagers(
    val collidableActorTypeNames: Set<String> = emptySet(),
    val usesSolids: Boolean = false,
    val navigatingActorTypeNames: Set<String> = emptySet(),
    val usesKeyboard: Boolean = false,
    val usesPointer: Boolean = false,
    val usesGamepad: Boolean = false,
    val usesAudio: Boolean = false,
    val sounds: Set<String> = emptySet(),
    val usesSoundVolume: Boolean = false,
    val music: Set<String> = emptySet(),
    val sprites: Set<String> = emptySet(),
    val hasStaying: Boolean = false,
    val hasCollidingStaying: Boolean = false,
    val usesSaving: Boolean = false,
    val savesBeats: Boolean = false,
    val createdByGame: Set<String> = emptySet(),
) {
    val usesCollisions get() = collidableActorTypeNames.isNotEmpty()
    val usesNavigation get() = navigatingActorTypeNames.isNotEmpty()
    val usesSprites get() = sprites.isNotEmpty()

    /**
     * The plugins' Managers the game creates with `newInstance`, other than the one that draws sprites.
     */
    val managerNames
        get() = listOfNotNull(
            "CollisionManager".takeIf { usesCollisions },
            NavigationCode.MANAGER.takeIf { usesNavigation },
            InputTrait.KEYBOARD.managerName.takeIf { usesKeyboard },
            InputTrait.POINTER.qualifiedManagerName.takeIf { usesPointer },
            InputTrait.GAMEPAD.qualifiedManagerName.takeIf { usesGamepad },
            "MusicManager".takeIf { usesAudio },
            "SoundManager".takeIf { usesAudio },
            PERSISTENCE_MANAGER.takeIf { usesSaving },
        ).filterNot { it.substringAfterLast('.') in createdByGame }

    /**
     * Those the Scene editor has only when it is given them.
     */
    val sceneEditorManagerNames get() = listOfNotNull(InputTrait.GAMEPAD.qualifiedManagerName.takeIf { usesGamepad })

    companion object {
        const val PERSISTENCE_MANAGER = "com.pandulapeter.kubriko.persistence.PersistenceManager"

        /**
         * @param sceneMusic The music of every Scene that has some, by its path from `composeResources`.
         * @param family The families of the Actor types among [definitions], passed in when the caller has them already.
         * @param customEvents The project's custom Events, whose parameters the Blocks receiving them may play.
         * @param kotlinParents The project's hand-written classes the types may extend.
         */
        fun of(
            definitions: List<BlockTypeDefinition>,
            sceneMusic: Set<String> = emptySet(),
            family: ActorTypeFamily = ActorTypeFamily(definitions.filterIsInstance<ActorTypeDefinition>()),
            customEvents: List<CustomEventDefinition> = emptyList(),
            kotlinParents: List<KotlinParent> = emptyList(),
        ): PluginManagers {
            val actorTypes = definitions.filterIsInstance<ActorTypeDefinition>()
            val actorTypeNames = actorTypes.mapTo(mutableSetOf()) { it.name }
            // A parent stands for its children, and children inherit their parent's Events.
            val collidableActorTypeNames = actorTypes.flatMapTo(mutableSetOf()) { definition ->
                family.eventsOf(definition.name)
                    .filter { it.type == EventType.COLLISION && GeneratedCode.isGenerated(it, BlockTypeKind.ACTOR, actorTypeNames, family.familyStatesOf(definition.name)) }
                    .flatMap { listOf(definition.name) + family.familyOf(it.otherActorType!!) }
            }
            val solidActorTypeNames = actorTypeNames.filter(family::isSolid)
            val stayingTypes = actorTypes.filter { family.staysBetweenScenes(it.name) }
            val uses = PluginUse.of(definitions, family = family, customEvents = customEvents)
            val pluginsInUse = uses.mapTo(HashSet()) { it.artifact }
            val properties = definitions.flatMap { definition -> definition.properties + definition.customBlocks.flatMap { it.parameters } }
            val blocks = definitions.flatMap { definition ->
                definition.events.filter { GeneratedCode.isGenerated(it, definition.kind, actorTypeNames, GeneratedCode.stateNamesOf(definition, family)) }
                    .flatMap { event -> event.blocks.filter { GeneratedCode.isGenerated(it, event.type, definition.kind) } }
            }
            val inputTraits = if (kotlinParents.none { it.inputTraits.isNotEmpty() }) emptySet() else actorTypes.flatMapTo(HashSet()) { KotlinParent.of(it, family, kotlinParents)?.inputTraits.orEmpty() }
            return PluginManagers(
                collidableActorTypeNames = collidableActorTypeNames + solidActorTypeNames,
                usesSolids = solidActorTypeNames.isNotEmpty(),
                hasStaying = stayingTypes.isNotEmpty(),
                hasCollidingStaying = stayingTypes.any { type ->
                    family.familyOf(family.rootOf(type.name)).any { it in collidableActorTypeNames || it in solidActorTypeNames } || KotlinParent.of(type, family, kotlinParents)?.hasCollisionMask == true
                },
                navigatingActorTypeNames = uses.filter { it.artifact == KubrikoArtifact.NAVIGATION }.mapTo(HashSet()) { it.owner },
                usesKeyboard = KubrikoArtifact.KEYBOARD_INPUT in pluginsInUse || InputTrait.KEYBOARD.trait in inputTraits,
                usesPointer = InputTrait.POINTER.trait in inputTraits,
                usesGamepad = KubrikoArtifact.GAMEPAD_INPUT in pluginsInUse || InputTrait.GAMEPAD.trait in inputTraits,
                usesAudio = sceneMusic.isNotEmpty() || KubrikoArtifact.AUDIO_PLAYBACK in pluginsInUse,
                // A Property's and a parameter's starting file is preloaded too; one set later loads as it first plays.
                sounds = blocks.flatMapTo(sortedSetOf()) { block -> block.values.sounds.mapNotNull { it.fixedPath } } +
                    properties.mapNotNull { (it as? PropertyDefinition.Sound)?.initialValue?.ifEmpty { null } },
                usesSoundVolume = blocks.any { it is BlockDefinition.PlaySound && it.volume != NumberValue.Fixed(FULL_VOLUME) },
                music = blocks.flatMapTo(sortedSetOf()) { block -> block.values.music.mapNotNull { it.fixedPath } } + sceneMusic +
                    properties.mapNotNull { (it as? PropertyDefinition.Music)?.initialValue?.ifEmpty { null } },
                usesSaving = KubrikoArtifact.PERSISTENCE in pluginsInUse,
                savesBeats = SavingCode.savesBeats(blocks.asSequence()),
                sprites = actorTypes.mapNotNullTo(sortedSetOf()) { type -> type.sprite?.let(SpriteFiles::accessorOf) },
            )
        }
    }
}
