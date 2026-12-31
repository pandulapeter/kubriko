/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.actors.store

import com.pandulapeter.kubrikoCreator.actors.ActorTypeFamily
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.Conversations
import com.pandulapeter.kubrikoCreator.actors.CustomEventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.GeneratedNames
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.NameList
import com.pandulapeter.kubrikoCreator.actors.SavedNames
import com.pandulapeter.kubrikoCreator.actors.Storylines
import com.pandulapeter.kubrikoCreator.actors.codegen.ActedOnCode
import com.pandulapeter.kubrikoCreator.actors.codegen.ActorCreationCode
import com.pandulapeter.kubrikoCreator.actors.codegen.ActorDescriptionCode
import com.pandulapeter.kubrikoCreator.actors.codegen.ActorTypeCodeGenerator
import com.pandulapeter.kubrikoCreator.actors.codegen.AudioCodeGenerator
import com.pandulapeter.kubrikoCreator.actors.codegen.CastCode
import com.pandulapeter.kubrikoCreator.actors.codegen.ConversationsCode
import com.pandulapeter.kubrikoCreator.actors.codegen.ConversationsCode.hasTexts
import com.pandulapeter.kubrikoCreator.actors.codegen.CustomEventDelivery
import com.pandulapeter.kubrikoCreator.actors.codegen.GeneratedFamilies
import com.pandulapeter.kubrikoCreator.actors.codegen.GeneratedFile
import com.pandulapeter.kubrikoCreator.actors.codegen.ManagerTypeCodeGenerator
import com.pandulapeter.kubrikoCreator.actors.codegen.NamedActorCode
import com.pandulapeter.kubrikoCreator.actors.codegen.NavigationCode
import com.pandulapeter.kubrikoCreator.actors.codegen.PluginManagers
import com.pandulapeter.kubrikoCreator.actors.codegen.SavingCode
import com.pandulapeter.kubrikoCreator.actors.codegen.SceneHoldCode
import com.pandulapeter.kubrikoCreator.actors.codegen.SceneSettingsCodeGenerator
import com.pandulapeter.kubrikoCreator.actors.codegen.ScenesCodeGenerator
import com.pandulapeter.kubrikoCreator.actors.codegen.SolidCode
import com.pandulapeter.kubrikoCreator.actors.codegen.SpritesCodeGenerator
import com.pandulapeter.kubrikoCreator.actors.codegen.StartsCode

/**
 * The generated files every project has besides its types' ([com.pandulapeter.kubrikoCreator.actors.GeneratedNames.ALL]),
 * which [BlockTypeStore] writes through [generatedCode] like a type's: never over one changed by hand, unless it is
 * among those being overwritten.
 */
