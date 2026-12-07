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
import com.pandulapeter.kubrikoCreator.actors.BlockArgument
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.CallsCustomBlock
import com.pandulapeter.kubrikoCreator.actors.ConditionBlock
import com.pandulapeter.kubrikoCreator.actors.ConditionDefinition
import com.pandulapeter.kubrikoCreator.actors.CustomBlockCall
import com.pandulapeter.kubrikoCreator.actors.CustomBlockResult
import com.pandulapeter.kubrikoCreator.actors.CustomEventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventReceivers
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.KotlinParent
import com.pandulapeter.kubrikoCreator.actors.KotlinWord
import com.pandulapeter.kubrikoCreator.actors.KotlinWordHistory
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.PropertyBlock
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.PropertyPlaceholders
import com.pandulapeter.kubrikoCreator.actors.actorTypeReferences
import com.pandulapeter.kubrikoCreator.actors.call
import com.pandulapeter.kubrikoCreator.actors.codegen.SceneMarkerCode
import com.pandulapeter.kubrikoCreator.actors.codegen.SceneSettingsCodeGenerator
import com.pandulapeter.kubrikoCreator.actors.customBlockCalls
import com.pandulapeter.kubrikoCreator.actors.customBlockOwnerOf
import com.pandulapeter.kubrikoCreator.actors.customBlocks
import com.pandulapeter.kubrikoCreator.actors.fixedName
import com.pandulapeter.kubrikoCreator.actors.measuredActorTypes
import com.pandulapeter.kubrikoCreator.actors.placeActorTypes
import com.pandulapeter.kubrikoCreator.actors.propertyReference
import com.pandulapeter.kubrikoCreator.actors.propertyReferences
import com.pandulapeter.kubrikoCreator.actors.reachesItsOther
import com.pandulapeter.kubrikoCreator.actors.seenActorTypes
import com.pandulapeter.kubrikoCreator.actors.sensedActorTypes
import com.pandulapeter.kubrikoCreator.actors.sightBlockingActorTypes
import com.pandulapeter.kubrikoCreator.actors.stateCheckedActorTypes
import com.pandulapeter.kubrikoCreator.actors.timedActorTypes
import com.pandulapeter.kubrikoCreator.actors.valuePropertyReferences

/**
 * Every reference between the parts of a game, read from Kubriko Creator's model of it rather than from its code: what
 * an Actor type, a Manager type, a Property, or a Scene refers to, and what refers to it.
 *
 * @param scenes The number of Actors of each type ID that each Scene places, by the Scene's name.
 * @param customEvents The project's custom Events, whose parameters the Events receiving them read like Properties.
 * @param words The project's hand-written functions its Blocks can call.
 * @param wordHistory What those functions were before.
 */
