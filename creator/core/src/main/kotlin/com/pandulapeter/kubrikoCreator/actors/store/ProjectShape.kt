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

import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.DefinitionSets
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.KotlinParent
import com.pandulapeter.kubrikoCreator.actors.KotlinWord
import com.pandulapeter.kubrikoCreator.actors.codegen.ActedOnTypes
import com.pandulapeter.kubrikoCreator.actors.codegen.ActorWatch
import com.pandulapeter.kubrikoCreator.actors.codegen.GeneratedFamilies
import com.pandulapeter.kubrikoCreator.sprites.SpriteSheet

/**
 * What the code of a type outside every family reads of the rest of the project, so that [GeneratedTypeCode] generates it
 * again only when this or its own definition changed: every type with the Blocks of its Events left out (but its custom
 * Blocks', which calls of them read), and what is worked out from those Blocks for every type at once. Anything a type's
 * code reads of another type's Blocks has to be here, or the cache serves outdated code. Which types have a collision
 * mask isn't, since it follows from the Events.
 */
internal data class ProjectShape(
    val packageName: String,
    val types: List<BlockTypeDefinition>,
    val converted: List<ActorTypeDefinition>,
    val kubrikoVersion: String?,
    val spriteSheets: Map<String, SpriteSheet>,
    val definitions: DefinitionSets,
    val words: List<KotlinWord>,
    val kotlinParents: List<KotlinParent>,
    val kotlinManagers: List<String>,
    val countedTypes: List<String>,
    val timedFamilies: Set<String>,
    val watches: List<ActorWatch>,
    val actedOn: Map<String, Set<ActedOnTypes.Act>>,
    val navigatingActorTypeNames: Set<String>,
    val conversations: Map<String, String?>,
    val usesSaving: Boolean,
) {
    companion object {

        /**
         * The shape of the project whose types, as their code is generated from them, are [receivable], and whose
         * [families] were built from them.
         */
        fun of(
            packageName: String,
            receivable: List<BlockTypeDefinition>,
            converted: List<ActorTypeDefinition>,
            kotlin: ProjectKotlin,
            kubrikoVersion: String?,
            definitions: DefinitionSets,
            families: GeneratedFamilies,
            usesSaving: Boolean,
        ) = ProjectShape(
            packageName = packageName,
            types = receivable.map(::withoutBlocks),
            converted = converted,
            kubrikoVersion = kubrikoVersion,
            spriteSheets = families.spriteSheets,
            definitions = definitions.readByTypeCode(),
            words = kotlin.words,
            kotlinParents = kotlin.parents,
            kotlinManagers = kotlin.managers,
            countedTypes = families.countedTypes,
            timedFamilies = families.timedFamilies,
            watches = families.watches,
            actedOn = receivable.filterIsInstance<ActorTypeDefinition>().associate { it.name to families.actedOn.actsOn(it.name) },
            navigatingActorTypeNames = families.navigatingActorTypeNames,
            conversations = families.conversations,
            usesSaving = usesSaving,
        )

        private fun withoutBlocks(definition: BlockTypeDefinition) = definition.withEvents(
            definition.events.map { event -> if (event.type == EventType.CUSTOM_BLOCK) event else event.copy(blocks = emptyList()) },
        )
    }
}
