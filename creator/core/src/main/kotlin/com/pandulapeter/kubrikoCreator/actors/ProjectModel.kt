/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.actors

/**
 * The project's types and what they share, as they are at one moment, or as a change would leave them ([withType]), so that
 * nothing reads the types of one moment with the custom Events of another. It never changes: a change makes another one. What
 * is worked out from it is worked out once, when it is first asked for, on whichever thread that is.
 *
 * @param types Every Actor type and Manager type, sorted by name, without the stand-in of the project custom Blocks
 *   ([ProjectCustomBlocks.standIn]).
 * @param definitions The project-wide definitions of every kind.
 * @param words The hand-written functions the Blocks can call.
 * @param wordHistory What [words] were before.
 * @param kotlinParents The hand-written classes the types can extend.
 */
public data class ProjectModel(
    val types: List<BlockTypeDefinition>,
    val definitions: DefinitionSets,
    val words: List<KotlinWord>,
    val wordHistory: KotlinWordHistory,
    val kotlinParents: List<KotlinParent>,
) {
    public val projectBlocks: List<EventDefinition> get() = definitions[DefinitionKinds.PROJECT_BLOCKS]
    public val customEvents: List<CustomEventDefinition> get() = definitions[DefinitionKinds.CUSTOM_EVENTS]
    public val cast: List<CastMemberDefinition> get() = definitions[DefinitionKinds.CAST]

    public val actorTypes: List<ActorTypeDefinition> by lazy { types.filterIsInstance<ActorTypeDefinition>() }
    public val managerTypes: List<ManagerTypeDefinition> by lazy { types.filterIsInstance<ManagerTypeDefinition>() }

    /**
     * How the Actor types inherit, the stand-in left out, and who of the cast is of them.
     */
    public val family: ActorTypeFamily by lazy { ActorTypeFamily(actorTypes, cast) }

    /**
     * What names Actors: every Actor type, then every member of the cast the game can have.
     */
    public val actorNames: List<String> by lazy { actorTypes.map { it.name } + family.cast.keys.sorted() }

    /**
     * [types] with the stand-in among them when there are project custom Blocks ([ProjectCustomBlocks.withStandIn]): for what
     * follows references across the project.
     */
    public val typesWithProjectBlocks: List<BlockTypeDefinition> by lazy { ProjectCustomBlocks.withStandIn(types, projectBlocks) }

    /**
     * The definitions of every kind but the project custom Blocks, which [typesWithProjectBlocks] holds: together they are
     * all that can name something of the project.
     */
    public val definitionsBesideTypes: DefinitionSets get() = definitions.with(DefinitionKinds.PROJECT_BLOCKS, emptyList())

    /**
     * [types] as their code is generated: each Actor type declaring the project custom Blocks it calls ([ProjectCustomBlocks.mergedInto]).
     */
    public val typesAsGenerated: List<BlockTypeDefinition> by lazy { ProjectCustomBlocks.mergedInto(types, projectBlocks) }

    /**
     * Everything a customEvent Event can name: the custom Events, and the Events of the hand-written classes.
     */
    public val receivableEvents: List<CustomEventDefinition> by lazy { KotlinWord.withEventsOf(words, customEvents) }

    private val customBlockCalls by lazy { CustomBlockCalls(types + ProjectCustomBlocks.standIn(projectBlocks), family) }
    private val customEventGraph by lazy { CustomEventGraph(types + ProjectCustomBlocks.standIn(projectBlocks), customBlockCalls) }

    /**
     * The Actor type or Manager type called [name], or for [ProjectCustomBlocks.TYPE_NAME] the stand-in holding the project
     * custom Blocks.
     */
    public operator fun get(name: String): BlockTypeDefinition? =
        if (name == ProjectCustomBlocks.TYPE_NAME) ProjectCustomBlocks.standIn(projectBlocks) else types.firstOrNull { it.name == name }

    public fun actorType(name: String): ActorTypeDefinition? = family.definitionOf(name)

    public fun managerType(name: String): ManagerTypeDefinition? = managerTypes.firstOrNull { it.name == name }

    public fun castMember(name: String): CastMemberDefinition? = cast.firstOrNull { it.name == name }

    public fun customEvent(name: String): CustomEventDefinition? = customEvents.firstOrNull { it.name == name }

    /**
     * What the Blocks of [definition] can refer to in the project, whose Scenes and audio files aren't part of this.
     */
    public fun scopeOf(definition: BlockTypeDefinition, sceneNames: List<String>?, audioFiles: AudioFiles?): BlockScope = BlockScope.of(
        definition = definition,
        types = types,
        sceneNames = sceneNames,
        audioFiles = audioFiles,
        family = family,
        projectBlocks = projectBlocks,
        customEvents = customEvents,
        words = words,
        customBlockCalls = customBlockCalls,
        customEventGraph = customEventGraph,
    )

    /**
     * The project with [definition] in place of the type of its name, or added to it; the stand-in's custom Blocks become the
     * project's.
     */
    public fun withType(definition: BlockTypeDefinition): ProjectModel =
        if (definition.name == ProjectCustomBlocks.TYPE_NAME) withTypes(types + definition) else withTypes((types.filter { it.name != definition.name } + definition).sortedBy { it.name })

    /**
     * The project with [types] as all its types, in their order. When the stand-in is among them, its custom Blocks become the
     * project's, which stay as they are otherwise.
     */
    public fun withTypes(types: List<BlockTypeDefinition>): ProjectModel {
        val standIn = types.firstOrNull { it.name == ProjectCustomBlocks.TYPE_NAME } ?: return copy(types = types)
        return copy(types = types.filter { it !== standIn }, definitions = definitions.with(DefinitionKinds.PROJECT_BLOCKS, standIn.events))
    }

    /**
     * The project once its Blocks call the hand-written functions, and their parameters, what they are called now: this one when
     * they do already.
     */
    public fun withWordsFollowed(): ProjectModel {
        if (wordHistory.renames.isEmpty() && wordHistory.parameterRenames.isEmpty()) return this
        val followed = typesWithProjectBlocks.map { type ->
            val properties = if (type is ActorTypeDefinition) family.propertiesOf(type.name) else type.properties
            wordHistory.followedIn(type, words, properties.mapTo(HashSet()) { it.name })
        }
        return if (followed == typesWithProjectBlocks) this else withTypes(followed)
    }

    public companion object {

        /**
         * A project with nothing in it, as one is until it is read.
         */
        public val EMPTY: ProjectModel = ProjectModel(
            types = emptyList(),
            definitions = DefinitionSets.EMPTY,
            words = emptyList(),
            wordHistory = KotlinWordHistory(),
            kotlinParents = emptyList(),
        )
    }
}
