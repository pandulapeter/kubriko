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
 * [this] Block with every name it uses, its own and those in its condition and its values, replaced by what [transform]
 * makes of it, an empty one leaving the place naming nothing. Kotlin Blocks name things in code, which this doesn't reach ([KotlinIdentifiers]).
 */
public fun BlockDefinition.withNames(transform: NameTransform): BlockDefinition = withOwnNames(transform).withValues(NamesOfValues(transform))

/**
 * [this] condition with every name it, those it combines, and their values use replaced by what [transform] makes of it.
 */
public fun ConditionDefinition.withNames(transform: NameTransform): ConditionDefinition = withValues(NamesOfValues(transform))

/**
 * Every name [this] Block uses, its own first, then those in its condition and its values.
 */
public val BlockDefinition.nameUses: List<NameUse>
    get() = collectingNames { withNames(it) }

/**
 * Every name [this] condition, those it combines, and their values use.
 */
public val ConditionDefinition.nameUses: List<NameUse>
    get() = collectingNames { withNames(it) }

internal inline fun collectingNames(read: (NameTransform) -> Unit): List<NameUse> = buildList {
    read { use -> use.name.also { if (use.isUsed) add(use) } }
}

/**
 * The names the fields of [this] Block itself hold; those of its condition and values are [NamesOfValues]'s.
 */
private fun BlockDefinition.withOwnNames(transform: NameTransform): BlockDefinition = when (this) {
    is PropertyBlock -> propertyReference?.let { changing(transform.ownerOf(it.manager, it.name, NameRole.CHANGES), transform.propertyOf(it.manager, it.name, NameRole.CHANGES)) } ?: this
    is TimerBlock -> withTimer(transform.name(NamedKind.TIMER, timer, NameRole.CONTROLS))
    is RoutineBlock -> withRoutine(transform.name(NamedKind.ROUTINE, routine, NameRole.CONTROLS))
    is BlockDefinition.SwitchState -> copy(state = transform.name(NamedKind.STATE, state, NameRole.SWITCHES_TO))
    is BlockDefinition.WithActors -> copy(actorType = transform.name(NamedKind.TYPE, actorType, NameRole.RUNS_FOR))
    is BlockDefinition.AddActor -> actorType.fixedName?.ifEmpty { null }?.let { type ->
        copy(arguments = arguments.map { it.withParameter(transform.propertyOf(type, it.parameter, NameRole.GIVES)) })
    } ?: this
    is BlockDefinition.SendEvent -> {
        val sent = NameUse(NamedKind.CUSTOM_EVENT, event, NameRole.SENDS)
        copy(
            event = transform.name(sent),
            actorType = actorType?.let { transform.name(NameUse(NamedKind.TYPE, it, NameRole.SENDS_TO, isUsed = to == EventReceivers.ACTORS_OF_TYPE)) },
            arguments = arguments.map { it.withParameter(transform.name(NameUse(NamedKind.PARAMETER, it.parameter, NameRole.GIVES, of = sent))) },
        )
    }
    is BlockDefinition.CallBlock -> transform.callOf(call, NameRole.CALLS).let { copy(block = it.block, manager = it.manager, arguments = it.arguments) }
    is ConversationBlock.Say -> copy(speaker = (speaker as? Speaker.Member)?.let { Speaker.Member(transform.name(NamedKind.TYPE, it.name, NameRole.SAYS)) } ?: speaker, text = transform.placeholdersOf(text))
    is StoryBlock.GoToBeat -> copy(beat = transform.name(NamedKind.BEAT, beat, NameRole.GOES_ON_WITH))
    is TimeBlock.WaitForEvent -> copy(event = transform.name(NamedKind.CUSTOM_EVENT, event, NameRole.WAITS_FOR))
    is TemplateBlock -> withTemplate(transform.placeholdersOf(template))
    is ConversationBlock.StartConversation -> copy(conversation = transform.name(NamedKind.CONVERSATION, conversation, NameRole.STARTS))
    is SavingBlock, is ConditionBlock, is ActingBlock, is MovingBlock, is TimeBlock, is CameraBlock, is OfferInteraction, is NoteBlock, is BlockDefinition.MoveWithKeys, BlockDefinition.RunParentEvent, BlockDefinition.BounceOffEdge,
    BlockDefinition.RemoveSelf, BlockDefinition.BounceOffOther, BlockDefinition.RemoveOther, is BlockDefinition.MoveTowardsNearest, is BlockDefinition.MoveTowardsOther, is BlockDefinition.GoToScene,
    BlockDefinition.RestartScene, is BlockDefinition.PauseGame, is BlockDefinition.PlaySound, is BlockDefinition.PlayMusic, BlockDefinition.StopMusic, is BlockDefinition.SetFrame, is BlockDefinition.SetAnimation,
    is BlockDefinition.Animate, BlockDefinition.Else, is BlockDefinition.Repeat, BlockDefinition.End, is BlockDefinition.ResultNumber, is BlockDefinition.ResultText, is BlockDefinition.ResultToggle, is BlockDefinition.Kotlin,
    StoryBlock.EndStory, is ConversationBlock.Section, is ConversationBlock.GoToSection, ConversationBlock.EndConversation, ConversationBlock.AdvanceConversation, is ConversationBlock.HighlightChoice,
    -> this
}

