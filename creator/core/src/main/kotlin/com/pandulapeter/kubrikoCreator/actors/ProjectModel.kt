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
 * @param types Every Actor type and Manager type, sorted by name, without the types standing in for project-wide definitions
 *   ([StandIn]).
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
    public val conversations: List<EventDefinition> get() = definitions[DefinitionKinds.CONVERSATIONS]

    public val actorTypes: List<ActorTypeDefinition> by lazy { types.filterIsInstance<ActorTypeDefinition>() }
    public val managerTypes: List<ManagerTypeDefinition> by lazy { types.filterIsInstance<ManagerTypeDefinition>() }

    /**
     * How the Actor types inherit, the stand-ins left out, and who of the cast is of them.
     */
    public val family: ActorTypeFamily by lazy { ActorTypeFamily(actorTypes, cast) }

    /**
     * What names Actors: every Actor type, then every member of the cast the game can have.
     */
    public val actorNames: List<String> by lazy { actorTypes.map { it.name } + family.cast.keys.sorted() }

    /**
     * [types] with the stand-ins of the definitions the project has among them ([StandIn.addedTo]): for what follows references
     * across the project.
     */
    public val typesWithStandIns: List<BlockTypeDefinition> by lazy { StandIn.addedTo(types, definitions) }

    /**
     * The definitions of every kind but those made of Blocks, which [typesWithStandIns] holds: together they are all that can
     * name something of the project.
     */
    public val definitionsBesideTypes: DefinitionSets get() = StandIn.entries.fold(definitions) { sets, standIn -> sets.with(standIn.kind, emptyList()) }

    /**
     * [types] as their code is generated: each Actor type declaring the project custom Blocks it calls ([ProjectCustomBlocks.mergedInto]).
     */
    public val typesAsGenerated: List<BlockTypeDefinition> by lazy { ProjectCustomBlocks.mergedInto(types, projectBlocks) }

    /**
     * Everything a customEvent Event can name: the custom Events, and the Events of the hand-written classes.
     */
    public val receivableEvents: List<CustomEventDefinition> by lazy { KotlinWord.withEventsOf(words, customEvents) }

    private val customBlockCalls by lazy { CustomBlockCalls(types + StandIn.entries.map { it.of(definitions) }, family) }
    private val customEventGraph by lazy { CustomEventGraph(types + StandIn.entries.map { it.of(definitions) }, customBlockCalls) }

    /**
     * The Actor type or Manager type called [name], or the stand-in called it ([StandIn.typeName]).
     */
    public operator fun get(name: String): BlockTypeDefinition? =
        StandIn.called(name)?.of(definitions) ?: types.firstOrNull { it.name == name }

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
        conversations = conversations,
        customEvents = customEvents,
        words = words,
        customBlockCalls = customBlockCalls,
        customEventGraph = customEventGraph,
    )

    /**
     * The project with [definition] in place of the type of its name, or added to it; a stand-in's Events become the
     * definitions it stands in for.
     */
    public fun withType(definition: BlockTypeDefinition): ProjectModel =
        if (definition.isStandIn) withTypes(types + definition) else withTypes((types.filter { it.name != definition.name } + definition).sortedBy { it.name })

    /**
     * The project with [types] as all its types, in their order. The Events of a stand-in among them become the
     * definitions it stands in for, which stay as they are otherwise.
     */
    public fun withTypes(types: List<BlockTypeDefinition>): ProjectModel =
        if (types.none { it.isStandIn }) copy(types = types) else copy(types = types.filterNot { it.isStandIn }, definitions = StandIn.takenFrom(types, definitions))

    /**
     * The project once its Blocks call the hand-written functions, and their parameters, what they are called now: this one when
     * they do already.
     */
    public fun withWordsFollowed(): ProjectModel {
        if (wordHistory.renames.isEmpty() && wordHistory.parameterRenames.isEmpty()) return this
        val followed = typesWithStandIns.map { type ->
            val properties = if (type is ActorTypeDefinition) family.propertiesOf(type.name) else type.properties
            wordHistory.followedIn(type, words, properties.mapTo(HashSet()) { it.name })
        }
        return if (followed == typesWithStandIns) this else withTypes(followed)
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
