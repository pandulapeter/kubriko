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
 * What makes an Event happen: its type and the one detail that type has. Two Events with the same trigger run at the
 * same moment, and a child's replaces its parent's. Not an identity: a type may have several Events with one trigger,
 * which run in order. A custom Block's trigger is its name, so a child's custom Block of that name replaces its parent's,
 * and a custom Event's receiving Event's is the custom Event's name. The state an Event is limited to is part of it, so
 * Events that differ only in theirs never replace each other, and so is the group of rules of a Decide the state Event
 * and the name of a routine, a conversation, or a beat.
 */
public data class EventTrigger(
    val type: EventType,
    val key: KeyChoice?,
    val otherActorType: String?,
    val timer: String?,
    val customBlock: String?,
    val customEvent: String? = null,
    val state: String? = null,
    val group: String? = null,
    val routine: String? = null,
    val conversation: String? = null,
    val beat: String? = null,
)
