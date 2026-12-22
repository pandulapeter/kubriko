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
import com.pandulapeter.kubrikoCreator.actors.ActorTypeValue
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.CallsCustomBlock
import com.pandulapeter.kubrikoCreator.actors.ColorValue
import com.pandulapeter.kubrikoCreator.actors.ConditionBlock
import com.pandulapeter.kubrikoCreator.actors.ConditionDefinition
import com.pandulapeter.kubrikoCreator.actors.CustomEventDefinition
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.MusicValue
import com.pandulapeter.kubrikoCreator.actors.NameRole
import com.pandulapeter.kubrikoCreator.actors.NumberValue
import com.pandulapeter.kubrikoCreator.actors.PlaceValue
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.PropertyPlaceholders
import com.pandulapeter.kubrikoCreator.actors.SceneValue
import com.pandulapeter.kubrikoCreator.actors.SoundValue
import com.pandulapeter.kubrikoCreator.actors.TextValue
import com.pandulapeter.kubrikoCreator.actors.ToggleValue
import com.pandulapeter.kubrikoCreator.actors.ValueTransform
import com.pandulapeter.kubrikoCreator.actors.actorTypeReference
import com.pandulapeter.kubrikoCreator.actors.call
import com.pandulapeter.kubrikoCreator.actors.extentOf
import com.pandulapeter.kubrikoCreator.actors.fixedName
import com.pandulapeter.kubrikoCreator.actors.fixedPath
import com.pandulapeter.kubrikoCreator.actors.measuredActorTypes
import com.pandulapeter.kubrikoCreator.actors.propertyReference
import com.pandulapeter.kubrikoCreator.actors.seenActorTypes
import com.pandulapeter.kubrikoCreator.actors.stateCheckedActorTypes
import com.pandulapeter.kubrikoCreator.actors.withCondition
import com.pandulapeter.kubrikoCreator.actors.withFixedNumbersWithinLimits
import com.pandulapeter.kubrikoCreator.actors.withSensedTypeRenamed
import com.pandulapeter.kubrikoCreator.actors.withValues
import com.pandulapeter.kubrikoCreator.actors.without
import com.pandulapeter.kubrikoCreator.foundation.ColorHex

/**
 * What deleting something does to the types that use it ([ProjectReferences.typesAfterDeleting]):
 * - Blocks and Events that only mean something with it are removed (an Event left empty stays), as are texts shown only
 *   while a condition on it holds.
 * - Placeholders showing its Properties become plain text, and numbers reading them (or its custom Blocks' results) their
 *   starting values (or their kind's default), within what their fields take.
 * - An Actor type drawn as its sprite is drawn as its shape, and a state carrying an Actor of a deleted type carries none.
 *
 * Kotlin and Scenes are left to others.
 */