/**
 * The names the values and conditions [withValues] reaches use.
 */
private class NamesOfValues(private val transform: NameTransform) : ValueTransform {

    override fun number(value: NumberValue, role: NumberRole): NumberValue = when {
        value is NumberValue.TimeInState -> value.copy(actorType = value.actorType?.let { transform.name(NamedKind.TYPE, it, NameRole.READS_TIME_IN_STATE_OF) })
        value is NumberValue.Sensing -> value.sensedType?.let { value.withSensedTypeRenamed(it, transform.name(NamedKind.TYPE, it, NameRole.SENSES)) } ?: value
        else -> value.propertyReference?.let { value.withPropertyReference(ownerRead(it.name, it.manager), valueRead(it.name, it.manager)) } ?: value
    }

    override fun text(value: TextValue): TextValue = value.propertyReference?.let { value.withPropertyReference(ownerRead(it.name, it.manager), valueRead(it.name, it.manager)) } ?: value

    override fun color(value: ColorValue): ColorValue = if (value is ColorValue.Property) value.copy(property = valueRead(value.property, value.manager), manager = ownerRead(value.property, value.manager)) else value

    override fun toggle(value: ToggleValue): ToggleValue = if (value is ToggleValue.Property) value.copy(property = valueRead(value.property, value.manager), manager = ownerRead(value.property, value.manager)) else value

    override fun key(value: KeyValue): KeyValue = if (value is KeyValue.Property) value.copy(property = valueRead(value.property, value.manager), manager = ownerRead(value.property, value.manager)) else value

    override fun actorType(value: ActorTypeValue, role: NameRole): ActorTypeValue = when (value) {
        is ActorTypeValue.Fixed -> ActorTypeValue.Fixed(transform.name(NamedKind.TYPE, value.name, role))
        is ActorTypeValue.Property -> value.copy(property = valueRead(value.property, value.manager), manager = ownerRead(value.property, value.manager))
        else -> value
    }

    override fun sound(value: SoundValue, role: NameRole): SoundValue = when {
        value is SoundValue.Property -> value.copy(property = valueRead(value.property, value.manager), manager = ownerRead(value.property, value.manager))
        else -> value.fixedPath?.let { SoundValue.Fixed(transform.name(NamedKind.SOUND, it, role)) } ?: value
    }

    override fun music(value: MusicValue, role: NameRole): MusicValue = when {
        value is MusicValue.Property -> value.copy(property = valueRead(value.property, value.manager), manager = ownerRead(value.property, value.manager))
        else -> value.fixedPath?.let { MusicValue.Fixed(transform.name(NamedKind.MUSIC, it, role)) } ?: value
    }

    override fun scene(value: SceneValue, role: NameRole): SceneValue = when {
        value is SceneValue.Property -> value.copy(property = valueRead(value.property, value.manager), manager = ownerRead(value.property, value.manager))
        else -> value.fixedName?.let { SceneValue.Fixed(transform.name(NamedKind.SCENE, it, role)) } ?: value
    }

    override fun place(value: PlaceValue): PlaceValue = if (value is PlaceValue.Nearest) value.copy(actorType = transform.name(NamedKind.TYPE, value.actorType, NameRole.HEADS_FOR)) else value

    override fun call(call: CustomBlockCall, result: CustomBlockResult?): CustomBlockCall = transform.callOf(call, if (result == CustomBlockResult.TOGGLE) NameRole.CHECKS_RESULT else NameRole.READS_RESULT)

