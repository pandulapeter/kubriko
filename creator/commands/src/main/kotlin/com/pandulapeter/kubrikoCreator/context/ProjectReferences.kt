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
import com.pandulapeter.kubrikoCreator.actors.ConditionBlock
import com.pandulapeter.kubrikoCreator.actors.CustomEventDefinition
import com.pandulapeter.kubrikoCreator.actors.CustomEventNaming
import com.pandulapeter.kubrikoCreator.actors.KotlinIdentifiers
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.OtherActor
import com.pandulapeter.kubrikoCreator.actors.PropertyReference
import com.pandulapeter.kubrikoCreator.actors.ResourceKind
import com.pandulapeter.kubrikoCreator.actors.checkedCondition
import com.pandulapeter.kubrikoCreator.actors.customBlockOwnerOf
import com.pandulapeter.kubrikoCreator.actors.extentOf
import com.pandulapeter.kubrikoCreator.actors.otherActorTypesOf
import com.pandulapeter.kubrikoCreator.actors.propertyReference
import com.pandulapeter.kubrikoCreator.actors.propertyReferences
import com.pandulapeter.kubrikoCreator.actors.valuePropertyReferences
import com.pandulapeter.kubrikoCreator.screenplay.PageLinks

/**
 * Everything that refers to a part of the game, read from Kubriko Creator's model ([ProjectRelations]), the game's first
 * Scene, and hand-written Kotlin: what deleting that part changes, shows, and is refused for. Deletes and their
 * confirmation both read it, so neither can miss what the other sees.
 *
 * @param relations The relations between the parts of the project, which the references of several subjects share.
 * @param firstScene The Scene the game starts with, if its settings name one.
 * @param kotlinFiles The text of every hand-written Kotlin file, by its path from the project's root (only those
 *   [readsKotlinFiles] says the usages of a subject need).
 * @param markdown The text of every page, by its path from the project's root.
 * @param sceneMusic The music each Scene plays, by the Scene's name ([SceneCounts.music]; only for the usages of a music
 *   file, the one subject they matter to).
 * @param sceneSavedReferences How many saved reference values name each Actor type, sound, or music, by Scene
 *   ([SceneCounts.savedReferences]; only for the usages of a type, a sound, or music).
 * @param mentionedPath The file a page links to to mention the subject asked about, a path from the project's root, if it
 *   can be mentioned.
 */
