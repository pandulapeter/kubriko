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

import com.pandulapeter.kubrikoCreator.actors.ActorNames
import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.ActorTypeFamily
import com.pandulapeter.kubrikoCreator.actors.AudioFiles
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.ConditionDefinition
import com.pandulapeter.kubrikoCreator.actors.EndlessStates
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.NoteBlock
import com.pandulapeter.kubrikoCreator.actors.PlaceValue
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.RoutineBlock
import com.pandulapeter.kubrikoCreator.actors.RoutineNaming
import com.pandulapeter.kubrikoCreator.actors.TextValue
import com.pandulapeter.kubrikoCreator.actors.WhichActors
import com.pandulapeter.kubrikoCreator.actors.codegen.SceneMarkerCode
import com.pandulapeter.kubrikoCreator.actors.customBlocks
import com.pandulapeter.kubrikoCreator.actors.isStandIn
import com.pandulapeter.kubrikoCreator.actors.placeValues
import com.pandulapeter.kubrikoCreator.actors.propertyReference
import com.pandulapeter.kubrikoCreator.actors.routineNames
import com.pandulapeter.kubrikoCreator.actors.valuePropertyReferences

/**
 * Works out what about a game is worth a look ([HealthFinding]) from its types, the relations between its parts, and
 * its Scenes, as the editor shows it and the AI reads it, with the Scene the game starts with when the project's settings
 * name it.
 */
internal object HealthChecks {