internal class ProjectRelations(
    private val types: List<BlockTypeDefinition>,
    scenes: Map<String, Map<String, Int>>,
    val customEvents: List<CustomEventDefinition> = emptyList(),
    val words: List<KotlinWord> = emptyList(),
    kotlinParents: List<KotlinParent> = emptyList(),
    private val wordHistory: KotlinWordHistory = KotlinWordHistory(),
) {
    private val kotlinParentNames = kotlinParents.mapTo(HashSet()) { it.kind to it.qualifiedName }
    private val wordsByName = words.associateBy { it.qualifiedName }
    private val customEventParameters = KotlinWord.withEventsOf(words, customEvents).associate { event -> event.name to event.parameters }

    /**
     * The names of the project's custom Events.
     */
    private val customEventNames: Set<String> = customEvents.mapTo(HashSet()) { it.name }
    private val typeNames = types.mapTo(HashSet()) { it.name }
    private val managerTypeNames = types.filterIsInstance<ManagerTypeDefinition>().mapTo(HashSet()) { it.name }
    private val actorTypeNames = types.filterIsInstance<ActorTypeDefinition>().mapTo(HashSet()) { it.name }
    val family = ActorTypeFamily(types.filterIsInstance<ActorTypeDefinition>())
    private val declaredProperties = types.associate { type -> type.name to type.properties.mapTo(HashSet()) { it.name } }

    /**
     * The scopes of the Actor types of the families whose states carry Actors, built once per family, since only their Events
     * reach a carried Actor.
     */
    private val carryingScopes: Map<String, BlockScope> = types.filterIsInstance<ActorTypeDefinition>()
        .mapTo(LinkedHashSet()) { family.rootOf(it.name) }
        .filter { root -> family.familyOf(root).any { family.carriedActorsOf(it).isNotEmpty() } }
        .flatMap { root -> BlockScope.ofFamily(family.familyOf(root).mapNotNull(family::definitionOf), types, family, customEvents, words).entries }
        .associate { it.key to it.value }

    val all: List<Relation> = buildList {
        types.forEach { type -> addRelationsOf(type) }
        customEvents.forEach { event -> addStartingReferences(RelationPlace.CustomEvent(event.name), event.parameters) }
        scenes.forEach { (scene, counts) ->
            counts.forEach { (typeId, count) ->
                when (typeId) {
                    SceneSettingsCodeGenerator.SETTINGS_NAME, SceneMarkerCode.NAME -> Unit
                    in managerTypeNames -> add(Relation(RelationPlace.Scene(scene), RelationKind.GIVES_VALUES_TO, RelationSubject.Type(typeId)))
                    else -> add(Relation(RelationPlace.Scene(scene), RelationKind.PLACES, RelationSubject.Type(typeId), count))
                }
            }
        }
    }

    /**
     * What [subject] refers to: for a type, also what its Events and Blocks do.
     */
    fun from(subject: RelationSubject) = all.filter { it.place.owner == subject }

    /**
     * What refers to [subject]: for a type, also to its Properties.
     */
    fun to(subject: RelationSubject) = all.filter { relation ->
        relation.subject == subject || (subject is RelationSubject.Type && (relation.subject as? RelationSubject.Property)?.owner == subject.name)
    }

    /**
     * The type that declares the Property [name] that [typeName] uses as its own: itself or the nearest ancestor that does.
     */
    fun ownerOfProperty(typeName: String, name: String) = (listOf(typeName) + family.ancestorsOf(typeName))
        .firstOrNull { declaredProperties[it]?.contains(name) == true } ?: typeName

    /**
     * Whether the Blocks at [place] can call the hand-written function [name]: it exists, and fits their type.
     */
    fun canCallWord(place: RelationPlace, name: String): Boolean {
        val type = types.firstOrNull { RelationSubject.Type(it.name) == place.owner } ?: return false
        return wordsByName[name]?.let { !it.isEvent && it.fits(type, family) } == true
    }

    /**
     * Whether the type at [place] can have Events for the custom Event, or the function of its hand-written parent, called [name].
     */
    fun canReceive(place: RelationPlace, name: String): Boolean {
        if (name in customEventNames) return true
        val type = types.firstOrNull { RelationSubject.Type(it.name) == place.owner } ?: return false
        return wordsByName[name]?.let { it.isEvent && it.fits(type, family) } == true
    }

    /**
     * What [subject], which no longer exists, is called where it is missing: a hand-written function also by its last sentence.
     */
    fun missingNameOf(subject: RelationSubject): String {
        val sentence = when (subject) {
            is RelationSubject.CustomBlock -> subject.name.takeIf { subject.owner == KotlinWord.OWNER }
            is RelationSubject.CustomEvent -> subject.name
            else -> null
        }?.let(wordHistory::sentenceOf)
        return if (sentence == null) subject.toString() else "\"$sentence\" ($subject)"
    }

    private fun MutableList<Relation>.addStartingReferences(place: RelationPlace, properties: List<PropertyDefinition>) = properties.forEach { property ->
        (property as? PropertyDefinition.ActorType)?.initialValue?.ifEmpty { null }?.let { add(Relation(place, RelationKind.STARTS_AS, RelationSubject.Type(it))) }
        (property as? PropertyDefinition.Scene)?.initialValue?.ifEmpty { null }?.let { add(Relation(place, RelationKind.STARTS_AS, RelationSubject.Scene(it))) }
    }

    /**
     * The Actors [type]'s states carry, and its Events reaching one as their other Actor, which only mean something with it.
     */
    private fun MutableList<Relation>.addCarriedActorsOf(type: ActorTypeDefinition) {
        type.carriedActors.forEach { add(Relation(RelationPlace.Type(type.name), RelationKind.CARRIES, RelationSubject.Type(it.actorType))) }
        val scope = carryingScopes[type.name] ?: return
        type.events.forEachIndexed { eventIndex, event ->
            val carried = scope.carriedBy(event) ?: return@forEachIndexed
            if (event.reachesItsOther(actorTypeNames, scope.forEvent(event))) add(Relation(RelationPlace.Type(type.name, eventIndex), RelationKind.CARRIES, RelationSubject.Type(carried.actorType)))
        }
    }

    private fun MutableList<Relation>.addRelationsOf(type: BlockTypeDefinition) {
        type.parent?.takeIf { (type.kind to it) !in kotlinParentNames }?.let { add(Relation(RelationPlace.Type(type.name), RelationKind.INHERITS_FROM, RelationSubject.Type(it))) }
        addStartingReferences(RelationPlace.Type(type.name), type.properties + type.customBlocks.flatMap { it.parameters })
        (type as? ActorTypeDefinition)?.let { addCarriedActorsOf(it) }
        type.events.forEachIndexed { eventIndex, event ->
            // The trigger leaves out a field the Event's type doesn't use, which a file edited by hand may still have.
            event.trigger.otherActorType?.let {
                val kind = if (event.type == EventType.COLLISION) RelationKind.COLLIDES_WITH else RelationKind.REACTS_TO
                add(Relation(RelationPlace.Type(type.name, eventIndex), kind, RelationSubject.Type(it)))
            }
            event.trigger.customEvent?.let { add(Relation(RelationPlace.Type(type.name, eventIndex), RelationKind.RECEIVES, RelationSubject.CustomEvent(it))) }
            val parameters = when {
                event.type.isCustomBlock -> event.parameters
                event.type.isCustomEvent -> event.customEvent?.let(customEventParameters::get).orEmpty()
                else -> emptyList()
            }.plus(event.locals).mapTo(HashSet()) { it.name }
            event.blocks.forEachIndexed { blockIndex, block ->
                val relations = buildList { addRelationsOf(type.name, RelationPlace.Type(type.name, eventIndex, blockIndex), block) }
                // A custom Block's parameters and an Event's local values are read like the type's Properties, but no Property has their names.
                addAll(if (parameters.isEmpty()) relations else relations.filterNot { it.kind != RelationKind.GIVES_NEW_ACTOR && (it.subject as? RelationSubject.Property)?.let { subject -> subject.owner == type.name && subject.name in parameters } == true })
            }
        }
        if (type is ManagerTypeDefinition) {
            type.texts.forEachIndexed { index, text ->
                addPlaceholders(type.name, RelationPlace.Text(type.name, index), text.text)
                text.shownWhen?.let { addRelationsOf(type.name, RelationPlace.Text(type.name, index, isCondition = true), it) }
            }
            type.kotlinUi?.let { addKotlinNames(RelationPlace.KotlinUi(type.name), it) }
        }
    }

    private fun MutableList<Relation>.addRelationsOf(typeName: String, place: RelationPlace, block: BlockDefinition) {
        when (block) {
            is BlockDefinition.AddActor -> block.actorType.fixedName?.let { actorType ->
                add(Relation(place, RelationKind.ADDS, RelationSubject.Type(actorType)))
                block.arguments.forEach { add(Relation(place, RelationKind.GIVES_NEW_ACTOR, propertyOf(typeName, actorType, it.parameter))) }
            }
            is BlockDefinition.MoveTowardsNearest -> block.actorType.fixedName?.let { add(Relation(place, RelationKind.MOVES_TOWARDS, RelationSubject.Type(it))) }
            is BlockDefinition.WithActors -> block.actorType.ifEmpty { null }?.let { add(Relation(place, RelationKind.RUNS_FOR, RelationSubject.Type(it))) }
            is ConditionBlock -> addCheckedBy(typeName, place, block.condition)
            is BlockDefinition.GoToScene -> block.scene.fixedName?.let { add(Relation(place, RelationKind.GOES_TO, RelationSubject.Scene(it))) }
            is BlockDefinition.Log -> addPlaceholders(typeName, place, block.message)
            is BlockDefinition.Kotlin -> addKotlinNames(place, block.code)
            is BlockDefinition.CallBlock -> block.block.ifEmpty { null }?.let { name ->
                val owner = block.manager ?: customBlockOwnerOf(typeName, name, types, family)
                add(Relation(place, RelationKind.CALLS, RelationSubject.CustomBlock(owner, name)))
                block.manager?.let { add(Relation(place, RelationKind.CALLS, RelationSubject.Type(it))) }
            }
            is BlockDefinition.SendEvent -> block.event.ifEmpty { null }?.let { name ->
                add(Relation(place, RelationKind.SENDS, RelationSubject.CustomEvent(name)))
                block.actorType?.takeIf { block.to == EventReceivers.ACTORS_OF_TYPE && it.isNotEmpty() }?.let { add(Relation(place, RelationKind.SENDS_TO, RelationSubject.Type(it))) }
            }
            is PropertyBlock -> block.propertyReference?.takeIf { it.name.isNotEmpty() }?.let { reference ->
                addProperty(typeName, place, RelationKind.CHANGES, reference.manager, reference.name)
            }
            else -> Unit
        }
        block.valuePropertyReferences.forEach { reference ->
            if (reference.name.isNotEmpty()) addProperty(typeName, place, RelationKind.READS_VALUE, reference.manager, reference.name)
        }
        block.timedActorTypes.forEach { add(Relation(place, RelationKind.READS_TIME_IN_STATE_OF, RelationSubject.Type(it))) }
        block.sensedActorTypes.forEach { add(Relation(place, RelationKind.SENSES, RelationSubject.Type(it))) }
        block.placeActorTypes.distinct().forEach { add(Relation(place, RelationKind.HEADS_FOR, RelationSubject.Type(it))) }
        addResultReads(typeName, place, block.customBlockCalls)
        (block.customBlockCalls.flatMap { it.arguments } + (block as? BlockDefinition.SendEvent)?.arguments.orEmpty() + (block as? BlockDefinition.AddActor)?.arguments.orEmpty()).forEach { argument ->
            (argument as? BlockArgument.ActorType)?.value?.fixedName?.ifEmpty { null }?.let { add(Relation(place, RelationKind.HANDS_ON, RelationSubject.Type(it))) }
            (argument as? BlockArgument.Scene)?.value?.fixedName?.ifEmpty { null }?.let { add(Relation(place, RelationKind.HANDS_ON, RelationSubject.Scene(it))) }
        }
    }

    /**
     * The custom Blocks whose results [calls] read or check, and the Manager types they belong to.
     */
    private fun MutableList<Relation>.addResultReads(typeName: String, place: RelationPlace, calls: List<CallsCustomBlock>) {
        calls.forEach { call ->
            val kind = when (call.readsResult) {
                null -> return@forEach
                CustomBlockResult.TOGGLE -> RelationKind.CHECKS_RESULT
                CustomBlockResult.NUMBER, CustomBlockResult.TEXT -> RelationKind.READS_RESULT
            }
            customBlockOf(typeName, call.call)?.let { add(Relation(place, kind, it)) }
            call.manager?.let { add(Relation(place, kind, RelationSubject.Type(it))) }
        }
    }

    /**
     * The custom Block [call] reaches from [typeName], known by its owner ([customBlockOwnerOf]), if it names one.
     */
    fun customBlockOf(typeName: String, call: CustomBlockCall): RelationSubject.CustomBlock? = call.block.ifEmpty { null }?.let { name ->
        RelationSubject.CustomBlock(call.manager ?: customBlockOwnerOf(typeName, name, types, family), name)
    }

    /**
     * What [condition] checks and reads as numbers, at [place] of [typeName].
     */
    private fun MutableList<Relation>.addRelationsOf(typeName: String, place: RelationPlace, condition: ConditionDefinition) {
        addCheckedBy(typeName, place, condition)
        condition.valuePropertyReferences.forEach { reference ->
            if (reference.name.isNotEmpty()) addProperty(typeName, place, RelationKind.READS_VALUE, reference.manager, reference.name)
        }
        condition.timedActorTypes.forEach { add(Relation(place, RelationKind.READS_TIME_IN_STATE_OF, RelationSubject.Type(it))) }
        condition.sensedActorTypes.forEach { add(Relation(place, RelationKind.SENSES, RelationSubject.Type(it))) }
        addResultReads(typeName, place, condition.customBlockCalls)
    }

    private fun MutableList<Relation>.addCheckedBy(typeName: String, place: RelationPlace, condition: ConditionDefinition) {
        condition.propertyReferences.forEach { if (it.name.isNotEmpty()) addProperty(typeName, place, RelationKind.READS, it.manager, it.name) }
        condition.actorTypeReferences.distinct().forEach { if (it.isNotEmpty()) add(Relation(place, RelationKind.COUNTS, RelationSubject.Type(it))) }
        condition.measuredActorTypes.distinct().forEach { add(Relation(place, RelationKind.MEASURES, RelationSubject.Type(it))) }
        condition.seenActorTypes.distinct().forEach { add(Relation(place, RelationKind.LOOKS_FOR, RelationSubject.Type(it))) }
        condition.sightBlockingActorTypes.distinct().forEach { add(Relation(place, RelationKind.LOOKS_PAST, RelationSubject.Type(it))) }
        condition.stateCheckedActorTypes.distinct().forEach { add(Relation(place, RelationKind.CHECKS_STATE_OF, RelationSubject.Type(it))) }
    }

    private fun MutableList<Relation>.addPlaceholders(typeName: String, place: RelationPlace, text: String) {
        PropertyPlaceholders.find(text).forEach { placeholder -> addProperty(typeName, place, RelationKind.READS, placeholder.manager, placeholder.name) }
    }

    /**
     * That a Block or text uses the Property [name] of [manager]. The other Actor's may be one the Actor type named inherits,
     * which then is referred to as well, since the Block means nothing without it.
     */
    private fun MutableList<Relation>.addProperty(typeName: String, place: RelationPlace, kind: RelationKind, manager: String?, name: String) {
        val property = propertyOf(typeName, manager, name)
        add(Relation(place, kind, property))
        if (manager != null && manager in actorTypeNames && manager != property.owner) add(Relation(place, kind, RelationSubject.Type(manager)))
    }

    private fun MutableList<Relation>.addKotlinNames(place: RelationPlace, code: String) {
        identifier.findAll(code).map { it.value }.filter { it in typeNames }.distinct().forEach { add(Relation(place, RelationKind.NAMES_IN_KOTLIN, RelationSubject.Type(it))) }
    }

    /**
     * The Property called [name] of [manager] (the type's own one, if null, and the other Actor's, if an Actor type) as
     * [typeName] uses it.
     */
    fun propertyOf(typeName: String, manager: String?, name: String) =
        RelationSubject.Property(owner = if (manager in managerTypeNames) checkNotNull(manager) else ownerOfProperty(manager ?: typeName, name), name = name)

    private companion object {
        val identifier = Regex("\\b[A-Z][A-Za-z0-9]*\\b")
    }
}
