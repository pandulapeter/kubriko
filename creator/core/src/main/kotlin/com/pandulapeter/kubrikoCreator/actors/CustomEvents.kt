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
 * The project's own custom Events ([CustomEventDefinition]), kept one file each in [FOLDER], and what refers to them: the
 * Send Blocks that send one and the customEvent Events that receive one.
 */
public object CustomEvents {

    /**
     * The folder under `.kubriko` that keeps them, one file each, named after it.
     */
    public const val FOLDER: String = "events"

    /**
     * What the editor and the commands call the place the custom Events are edited in, as a type's are in its editor: no
     * type can have it, since a type's name starts with an uppercase letter.
     */
    public const val EDITOR_NAME: String = "events"

    /**
     * The names of the custom Events [type]'s own Events receive, without one left unchosen.
     */
    public fun receivedBy(type: BlockTypeDefinition): Set<String> = type.events.mapNotNullTo(LinkedHashSet()) { it.trigger.customEvent }

    /**
     * The types among [types] with an Event receiving the custom Event [name].
     */
    public fun receiversOf(name: String, types: List<BlockTypeDefinition>): List<BlockTypeDefinition> = types.filter { name in receivedBy(it) }

    /**
     * Every Send Block among [blocks] (a Block list holds no others inside it).
     */
    public fun sendsIn(blocks: List<BlockDefinition>): List<BlockDefinition.SendEvent> = blocks.filterIsInstance<BlockDefinition.SendEvent>()

    /**
     * The types among [types] with a Send Block of the custom Event [name].
     */
    public fun sendersOf(name: String, types: List<BlockTypeDefinition>): List<BlockTypeDefinition> =
        types.filter { type -> type.events.any { event -> sendsIn(event.blocks).any { it.event == name } } }
}