    fun of(
        types: List<BlockTypeDefinition>,
        relations: ProjectRelations,
        sceneNames: Collection<String>,
        audioFiles: AudioFiles? = null,
        sceneMusic: Map<String, String> = emptyMap(),
        firstScene: String? = null,
        sceneSavedAudio: Map<String, SavedAudio> = emptyMap(),
        actorNames: Map<String, Set<String>> = emptyMap(),
        handWrittenKotlin: Collection<String> = emptyList(),
        spriteAndFontPaths: Collection<String>? = null,
        pageNames: Collection<String>? = null,
    ): List<HealthFinding> {
        // The stand-in of the project custom Blocks is no type of the game, though what its Blocks name is checked.
        val actorTypes = types.filterIsInstance<ActorTypeDefinition>().filter { !it.isStandIn }
        val family = ActorTypeFamily(actorTypes, relations.cast)
        // A type or Scene a custom Block or Event is given, or one of its parameters starts as, may be added or gone to through it.
        val handedOn = setOf(RelationKind.HANDS_ON, RelationKind.STARTS_AS)
        val startingParameters = (types.flatMap { type -> type.customBlocks.flatMap { it.parameters } } + relations.customEvents.flatMap { it.parameters }).mapNotNull { (it as? PropertyDefinition.ActorType)?.initialValue }
        val instantiated = relations.all.filter { it.kind == RelationKind.PLACES || it.kind == RelationKind.ADDS || it.kind == RelationKind.HANDS_ON }
            .mapNotNullTo(HashSet()) { (it.subject as? RelationSubject.Type)?.name ?: (it.subject as? RelationSubject.CastMember)?.name } + startingParameters
        val presentMembers = family.cast.values.filter { it.name in instantiated }
        val instantiatedTypes = instantiated + presentMembers.map { it.actorType }
        fun isPresent(name: String) = name in instantiatedTypes || family.descendantsOf(name).any { it in instantiatedTypes }
        val read = relations.all.filter { it.kind == RelationKind.READS || it.kind == RelationKind.READS_VALUE }.mapNotNullTo(HashSet()) { it.subject as? RelationSubject.Property }
        val kotlin = types.flatMap { type -> type.events.flatMap { it.blocks }.filterIsInstance<BlockDefinition.Kotlin>().map { it.code } + listOfNotNull((type as? ManagerTypeDefinition)?.kotlinUi) }
        val reached = relations.all.filter { it.kind == RelationKind.GOES_TO || it.kind in handedOn }.mapNotNullTo(HashSet()) { (it.subject as? RelationSubject.Scene)?.name }
        val declared = types.associate { it.name to it.properties.mapTo(HashSet()) { property -> property.name } }
        fun rootOwnerOf(owner: String, name: String) = (listOf(owner) + family.ancestorsOf(owner)).lastOrNull { declared[it]?.contains(name) == true } ?: owner
        val readByRoot = read.mapTo(HashSet()) { RelationSubject.Property(rootOwnerOf(it.owner, it.name), it.name) }
        val actorTypeNames = actorTypes.mapTo(HashSet()) { it.name }
        val startedTimers = types.associate { type -> type.name to type.events.flatMap { it.blocks }.filterIsInstance<BlockDefinition.StartTimer>().map { it.timer } }
        val startedRoutines = types.associate { type -> type.name to type.events.flatMap { it.blocks }.filterIsInstance<RoutineBlock.StartRoutine>().map { it.routine } }
        val endlessStates = EndlessStates(family)
        return buildList {
            actorTypes.filterNot { isPresent(it.name) }.forEach { add(HealthFinding(HealthFinding.Kind.UNUSED_ACTOR_TYPE, RelationSubject.Type(it.name))) }
            family.cast.values.sortedBy { it.name }.filterNot { it.name in instantiated }.forEach { add(HealthFinding(HealthFinding.Kind.CAST_MEMBER_NEVER_THERE, RelationSubject.CastMember(it.name))) }
            addAll(sceneFindings(sceneNames, reached, firstScene))
            types.forEach { type ->
                type.properties.forEach { property ->
                    val pattern = Regex("\\b" + Regex.escape(property.name) + "\\b")
                    if (RelationSubject.Property(rootOwnerOf(type.name, property.name), property.name) !in readByRoot && kotlin.none(pattern::containsMatchIn)) {
                        add(HealthFinding(HealthFinding.Kind.UNREAD_PROPERTY, RelationSubject.Property(type.name, property.name)))
                    }
                }
                if (type is ActorTypeDefinition) {
                    family.statesOf(type.name).firstOrNull()?.takeIf { it in family.carriedActorsOf(type.name) }?.let { add(HealthFinding(HealthFinding.Kind.CARRIED_BY_FIRST_STATE, RelationSubject.Type(type.name), it)) }
                    endlessStates.of(type.name).forEach { add(HealthFinding(HealthFinding.Kind.STATES_SWITCH_ENDLESSLY, RelationSubject.Type(type.name), it.joinToString(" → "))) }
                }
                val familyNames = if (type is ActorTypeDefinition) listOf(type.name) + family.ancestorsOf(type.name) + family.descendantsOf(type.name) else listOf(type.name)
                val started = familyNames.flatMapTo(HashSet()) { startedTimers[it].orEmpty() }
                val startedRoutinesOfFamily = familyNames.flatMapTo(HashSet()) { startedRoutines[it].orEmpty() }
                // A child's routine replacing an ancestor's is one routine, reported on the ancestor alone.
                val inheritedRoutines = if (type is ActorTypeDefinition) family.ancestorsOf(type.name).flatMapTo(HashSet()) { name -> types.firstOrNull { it.name == name }?.routineNames.orEmpty() } else emptySet()
                type.events.forEachIndexed { eventIndex, event ->
                    val place = RelationPlace.Type(type.name, eventIndex)
                    event.blocks.forEachIndexed { blockIndex, block ->
                        if (block is NoteBlock) add(noteLeft(block, place.copy(blockIndex = blockIndex)))
                    }
                    val timer = event.timer
                    if (event.type == EventType.TIMER_FINISHED && timer != null && timer !in started) {
                        add(HealthFinding(HealthFinding.Kind.TIMER_NEVER_STARTED, RelationSubject.Type(type.name), timer, place = place))
                    }
                    val routine = event.trigger.routine
                    if (routine != null && routine !in startedRoutinesOfFamily && routine !in inheritedRoutines && !isUsedIn(kotlin + handWrittenKotlin, RoutineNaming.generatedNamesOf(routine))) {
                        add(HealthFinding(HealthFinding.Kind.ROUTINE_NEVER_STARTED, RelationSubject.Type(type.name), routine, place = place))
                    }
                    val other = event.trigger.otherActorType.takeUnless { event.type.isCustomBlock }
                    if (other != null && other in actorTypeNames && !isPresent(other)) {
                        val kind = if (event.type == EventType.COLLISION) HealthFinding.Kind.COLLISION_WITH_ABSENT_TYPE else HealthFinding.Kind.REACTION_TO_ABSENT_TYPE
                        add(HealthFinding(kind, RelationSubject.Type(type.name), other, place = place))
                    }
                }
                relations.from(RelationSubject.Type(type.name))
                    .mapNotNull { relation -> ABSENT_TYPE_FINDINGS[relation.kind]?.let { kind -> (relation.subject as? RelationSubject.Type)?.name?.let { HealthFinding(kind, RelationSubject.Type(type.name), it, place = relation.place) } } }
                    .distinctBy { it.kind to it.detail }
                    .filterTo(this) { finding -> finding.detail.orEmpty().let { it in actorTypeNames && !isPresent(it) } }
                (type as? ManagerTypeDefinition)?.texts?.forEachIndexed { index, text ->
                    if (text.shownWhen?.let(::isNeverTrue) == true) add(HealthFinding(HealthFinding.Kind.TEXT_NEVER_SHOWN, RelationSubject.Type(type.name), (index + 1).toString(), place = RelationPlace.Text(type.name, index, isCondition = true)))
                }
            }
            addAll(ConversationChecks.of(types, relations, kotlin + handWrittenKotlin) { it in instantiated })
            addAll(StorylineChecks.of(types))
            addAll(SavingChecks.of(types, kotlin + handWrittenKotlin))
            addAll(KotlinBlockScopeChecks.of(types, family))
            // Kotlin may name any Actor while the game runs.
            if (kotlin.none { ActorNames.PROPERTY in it }) {
                addAll(unusedActorNames(types, actorTypeNames, family, actorNames))
                addAll(unusedMarkerNames(types, actorNames[SceneMarkerCode.NAME].orEmpty()))
            }
            addAll(CustomEventChecks.of(types, relations.customEvents, handWrittenKotlin))
            addAll(InteractionChecks.of(types, family))
            addAll(MissingReferenceChecks.of(types, relations, sceneNames, audioFiles, sceneMusic, sceneSavedAudio, spriteAndFontPaths, pageNames))
        }
    }