    override fun condition(condition: ConditionDefinition): ConditionDefinition = when (condition) {
        is ConditionDefinition.ActorCount -> condition.copy(actorType = transform.name(NamedKind.TYPE, condition.actorType, NameRole.COUNTS))
        is ConditionDefinition.CanSee -> condition.copy(
            actorType = transform.name(NamedKind.TYPE, condition.actorType, NameRole.LOOKS_FOR),
            blockedBy = condition.blockedBy.mapNotNull { type -> transform.name(NamedKind.TYPE, type, NameRole.LOOKS_PAST).takeIf { it.isNotEmpty() || type.isEmpty() } },
        )
        is ConditionDefinition.InState -> condition.copy(
            state = transform.name(NameUse(NamedKind.STATE, condition.state, NameRole.CHECKS_STATE, owner = condition.actorType)),
            actorType = condition.actorType?.let { transform.name(NamedKind.TYPE, it, NameRole.CHECKS_STATE) },
        )
        is ConditionDefinition.Conversation -> condition.copy(conversation = condition.conversation?.let { transform.name(NamedKind.CONVERSATION, it, NameRole.CHECKS_CONVERSATION) })
        is ConditionDefinition.Beat -> condition.copy(beat = transform.name(NamedKind.BEAT, condition.beat, NameRole.CHECKS_BEAT))
        is ConditionDefinition.CastMember -> condition.copy(member = transform.name(NamedKind.TYPE, condition.member, NameRole.CHECKS_MEMBER))
        is ConditionDefinition.Number, is ConditionDefinition.Text, is ConditionDefinition.Toggle, is ConditionDefinition.NumberList, is ConditionDefinition.TextList, is ConditionDefinition.ListCount ->
            condition.propertyReference?.let { condition.withPropertyReference(transform.ownerOf(it.manager, it.name, NameRole.CHECKS), transform.propertyOf(it.manager, it.name, NameRole.CHECKS)) } ?: condition
        is ConditionDefinition.KeyHeld, is ConditionDefinition.Velocity, is ConditionDefinition.Distance, is ConditionDefinition.Compare, is ConditionDefinition.Chance, is ConditionDefinition.Paused,
        is ConditionDefinition.LostActor, is ConditionDefinition.Combined, is ConditionDefinition.Result, is ConditionDefinition.SavedGame,
        -> condition
    }

    private fun ownerRead(property: String, manager: String?) = transform.ownerOf(manager, property, NameRole.READS_VALUE)

    private fun valueRead(property: String, manager: String?) = transform.propertyOf(manager, property, NameRole.READS_VALUE)
}

/**
 * [name] as [NameTransform.nameOf] has it, or as it is while it is empty and so names nothing.
 */
internal fun NameTransform.name(kind: NamedKind, name: String, role: NameRole): String = name(NameUse(kind, name, role))

internal fun NameTransform.name(use: NameUse): String = if (use.name.isEmpty()) use.name else nameOf(use)

/**
 * [type], whose Property called [property] (or none yet) a place uses for [role].
 */
private fun NameTransform.ownerOf(type: String?, property: String, role: NameRole): String? =
    type?.let { name(NameUse(NamedKind.TYPE, it, role, of = NameUse(NamedKind.PROPERTY, property, role, owner = it))) }

private fun NameTransform.propertyOf(owner: String?, name: String, role: NameRole) = name(NameUse(NamedKind.PROPERTY, name, role, owner = owner))

/**
 * [call] calling, on what, and giving a value to what this makes of each.
 */
private fun NameTransform.callOf(call: CustomBlockCall, role: NameRole): CustomBlockCall {
    val called = NameUse(NamedKind.CUSTOM_BLOCK, call.block, role, owner = call.manager)
    return CustomBlockCall(
        block = name(called),
        manager = call.manager?.let { name(NameUse(NamedKind.TYPE, it, role, of = called)) },
        arguments = call.arguments.map { it.withParameter(name(NameUse(NamedKind.PARAMETER, it.parameter, NameRole.GIVES, of = called))) },
    )
}

/**
 * [text] with the Properties its placeholders show, and the types they are of, named as this has them.
 */
internal fun NameTransform.placeholdersOf(text: String): String = PropertyPlaceholders.replace(text) { placeholder ->
    placeholder.copy(manager = ownerOf(placeholder.manager, placeholder.name, NameRole.SHOWS), name = propertyOf(placeholder.manager, placeholder.name, NameRole.SHOWS))
}
