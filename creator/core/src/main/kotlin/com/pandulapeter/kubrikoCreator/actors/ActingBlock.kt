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

import kotlinx.serialization.Serializable

/**
 * A Block that moves or draws an Actor: the one whose Block it is, or the other Actor ([BlockScope.otherActor]) where there is one,
 * which is all a Manager type can have it for.
 */
@Serializable
public sealed interface ActingBlock : BlockDefinition {

    /**
     * Whether it acts on the other Actor. The AI reads what this means once for every Block (`get_block_catalog`).
     */
    public val onOther: Boolean
}

/**
 * Whether [this] Block works only where there is another Actor, as every Block of its kind does or because it acts on it.
 */
public val BlockDefinition.needsOther: Boolean get() = BlockKind.of(this).needsOther || (this is ActingBlock && onOther)

/**
 * Whether an Event of [eventType] of a type of [kind] can have [this] Block ([BlockKind.isAvailableIn]), acting on the Actor it
 * says it does.
 */
public fun BlockDefinition.isAvailableIn(eventType: EventType, kind: BlockTypeKind, hasOther: Boolean): Boolean = when {
    this !is ActingBlock -> BlockKind.of(this).isAvailableIn(eventType, kind, hasOther)
    onOther -> hasOther
    else -> kind == BlockTypeKind.ACTOR
}

/**
 * [this] Block acting on the other Actor, or on the one whose Block it is.
 */
public fun ActingBlock.acting(onOther: Boolean): ActingBlock = when (this) {
    is BlockDefinition.SetVelocity -> copy(onOther = onOther)
    is BlockDefinition.AddToVelocity -> copy(onOther = onOther)
    is BlockDefinition.MoveInDirection -> copy(onOther = onOther)
    is BlockDefinition.Stop -> copy(onOther = onOther)
    is BlockDefinition.JumpTo -> copy(onOther = onOther)
    is BlockDefinition.SetColor -> copy(onOther = onOther)
    is BlockDefinition.SetOpacity -> copy(onOther = onOther)
    is BlockDefinition.ChangeOpacity -> copy(onOther = onOther)
    is BlockDefinition.SetSize -> copy(onOther = onOther)
    is BlockDefinition.SetScale -> copy(onOther = onOther)
    is BlockDefinition.ChangeScale -> copy(onOther = onOther)
}