    private fun noteLeft(note: NoteBlock, place: RelationPlace.Type) =
        HealthFinding(HealthFinding.Kind.NOTE_LEFT, RelationSubject.Type(place.name), place.toString(), usage = note.text.lines().joinToString(" ").trim().ifEmpty { null }, place = place)

    /**
     * Whether [condition] is always false because a Property it checks, or reads a value it compares with from, isn't
     * chosen yet: one whose own Property isn't, or
     * an or all of whose conditions are always false (so one combining none), or an and one of whose conditions is.
     */
    private fun isNeverTrue(condition: ConditionDefinition): Boolean = when (condition) {
        is ConditionDefinition.Combined -> if (condition.isAll) condition.conditions.any(::isNeverTrue) else condition.conditions.all(::isNeverTrue)
        else -> condition.propertyReference?.name?.isEmpty() == true || condition.valuePropertyReferences.any { it.name.isEmpty() }
    }

    /**
     * The With Actors Blocks of [types] running for a name that none of the Actors of their type ([actorTypeNames] has it)
     * have in the Scenes ([actorNames], by type ID).
     */
    private fun unusedActorNames(types: List<BlockTypeDefinition>, actorTypeNames: Set<String>, family: ActorTypeFamily, actorNames: Map<String, Set<String>>) = buildList {
        types.forEach { type ->
            type.events.forEachIndexed { eventIndex, event ->
                event.blocks.forEachIndexed { blockIndex, block ->
                    val name = (block as? BlockDefinition.WithActors)?.takeIf { it.which == WhichActors.NAMED && it.actorType in actorTypeNames }?.let { (it.name as? TextValue.Fixed)?.text }
                    if (!name.isNullOrEmpty() && family.familyOf(block.actorType).none { actorNames[it]?.contains(name) == true }) {
                        val place = RelationPlace.Type(type.name, eventIndex, blockIndex)
                        add(HealthFinding(HealthFinding.Kind.ACTOR_NAME_UNUSED, RelationSubject.Type(type.name), place.toString(), name, place))
                    }
                }
            }
        }
    }

