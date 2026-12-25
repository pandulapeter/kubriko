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

import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.ConditionBlock
import com.pandulapeter.kubrikoCreator.actors.ConditionDefinition
import com.pandulapeter.kubrikoCreator.actors.CustomEventNaming
import com.pandulapeter.kubrikoCreator.actors.DefinitionSets
import com.pandulapeter.kubrikoCreator.actors.GeneratedNames
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.NameRole
import com.pandulapeter.kubrikoCreator.actors.ResourceKind
import com.pandulapeter.kubrikoCreator.actors.TemplateBlock
import com.pandulapeter.kubrikoCreator.actors.extentOf
import com.pandulapeter.kubrikoCreator.actors.nameUses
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
    /**
     * Every usage of [asked] outside itself, in the order of the project: Kubriko Creator's model first, then the
     * game's settings, then hand-written Kotlin, then the pages mentioning it.
     */
    fun usagesOf(asked: RelationSubject): List<Usage> = buildList {
        val subject = relations.subjectOf(asked)
        val related = relations.to(subject)
        // A Block adding the type is one usage, whatever it gives the new Actor's Properties.
        val adding = related.filter { it.kind == RelationKind.ADDS }.mapTo(HashSet()) { it.place }
        related
            .filterNot { subject is RelationSubject.Type && (it.place.owner == subject || (it.kind == RelationKind.GIVES_NEW_ACTOR && it.place in adding)) }
            .forEach { relation -> add(usageOf(relation)) }
        if (subject is RelationSubject.Resource) {
            sceneMusic.keys.sorted().filter { sceneMusic[it] == subject.path }.forEach { scene -> add(Usage(UsagePlace.InModel(RelationPlace.Scene(scene)), RelationKind.PLAYS, subject, UsageEffect.MUSIC_CLEARED)) }
        }
        val savedName = (subject as? RelationSubject.Type)?.name ?: (subject as? RelationSubject.CastMember)?.name ?: (subject as? RelationSubject.Resource)?.path
        if (savedName != null) {
            sceneSavedReferences.toSortedMap().forEach { (scene, counts) ->
                counts[savedName]?.let { count -> add(Usage(UsagePlace.InModel(RelationPlace.Scene(scene)), RelationKind.SAVES_REFERENCE_TO, subject, UsageEffect.SAVED_REFERENCE_CLEARED, count)) }
            }
        }
        addAll(kotlinUsagesOf(subject, types, relations.family, relations.words))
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
    }.let { usages ->
        val (inModel, elsewhere) = usages.partition { it.place is UsagePlace.InModel }
        inModel.sortedWith(compareBy(relations.placeOrder) { (it.place as UsagePlace.InModel).place }) + elsewhere
    }

    /**
     * The usages of [asked] deleting it does something of its own to: those of [usagesOf] but what is in an Event that goes,
     * and Kotlin in a Block that does.
     */
    fun usagesOfDeleting(asked: RelationSubject): List<Usage> = ReferenceCleanup(types, relations).withoutRemovedWithOthers(usagesOf(asked))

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
     * The custom Events and members of the cast as deleting what [usages] refer to leaves them, only those it changes:
     * parameters starting as it start as nothing, and members of a deleted type are of none.
     */
    fun definitionsAfterDeleting(usages: List<Usage>): DefinitionSets = ReferenceCleanup(types, relations).definitionsAfter(usages)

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
            RelationKind.COLLIDES_WITH, RelationKind.REACTS_TO, RelationKind.RECEIVES, RelationKind.DECLARES -> usage(UsageEffect.EVENT_REMOVED)
            RelationKind.COUNTS, RelationKind.MEASURES, RelationKind.LOOKS_FOR, RelationKind.CHECKS_STATE_OF, RelationKind.CHECKS_MEMBER, RelationKind.CHECKS_CONVERSATION, RelationKind.CHECKS_BEAT -> conditionUsage(relation.place, relation.subject, ::usage)
            RelationKind.IS_CAST_AS -> usage(UsageEffect.CAST_MEMBER_WITHOUT_TYPE)
            RelationKind.HAS_VALUE_FOR -> usage(UsageEffect.OWN_VALUE_DROPPED)
            RelationKind.SHOWN_AS -> usage(UsageEffect.PORTRAIT_CLEARED)
            RelationKind.DESCRIBED_ON -> usage(UsageEffect.PAGE_CLEARED)
            RelationKind.PLAYED_IN -> usage(UsageEffect.BEAT_SCENE_CLEARED)
            RelationKind.HELD_WITH -> usage(UsageEffect.CONVERSATION_WITH_NOBODY)
            RelationKind.TAKES -> usage(UsageEffect.CUSTOM_BLOCK_WITHOUT_OTHER)
            RelationKind.SAID_BY -> usage(UsageEffect.SPEAKER_UNCHOSEN)
            RelationKind.PLACES -> usage(UsageEffect.ACTORS_REMOVED)
            RelationKind.GIVES_VALUES_TO -> usage(UsageEffect.SCENE_VALUES_REMOVED)
            RelationKind.NAMES_IN_KOTLIN -> usage(UsageEffect.KOTLIN_TO_CHANGE)
            RelationKind.RUNS_FOR -> usage(UsageEffect.SECTION_REMOVED, sectionOf(relation.place as RelationPlace.Type).count() - 1)
            RelationKind.ADDS, RelationKind.MOVES_TOWARDS, RelationKind.GOES_TO, RelationKind.CHANGES, RelationKind.CALLS, RelationKind.SENDS, RelationKind.SENDS_TO, RelationKind.STARTS_CONVERSATION, RelationKind.GOES_ON_WITH, RelationKind.WAITS_FOR -> usage(UsageEffect.BLOCK_REMOVED)
            RelationKind.STARTS_WITH -> usage(UsageEffect.PREVENTS_DELETING)
            RelationKind.MENTIONS -> usage(UsageEffect.MENTION_TO_TEXT)
            RelationKind.USES_TIMER -> usage(if (blockAt(relation.place) == null) UsageEffect.EVENT_REMOVED else UsageEffect.BLOCK_REMOVED)
            RelationKind.USES_ROUTINE -> usage(UsageEffect.ROUTINE_UNCHOSEN)
            RelationKind.USES_STATE -> when (blockAt(relation.place)) {
                null -> usage(UsageEffect.EVENT_REMOVED)
                is BlockDefinition.SwitchState -> usage(UsageEffect.BLOCK_REMOVED)
                else -> conditionUsage(relation.place, relation.subject, ::usage)
            }
            RelationKind.PLAYS -> usage(if (blockAt(relation.place)?.nameUses.orEmpty().any { it.role == NameRole.PLAYS && it.name == (relation.subject as RelationSubject.Resource).path }) UsageEffect.BLOCK_REMOVED else UsageEffect.VALUE_TO_FIXED)
            RelationKind.DRAWN_AS -> usage(UsageEffect.SPRITE_CLEARED)
            RelationKind.WRITES_IN -> usage(UsageEffect.FONT_CLEARED)
            RelationKind.SHOWS, RelationKind.IS_IN, RelationKind.SAVES_REFERENCE_TO -> error("${relation.kind} is found apart from the relations, never among them.")
            RelationKind.READS -> when (val block = blockAt(relation.place)) {
                is ConditionBlock -> conditionUsage(relation.place, relation.subject, ::usage)
                null, is TemplateBlock -> if ((relation.place as? RelationPlace.Text)?.isCondition == true) conditionUsage(relation.place, relation.subject, ::usage) else usage(UsageEffect.PLACEHOLDER_TO_TEXT)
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
     * drops it ([ProjectRelations.conditionWithout]), otherwise an if Block goes with its section, and a text shown while
     * it holds goes too.
     */
    private fun conditionUsage(place: RelationPlace, subject: RelationSubject, usage: (UsageEffect, Int) -> Usage): Usage {
        fun isLeftOf(condition: ConditionDefinition, typeName: String) = relations.conditionWithout(condition, typeName, setOf(subject)) != null
        return when (place) {
            is RelationPlace.Type -> if (isLeftOf((blockAt(place) as ConditionBlock).condition, place.name)) usage(UsageEffect.CONDITION_DROPPED, 0) else usage(UsageEffect.SECTION_REMOVED, sectionOf(place).count() - 1)
            is RelationPlace.Text -> usage(if (isLeftOf(checkNotNull(textAt(place).shownWhen), place.manager)) UsageEffect.CONDITION_DROPPED else UsageEffect.TEXT_REMOVED, 0)
            is RelationPlace.KotlinUi, is RelationPlace.Scene, is RelationPlace.CustomEvent, is RelationPlace.CastMember -> error("$place checks no condition.")
        }
    }

    private fun textAt(place: RelationPlace.Text) = (types.first { it.name == place.manager } as ManagerTypeDefinition).texts[place.textIndex]

    private fun fileNaming(subject: RelationSubject): (String) -> Boolean = when (subject) {
        is RelationSubject.Type -> { text -> text.hasWord(subject.name) }
        is RelationSubject.Scene, is RelationSubject.CastMember, is RelationSubject.Conversation -> quoted(checkNotNull(quotedNameOf(subject))).let { quoted -> { text -> quoted in text } }
        is RelationSubject.Resource -> resourceNaming(subject)
        is RelationSubject.CustomEvent -> CustomEventNaming.generatedNamesOf(subject.name).let { names -> { text -> names.any { name -> text.hasWord(name) } } }
        is RelationSubject.Property, is RelationSubject.Page, is RelationSubject.Image, is RelationSubject.Timer, is RelationSubject.Routine, is RelationSubject.State, is RelationSubject.CustomBlock, is RelationSubject.Folder -> { _ -> false }
        is RelationSubject.Beat -> { text -> text.hasWord("${GeneratedNames.BEATS}.${subject.name}") }
    }

    private fun quotedNameOf(subject: RelationSubject) = when (subject) {
        is RelationSubject.Scene -> subject.name
        is RelationSubject.CastMember -> subject.name
        is RelationSubject.Conversation -> subject.name
        else -> null
    }

    private fun blockAt(place: RelationPlace) = (place as? RelationPlace.Type)?.let { type ->
        types.firstOrNull { it.name == type.name }?.events?.getOrNull(type.eventIndex ?: return@let null)?.blocks?.getOrNull(type.blockIndex ?: return@let null)
    }

    private fun sectionOf(place: RelationPlace.Type): IntRange {
        val blocks = types.first { it.name == place.name }.events[checkNotNull(place.eventIndex)].blocks
        return extentOf(blocks, checkNotNull(place.blockIndex))
    }

    /**
     * Whether [word] is in the text on its own rather than within a longer name.
     */
    private fun String.hasWord(word: String): Boolean {
        fun isPartOfName(index: Int) = getOrNull(index)?.let { it.isLetterOrDigit() || it == '_' } == true
        return generateSequence(indexOf(word)) { indexOf(word, it + 1) }.takeWhile { it >= 0 }.any { !isPartOfName(it - 1) && !isPartOfName(it + word.length) }
    }

    companion object {

        /**
         * Whether hand-written Kotlin can name [subject], so that its usages need [kotlinFiles]: a type's class, a
         * Scene's or a member of the cast's name in a string, a sprite, sound, or music file ([resourceNaming]), or what is generated for a custom
         * Event, but not a Property, whose name is an ordinary word, nor a page or an image, which the game's code doesn't
         * name.
         */
        fun readsKotlinFiles(subject: RelationSubject) = subject is RelationSubject.Type || subject is RelationSubject.Scene || subject is RelationSubject.CastMember || subject is RelationSubject.Resource || subject is RelationSubject.CustomEvent || subject is RelationSubject.Conversation || subject is RelationSubject.Beat
    }
}
