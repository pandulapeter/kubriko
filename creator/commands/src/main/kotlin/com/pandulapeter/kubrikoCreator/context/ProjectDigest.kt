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
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockTypeKind
import com.pandulapeter.kubrikoCreator.actors.Conversations
import com.pandulapeter.kubrikoCreator.actors.KotlinParent
import com.pandulapeter.kubrikoCreator.actors.KotlinWord
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.ProjectCustomBlocks
import com.pandulapeter.kubrikoCreator.actors.ProjectModel
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.PropertyKind
import com.pandulapeter.kubrikoCreator.actors.codegen.SceneSettingsCodeGenerator
import com.pandulapeter.kubrikoCreator.commands.actorTypes.serialName
import com.pandulapeter.kubrikoCreator.myBlocks.MyBlocks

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
    val cast: List<CastMember> = emptyList(),
    val conversations: List<Conversation> = emptyList(),
    val words: List<Word> = emptyList(),
    val kotlinEvents: List<Word> = emptyList(),
    val kotlinParents: List<String> = emptyList(),
    val kotlinManagerParents: List<String> = emptyList(),
    val myBlocks: List<SharedCustomBlock> = emptyList(),
) {
    /**
     * This digest with those of the user's own Blocks in [library] that the project has no copy of, which only a tool can bring into it.
     */
    internal fun withMyBlocks(library: MyBlocks, project: ProjectModel): ProjectDigest {
        val copied = project.projectBlocks.mapNotNullTo(HashSet()) { it.origin?.name }
        return copy(myBlocks = library.blocks.filter { it.name !in copied }.map { SharedCustomBlock(it.name, EventNotation.of(it.definition)) })
    }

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
        val folder: String = "",
    )

    /**
     * A conversation, with the Actor type of whom it is held with, if any, and the members of the cast who say something in it.
     */
    public data class Conversation(
        val name: String,
        val with: String?,
        val speakers: List<String>,
        val description: String?,
    )

    /**
     * A member of the cast.
     *
     * @param values Its own values, as [TypeNotation] writes the Properties they are of.
     */
    public data class CastMember(
        val name: String,
        val actorType: String,
        val description: String?,
        val values: List<String>,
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
     * @param sleepsFarAway Whether they sleep far off screen, by itself or as its parent.
     * @param staysBetweenScenes Whether they stay when the Scene changes, by itself or as its parent.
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
        val sleepsFarAway: Boolean = false,
        val staysBetweenScenes: Boolean = false,
    )

    /**
     * @param actorCounts How many Actors of each type ID it places, its settings left out, and the members of the cast among them.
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
         * @param sceneCounts How many Actors of each type ID each Scene places, by its name.
         * @param sceneDescriptions What each Scene is for, by its name.
         */
        public fun of(
            projectName: String,
            project: ProjectModel,
            sceneCounts: Map<String, Map<String, Int>>,
            sceneDescriptions: Map<String, String>,
        ): ProjectDigest {
            val managerTypeNames = project.types.filterIsInstance<ManagerTypeDefinition>().mapTo(HashSet()) { it.name }
            val sorted = project.types.sortedWith(compareBy({ it.folder }, { it.name }))
            return ProjectDigest(
                projectName = projectName,
                actorTypes = sorted.filterIsInstance<ActorTypeDefinition>().map { typeOf(it).copy(isSolid = project.family.isSolid(it.name), sleepsFarAway = project.family.sleepsFarAway(it.name), staysBetweenScenes = project.family.staysBetweenScenes(it.name)) },
                managerTypes = sorted.filterIsInstance<ManagerTypeDefinition>().map(::typeOf),
                scenes = sceneCounts.toSortedMap().map { (name, counts) ->
                    // The Scene settings and the values given to Manager types are no Actors of the Scene; the relations say what it gives values to.
                    Scene(name, sceneDescriptions[name], counts.filterKeys { typeId -> typeId != SceneSettingsCodeGenerator.SETTINGS_NAME && typeId !in managerTypeNames })
                },
                relations = linesOf(ProjectRelations.of(project, sceneCounts).all),
                sharedCustomBlocks = project.projectBlocks.map { SharedCustomBlock(it.name.orEmpty(), EventNotation.of(it)) },
                customEvents = project.customEvents.sortedWith(compareBy({ it.folder }, { it.name })).map { CustomEvent(it.name, EventNotation.of(it), it.folder) },
                conversations = project.conversations.map { Conversation(it.name.orEmpty(), it.otherActorType, Conversations.speakersOf(it.blocks), it.description) },
                cast = project.cast.map { CastMember(it.name, it.actorType, it.description, it.values.map(TypeNotation::of)) },
                kotlinEvents = project.words.filter { it.isEvent }.map { Word(it.qualifiedName, notationOf(it)) },
                words = project.words.filterNot { it.isEvent }.map { Word(it.qualifiedName, notationOf(it)) },
                kotlinParents = notationsOf(project.kotlinParents, BlockTypeKind.ACTOR),
                kotlinManagerParents = notationsOf(project.kotlinParents, BlockTypeKind.MANAGER),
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
            .filter { it.kind != RelationKind.INHERITS_FROM && it.kind != RelationKind.PLACES && it.kind != RelationKind.IS_CAST_AS && it.kind != RelationKind.HAS_VALUE_FOR }
            .groupBy { it.place.owner to it.kind }
            .map { (key, grouped) -> RelationLine(owner = key.first, kind = key.second, subjects = grouped.map { it.subject }.distinct()) }
    }
}
