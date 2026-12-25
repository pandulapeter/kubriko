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
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.CastMemberDefinition
import com.pandulapeter.kubrikoCreator.actors.ConditionDefinition
import com.pandulapeter.kubrikoCreator.actors.CustomEventDefinition
import com.pandulapeter.kubrikoCreator.actors.KotlinParent
import com.pandulapeter.kubrikoCreator.actors.KotlinWord
import com.pandulapeter.kubrikoCreator.actors.KotlinWordHistory
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.NameRole
import com.pandulapeter.kubrikoCreator.actors.NameUse
import com.pandulapeter.kubrikoCreator.actors.NamedKind
import com.pandulapeter.kubrikoCreator.actors.ProjectModel
import com.pandulapeter.kubrikoCreator.actors.call
import com.pandulapeter.kubrikoCreator.actors.codegen.SceneMarkerCode
import com.pandulapeter.kubrikoCreator.actors.codegen.SceneSettingsCodeGenerator
import com.pandulapeter.kubrikoCreator.actors.customBlockOwnerOf
import com.pandulapeter.kubrikoCreator.actors.nameUses
import com.pandulapeter.kubrikoCreator.actors.reachesItsOther
import com.pandulapeter.kubrikoCreator.actors.without

/**
 * Every reference between the parts of a game, read from Kubriko Creator's model of it rather than from its code: what
 * an Actor type, a Manager type, a Property, or a Scene refers to, and what refers to it.
 *
 * @param types The project's types, with the stand-in of its custom Blocks among them.
 * @param scenes The number of Actors of each type ID that each Scene places, by the Scene's name.
 * @param customEvents The project's custom Events, whose parameters the Events receiving them read like Properties.
 * @param words The project's hand-written functions its Blocks can call.
 * @param cast The members of the project's cast.
 * @param wordHistory What those functions were before.
 */
