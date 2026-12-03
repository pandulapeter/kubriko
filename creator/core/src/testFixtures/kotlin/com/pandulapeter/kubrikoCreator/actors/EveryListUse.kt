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
 * What format version 40 added to [EveryBlockTypes]: list Properties, and every way Blocks, conditions, values, and texts use
 * them.
 */
object EveryListUse {

    val properties: List<PropertyDefinition> = listOf(
        PropertyDefinition.NumberList("scores", listOf(1f, -2.5f)),
        PropertyDefinition.TextList("inventory", listOf("key", "Say \"\$hi\"")),
        PropertyDefinition.NumberList("route"),
        PropertyDefinition.TextList("notes"),
    )

    /**
     * The inherited list an Actor type starts with other items.
     */
    val changedProperty: PropertyDefinition = PropertyDefinition.NumberList("scores", listOf(3f))

    /**
     * A text showing lists, and shown only while each condition on a list a text allows holds.
     */
    val text = ScreenTextDefinition(
        text = "{EveryManager.scores} {EveryManager.inventory}",
        shownWhen = ConditionDefinition.Combined(
            listOf(
                ConditionDefinition.NumberList("scores", NumberValue.Item("scores", manager = "EveryManager"), manager = "EveryManager"),
                ConditionDefinition.TextList("inventory", TextValue.Item("inventory", NumberValue.Fixed(1f), manager = "EveryManager"), manager = "EveryManager"),
                ConditionDefinition.ListCount("notes", Comparison.LESS, NumberValue.Count("inventory", manager = "EveryManager"), manager = "EveryManager"),
            ),
        ),
    )

    /**
     * Every use of the lists of [owner], or of the type's own ones if it is null.
     */
    private fun blocksOn(owner: String?): List<BlockDefinition> = ListChange.entries.flatMap { change ->
        listOf(
            ListBlock.ChangeNumberList("scores", change, if (change.takesValue) NumberValue.Item("route", NumberValue.Count("scores", owner), owner) else NumberValue.Fixed(0f), owner),
            ListBlock.ChangeTextList("inventory", change, if (change.takesValue) TextValue.Item("notes", NumberValue.Random(0f, 3f), owner) else TextValue.Fixed(""), owner),
        )
    } + listOf(
        BlockDefinition.Log(if (owner == null) "{scores} {inventory}" else "{$owner.scores} {$owner.inventory}"),
        BlockDefinition.If(ConditionDefinition.NumberList("scores", NumberValue.Fixed(1f), manager = owner)),
        BlockDefinition.If(ConditionDefinition.NumberList("scores", NumberValue.Item("scores", NumberValue.Item("route", manager = owner), owner), isHeld = false, manager = owner)),
        BlockDefinition.If(ConditionDefinition.TextList("inventory", TextValue.Fixed("key"), manager = owner)),
        BlockDefinition.If(ConditionDefinition.TextList("inventory", isHeld = false, manager = owner)),
        BlockDefinition.If(ConditionDefinition.ListCount("notes", Comparison.EQUAL, NumberValue.Count("route", owner), owner)),
        BlockDefinition.Repeat(NumberValue.Count("inventory", owner)),
        BlockDefinition.Repeat(NumberValue.Item("scores", NumberValue.Fixed(1f), owner)),
        BlockDefinition.End,
        BlockDefinition.End,
        BlockDefinition.End,
        BlockDefinition.End,
        BlockDefinition.End,
        BlockDefinition.End,
        BlockDefinition.End,
    )

    /**
     * Blocks naming no list, and ones that aren't there or are of another kind.
     */
    private val missingBlocks = listOf(
        ListBlock.ChangeNumberList(),
        ListBlock.ChangeTextList("missing"),
        ListBlock.ChangeNumberList("scores", value = NumberValue.Item("missing")),
        ListBlock.ChangeNumberList("scores", value = NumberValue.Count("score")),
        ListBlock.ChangeTextList("inventory", value = TextValue.Item()),
        ListBlock.ChangeTextList("scores"),
    )

    /**
     * The Events using lists, by the type they are in: its own, a Manager type's, and those of the other Actor, of a type
     * that is certain and of one that isn't.
     */
    val events: Map<String, EventDefinition> = mapOf(
        "EveryBlock" to EventDefinition(
            EventType.EVERY_FRAME,
            blocks = blocksOn(null) + blocksOn("EveryManager") + missingBlocks + BlockDefinition.WithActors("EveryParent") + blocksOn("EveryParent") + blocksOn("EveryChild") + BlockDefinition.End,
        ),
        "EveryGrandchild" to EventDefinition(EventType.CUSTOM_EVENT, customEvent = "LevelUp", blocks = blocksOn(null)),
        "EveryManager" to EventDefinition(EventType.EVERY_FRAME, blocks = blocksOn(null) + blocksOn("EveryManager") + missingBlocks),
    )
}