    /**
     * The places of the Blocks of [types] that are the Marker of a name no Marker of the Scenes has ([markerNames]).
     */
    private fun unusedMarkerNames(types: List<BlockTypeDefinition>, markerNames: Set<String>) = buildList {
        types.forEach { type ->
            type.events.forEachIndexed { eventIndex, event ->
                event.blocks.forEachIndexed { blockIndex, block ->
                    val place = RelationPlace.Type(type.name, eventIndex, blockIndex)
                    block.placeValues.mapNotNullTo(LinkedHashSet()) { ((it as? PlaceValue.Marker)?.name as? TextValue.Fixed)?.text?.ifEmpty { null } }
                        .filterNot { it in markerNames }
                        .forEach { add(HealthFinding(HealthFinding.Kind.MARKER_NAME_UNUSED, RelationSubject.Type(type.name), place.toString(), it, place)) }
                }
            }
        }
    }

    /**
     * The Scenes nothing goes to, and the first Scene if it is missing. Without knowing which Scene the game starts with (a
     * project whose build doesn't read its settings, or whose first Scene is missing), any one of them may be, so only a
     * game of several has any, and none names a first Scene.
     */
    private fun sceneFindings(sceneNames: Collection<String>, reached: Set<String>, firstScene: String?) = buildList {
        if (firstScene != null && firstScene !in sceneNames) add(HealthFinding(HealthFinding.Kind.FIRST_SCENE_MISSING, RelationSubject.Scene(firstScene)))
        val knownFirstScene = firstScene?.takeIf { it in sceneNames }
        if (knownFirstScene != null || sceneNames.size > 1) {
            sceneNames.sorted().filterNot { it in reached || it == knownFirstScene }.forEach { add(HealthFinding(HealthFinding.Kind.UNREACHED_SCENE, RelationSubject.Scene(it), knownFirstScene)) }
        }
    }

    /**
     * What a condition naming an Actor type that is never there is pointed out as, by how it names it.
     */
    private val ABSENT_TYPE_FINDINGS = mapOf(
        RelationKind.COUNTS to HealthFinding.Kind.COUNT_OF_ABSENT_TYPE,
        RelationKind.MEASURES to HealthFinding.Kind.DISTANCE_TO_ABSENT_TYPE,
        RelationKind.CHECKS_STATE_OF to HealthFinding.Kind.STATE_OF_ABSENT_TYPE,
        RelationKind.READS_TIME_IN_STATE_OF to HealthFinding.Kind.TIME_IN_STATE_OF_ABSENT_TYPE,
        RelationKind.SENSES to HealthFinding.Kind.SENSING_OF_ABSENT_TYPE,
        RelationKind.LOOKS_FOR to HealthFinding.Kind.SIGHT_OF_ABSENT_TYPE,
        RelationKind.HEADS_FOR to HealthFinding.Kind.PLACE_OF_ABSENT_TYPE,
    )

    /**
     * Whether any of [code] names one of [names] as a whole word, so `_runPatrolRoutineStep` isn't found in a longer name.
     */
    private fun isUsedIn(code: Collection<String>, names: List<String>): Boolean {
        val pattern = Regex(names.joinToString("|", prefix = "\\b(", postfix = ")\\b") { Regex.escape(it) })
        return code.any(pattern::containsMatchIn)
    }
}