internal class ProjectReferences(
    private val types: List<BlockTypeDefinition>,
    val relations: ProjectRelations,
    private val firstScene: String?,
    private val kotlinFiles: Map<String, String>,
    private val markdown: Map<String, String> = emptyMap(),
    val mentionedPath: String? = null,
    private val sceneMusic: Map<String, String> = emptyMap(),
    private val sceneSavedReferences: Map<String, Map<String, Int>> = emptyMap(),
) {
    private val family by lazy { ActorTypeFamily(types.filterIsInstance<ActorTypeDefinition>()) }

    /**
     * Every usage of [asked] outside itself, in the order of the project: Kubriko Creator's model first, then the
     * game's settings, then hand-written Kotlin, then the pages mentioning it.
     */
    fun usagesOf(asked: RelationSubject): List<Usage> = buildList {
        // A custom Block is one subject whichever type of its family it was asked about through, as a Timer is.
        val subject = if (asked is RelationSubject.CustomBlock) asked.copy(owner = customBlockOwnerOf(asked.owner, asked.name, types, family)) else asked
        val related = relations.to(subject)
        // A Block adding the type is one usage, whatever it gives the new Actor's Properties.
        val adding = related.filter { it.kind == RelationKind.ADDS }.mapTo(HashSet()) { it.place }
        related
            .filterNot { subject is RelationSubject.Type && (it.place.owner == subject || (it.kind == RelationKind.GIVES_NEW_ACTOR && it.place in adding)) }
            .distinct()
            .forEach { relation -> add(usageOf(relation)) }
        if (subject is RelationSubject.Resource) addAll(resourceUsagesOf(subject, types, sceneMusic, relations.customEvents))
        if (subject is RelationSubject.Timer) addAll(timerUsagesOf(subject, types, family))
        if (subject is RelationSubject.State) addAll(stateUsagesOf(subject, types, family))
        if (subject is RelationSubject.CustomBlock) addAll(customBlockUsagesOf(subject, types, family))
        val savedName = (subject as? RelationSubject.Type)?.name ?: (subject as? RelationSubject.Resource)?.path
        if (savedName != null) {
            sceneSavedReferences.toSortedMap().forEach { (scene, counts) ->
                counts[savedName]?.let { count -> add(Usage(UsagePlace.InModel(RelationPlace.Scene(scene)), RelationKind.SAVES_REFERENCE_TO, subject, UsageEffect.SAVED_REFERENCE_CLEARED, count)) }
            }
        }
        addAll(managerChoiceUsagesOf(subject))
        addAll(kotlinBlockUsagesOf(subject))
        if (subject is RelationSubject.Scene && subject.name == firstScene) {
            add(Usage(UsagePlace.GameSettings, RelationKind.STARTS_WITH, subject, UsageEffect.PREVENTS_DELETING))
        }
        val isNamedIn = fileNaming(subject)
        kotlinFiles.keys.sorted().filter { path -> isNamedIn(kotlinFiles.getValue(path)) }.forEach { path ->
            add(Usage(UsagePlace.KotlinFile(path), RelationKind.NAMES_IN_KOTLIN, subject, UsageEffect.KOTLIN_TO_CHANGE))
        }
        addAll(mentionUsagesOf(subject))
        if (subject is RelationSubject.Resource && mentionedPath != null && ResourceKind.of(subject.path) == ResourceKind.SPRITE) {
            addAll(imageUsagesOf(subject, mentionedPath, markdown))
        }
    }

    /**
     * The pages linking to [subject], each once with how many links it has.
     */
    private fun mentionUsagesOf(subject: RelationSubject): List<Usage> {
        val path = mentionedPath ?: return emptyList()
        return markdown.keys.sorted().filter { it != path }.mapNotNull { file ->
            val count = PageLinks.linksOf(markdown.getValue(file)).count { !it.isImage && PageLinks.resolve(file, it.destination) == path }
            if (count == 0) null else Usage(UsagePlace.Markdown(file), RelationKind.MENTIONS, subject, UsageEffect.MENTION_TO_TEXT, count)
        }
    }

    /**
     * The types as deleting what [usages] refer to leaves them: only those it changes, with the Blocks and Events removed
     * and the placeholders turned into text.
     */
    fun typesAfterDeleting(usages: List<Usage>): List<BlockTypeDefinition> = ReferenceCleanup(types, relations).typesAfter(usages)

    /**
     * The custom Events as deleting what [usages] refer to leaves them, only those it changes: parameters starting as it
     * start as nothing.
     */
    fun customEventsAfterDeleting(usages: List<Usage>): List<CustomEventDefinition> = ReferenceCleanup(types, relations).customEventsAfter(usages)

    /**
     * [usages] as they are once deleting has removed the Blocks and Events it removes: the Kotlin left to change at the
     * place it moved to, which is what the AI is told, and the rest as they were.
     */
    fun usagesAfterDeleting(usages: List<Usage>): List<Usage> = ReferenceCleanup(types, relations).usagesAfter(usages)

    private fun usageOf(relation: Relation): Usage {
        val place = UsagePlace.InModel(relation.place)
        fun usage(effect: UsageEffect, blocksInside: Int = 0) = Usage(place, relation.kind, relation.subject, effect, relation.count, blocksInside)
        return when (relation.kind) {
            RelationKind.INHERITS_FROM -> usage(UsageEffect.INHERITED_COPIED)
            RelationKind.STARTS_AS -> usage(UsageEffect.STARTING_VALUE_CLEARED)
            RelationKind.CARRIES -> usage(if ((relation.place as? RelationPlace.Type)?.eventIndex == null) UsageEffect.CARRIED_ACTOR_DROPPED else UsageEffect.EVENT_REMOVED)
            RelationKind.COLLIDES_WITH, RelationKind.REACTS_TO, RelationKind.RECEIVES -> usage(UsageEffect.EVENT_REMOVED)
            RelationKind.COUNTS, RelationKind.MEASURES, RelationKind.LOOKS_FOR, RelationKind.CHECKS_STATE_OF -> conditionUsage(relation.place, relation.subject, ::usage)
            RelationKind.PLACES -> usage(UsageEffect.ACTORS_REMOVED)
            RelationKind.GIVES_VALUES_TO -> usage(UsageEffect.SCENE_VALUES_REMOVED)
            RelationKind.NAMES_IN_KOTLIN -> usage(UsageEffect.KOTLIN_TO_CHANGE)
            RelationKind.RUNS_FOR -> usage(UsageEffect.SECTION_REMOVED, sectionOf(relation.place as RelationPlace.Type).count() - 1)
            RelationKind.ADDS, RelationKind.MOVES_TOWARDS, RelationKind.GOES_TO, RelationKind.CHANGES, RelationKind.CALLS, RelationKind.SENDS, RelationKind.SENDS_TO -> usage(UsageEffect.BLOCK_REMOVED)
            RelationKind.STARTS_WITH -> usage(UsageEffect.PREVENTS_DELETING)
            RelationKind.MENTIONS -> usage(UsageEffect.MENTION_TO_TEXT)
            RelationKind.DRAWN_AS, RelationKind.WRITES_IN, RelationKind.PLAYS, RelationKind.SHOWS, RelationKind.USES_TIMER, RelationKind.USES_STATE, RelationKind.DECLARES, RelationKind.IS_IN, RelationKind.SAVES_REFERENCE_TO -> error("${relation.kind} is found apart from the relations, never among them.")
            RelationKind.READS -> when (val block = blockAt(relation.place)) {
                is ConditionBlock -> conditionUsage(relation.place, relation.subject, ::usage)
                null, is BlockDefinition.Log -> if ((relation.place as? RelationPlace.Text)?.isCondition == true) conditionUsage(relation.place, relation.subject, ::usage) else usage(UsageEffect.PLACEHOLDER_TO_TEXT)
                else -> error("${block::class.simpleName} doesn't read a Property.")
            }
            RelationKind.READS_VALUE, RelationKind.READS_RESULT, RelationKind.HANDS_ON, RelationKind.READS_TIME_IN_STATE_OF -> usage(UsageEffect.VALUE_TO_FIXED)
            RelationKind.SENSES -> usage(UsageEffect.SENSED_TYPE_UNCHOSEN)
            RelationKind.HEADS_FOR -> usage(UsageEffect.PLACE_TYPE_UNCHOSEN)
            RelationKind.LOOKS_PAST -> usage(UsageEffect.SIGHT_BLOCKER_DROPPED)
            RelationKind.GIVES_NEW_ACTOR -> usage(UsageEffect.NEW_ACTOR_VALUE_DROPPED)
            RelationKind.CHECKS_RESULT -> conditionUsage(relation.place, relation.subject, ::usage)
        }
    }

    /**
     * What deleting [subject], which the condition at [place] checks, does: an or that still means something without it
     * drops it ([ReferenceCleanup.conditionWithout]), otherwise an if Block goes with its section, and a text shown while
     * it holds goes too.
     */
    private fun conditionUsage(place: RelationPlace, subject: RelationSubject, usage: (UsageEffect, Int) -> Usage): Usage {
        val deletedProperties = setOfNotNull(subject as? RelationSubject.Property)
        val deletedTypes = setOfNotNull((subject as? RelationSubject.Type)?.name)
        val deletedCustomBlocks = setOfNotNull(subject as? RelationSubject.CustomBlock)
        return when (place) {
            is RelationPlace.Type -> if (relations.conditionWithout((blockAt(place) as ConditionBlock).condition, place.name, deletedProperties, deletedTypes, deletedCustomBlocks) != null) {
                usage(UsageEffect.CONDITION_DROPPED, 0)
            } else {
                usage(UsageEffect.SECTION_REMOVED, sectionOf(place).count() - 1)
            }
            is RelationPlace.Text -> if (relations.conditionWithout(checkNotNull(textAt(place).shownWhen), place.manager, deletedProperties, deletedTypes, deletedCustomBlocks) != null) {
                usage(UsageEffect.CONDITION_DROPPED, 0)
            } else {
                usage(UsageEffect.TEXT_REMOVED, 0)
            }
            is RelationPlace.KotlinUi, is RelationPlace.Scene, is RelationPlace.CustomEvent -> error("$place checks no condition.")
        }
    }

    private fun textAt(place: RelationPlace.Text) = (types.first { it.name == place.manager } as ManagerTypeDefinition).texts[place.textIndex]

    /**
     * Blocks and text conditions that have the type [subject] chosen but none of its Properties yet, which
     * [ProjectRelations] leaves out, since they refer to no Property: as the Property they change or check, or as one of
     * their values.
     */
    private fun managerChoiceUsagesOf(subject: RelationSubject) = buildList {
        if (subject !is RelationSubject.Type) return@buildList
        fun isUnchosenOf(reference: PropertyReference) = reference.manager == subject.name && reference.name.isEmpty()
        fun addChoiceUsages(place: RelationPlace, references: List<PropertyReference>, valueReferences: List<PropertyReference>, referenceUsage: () -> Usage) {
            if (valueReferences.any(::isUnchosenOf)) add(Usage(UsagePlace.InModel(place), RelationKind.READS_VALUE, subject, UsageEffect.VALUE_TO_FIXED))
            if (references.any(::isUnchosenOf)) add(referenceUsage())
        }
        types.forEach { type ->
            if (type.name == subject.name) return@forEach
            type.events.forEachIndexed { eventIndex, event ->
                event.blocks.forEachIndexed { blockIndex, block ->
                    val place = RelationPlace.Type(type.name, eventIndex, blockIndex)
                    addChoiceUsages(place, block.checkedCondition?.propertyReferences ?: listOfNotNull(block.propertyReference), block.valuePropertyReferences) {
                        if (block is ConditionBlock) {
                            conditionUsage(place, subject) { effect, blocksInside -> Usage(UsagePlace.InModel(place), RelationKind.READS, subject, effect, blocksInside = blocksInside) }
                        } else {
                            Usage(UsagePlace.InModel(place), RelationKind.CHANGES, subject, UsageEffect.BLOCK_REMOVED)
                        }
                    }
                }
            }
            (type as? ManagerTypeDefinition)?.texts?.forEachIndexed { index, text ->
                val condition = text.shownWhen ?: return@forEachIndexed
                val place = RelationPlace.Text(type.name, index, isCondition = true)
                addChoiceUsages(place, condition.propertyReferences, condition.valuePropertyReferences) {
                    conditionUsage(place, subject) { effect, blocksInside -> Usage(UsagePlace.InModel(place), RelationKind.READS, subject, effect, blocksInside = blocksInside) }
                }
            }
        }
    }

    /**
     * Kotlin Blocks and Kotlin UI naming a Property, which [ProjectRelations] doesn't follow, since a Property's name is
     * an ordinary word: those of the family of the Actor type declaring it, or, for a Manager type's, those reaching it
     * through its field (and its own). For an Actor type's, also those reaching it through the other Actor.
     */
    private fun kotlinBlockUsagesOf(subject: RelationSubject) = buildList {
        val reaching: (BlockTypeDefinition) -> (KotlinIdentifiers.Occurrence) -> Boolean = when (subject) {
            is RelationSubject.Property -> { type ->
                val ownerType = types.firstOrNull { it.name == subject.owner }
                when {
                    ownerType is ManagerTypeDefinition -> { occurrence ->
                        occurrence.name == subject.name && (occurrence.receiver == BlockScope.managerFieldOf(ownerType.name) || (type.name == ownerType.name && KotlinIdentifiers.isReachedThrough(occurrence, null)))
                    }
                    type.name in family.familyOf(subject.owner) -> { occurrence -> occurrence.name == subject.name && KotlinIdentifiers.isReachedThrough(occurrence, null) }
                    else -> { _ -> false }
                }
            }
            is RelationSubject.Type -> if (types.any { it is ManagerTypeDefinition && it.name == subject.name }) {
                { _ -> { occurrence -> occurrence.name == BlockScope.managerFieldOf(subject.name) } }
            } else {
                return@buildList
            }
            is RelationSubject.Scene -> {
                addAll(kotlinNamingScene(subject))
                return@buildList
            }
            is RelationSubject.CustomEvent -> CustomEventNaming.generatedNamesOf(subject.name).let { names -> { _ -> { occurrence -> occurrence.name in names } } }
            is RelationSubject.Page, is RelationSubject.Image, is RelationSubject.Resource, is RelationSubject.Timer, is RelationSubject.State, is RelationSubject.CustomBlock, is RelationSubject.Folder -> return@buildList
        }
        val ownersOfProperty = if (subject is RelationSubject.Property) family.familyOf(subject.owner) else emptyList()
        types.forEach { type ->
            if (subject is RelationSubject.Type && type.name == subject.name) return@forEach
            val isNaming = reaching(type)
            type.events.forEachIndexed { eventIndex, event ->
                val others = otherActorTypesOf(event, relations.words, family, type.name)
                event.blocks.forEachIndexed { blockIndex, block ->
                    if (block !is BlockDefinition.Kotlin) return@forEachIndexed
                    val isNamingOthers = { occurrence: KotlinIdentifiers.Occurrence ->
                        others[blockIndex] in ownersOfProperty && occurrence.receiver == OtherActor.NAME && occurrence.name == (subject as? RelationSubject.Property)?.name
                    }
                    if (KotlinIdentifiers.find(block.code).any { isNaming(it) || isNamingOthers(it) }) {
                        add(Usage(UsagePlace.InModel(RelationPlace.Type(type.name, eventIndex, blockIndex)), RelationKind.NAMES_IN_KOTLIN, subject, UsageEffect.KOTLIN_TO_CHANGE))
                    }
                }
            }
            val kotlinUi = (type as? ManagerTypeDefinition)?.kotlinUi
            if (kotlinUi != null && KotlinIdentifiers.find(kotlinUi).any(isNaming)) {
                add(Usage(UsagePlace.InModel(RelationPlace.KotlinUi(type.name)), RelationKind.NAMES_IN_KOTLIN, subject, UsageEffect.KOTLIN_TO_CHANGE))
            }
        }
    }

    /**
     * Kotlin Blocks and Kotlin UI naming the Scene [subject] in a string, as `goToScene("level-2")` would.
     */
    private fun kotlinNamingScene(subject: RelationSubject.Scene) = buildList {
        val quoted = sceneString(subject.name)
        types.forEach { type ->
            type.events.forEachIndexed { eventIndex, event ->
                event.blocks.forEachIndexed { blockIndex, block ->
                    if (block is BlockDefinition.Kotlin && quoted in block.code) {
                        add(Usage(UsagePlace.InModel(RelationPlace.Type(type.name, eventIndex, blockIndex)), RelationKind.NAMES_IN_KOTLIN, subject, UsageEffect.KOTLIN_TO_CHANGE))
                    }
                }
            }
            if ((type as? ManagerTypeDefinition)?.kotlinUi?.contains(quoted) == true) {
                add(Usage(UsagePlace.InModel(RelationPlace.KotlinUi(type.name)), RelationKind.NAMES_IN_KOTLIN, subject, UsageEffect.KOTLIN_TO_CHANGE))
            }
        }
    }

    private fun sceneString(name: String) = "\"$name\""

    private fun fileNaming(subject: RelationSubject): (String) -> Boolean = when (subject) {
        is RelationSubject.Type -> Regex("\\b" + Regex.escape(subject.name) + "\\b")::containsMatchIn
        is RelationSubject.Scene -> sceneString(subject.name).let { quoted -> { text -> quoted in text } }
        is RelationSubject.Resource -> resourceNaming(subject)
        is RelationSubject.CustomEvent -> CustomEventNaming.generatedNamesOf(subject.name).joinToString("|", prefix = "\\b(", postfix = ")\\b").let(::Regex)::containsMatchIn
        is RelationSubject.Property, is RelationSubject.Page, is RelationSubject.Image, is RelationSubject.Timer, is RelationSubject.State, is RelationSubject.CustomBlock, is RelationSubject.Folder -> { _ -> false }
    }

    private fun blockAt(place: RelationPlace) = (place as? RelationPlace.Type)?.let { type ->
        types.firstOrNull { it.name == type.name }?.events?.getOrNull(type.eventIndex ?: return@let null)?.blocks?.getOrNull(type.blockIndex ?: return@let null)
    }

    private fun sectionOf(place: RelationPlace.Type): IntRange {
        val blocks = types.first { it.name == place.name }.events[checkNotNull(place.eventIndex)].blocks
        return extentOf(blocks, checkNotNull(place.blockIndex))
    }

    companion object {

        /**
         * Whether hand-written Kotlin can name [subject], so that its usages need [kotlinFiles]: a type's class, a
         * Scene's name in a string, or a sprite, sound, or music file ([resourceNaming]), but not a Property, whose name
         * is an ordinary word, nor a page or an image, which the game's code doesn't name.
         */
        fun readsKotlinFiles(subject: RelationSubject) = subject is RelationSubject.Type || subject is RelationSubject.Scene || subject is RelationSubject.Resource
    }
}
