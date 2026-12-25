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
 * [this] type with every name it uses, in what it declares and carries, its Events, their Blocks, and its texts, replaced by
 * what [transform] makes of it; its own name, and a parent that is a Kotlin class, stay as they are. Kotlin code names
 * things too, which this doesn't reach ([KotlinIdentifiers]).
 */
public fun BlockTypeDefinition.withNames(transform: NameTransform): BlockTypeDefinition = withProperties(properties.map { it.withDeclaredNames(transform) })
    .withEvents(events.map { it.withNames(transform) })
    .let { type ->
        when (type) {
            is ActorTypeDefinition -> type.copy(
                parent = type.parentType?.let { transform.name(NamedKind.TYPE, it, NameRole.IS_PARENT) } ?: type.parent,
                sprite = type.sprite?.let { transform.name(NamedKind.SPRITE, it, NameRole.DRAWN_AS) },
                states = type.states.map { transform.name(NamedKind.STATE, it, NameRole.DECLARES) },
                carriedActors = type.carriedActors.map {
                    it.copy(state = transform.name(NamedKind.STATE, it.state, NameRole.CARRIES), actorType = transform.name(NamedKind.TYPE, it.actorType, NameRole.IS_CARRIED))
                },
            )
            is ManagerTypeDefinition -> type.copy(
                texts = type.texts.map { it.withNames(transform) },
            )
        }
    }

/**
 * Every name [this] type uses, in the order [withNames] reaches them.
 */
public val BlockTypeDefinition.nameUses: List<NameUse>
    get() = collectingNames { withNames(it) }

/**
 * [this] Event with what it is about, what it declares, and every name its Blocks use replaced by what [transform] makes of
 * it.
 */
public fun EventDefinition.withNames(transform: NameTransform): EventDefinition = copy(
    otherActorType = when (type) {
        EventType.CONVERSATION -> otherActorType?.let { transform.name(NamedKind.TYPE, it, NameRole.HELD_WITH) }?.ifEmpty { null }
        EventType.CUSTOM_BLOCK -> otherActorType?.let { transform.name(NamedKind.TYPE, it, NameRole.TAKES) }?.ifEmpty { null }
        else -> otherActorType?.let { transform.name(NameUse(NamedKind.TYPE, it, NameRole.TRIGGERS, isUsed = type.takesActorType)) }
    },
    timer = if (trigger.timer == null) timer else timer?.let { transform.name(NamedKind.TIMER, it, NameRole.TRIGGERS) },
    state = if (trigger.state == null) state else state?.let { transform.name(NamedKind.STATE, it, NameRole.TRIGGERS) },
    routine = if (type == EventType.ROUTINE) routine?.let { transform.name(NamedKind.ROUTINE, it, NameRole.DECLARES) } else routine,
    name = when {
        type.isCustomBlock -> name?.let { transform.name(NamedKind.CUSTOM_BLOCK, it, NameRole.DECLARES) }
        type == EventType.BEAT -> name?.let { transform.name(NamedKind.BEAT, it, NameRole.DECLARES) }
        type == EventType.CONVERSATION -> name?.let { transform.name(NamedKind.CONVERSATION, it, NameRole.DECLARES) }
        else -> name
    },
    journal = journal?.let(transform::placeholdersOf),
    page = page?.let { transform.name(NamedKind.PAGE, it, NameRole.DESCRIBED_ON) }?.ifEmpty { null },
    startingFacts = startingFacts?.map { it.withName(transform.name(NamedKind.PROPERTY, it.name, NameRole.HAS_VALUE_FOR)).withStartingName(transform) }?.filter { it.name.isNotEmpty() },
    startingScene = startingScene?.let { transform.name(NamedKind.SCENE, it, NameRole.PLAYED_IN) }?.ifEmpty { null },
    customEvent = if (type.isCustomEvent) customEvent?.let { transform.name(NamedKind.CUSTOM_EVENT, it, NameRole.TRIGGERS) } else customEvent,
    parameters = parameters.map { it.withStartingName(transform) },
    locals = locals.map { it.withStartingName(transform) },
).withBlocksChanged { it.withNames(transform) }

/**
 * Every name [this] Event uses, in what it is about, what it declares, and its Blocks.
 */
public val EventDefinition.nameUses: List<NameUse>
    get() = collectingNames { withNames(it) }

/**
 * [this] text with the Properties it shows, what its condition uses, and its font file replaced by what [transform] makes of
 * them.
 */
private fun ScreenTextDefinition.withNames(transform: NameTransform): ScreenTextDefinition = copy(
    text = transform.placeholdersOf(text),
    shownWhen = shownWhen?.withNames(transform),
    fontFile = fontFile?.let { transform.name(NamedKind.FONT, it, NameRole.WRITES_IN) },
)

/**
 * Every name [this] text uses, in its words, its condition, and its font file.
 */
public val ScreenTextDefinition.nameUses: List<NameUse>
    get() = collectingNames { withNames(it) }

/**
 * [this] custom Event with what its parameters start as replaced by what [transform] makes of it; its own name stays as it is.
 */
public fun CustomEventDefinition.withNames(transform: NameTransform): CustomEventDefinition = copy(parameters = parameters.map { it.withStartingName(transform) })

/**
 * Every name [this] custom Event's parameters start as.
 */
public val CustomEventDefinition.nameUses: List<NameUse>
    get() = collectingNames { withNames(it) }

/**
 * [this] member of the cast with its Actor type, the Properties it has values for, what those are, and its portrait replaced by
 * what [transform] makes of them; its own name stays as it is.
 */
public fun CastMemberDefinition.withNames(transform: NameTransform): CastMemberDefinition = copy(
    actorType = transform.name(NamedKind.TYPE, actorType, NameRole.IS_CAST_AS),
    portrait = portrait?.let { transform.name(NamedKind.SPRITE, it, NameRole.SHOWN_AS) }?.ifEmpty { null },
    values = values.map { it.withName(transform.name(NameUse(NamedKind.PROPERTY, it.name, NameRole.HAS_VALUE_FOR, owner = actorType))).withStartingName(transform) }.filter { it.name.isNotEmpty() },
)

/**
 * Every name [this] member of the cast uses.
 */
public val CastMemberDefinition.nameUses: List<NameUse>
    get() = collectingNames { withNames(it) }

/**
 * [this] Property with its name, and what it starts as, replaced by what [transform] makes of them.
 */
private fun PropertyDefinition.withDeclaredNames(transform: NameTransform): PropertyDefinition =
    withName(transform.name(NamedKind.PROPERTY, name, NameRole.DECLARES)).withStartingName(transform)

private fun PropertyDefinition.withStartingName(transform: NameTransform): PropertyDefinition = when (this) {
    is PropertyDefinition.ActorType -> copy(initialValue = transform.name(NamedKind.TYPE, initialValue, NameRole.IS_STARTING_VALUE))
    is PropertyDefinition.Scene -> copy(initialValue = transform.name(NamedKind.SCENE, initialValue, NameRole.IS_STARTING_VALUE))
    is PropertyDefinition.AudioFile -> withInitialValue(transform.name(if (this is PropertyDefinition.Sound) NamedKind.SOUND else NamedKind.MUSIC, initialValue, NameRole.IS_STARTING_VALUE))
    else -> this
}
