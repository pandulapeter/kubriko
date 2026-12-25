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
     * Whether a Send in an Event of [eventType] of a type of [kind] sends for the next frame rather than at once: an
     * Actor's added Event runs on Kubriko's own thread, while the game's frame may be running. Every other Event runs on
     * the frame's thread, since generated games tick from Compose's frames, where key and pointer events arrive too.
     */
    public fun isSentNextFrame(eventType: EventType, kind: BlockTypeKind): Boolean = eventType == EventType.ADDED_TO_SCENE && kind == BlockTypeKind.ACTOR

    /**
     * The folder under `.kubriko` that keeps them, one file each, named after it.
     */
    public const val FOLDER: String = "events"

    /**
     * The names of the custom Events [type]'s own Events receive or its Blocks wait for, without one left unchosen.
     */
    public fun receivedBy(type: BlockTypeDefinition): Set<String> = type.events.mapNotNullTo(LinkedHashSet()) { it.trigger.customEvent } +
        type.events.flatMap { it.blocks }.filterIsInstance<TimeBlock.WaitForEvent>().mapNotNull { block -> block.event.ifEmpty { null } }

    /**
     * The types among [types] with an Event receiving the custom Event [name].
     */
    public fun receiversOf(name: String, types: List<BlockTypeDefinition>): List<BlockTypeDefinition> = types.filter { name in receivedBy(it) }

    /**
     * Every Send Block among [blocks] (a Block list holds no others inside it).
     */
    public fun sendsIn(blocks: List<BlockDefinition>): List<BlockDefinition.SendEvent> = blocks.filterIsInstance<BlockDefinition.SendEvent>()

    /**
     * The types among [types] with a Send Block of the custom Event [name], or with Kotlin sending it ([isSentIn]).
     */
    public fun sendersOf(name: String, types: List<BlockTypeDefinition>): List<BlockTypeDefinition> =
        types.filter { type -> type.events.any { event -> sendsIn(event.blocks).any { it.event == name } } || kotlinOf(type).any { isSentIn(it, name) } }

    /**
     * Whether the Kotlin [code] names one of the generated functions sending the custom Event [name], outside its comments
     * and strings.
     */
    public fun isSentIn(code: String, name: String): Boolean {
        val functions = listOf(CustomEventNaming.senderOf(name), CustomEventNaming.queuerOf(name))
        return functions.any { it in code } && KotlinIdentifiers.find(code).any { it.name in functions }
    }

    private fun kotlinOf(type: BlockTypeDefinition) =
        type.events.flatMap { it.blocks }.filterIsInstance<BlockDefinition.Kotlin>().map { it.code } + listOfNotNull((type as? ManagerTypeDefinition)?.kotlinUi)
}