internal class ProjectRelations(
    private val types: List<BlockTypeDefinition>,
    scenes: Map<String, Map<String, Int>>,
    val customEvents: List<CustomEventDefinition> = emptyList(),
    val words: List<KotlinWord> = emptyList(),
    kotlinParents: List<KotlinParent> = emptyList(),
    val cast: List<CastMemberDefinition> = emptyList(),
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
    private val typesByName = types.associateBy { it.name }
    private val typeOrder = types.withIndex().associate { (index, type) -> type.name to index }

    /**
     * The project's order: each type's own fields, then its Events and Blocks, its texts, and its Kotlin UI, then the custom
     * Events, the cast, and then the Scenes.
     */
    val placeOrder: Comparator<RelationPlace> = compareBy(
        { place ->
            when (place) {
                is RelationPlace.Type, is RelationPlace.Text, is RelationPlace.KotlinUi -> typeOrder[(place.owner as RelationSubject.Type).name] ?: types.size
                is RelationPlace.CustomEvent -> types.size + 1
                is RelationPlace.CastMember -> types.size + 2
                is RelationPlace.Scene -> types.size + 3
            }
        },
        { place ->
            when (place) {
                is RelationPlace.Type -> place.eventIndex ?: -1
                is RelationPlace.Text -> Int.MAX_VALUE - 1
                is RelationPlace.KotlinUi -> Int.MAX_VALUE
                is RelationPlace.CustomEvent, is RelationPlace.CastMember, is RelationPlace.Scene -> 0
            }
        },
        { place -> (place as? RelationPlace.Type)?.blockIndex ?: (place as? RelationPlace.Text)?.textIndex ?: -1 },
    )
    private val managerTypeNames = types.filterIsInstance<ManagerTypeDefinition>().mapTo(HashSet()) { it.name }
    private val actorTypeNames = types.filterIsInstance<ActorTypeDefinition>().mapTo(HashSet()) { it.name }
    val family = ActorTypeFamily(types.filterIsInstance<ActorTypeDefinition>(), cast)
    private val castNames = cast.mapTo(HashSet()) { it.name }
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

    /**
     * Every name the types, the custom Events, and the cast use, with where.
     */
    val names: List<NamedPlace> = buildList {
        types.forEach { type -> addNamesOf(type) }
        customEvents.forEach { event -> addNames(RelationPlace.CustomEvent(event.name), typeName = "", event.nameUses) }
        cast.forEach { member -> addNames(RelationPlace.CastMember(member.name), typeName = "", member.nameUses) }
    }

    /**
     * Every relation, those within one part too ([all] has those between parts): its Timers and states, the files it uses, and
     * the custom Blocks it declares.
     */
    val everyRelation: List<Relation> = buildList {
        types.forEach { type ->
            type.parent?.takeIf { (type as? ActorTypeDefinition)?.parentType == null && (type.kind to it) !in kotlinParentNames }?.let { add(Relation(RelationPlace.Type(type.name), RelationKind.INHERITS_FROM, RelationSubject.Type(it))) }
        }
        names.forEach { named ->
            val subject = subjectOf(named) ?: return@forEach
            named.use.relationKind(eventAt(named.place)?.type)?.let { add(Relation(named.place, it, subject)) }
        }
        types.forEach { type ->
            (type as? ActorTypeDefinition)?.let { addEventsReachingCarriedActorsOf(it) }
            type.events.forEachIndexed { eventIndex, event ->
                event.blocks.forEachIndexed { blockIndex, block -> if (block is BlockDefinition.Kotlin) addKotlinNames(RelationPlace.Type(type.name, eventIndex, blockIndex), block.code) }
            }
            (type as? ManagerTypeDefinition)?.kotlinUi?.let { addKotlinNames(RelationPlace.KotlinUi(type.name), it) }
        }
    }.distinct().sortedWith(compareBy(placeOrder, Relation::place).thenBy { it.kind })

    /**
     * Every relation between the parts of the game: what the digest, the map of the game, and the health checks are about.
     */
    val all: List<Relation> = buildList {
        addAll(
            everyRelation.filter {
                it.kind != RelationKind.DECLARES && when (it.subject) {
                    is RelationSubject.Type, is RelationSubject.Property, is RelationSubject.Scene, is RelationSubject.CustomBlock, is RelationSubject.CustomEvent, is RelationSubject.CastMember, is RelationSubject.Conversation, is RelationSubject.Beat -> true
                    is RelationSubject.Page, is RelationSubject.Timer, is RelationSubject.Routine, is RelationSubject.State, is RelationSubject.Resource, is RelationSubject.Image, is RelationSubject.Folder -> false
                }
            },
        )
        scenes.forEach { (scene, counts) ->
            counts.forEach { (typeId, count) ->
                when (typeId) {
                    SceneSettingsCodeGenerator.SETTINGS_NAME, SceneMarkerCode.NAME -> Unit
                    in castNames -> add(Relation(RelationPlace.Scene(scene), RelationKind.PLACES, RelationSubject.CastMember(typeId), count))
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
    fun to(subject: RelationSubject) = (all + everyRelation).distinct().filter { relation ->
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

    private fun MutableList<NamedPlace>.addNames(place: RelationPlace, typeName: String, uses: List<NameUse>) = uses.forEach { add(NamedPlace(place, typeName, it)) }

    private fun MutableList<NamedPlace>.addNamesOf(type: BlockTypeDefinition) {
        addNames(RelationPlace.Type(type.name), type.name, type.withEvents(emptyList()).let { if (it is ManagerTypeDefinition) it.copy(texts = emptyList()) else it }.nameUses)
        type.events.forEachIndexed { eventIndex, event ->
            val (starting, own) = event.copy(blocks = emptyList()).nameUses.partition { it.role == NameRole.IS_STARTING_VALUE }
            addNames(RelationPlace.Type(type.name), type.name, starting)
            addNames(RelationPlace.Type(type.name, eventIndex), type.name, own)
            val ownValues = when {
                event.type.isCustomBlock -> event.parameters
                event.type.isCustomEvent -> event.customEvent?.let(customEventParameters::get).orEmpty()
                else -> emptyList()
            }.plus(event.locals).mapTo(HashSet()) { it.name }
            event.blocks.forEachIndexed { blockIndex, block ->
                // A custom Block's parameters and an Event's local values are read like the type's Properties, but are the Event's own.
                addNames(RelationPlace.Type(type.name, eventIndex, blockIndex), type.name, block.nameUses.filterNot { it.kind == NamedKind.PROPERTY && it.owner == null && it.name in ownValues })
            }
        }
        (type as? ManagerTypeDefinition)?.texts?.forEachIndexed { index, text ->
            addNames(RelationPlace.Text(type.name, index), type.name, text.copy(shownWhen = null).nameUses)
            addNames(RelationPlace.Text(type.name, index, isCondition = true), type.name, text.shownWhen?.nameUses.orEmpty())
        }
    }

    /**
     * What [named] names, as one subject whichever type it is named in: a Property by the type declaring it, a custom Block by
     * the one that owns it, and a Timer, routine, or state by the topmost of its family. Null for a parameter, which only means something
     * with what takes it, and for the type owning a Property that is related to by itself.
     */
    fun subjectOf(named: NamedPlace): RelationSubject? = subjectOf(named.typeName, named.use)

    fun subjectOf(typeName: String, use: NameUse): RelationSubject? {
        val owner = use.owner?.let { family.actorTypeOf(it) ?: it } ?: typeName
        return when (use.kind) {
            NamedKind.TYPE -> subjectNamed(use.name).takeIf {
                val used = use.of
                // The other Actor's Property may be one the Actor type named inherits, which then is referred to as well, since
                // the Block means nothing without it.
                used == null || used.kind == NamedKind.CUSTOM_BLOCK || used.name.isEmpty() || (family.actorTypeOf(use.name) != null && propertyOf(typeName, use.name, used.name).owner != use.name)
            }
            NamedKind.PROPERTY -> propertyOf(typeName, use.owner, use.name)
            NamedKind.PARAMETER -> null
            NamedKind.ROUTINE -> subjectOf(RelationSubject.Routine(owner, use.name))
            NamedKind.STATE -> subjectOf(RelationSubject.State(owner, use.name))
            NamedKind.TIMER -> subjectOf(RelationSubject.Timer(owner, use.name))
            NamedKind.CUSTOM_BLOCK -> subjectOf(RelationSubject.CustomBlock(owner, use.name))
            NamedKind.CUSTOM_EVENT -> RelationSubject.CustomEvent(use.name)
            NamedKind.BEAT -> RelationSubject.Beat(use.name)
            NamedKind.CONVERSATION -> RelationSubject.Conversation(use.name)
            NamedKind.SCENE -> RelationSubject.Scene(use.name)
            NamedKind.PAGE -> RelationSubject.Page(use.name)
            NamedKind.SPRITE, NamedKind.FONT, NamedKind.SOUND, NamedKind.MUSIC -> RelationSubject.Resource(use.name)
        }
    }

    /**
     * The type or member of the cast called [name], which share their names.
     */
    private fun subjectNamed(name: String) = if (name in castNames) RelationSubject.CastMember(name) else RelationSubject.Type(name)

    /**
     * [subject] as one subject whichever type of its family it was asked about through.
     */
    fun subjectOf(subject: RelationSubject): RelationSubject = when (subject) {
        is RelationSubject.CustomBlock -> if (subject.owner in managerTypeNames) subject else subject.copy(owner = customBlockOwnerOf(subject.owner, subject.name, types, family))
        is RelationSubject.Timer -> if (subject.owner in actorTypeNames) subject.copy(owner = family.rootOf(subject.owner)) else subject
        is RelationSubject.Routine -> if (subject.owner in actorTypeNames) subject.copy(owner = family.rootOf(subject.owner)) else subject
        is RelationSubject.State -> if (subject.owner in actorTypeNames) subject.copy(owner = family.rootOf(subject.owner)) else subject
        is RelationSubject.Type, is RelationSubject.Property, is RelationSubject.Scene, is RelationSubject.Page, is RelationSubject.CustomEvent, is RelationSubject.CastMember, is RelationSubject.Conversation, is RelationSubject.Beat, is RelationSubject.Resource, is RelationSubject.Image, is RelationSubject.Folder -> subject
    }

    /**
     * Whether what [use] in [typeName] names is among [deleted], or belongs to a type that is.
     */
    fun isDeleted(typeName: String, use: NameUse, deleted: Set<RelationSubject>): Boolean {
        if (use.kind == NamedKind.TYPE) return subjectNamed(use.name) in deleted
        val subject = subjectOf(typeName, use) ?: return false
        val owner = (subject as? RelationSubject.Property)?.owner ?: (subject as? RelationSubject.CustomBlock)?.owner ?: (subject as? RelationSubject.State)?.owner
        return subject in deleted || listOfNotNull(owner, use.owner).any { subjectNamed(it) in deleted }
    }

    /**
     * [condition] of the type [typeName] without the conditions checking anything of [deleted] ([ConditionDefinition.without]).
     */
    fun conditionWithout(condition: ConditionDefinition, typeName: String, deleted: Set<RelationSubject>): ConditionDefinition? =
        condition.without { part -> part.nameUses.any { it.isChecked && isDeleted(typeName, it, deleted) } }

    private fun eventAt(place: RelationPlace) = (place as? RelationPlace.Type)?.eventIndex?.let { typesByName.getValue(place.name).events[it] }

    /**
     * The Events of [type] reaching an Actor one of its states carries as their other Actor, which only mean something with it.
     */
    private fun MutableList<Relation>.addEventsReachingCarriedActorsOf(type: ActorTypeDefinition) {
        val scope = carryingScopes[type.name] ?: return
        type.events.forEachIndexed { eventIndex, event ->
            val carried = scope.carriedBy(event) ?: return@forEachIndexed
            if (event.reachesItsOther(actorTypeNames, scope.forEvent(event))) add(Relation(RelationPlace.Type(type.name, eventIndex), RelationKind.CARRIES, RelationSubject.Type(carried.actorType)))
        }
    }

    private fun MutableList<Relation>.addKotlinNames(place: RelationPlace, code: String) {
        identifier.findAll(code).map { it.value }.filter { it in typeNames }.distinct().forEach { add(Relation(place, RelationKind.NAMES_IN_KOTLIN, RelationSubject.Type(it))) }
    }

    /**
     * The Property called [name] of [manager] (the type's own one, if null, and the other Actor's, if an Actor type or a member of the cast) as
     * [typeName] uses it.
     */
    fun propertyOf(typeName: String, manager: String?, name: String) =
        RelationSubject.Property(owner = if (manager in managerTypeNames) checkNotNull(manager) else ownerOfProperty(manager?.let { family.actorTypeOf(it) ?: it } ?: typeName, name), name = name)

    companion object {
        private val identifier = Regex("\\b[A-Z][A-Za-z0-9]*\\b")

        /**
         * What refers to what in [project] and the [scenes] placing its types.
         */
        fun of(project: ProjectModel, scenes: Map<String, Map<String, Int>>) =
            ProjectRelations(project.typesWithStandIns, scenes, project.customEvents, project.words, project.kotlinParents, project.cast, project.wordHistory)
    }
}