internal class ReferenceCleanup(
    private val types: List<BlockTypeDefinition>,
    private val relations: ProjectRelations,
) {

    fun typesAfter(usages: List<Usage>): List<BlockTypeDefinition> {
        val deleted = deletedBy(usages)
        val removals = removalsOf(usages)
        return types.mapNotNull { type ->
            val removal = removals[type.name] ?: return@mapNotNull null
            cleaned(type, removal, deleted).takeIf { it != type }
        }
    }

    fun customEventsAfter(usages: List<Usage>): List<CustomEventDefinition> {
        val deleted = deletedBy(usages)
        return relations.customEvents.mapNotNull { event ->
            event.copy(parameters = event.parameters.map { it.cleared(deleted) }).takeIf { it != event }
        }
    }

    /**
     * [usages] with the places of the Kotlin left to change moved to where the removed Blocks and Events before them
     * leave them.
     */
    fun usagesAfter(usages: List<Usage>): List<Usage> {
        val removals = removalsOf(usages)
        return usages.map { usage ->
            val place = (usage.place as? UsagePlace.InModel)?.place as? RelationPlace.Type
            val removal = place?.let { removals[it.name] }
            if (usage.effect != UsageEffect.KOTLIN_TO_CHANGE || place?.eventIndex == null || removal == null) return@map usage
            val eventIndex = place.eventIndex
            val moved = place.copy(
                eventIndex = eventIndex - removal.events.count { it < eventIndex },
                blockIndex = place.blockIndex?.let { blockIndex -> blockIndex - removal.blocks[eventIndex].orEmpty().count { it < blockIndex } },
            )
            usage.copy(place = UsagePlace.InModel(moved))
        }
    }

    /**
     * What deleting removes from each type, by its name: Events, Blocks by Event, the texts whose placeholders change,
     * and the texts shown only while a condition on it holds.
     */
    private fun removalsOf(usages: List<Usage>): Map<String, Removal> {
        val deleted = deletedBy(usages)
        val removals = HashMap<String, Removal>()
        usages.forEach { usage ->
            val place = (usage.place as? UsagePlace.InModel)?.place ?: return@forEach
            val removal = removals.getOrPut((place.owner as? RelationSubject.Type)?.name ?: return@forEach, ::Removal)
            when (place) {
                is RelationPlace.Type -> {
                    if (usage.effect == UsageEffect.SPRITE_CLEARED) removal.clearsSprite = true
                    if (usage.effect == UsageEffect.STARTING_VALUE_CLEARED) removal.clearsStartingValues = true
                    if (usage.effect == UsageEffect.CARRIED_ACTOR_DROPPED) removal.dropsCarriedActors = true
                    val eventIndex = place.eventIndex ?: return@forEach
                    val blockIndex = place.blockIndex
                    when (usage.effect) {
                        UsageEffect.EVENT_REMOVED -> removal.events += eventIndex
                        UsageEffect.BLOCK_REMOVED -> removal.blocks.getOrPut(eventIndex, ::HashSet) += checkNotNull(blockIndex)
                        UsageEffect.SECTION_REMOVED -> removal.removeSection(place.name, eventIndex, checkNotNull(blockIndex))
                        UsageEffect.CONDITION_DROPPED -> {
                            // What is left of the or with everything deleted, which one subject's usage can't know.
                            val block = types.first { it.name == place.name }.events[eventIndex].blocks[checkNotNull(blockIndex)] as ConditionBlock
                            val condition = relations.conditionWithout(block.condition, place.name, deleted.properties, deleted.types, deleted.customBlocks)
                                ?.let { left ->
                                    deleted.states.fold<RelationSubject.State, ConditionDefinition?>(left) { rest, state ->
                                        rest?.withoutState(state.name, place.name, relations.family.familyOf(state.owner).toSet())
                                    }
                                }
                            if (condition == null) removal.removeSection(place.name, eventIndex, blockIndex) else removal.conditions[eventIndex to blockIndex] = condition
                        }
                        UsageEffect.PLACEHOLDER_TO_TEXT, UsageEffect.VALUE_TO_FIXED, UsageEffect.SENSED_TYPE_UNCHOSEN, UsageEffect.PLACE_TYPE_UNCHOSEN, UsageEffect.SIGHT_BLOCKER_DROPPED, UsageEffect.NEW_ACTOR_VALUE_DROPPED, UsageEffect.ACTORS_REMOVED, UsageEffect.SCENE_VALUES_REMOVED, UsageEffect.STARTING_VALUE_CLEARED, UsageEffect.CARRIED_ACTOR_DROPPED, UsageEffect.SAVED_REFERENCE_CLEARED, UsageEffect.TEXT_REMOVED, UsageEffect.KOTLIN_TO_CHANGE, UsageEffect.PREVENTS_DELETING, UsageEffect.INHERITED_COPIED, UsageEffect.MENTION_TO_TEXT,
                        UsageEffect.SPRITE_CLEARED, UsageEffect.FONT_CLEARED, UsageEffect.MUSIC_CLEARED, UsageEffect.IMAGE_COPIED, UsageEffect.DELETED_WITH_FOLDER,
                        -> Unit
                    }
                }
                is RelationPlace.Text -> when (usage.effect) {
                    UsageEffect.PLACEHOLDER_TO_TEXT -> removal.texts += place.textIndex
                    UsageEffect.TEXT_REMOVED -> removal.removedTexts += place.textIndex
                    UsageEffect.FONT_CLEARED -> removal.clearedFonts += place.textIndex
                    UsageEffect.CONDITION_DROPPED -> {
                        val text = (types.first { it.name == place.manager } as ManagerTypeDefinition).texts[place.textIndex]
                        val condition = relations.conditionWithout(checkNotNull(text.shownWhen), place.manager, deleted.properties, deleted.types, deleted.customBlocks)
                        if (condition == null) removal.removedTexts += place.textIndex else removal.textConditions[place.textIndex] = condition
                    }
                    else -> Unit
                }
                is RelationPlace.KotlinUi, is RelationPlace.Scene, is RelationPlace.CustomEvent -> Unit
            }
        }
        return removals
    }

    private fun cleaned(type: BlockTypeDefinition, removal: Removal, deleted: Deleted): BlockTypeDefinition {
        fun isDeleted(placeholder: PropertyPlaceholders.Placeholder) =
            placeholder.manager in deleted.types || relations.propertyOf(type.name, placeholder.manager, placeholder.name) in deleted.properties
        val fixing = fixingDeletedValues(type.name, deleted, isOpaque = false)
        val fixingOpaque = fixingDeletedValues(type.name, deleted, isOpaque = true)
        val events = type.events.mapIndexedNotNull { eventIndex, event ->
            if (eventIndex in removal.events) return@mapIndexedNotNull null
            val removed = removal.blocks[eventIndex].orEmpty()
            event.copy(
                blocks = event.blocks.mapIndexedNotNull { blockIndex, block ->
                    when {
                        blockIndex in removed -> null
                        block is ConditionBlock && (eventIndex to blockIndex) in removal.conditions ->
                            block.withCondition(removal.conditions.getValue(eventIndex to blockIndex)).withValues(fixing).withFixedNumbersWithinLimits()
                        block is BlockDefinition.Log -> block.copy(message = PropertyPlaceholders.withPlaceholdersAsText(block.message, ::isDeleted))
                        else -> withoutDeletedNewActorValues(type.name, block, deleted).withValues(if (block.takesOnlyOpaqueColors) fixingOpaque else fixing).let { if (it == block) it else it.withFixedNumbersWithinLimits() }
                    }
                },
            )
        }
        val withEvents = type.withEvents(events).let { if (removal.clearsSprite && it is ActorTypeDefinition) it.withoutSprite() else it }.let { changed ->
            if (removal.dropsCarriedActors && changed is ActorTypeDefinition) changed.copy(carriedActors = changed.carriedActors.filter { it.actorType !in deleted.types }) else changed
        }.let { changed ->
            if (!removal.clearsStartingValues) {
                changed
            } else {
                changed.withProperties(changed.properties.map { it.cleared(deleted) })
                    .let { it.withEvents(it.events.map { event -> event.copy(parameters = event.parameters.map { parameter -> parameter.cleared(deleted) }) }) }
            }
        }
        return if (withEvents is ManagerTypeDefinition && withEvents.texts.isNotEmpty()) {
            withEvents.copy(
                texts = withEvents.texts.mapIndexedNotNull { index, text ->
                    if (index in removal.removedTexts) return@mapIndexedNotNull null
                    text.copy(
                        text = if (index in removal.texts) PropertyPlaceholders.withPlaceholdersAsText(text.text, ::isDeleted) else text.text,
                        shownWhen = (removal.textConditions[index] ?: text.shownWhen)?.withValues(fixing),
                        fontFile = text.fontFile.takeIf { index !in removal.clearedFonts },
                    )
                },
            )
        } else {
            withEvents
        }
    }

    /**
     * [block] of the type [typeName], giving the Actor it adds, if it adds one, no value for a Property that is deleted.
     */
    private fun withoutDeletedNewActorValues(typeName: String, block: BlockDefinition, deleted: Deleted): BlockDefinition {
        val actorType = (block as? BlockDefinition.AddActor)?.actorType?.fixedName ?: return block
        return block.copy(arguments = block.arguments.filter { relations.propertyOf(typeName, actorType, it.parameter) !in deleted.properties })
    }

    /**
     * Turns every value of a type [typeName] that reads a Property that is deleted (or one of a Manager type that is)
     * into that Property's starting value, or its kind's default when no type declares it; a color into an opaque one when
     * [isOpaque], for the Blocks taking only those.
     */
    private fun fixingDeletedValues(typeName: String, deleted: Deleted, isOpaque: Boolean) = object : ValueTransform {
        fun definitionRead(manager: String?, property: String) = deletedPropertyRead(typeName, manager, property, deleted)

        fun isDeletedCall(call: CallsCustomBlock) = call.manager in deleted.types || relations.customBlockOf(typeName, call.call) in deleted.customBlocks

        override fun number(value: NumberValue) = when {
            value is NumberValue.Result && isDeletedCall(value) -> NumberValue.Fixed(0f)
            value is NumberValue.TimeInState && value.actorType in deleted.types -> NumberValue.Fixed(0f)
            value is NumberValue.Sensing && value.sensedType in deleted.types -> value.withSensedTypeRenamed(checkNotNull(value.sensedType), "")
            else -> value.propertyReference?.let { definitionRead(it.manager, it.name) }?.let { NumberValue.Fixed(startingNumberOf(value, it.definition)) } ?: value
        }

        override fun place(value: PlaceValue) = if (value is PlaceValue.Nearest && value.actorType in deleted.types) value.copy(actorType = "") else value

        override fun condition(condition: ConditionDefinition) =
            if (condition is ConditionDefinition.CanSee && condition.blockedBy.any { it in deleted.types }) condition.copy(blockedBy = condition.blockedBy.filter { it !in deleted.types }) else condition

        override fun color(value: ColorValue) = (value as? ColorValue.Property)?.let { definitionRead(it.manager, it.property) }
            ?.let { (it.definition as? PropertyDefinition.Color)?.initialValue ?: PropertyDefinition.Color(value.property).initialValue }
            ?.let { ColorValue.Fixed(if (isOpaque) ColorHex.opaque(it) else it) } ?: value

        override fun actorType(value: ActorTypeValue, role: NameRole) = if (value.fixedName in deleted.types) {
            ActorTypeValue.Fixed("")
        } else {
            (value as? ActorTypeValue.Property)?.let { definitionRead(it.manager, it.property) }
                ?.let { ActorTypeValue.Fixed((it.definition as? PropertyDefinition.ActorType)?.initialValue.orEmpty()) } ?: value
        }

        override fun text(value: TextValue) = when {
            value is TextValue.Result && isDeletedCall(value) -> TextValue.Fixed("")
            else -> value.propertyReference?.let { definitionRead(it.manager, it.name) }?.let { TextValue.Fixed(startingTextOf(value, it.definition)) } ?: value
        }

        override fun toggle(value: ToggleValue) = (value as? ToggleValue.Property)?.let { definitionRead(it.manager, it.property) }
            ?.let { ToggleValue.Fixed((it.definition as? PropertyDefinition.Toggle)?.initialValue ?: false) } ?: value

        override fun sound(value: SoundValue, role: NameRole) = if (value.fixedPath in deleted.files) {
            SoundValue.Fixed("")
        } else {
            (value as? SoundValue.Property)?.let { definitionRead(it.manager, it.property) }
                ?.let { SoundValue.Fixed((it.definition as? PropertyDefinition.Sound)?.initialValue.orEmpty()) } ?: value
        }

        override fun scene(value: SceneValue, role: NameRole) = if (value.fixedName in deleted.scenes) SceneValue.Fixed("") else value

        override fun music(value: MusicValue, role: NameRole) = if (value.fixedPath in deleted.files) {
            MusicValue.Fixed("")
        } else {
            (value as? MusicValue.Property)?.let { definitionRead(it.manager, it.property) }
                ?.let { MusicValue.Fixed((it.definition as? PropertyDefinition.Music)?.initialValue.orEmpty()) } ?: value
        }
    }

    /**
     * What [value] reads of [property], a deleted one, while it is what it starts as; a list's item only at a fixed position.
     */
    private fun startingNumberOf(value: NumberValue, property: PropertyDefinition?): Float = when (property) {
        is PropertyDefinition.Number -> property.initialValue
        is PropertyDefinition.NumberList -> if (value is NumberValue.Item) value.position.itemOf(property.initialValue) ?: 0f else property.initialValue.size.toFloat()
        is PropertyDefinition.TextList -> property.initialValue.size.toFloat()
        else -> 0f
    }

    private fun startingTextOf(value: TextValue, property: PropertyDefinition?): String = when (property) {
        is PropertyDefinition.Text -> property.initialValue
        is PropertyDefinition.TextList -> (value as? TextValue.Item)?.position?.itemOf(property.initialValue).orEmpty()
        else -> ""
    }

    private fun <T> NumberValue.itemOf(items: List<T>): T? = (this as? NumberValue.Fixed)?.let { items.getOrNull(it.value.toInt()) }

    private fun PropertyDefinition.cleared(deleted: Deleted) = when {
        this is PropertyDefinition.ActorType && initialValue in deleted.types -> copy(initialValue = "")
        this is PropertyDefinition.Scene && initialValue in deleted.scenes -> copy(initialValue = "")
        this is PropertyDefinition.AudioFile && initialValue in deleted.files -> withInitialValue("")
        else -> this
    }

    /**
     * The Property [name] of [manager] (the type's own one, if null) that [typeName] reads, if it, or that Manager type,
     * is deleted.
     */
    private fun deletedPropertyRead(typeName: String, manager: String?, name: String, deleted: Deleted): DeletedProperty? {
        val property = relations.propertyOf(typeName, manager, name)
        if (property !in deleted.properties && manager !in deleted.types) return null
        return DeletedProperty(types.firstOrNull { it.name == property.owner }?.properties?.firstOrNull { it.name == property.name })
    }

    /**
     * @param definition The deleted Property, or null when no type declares it (one named but never made).
     */
    private class DeletedProperty(val definition: PropertyDefinition?)

    /**
     * Whether [this] Block's colors are opaque, the opacity Blocks setting how see-through the Actor is.
     */
    private val BlockDefinition.takesOnlyOpaqueColors get() = this is BlockDefinition.SetColor || this is BlockDefinition.Animate

    private class Deleted(
        val properties: Set<RelationSubject.Property>,
        val types: Set<String>,
        val files: Set<String>,
        val customBlocks: Set<RelationSubject.CustomBlock>,
        val scenes: Set<String>,
        val states: Set<RelationSubject.State>,
    )

    private fun deletedBy(usages: List<Usage>) = Deleted(
        properties = usages.mapNotNullTo(HashSet()) { it.subject as? RelationSubject.Property },
        types = usages.mapNotNullTo(HashSet()) { (it.subject as? RelationSubject.Type)?.name },
        files = usages.mapNotNullTo(HashSet()) { (it.subject as? RelationSubject.Resource)?.path },
        customBlocks = usages.mapNotNullTo(HashSet()) { it.subject as? RelationSubject.CustomBlock },
        scenes = usages.mapNotNullTo(HashSet()) { (it.subject as? RelationSubject.Scene)?.name },
        states = usages.mapNotNullTo(HashSet()) { it.subject as? RelationSubject.State },
    )

    private fun Removal.removeSection(typeName: String, eventIndex: Int, blockIndex: Int) {
        val blocks = types.first { it.name == typeName }.events[eventIndex].blocks
        this.blocks.getOrPut(eventIndex, ::HashSet) += extentOf(blocks, blockIndex)
    }

    private class Removal {
        val events = HashSet<Int>()
        val blocks = HashMap<Int, MutableSet<Int>>()

        /**
         * The conditions of if Blocks, by Event and Block, that lose what deleting drops from them.
         */
        val conditions = HashMap<Pair<Int, Int>, ConditionDefinition>()
        val texts = HashSet<Int>()
        val removedTexts = HashSet<Int>()

        /**
         * The texts whose font file is deleted, which are drawn in their family instead.
         */
        val clearedFonts = HashSet<Int>()
        val textConditions = HashMap<Int, ConditionDefinition>()
        var clearsSprite = false
        var clearsStartingValues = false
        var dropsCarriedActors = false
    }
}

/**
 * [condition] of the type [typeName] without the conditions that check what is deleted ([ConditionDefinition.without]): a
 * Property of [properties] or of a Manager type of [types], the count of, the distance to, the sight of, or the state of an Actor type of [types],
 * or the result of a custom Block of [customBlocks] (or of a Manager type of [types]).
 */
internal fun ProjectRelations.conditionWithout(
    condition: ConditionDefinition,
    typeName: String,
    properties: Set<RelationSubject.Property>,
    types: Set<String>,
    customBlocks: Set<RelationSubject.CustomBlock>,
) = condition.without { part ->
    val reference = part.propertyReference
    (reference != null && (reference.manager in types || propertyOf(typeName, reference.manager, reference.name) in properties)) || part.actorTypeReference in types ||
        part.measuredActorTypes.any { it in types } || part.seenActorTypes.any { it in types } || part.stateCheckedActorTypes.any { it in types } ||
        (part is ConditionDefinition.Result && (part.manager in types || customBlockOf(typeName, part.call) in customBlocks))
}
