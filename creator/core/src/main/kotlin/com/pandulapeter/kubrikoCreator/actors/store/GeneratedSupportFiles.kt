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
import com.pandulapeter.kubrikoCreator.actors.CustomEventDefinition
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.NameList
import com.pandulapeter.kubrikoCreator.actors.codegen.ActedOnCode
import com.pandulapeter.kubrikoCreator.actors.codegen.ActorCreationCode
import com.pandulapeter.kubrikoCreator.actors.codegen.ActorDescriptionCode
import com.pandulapeter.kubrikoCreator.actors.codegen.ActorTypeCodeGenerator
import com.pandulapeter.kubrikoCreator.actors.codegen.AudioCodeGenerator
import com.pandulapeter.kubrikoCreator.actors.codegen.CastCode
import com.pandulapeter.kubrikoCreator.actors.codegen.CustomEventDelivery
import com.pandulapeter.kubrikoCreator.actors.codegen.GeneratedFamilies
import com.pandulapeter.kubrikoCreator.actors.codegen.GeneratedFile
import com.pandulapeter.kubrikoCreator.actors.codegen.ManagerTypeCodeGenerator
import com.pandulapeter.kubrikoCreator.actors.codegen.NamedActorCode
import com.pandulapeter.kubrikoCreator.actors.codegen.NavigationCode
import com.pandulapeter.kubrikoCreator.actors.codegen.PluginManagers
import com.pandulapeter.kubrikoCreator.actors.codegen.SceneSettingsCodeGenerator
import com.pandulapeter.kubrikoCreator.actors.codegen.ScenesCodeGenerator
import com.pandulapeter.kubrikoCreator.actors.codegen.SolidCode
import com.pandulapeter.kubrikoCreator.actors.codegen.SpritesCodeGenerator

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
        pluginManagers: PluginManagers,
        kubrikoVersion: String?,
        kotlin: ProjectKotlin,
    ) {
        fun write(name: String, text: String?) = generatedCode.writeUnlessChangedByHand(name, text, isOverwriting = name in overwriting)
        write(ActorTypeCodeGenerator.REGISTRY_NAME, ActorTypeCodeGenerator.generateRegistry(actorTypeNames, packageName, managerTypes, family.namesWithChildren, ActorCreationCode.typesOf(families, generatedCode.changedByHand), family.cast.values))
        write(ScenesCodeGenerator.SCENES_NAME, ScenesCodeGenerator.generate(packageName, families.countedTypes, CustomEventDelivery.of(receivable, customEvents, family), hasCast = family.cast.isNotEmpty()))
        GeneratedFile.RESOURCES.forEach { write(it, GeneratedFile.fromResource(it, packageName)) }
        val goesAround = pluginManagers.usesNavigation || kotlin.usesNavigation
        val hasCast = family.cast.isNotEmpty() || kotlin.usesCast
        write(SolidCode.NAME, if (pluginManagers.usesSolids) SolidCode.generate(packageName, goesAround) else null)
        write(NavigationCode.NAME, if (goesAround) NavigationCode.generate(packageName) else null)
        write(CastCode.NAME, if (hasCast) CastCode.generate(packageName) else null)
        write(NamedActorCode.INTERFACE, NamedActorCode.generate(packageName))
        write(ActedOnCode.INTERFACE, ActedOnCode.generate(packageName))
        write(SceneSettingsCodeGenerator.SETTINGS_NAME, SceneSettingsCodeGenerator.generate(packageName))
        write(ManagerTypeCodeGenerator.WIRING_NAME, ManagerTypeCodeGenerator.generateWiring(managerTypes.map { it.name }, packageName, pluginManagers, kotlin.managers, managerTypes.filter { it.kotlinParent != null }.mapTo(HashSet()) { it.name }, ActorDescriptionCode.classesOf(families, generatedCode.changedByHand), hasCast))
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
}