internal class GeneratedSupportFiles(
    private val generatedCode: GeneratedCodeFiles,
) {

    /**
     * Writes every support file of the game made of [receivable], the types as their code is generated, each unless it
     * was changed by hand and isn't in [overwriting]; with what the user's own [kotlin] needs of them.
     */
    fun write(
        packageName: String,
        overwriting: Set<String>,
        receivable: List<BlockTypeDefinition>,
        actorTypeNames: NameList,
        managerTypes: List<ManagerTypeDefinition>,
        family: ActorTypeFamily,
        families: GeneratedFamilies,
        customEvents: List<CustomEventDefinition>,
        conversations: List<EventDefinition>,
        pluginManagers: PluginManagers,
        kubrikoVersion: String?,
        kotlin: ProjectKotlin,
        savedNames: SavedNames,
    ) {
        fun write(name: String, text: String?) = generatedCode.writeUnlessChangedByHand(name, text, isOverwriting = name in overwriting)
        write(ActorTypeCodeGenerator.REGISTRY_NAME, ActorTypeCodeGenerator.generateRegistry(actorTypeNames, packageName, managerTypes, family.namesWithChildren, ActorCreationCode.typesOf(families, generatedCode.changedByHand), family.cast.values))
        write(ScenesCodeGenerator.SCENES_NAME, ScenesCodeGenerator.generate(packageName, families.countedTypes, CustomEventDelivery.of(receivable + Conversations.standIn(conversations), customEvents, family), hasCast = family.cast.isNotEmpty(), isSaving = pluginManagers.usesSaving, hasStaying = pluginManagers.hasStaying, hasCollidingStaying = pluginManagers.hasCollidingStaying))
        write(StartsCode.NAME, StartsCode.generate(packageName))
        write(SceneHoldCode.NAME, SceneHoldCode.generate(packageName))
        GeneratedFile.RESOURCES.forEach { write(it, GeneratedFile.fromResource(it, packageName)) }
        val goesAround = pluginManagers.usesNavigation || kotlin.usesNavigation
        val hasConversations = needsConversations(conversations, receivable, kotlin)
        val hasCast = needsCast(family, hasConversations, pluginManagers, kotlin)
        write(SolidCode.NAME, if (pluginManagers.usesSolids) SolidCode.generate(packageName, goesAround) else null)
        write(NavigationCode.NAME, if (goesAround) NavigationCode.generate(packageName) else null)
        write(CastCode.NAME, if (hasCast) CastCode.generate(packageName) else null)
        write(ConversationsCode.PLAYER, if (hasConversations) ConversationsCode.generatePlayer(packageName) else null)
        val hasStorylines = Storylines.beatNamesOf(managerTypes).isNotEmpty()
        write(GeneratedNames.STORYLINE, if (hasStorylines) GeneratedFile.fromResource(GeneratedNames.STORYLINE, packageName) else null)
        write(GeneratedNames.LINE, if (hasConversations || hasStorylines) GeneratedFile.fromResource(GeneratedNames.LINE, packageName) else null)
        write(GeneratedNames.STORY_LOG, if (hasConversations || hasStorylines) GeneratedFile.fromResource(GeneratedNames.STORY_LOG, packageName) else null)
        write(GeneratedNames.SPEECH, if (hasConversations) ConversationsCode.generateSpeech(packageName) else null)
        write(ConversationsCode.BOX, if (hasConversations) ConversationsCode.generateBox(packageName) else null)
        write(ConversationsCode.NAME, if (hasConversations) ConversationsCode.generate(conversations, packageName, actorTypeNames, managerTypes, family, customEvents, kotlin.words) else null)
        write(GeneratedNames.TEXTS, if (conversations.isNotEmpty() || receivable.any { it.hasTexts }) ConversationsCode.generateTexts(conversations, actorTypeNames, managerTypes, family, customEvents, kotlin.words, receivable) else null)
        listOf(GeneratedNames.SAVED_GAME, GeneratedNames.SAVED_VALUES, GeneratedNames.SAVE_STORAGE).forEach { write(it, if (pluginManagers.usesSaving) GeneratedFile.fromResource(it, packageName) else null) }
        write(SavingCode.NAME, if (pluginManagers.usesSaving) SavingCode.generate(packageName, managerTypes, family, pluginManagers.savesBeats, savedNames, pluginManagers.hasStaying) else null)
        write(NamedActorCode.INTERFACE, NamedActorCode.generate(packageName))
        write(ActedOnCode.INTERFACE, ActedOnCode.generate(packageName))
        write(SceneSettingsCodeGenerator.SETTINGS_NAME, SceneSettingsCodeGenerator.generate(packageName))
        write(ManagerTypeCodeGenerator.WIRING_NAME, ManagerTypeCodeGenerator.generateWiring(managerTypes.map { it.name }, packageName, pluginManagers, kotlin.managers, managerTypes.filter { it.kotlinParent != null }.mapTo(HashSet()) { it.name }, ActorDescriptionCode.classesOf(families, generatedCode.changedByHand), hasCast, hasConversations, managerTypes.filter { it.name !in generatedCode.changedByHand }))
        write(
            AudioCodeGenerator.AUDIO_NAME,
            if (pluginManagers.usesAudio) {
                AudioCodeGenerator.generate(packageName, pluginManagers.sounds, pluginManagers.music, AudioCodeGenerator.takesSoundVolume(kubrikoVersion, pluginManagers.usesSoundVolume))
            } else {
                null
            },
        )
        write(
            SpritesCodeGenerator.SPRITES_NAME,
            if (pluginManagers.usesSprites) SpritesCodeGenerator.generate(packageName, pluginManagers.sprites) else null,
        )
    }

    companion object {

        /**
         * Whether the game made of [conversations] and [receivable] has the Manager holding conversations: the Actors hearing of
         * them are told by it, whether or not there is any.
         */
        fun needsConversations(conversations: List<EventDefinition>, receivable: List<BlockTypeDefinition>, kotlin: ProjectKotlin): Boolean =
            conversations.isNotEmpty() || kotlin.usesConversations || receivable.any { type -> type.hasTexts || type.events.any { it.type.isAboutConversation } }

        /**
         * Whether the game has the Manager finding the cast of [family].
         */
        fun needsCast(family: ActorTypeFamily, hasConversations: Boolean, pluginManagers: PluginManagers, kotlin: ProjectKotlin): Boolean =
            family.cast.isNotEmpty() || kotlin.usesCast || hasConversations || pluginManagers.usesSaving
    }
}
