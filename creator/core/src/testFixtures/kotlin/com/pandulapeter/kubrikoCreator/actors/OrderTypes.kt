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

import com.pandulapeter.kubrikoCreator.scenes.SceneActorEntry

/**
 * The types the behavior tests of order play: what Actors do as they start, together with the frames, and [mayfly]s that come, go,
 * switch their state, and run Timers at random.
 */
object OrderTypes {

    /**
     * Sends [RUNG] as the state it starts in starts.
     */
    val bellringer = ActorTypeDefinition(
        name = "Bellringer",
        states = listOf("ringing", "resting"),
        events = listOf(EventDefinition(EventType.STATE_STARTED, state = "ringing", blocks = listOf(BlockDefinition.SendEvent(RUNG)))),
    )

    /**
     * Sends [BLOWN] from its added Event.
     */
    val bugler = ActorTypeDefinition(
        name = "Bugler",
        events = listOf(EventDefinition(EventType.ADDED_TO_SCENE, blocks = listOf(BlockDefinition.SendEvent(BLOWN)))),
    )

    /**
     * Sends [RUNG], then [BLOWN], as the state it starts in starts.
     */
    val bellman = ActorTypeDefinition(
        name = "Bellman",
        states = listOf("crying"),
        events = listOf(EventDefinition(EventType.STATE_STARTED, state = "crying", blocks = listOf(BlockDefinition.SendEvent(RUNG), BlockDefinition.SendEvent(BLOWN)))),
    )

    /**
     * Counts the [RUNG]s and [BLOWN]s it hears.
     */
    val eavesdropper = ActorTypeDefinition(
        name = "Eavesdropper",
        properties = numbers("rings", "blows"),
        events = listOf(
            EventDefinition(EventType.CUSTOM_EVENT, customEvent = RUNG, blocks = listOf(BlockDefinition.ChangeNumber("rings"))),
            EventDefinition(EventType.CUSTOM_EVENT, customEvent = BLOWN, blocks = listOf(BlockDefinition.ChangeNumber("blows"))),
        ),
    )

    /**
     * Notes the thread it heard the last [RUNG] and [BLOWN] on, and what it `heard`, in order.
     */
    val belfry = ManagerTypeDefinition(
        name = "Belfry",
        properties = listOf(PropertyDefinition.Text("rungOn"), PropertyDefinition.Text("blownOn"), PropertyDefinition.TextList("heard")),
        events = listOf(
            EventDefinition(EventType.CUSTOM_EVENT, customEvent = RUNG, blocks = listOf(BlockDefinition.Kotlin("rungOn = Thread.currentThread().name"), hearing(RUNG))),
            EventDefinition(EventType.CUSTOM_EVENT, customEvent = BLOWN, blocks = listOf(BlockDefinition.Kotlin("blownOn = Thread.currentThread().name"), hearing(BLOWN))),
        ),
    )

