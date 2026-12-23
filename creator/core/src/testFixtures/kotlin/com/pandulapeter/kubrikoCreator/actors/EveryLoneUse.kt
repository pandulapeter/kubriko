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
 * Actor types of [EveryBlockTypes] that each name something in one place alone, so that code missing what that place needs
 * (the Manager it reads, an import) can't build because another Block of the type needs it too.
 */
object EveryLoneUse {
    private val number = NumberValue.Property("score", manager = "EveryManager")

    val types: List<ActorTypeDefinition> = listOf(
        going("EveryLoneWait", TimeBlock.Wait(number)),
        going("EveryLoneRepeat", BlockDefinition.Repeat(number), TimeBlock.Wait(), BlockDefinition.End),
        going("EveryLoneWalk", MovingBlock.WalkTo(PlaceValue.Point(x = number))),
        going("EveryLonePatrol", MovingBlock.Patrol(places = listOf(PlaceValue.Start, PlaceValue.Marker(TextValue.Property("title", manager = "EveryManager"))))),
        going("EveryLoneResult", MovingBlock.SlowToStop(NumberValue.Result("measure", manager = "EveryManager"))),
        ActorTypeDefinition(
            name = "EveryLoneRule",
            states = STATES,
            events = listOf(EventDefinition(EventType.DECIDE_STATE, blocks = listOf(BlockDefinition.SwitchState(STATES.first(), minimumSeconds = number)))),
        ),
    )

    /**
     * A Manager type with what only a file edited by hand has: local values of kinds the commands refuse, and a text shown
     * while a condition holds that its `Composable` can't follow.
     */
    val manager = ManagerTypeDefinition(
        name = "EveryLoneManager",
        events = listOf(
            EventDefinition(
                EventType.GAME_STARTED,
                locals = listOf(PropertyDefinition.Color("shade", 0xFF20C060), PropertyDefinition.Key("shortcut", KeyChoice.ENTER)),
                blocks = listOf(BlockDefinition.Log("Started")),
            ),
        ),
        texts = listOf(ScreenTextDefinition("Never", shownWhen = ConditionDefinition.ActorCount("EveryLoneWait"))),
    )

    private fun going(name: String, vararg blocks: BlockDefinition) =
        ActorTypeDefinition(name = name, states = STATES, events = listOf(EventDefinition(EventType.STATE_ROUTINE, state = STATES.first(), blocks = blocks.toList())))

    private val STATES get() = listOf("going")
}
