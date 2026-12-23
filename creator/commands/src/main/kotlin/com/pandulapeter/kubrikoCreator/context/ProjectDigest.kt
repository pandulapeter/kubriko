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
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockTypeKind
import com.pandulapeter.kubrikoCreator.actors.CustomEventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.KotlinParent
import com.pandulapeter.kubrikoCreator.actors.KotlinWord
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.ProjectCustomBlocks
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.PropertyKind
import com.pandulapeter.kubrikoCreator.actors.codegen.SceneSettingsCodeGenerator
import com.pandulapeter.kubrikoCreator.commands.actorTypes.serialName

/**
 * A map of the game that Kubriko Creator computes from its model, not the AI: its types by folder, each with what it is
 * for, its Scenes, and who adds, collides with, reads, changes, or goes to whom. It opens every conversation of the
 * assistant, and the user sees it as the map of the game.
 */
public data class ProjectDigest(
    val projectName: String,
    val actorTypes: List<Type>,
    val managerTypes: List<Type>,
    val scenes: List<Scene>,
    val relations: List<RelationLine>,
    val sharedCustomBlocks: List<SharedCustomBlock> = emptyList(),
    val customEvents: List<CustomEvent> = emptyList(),
    val words: List<Word> = emptyList(),
    val kotlinEvents: List<Word> = emptyList(),
    val kotlinParents: List<String> = emptyList(),
    val kotlinManagerParents: List<String> = emptyList(),
) {
    /**
     * A hand-written function the Blocks can call, with what its call reads and gives as [notation].
     */
    public data class Word(
        val name: String,
        val notation: String,
    )

    /**
     * A custom Event, with its [notation] as [EventNotation] writes it.
     */
    public data class CustomEvent(
        val name: String,
        val notation: String,
    )

    /**
     * A shared custom Block ([ProjectCustomBlocks]), with its [notation] as [EventNotation] writes its Event.
     */
    public data class SharedCustomBlock(
        val name: String,
        val notation: String,
    )

    /**
     * @param folder Its folder, as a path of folder names, empty for none.
     * @param isSolid Whether its Actors are solid, by itself or as its parent.
     * @param properties Its own Properties, as [TypeNotation] writes them.
     * @param events Its own Events, by title.
     */
    public data class Type(
        val name: String,
        val folder: String,
        val description: String?,
        val parent: String?,
        val properties: List<String>,
        val events: List<String>,
        val isSolid: Boolean = false,
    )

    /**
     * @param actorCounts How many Actors of each type ID it places, its settings left out.
     */
    public data class Scene(
        val name: String,
        val description: String?,
        val actorCounts: Map<String, Int>,
    )

    /**
     * Everything one type refers to in one way: `Ball collides with Brick, Paddle`. What Scenes place is in [Scene].
     *
     * @param subjects What it refers to, each once, in the order first referred to.
     */
    public data class RelationLine(
        val owner: RelationSubject,
        val kind: RelationKind,
        val subjects: List<RelationSubject>,
    )

    public companion object {

        /**
         * @param sceneDescriptions What each Scene is for, by its name.
         * @param projectBlocks The project's shared custom Blocks ([ProjectCustomBlocks]).
         * @param customEvents The project's custom Events.
         * @param words The project's hand-written functions its Blocks can call.
         */
        public fun of(
            projectName: String,
            types: List<BlockTypeDefinition>,
            sceneCounts: Map<String, Map<String, Int>>,
            sceneDescriptions: Map<String, String>,
            projectBlocks: List<EventDefinition> = emptyList(),
            customEvents: List<CustomEventDefinition> = emptyList(),
            words: List<KotlinWord> = emptyList(),
            kotlinParents: List<KotlinParent> = emptyList(),
        ): ProjectDigest {
            val relations = ProjectRelations(ProjectCustomBlocks.withStandIn(types, projectBlocks), sceneCounts, customEvents, words, kotlinParents)
            val managerTypeNames = types.filterIsInstance<ManagerTypeDefinition>().mapTo(HashSet()) { it.name }
            val family = ActorTypeFamily(types.filterIsInstance<ActorTypeDefinition>())
            val sorted = types.sortedWith(compareBy({ it.folder }, { it.name }))
            return ProjectDigest(
                projectName = projectName,
                actorTypes = sorted.filterIsInstance<ActorTypeDefinition>().map { typeOf(it).copy(isSolid = family.isSolid(it.name)) },
                managerTypes = sorted.filterIsInstance<ManagerTypeDefinition>().map(::typeOf),
                scenes = sceneCounts.toSortedMap().map { (name, counts) ->
                    // The Scene settings and the values given to Manager types are no Actors of the Scene; the relations say what it gives values to.
                    Scene(name, sceneDescriptions[name], counts.filterKeys { typeId -> typeId != SceneSettingsCodeGenerator.SETTINGS_NAME && typeId !in managerTypeNames })
                },
                relations = linesOf(relations.all),
                sharedCustomBlocks = projectBlocks.map { SharedCustomBlock(it.name.orEmpty(), EventNotation.of(it)) },
                customEvents = customEvents.map { CustomEvent(it.name, EventNotation.of(it)) },
                kotlinEvents = words.filter { it.isEvent }.map { Word(it.qualifiedName, notationOf(it)) },
                words = words.filterNot { it.isEvent }.map { Word(it.qualifiedName, notationOf(it)) },
                kotlinParents = notationsOf(kotlinParents, BlockTypeKind.ACTOR),
                kotlinManagerParents = notationsOf(kotlinParents, BlockTypeKind.MANAGER),
            )
        }

        private fun notationsOf(parents: List<KotlinParent>, kind: BlockTypeKind) = parents.filter { it.kind == kind }.map { parent ->
            parent.qualifiedName + parent.properties.joinToString { "${it.name}: ${PropertyKind.of(it).serialName}" }.let { if (it.isEmpty()) "" else " (needs the Properties $it)" }
        }

        private fun notationOf(word: KotlinWord) = buildString {
            append(word.qualifiedName)
            if (!word.isProperty) append(word.parameters.joinToString(prefix = " (", postfix = ")") { parameter ->
                "${parameter.definition.name}: " + (if (parameter.definition is PropertyDefinition.Actor) "actor ${parameter.kotlinType}" else PropertyKind.of(parameter.definition).serialName) + if (parameter.choices.isEmpty()) "" else parameter.choices.joinToString(" or ", prefix = " ")
            })
            word.result?.let { append(", giving a ").append(it.kind.serialName) }
            word.receiver?.let { append(", for ").append(it) }
            if (word.owner != null && !word.isInManager) append(word.parents.sorted().joinToString(prefix = ", for types with the parent ", separator = " or "))
            append(": ").append(word.sentence)
            word.description?.let { append(" (").append(it).append(')') }
            if (word.isExpensive) append(", expensive")
            if (word.step != null) append(", takes time")
        }

        private fun typeOf(type: BlockTypeDefinition) = Type(
            name = type.name,
            folder = type.folder,
            description = type.description,
            parent = type.parent,
            properties = type.properties.map(TypeNotation::of),
            events = type.events.map(EventNotation::of),
        )

        private fun linesOf(relations: List<Relation>) = relations
            .filter { it.kind != RelationKind.INHERITS_FROM && it.kind != RelationKind.PLACES }
            .groupBy { it.place.owner to it.kind }
            .map { (key, grouped) -> RelationLine(owner = key.first, kind = key.second, subjects = grouped.map { it.subject }.distinct()) }
    }
}