    /**
     * Counts what the [coin]s and [cashier]s put into it, and adds its `interest` on every frame.
     */
    val till = ManagerTypeDefinition(
        name = "Till",
        properties = numbers("count", "interest"),
        events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.ChangeNumber("count", NumberValue.Property("interest"))))),
    )

    /**
     * Puts 1 into the [till] as it starts, then removes itself.
     */
    val coin = ActorTypeDefinition(
        name = "Coin",
        events = listOf(
            EventDefinition(EventType.ADDED_TO_SCENE, blocks = listOf(BlockDefinition.ChangeNumber("count", manager = "Till"))),
            EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.RemoveSelf)),
        ),
    )

    /**
     * While `isOpen` is above 0, puts 1 into the [till] on every frame and adds a [coin], counting both.
     */
    val cashier = ActorTypeDefinition(
        name = "Cashier",
        properties = numbers("isOpen", "counted", "coins"),
        events = listOf(
            EventDefinition(
                EventType.EVERY_FRAME,
                blocks = listOf(
                    BlockDefinition.If(isAbove("isOpen", 0f)),
                    BlockDefinition.ChangeNumber("count", manager = "Till"),
                    BlockDefinition.ChangeNumber("counted"),
                    BlockDefinition.AddActor(ActorTypeValue.Fixed("Coin")),
                    BlockDefinition.ChangeNumber("coins"),
                    BlockDefinition.End,
                ),
            ),
        ),
    )

    /**
     * Adds a [banner] as it starts.
     */
    val tent = ActorTypeDefinition(
        name = "Tent",
        events = listOf(EventDefinition(EventType.ADDED_TO_SCENE, blocks = listOf(BlockDefinition.AddActor(ActorTypeValue.Fixed("Banner"))))),
    )

    val banner = ActorTypeDefinition(name = "Banner")

    /**
     * Comes to the middle of the Scene as it starts, wherever it was placed.
     */
    val swift = ActorTypeDefinition(
        name = "Swift",
        events = listOf(EventDefinition(EventType.ADDED_TO_SCENE, blocks = listOf(BlockDefinition.JumpTo(NumberValue.Fixed(0f), NumberValue.Fixed(0f))))),
    )

    /**
     * Has the camera look at [FAR_AWAY] as it starts.
     */
    val beacon = ActorTypeDefinition(
        name = "Beacon",
        events = listOf(EventDefinition(EventType.ADDED_TO_SCENE, blocks = listOf(CameraBlock.MoveCamera(NumberValue.Fixed(FAR_AWAY), NumberValue.Fixed(0f))))),
    )

    /**
     * Tries to start, once each time it does, and fails.
     */
    val klutz = ActorTypeDefinition(
        name = "Klutz",
        events = listOf(EventDefinition(EventType.ADDED_TO_SCENE, blocks = listOf(BlockDefinition.ChangeNumber("count", manager = "Till"), BlockDefinition.Kotlin("error(\"Tripped\")")))),
    )

    /**
     * Removes itself as it starts, which its `farewells` count, and would switch to a state counting `arrivals`.
     */
    val mirage = ActorTypeDefinition(
        name = "Mirage",
        states = listOf("here"),
        properties = numbers("farewells", "arrivals"),
        events = listOf(
            EventDefinition(EventType.ADDED_TO_SCENE, blocks = listOf(BlockDefinition.RemoveSelf)),
            EventDefinition(EventType.STATE_STARTED, state = "here", blocks = listOf(BlockDefinition.ChangeNumber("arrivals"))),
            EventDefinition(EventType.REMOVED_FROM_SCENE, blocks = listOf(BlockDefinition.ChangeNumber("farewells"))),
        ),
    )

    /**
     * Goes to the [POND] as it starts.
     */
    val angler = ActorTypeDefinition(
        name = "Angler",
        events = listOf(EventDefinition(EventType.ADDED_TO_SCENE, blocks = listOf(BlockDefinition.GoToScene(SceneValue.Fixed(POND))))),
    )

    /**
     * Starts its Timer `age`, taking `seconds`, as it starts and as `grown` starts, which goes on to `old` at once if it is
     * `restless`; `grown` ending stops it. Its `order` switches to `grown` (1) or `old` (2), starts `age` (3) or stops it (4),
     * removes itself (5) or every other one (6), switches there and back (7), starts and stops its Timers in one go, leaving
     * `pulse` repeating (8), adds another one (9), and stops `pulse` (10). It counts what happens to it, and as it starts, it adds
     * to the [registrar]'s `eggs` and sends [HATCHED].
     */
    val mayfly = ActorTypeDefinition(
        name = "Mayfly",
        states = listOf("young", "grown", "old"),
        properties = listOf(PropertyDefinition.Number("seconds", initialValue = MAYFLY_SECONDS)) + numbers("order", "restless", "frames", "rings", "pulses", "starts", "ends", "olds", "hatches"),
        events = listOf(
            EventDefinition(EventType.ADDED_TO_SCENE, blocks = listOf(startAge, BlockDefinition.ChangeNumber("hatches"), BlockDefinition.ChangeNumber("eggs", manager = "Registrar"), BlockDefinition.SendEvent(HATCHED))),
            EventDefinition(
                EventType.STATE_STARTED,
                state = "grown",
                blocks = listOf(BlockDefinition.ChangeNumber("starts"), startAge, BlockDefinition.If(isAbove("restless", 0f)), BlockDefinition.SwitchState("old"), BlockDefinition.End),
            ),
            EventDefinition(EventType.STATE_ENDED, state = "grown", blocks = listOf(BlockDefinition.ChangeNumber("ends"), BlockDefinition.StopTimer("age"))),
            EventDefinition(EventType.STATE_STARTED, state = "old", blocks = listOf(BlockDefinition.ChangeNumber("olds"))),
            EventDefinition(EventType.TIMER_FINISHED, timer = "age", blocks = listOf(BlockDefinition.ChangeNumber("rings"))),
            EventDefinition(EventType.TIMER_FINISHED, timer = "pulse", blocks = listOf(BlockDefinition.ChangeNumber("pulses"))),
            EventDefinition(EventType.REMOVED_FROM_SCENE, blocks = listOf(BlockDefinition.ChangeNumber("farewells", manager = "Registrar"))),
            EventDefinition(
                EventType.EVERY_FRAME,
                blocks = listOf(BlockDefinition.ChangeNumber("frames")) +
                    order(1, BlockDefinition.SwitchState("grown")) +
                    order(2, BlockDefinition.SwitchState("old")) +
                    order(3, startAge) +
                    order(4, BlockDefinition.StopTimer("age")) +
                    order(5, BlockDefinition.RemoveSelf) +
                    order(6, BlockDefinition.WithActors("Mayfly"), BlockDefinition.RemoveOther, BlockDefinition.End) +
                    order(7, BlockDefinition.SwitchState("grown"), BlockDefinition.SwitchState("old"), BlockDefinition.SwitchState("grown")) +
                    order(8, BlockDefinition.StopTimer("age"), startAge, BlockDefinition.StopTimer("age"), startPulse, BlockDefinition.StopTimer("pulse"), startPulse) +
                    order(9, BlockDefinition.AddActor(ActorTypeValue.Fixed("Mayfly"), arguments = listOf(BlockArgument.Number("seconds", NumberValue.Property("seconds"))))) +
                    order(10, BlockDefinition.StopTimer("pulse")),
            ),
        ),
    )

    /**
     * Counts the [mayfly]s that came, went, said farewell, and [HATCHED], and the frames without any, and those there as one came, together in
     * its `gathered`. It also counts the [hatchling]s that left (`fallen`) and the frames without any (`nestless`), and every frame adds to
     * its `eggs`.
     */
    val registrar = ManagerTypeDefinition(
        name = "Registrar",
        properties = numbers("births", "deaths", "farewells", "emptyFrames", "eggs", "hatched", "gathered", "fallen", "nestless"),
        events = listOf(
            EventDefinition(EventType.ACTOR_ADDED, otherActorType = "Mayfly", blocks = listOf(BlockDefinition.ChangeNumber("births"), BlockDefinition.WithActors("Mayfly"), BlockDefinition.ChangeNumber("gathered"), BlockDefinition.End)),
            EventDefinition(EventType.ACTOR_REMOVED, otherActorType = "Mayfly", blocks = listOf(BlockDefinition.ChangeNumber("deaths"))),
            EventDefinition(EventType.ACTOR_REMOVED, otherActorType = "Hatchling", blocks = listOf(BlockDefinition.ChangeNumber("fallen"))),
            EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.If(ConditionDefinition.ActorCount("Mayfly")), BlockDefinition.ChangeNumber("emptyFrames"), BlockDefinition.End, BlockDefinition.If(ConditionDefinition.ActorCount("Hatchling")), BlockDefinition.ChangeNumber("nestless"), BlockDefinition.End, BlockDefinition.ChangeNumber("eggs"))),
            EventDefinition(EventType.CUSTOM_EVENT, customEvent = HATCHED, blocks = listOf(BlockDefinition.ChangeNumber("hatched"))),
        ),
    )

    /**
     * Extends the hand-written `Nestling`, counting what it hears, its `frames`, and the times it started.
     */
    val hatchling = ActorTypeDefinition(
        name = "Hatchling",
        parent = "${PlayableKotlin.PACKAGE}.Nestling",
        states = listOf("nesting"),
        properties = numbers("volume", "chirps", "presses", "releases", "holds", "frames", "starts", "bumps"),
        events = listOf(
            EventDefinition(EventType.CUSTOM_EVENT, customEvent = "${PlayableKotlin.PACKAGE}.Nestling.onChirped", blocks = listOf(BlockDefinition.ChangeNumber("chirps"))),
            EventDefinition(EventType.STATE_STARTED, state = "nesting", blocks = listOf(BlockDefinition.ChangeNumber("starts"))),
            EventDefinition(EventType.KEY_PRESSED, key = KeyChoice.SPACE, blocks = listOf(BlockDefinition.ChangeNumber("presses"))),
            EventDefinition(EventType.KEY_RELEASED, key = KeyChoice.SPACE, blocks = listOf(BlockDefinition.ChangeNumber("releases"))),
            EventDefinition(EventType.KEY_HELD, key = KeyChoice.SPACE, blocks = listOf(BlockDefinition.ChangeNumber("holds"))),
            EventDefinition(EventType.COLLISION, otherActorType = "Hatchling", blocks = listOf(BlockDefinition.ChangeNumber("bumps"))),
            EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.ChangeNumber("frames"))),
        ),
    )

    /**
     * A [hatchling] whose own Events run too, and which sleeps far off screen, so that the whole family asks whether it is awake.
     */
    val fledgling = ActorTypeDefinition(
        name = "Fledgling",
        parent = "Hatchling",
        sleepsFarAway = true,
        events = listOf(
            EventDefinition(EventType.CUSTOM_EVENT, customEvent = "${PlayableKotlin.PACKAGE}.Nestling.onChirped", blocks = listOf(BlockDefinition.RunParentEvent)),
            EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.RunParentEvent)),
        ),
    )

    val all: List<BlockTypeDefinition> = listOf(bellringer, bugler, bellman, eavesdropper, belfry, till, coin, cashier, tent, banner, swift, beacon, klutz, mirage, angler, mayfly, registrar, hatchling, fledgling)

    val customEvents: List<CustomEventDefinition> = listOf(CustomEventDefinition(RUNG), CustomEventDefinition(BLOWN), CustomEventDefinition(HATCHED))

    /**
     * [POND] has two [mayfly]s, [NEST] a [swift] and a [banner], both [FAR_AWAY], and [BANK] a [coin] and what empties the [till], whose `interest` stops.
     */
    val scenes: Map<String, List<SceneActorEntry>> = mapOf(
        POND to listOf(SceneActorEntry(typeId = "Mayfly", state = "{}", id = "first"), SceneActorEntry(typeId = "Mayfly", state = "{}", id = "second")),
        NEST to listOf(
            SceneActorEntry(typeId = "Swift", state = """{"body":{"position":{"x":$FAR_AWAY,"y":0}}}""", id = "swift"),
            SceneActorEntry(typeId = "Banner", state = """{"body":{"position":{"x":$FAR_AWAY,"y":0}}}""", id = "far"),
        ),
        BANK to listOf(SceneActorEntry(typeId = "Coin", state = "{}", id = "coin"), SceneActorEntry(typeId = "Till", state = """{"count":0,"interest":0}""", id = "till")),
    )

    const val BANK = "Bank"
    const val POND = "Pond"
    const val NEST = "Nest"

    /**
     * A horizontal position far outside the view of the middle of a Scene.
     */
    const val FAR_AWAY = 50_000f

    /**
     * How long a [mayfly]'s Timer `age` takes unless it is told otherwise, and its `pulse`, in seconds.
     */
    const val MAYFLY_SECONDS = 0.25f
    const val PULSE_SECONDS = 0.125f

    private const val RUNG = "Rung"
    private const val BLOWN = "Blown"
    private const val HATCHED = "Hatched"

    private fun hearing(event: String) = ListBlock.ChangeTextList("heard", ListChange.ADD, TextValue.Fixed(event))

    private val startAge get() = BlockDefinition.StartTimer("age", NumberValue.Property("seconds"))
    private val startPulse get() = BlockDefinition.StartTimer("pulse", NumberValue.Fixed(PULSE_SECONDS), isRepeating = true)

    private fun isAbove(property: String, value: Float) = ConditionDefinition.Number(property, Comparison.GREATER, NumberValue.Fixed(value))
}
