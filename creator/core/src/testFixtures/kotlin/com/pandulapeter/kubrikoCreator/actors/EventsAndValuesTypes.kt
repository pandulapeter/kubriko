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
 * The types the behavior tests of the rest of the model play: Timers, custom Events, results of custom Blocks, list
 * Properties, a parent's Event run by a child's, and the Blocks that add and remove Actors. Most have an `order` Property
 * telling which of their Blocks to run.
 */
object EventsAndValuesTypes {

    /**
     * Timers of [TIMER_SECONDS]: `once` (order 1), `rounds`, which repeats and stops itself after three (2), and `middle`
     * (4), which starts one named before it and one after it, noting the `frames` they finish on. Order 3 stops them, and
     * 5 starts `middle` with `zulu`, finishing on the same frame, where `middle` stops `zulu` if it `silences`.
     */
    val alarm = ActorTypeDefinition(
        name = "Alarm",
        properties = numbers("order", "frames", "rings", "rounds", "middleAt", "alphaAt", "zuluAt", "silences"),
        events = listOf(
            EventDefinition(
                EventType.EVERY_FRAME,
                blocks = listOf(BlockDefinition.ChangeNumber("frames")) +
                    order(1, start("once")) +
                    order(2, start("again", isRepeating = true)) +
                    order(3, BlockDefinition.StopTimer("once"), BlockDefinition.StopTimer("again")) +
                    order(4, start("middle")) +
                    order(5, start("middle"), start("zulu")),
            ),
            EventDefinition(EventType.TIMER_FINISHED, timer = "once", blocks = listOf(BlockDefinition.ChangeNumber("rings"))),
            EventDefinition(
                EventType.TIMER_FINISHED,
                timer = "again",
                blocks = listOf(
                    BlockDefinition.ChangeNumber("rounds"),
                    BlockDefinition.If(ConditionDefinition.Number("rounds", Comparison.EQUAL, NumberValue.Fixed(3f))),
                    BlockDefinition.StopTimer("again"),
                    BlockDefinition.End,
                ),
            ),
            EventDefinition(
                EventType.TIMER_FINISHED,
                timer = "middle",
                blocks = listOf(
                    BlockDefinition.SetNumber("middleAt", NumberValue.Property("frames")),
                    BlockDefinition.If(ConditionDefinition.Number("silences")),
                    BlockDefinition.StopTimer("zulu"),
                    BlockDefinition.Else,
                    start("alpha"),
                    start("zulu"),
                    BlockDefinition.End,
                ),
            ),
            EventDefinition(EventType.TIMER_FINISHED, timer = "alpha", blocks = listOf(BlockDefinition.SetNumber("alphaAt", NumberValue.Property("frames")))),
            EventDefinition(EventType.TIMER_FINISHED, timer = "zulu", blocks = listOf(BlockDefinition.SetNumber("zuluAt", NumberValue.Property("frames")))),
        ),
    )

    /**
     * Counts the rounds of a Timer it starts with the game (`beats`), the calls it hears, and the [spark]s and [dud]s that
     * came and went, those gone counted by their own removed Events too (`farewells`). A spark coming also starts a Timer,
     * whose time shows in the `frames` it came at and it finished at.
     */
    val bureau = ManagerTypeDefinition(
        name = "Bureau",
        properties = numbers("beats", "frames", "sparkAt", "sparkRingAt", "calls", "sparksAdded", "sparksRemoved", "dudsAdded", "dudsRemoved", "farewells"),
        events = listOf(
            EventDefinition(EventType.GAME_STARTED, blocks = listOf(start("beat", isRepeating = true))),
            EventDefinition(EventType.TIMER_FINISHED, timer = "beat", blocks = listOf(BlockDefinition.ChangeNumber("beats"))),
            EventDefinition(EventType.CUSTOM_EVENT, customEvent = CALL, blocks = listOf(BlockDefinition.ChangeNumber("calls"))),
            EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.ChangeNumber("frames"))),
            EventDefinition(
                EventType.ACTOR_ADDED,
                otherActorType = "Spark",
                blocks = listOf(BlockDefinition.ChangeNumber("sparksAdded"), BlockDefinition.SetNumber("sparkAt", NumberValue.Property("frames")), start("sparkRing")),
            ),
            EventDefinition(EventType.TIMER_FINISHED, timer = "sparkRing", blocks = listOf(BlockDefinition.SetNumber("sparkRingAt", NumberValue.Property("frames")))),
            EventDefinition(EventType.ACTOR_REMOVED, otherActorType = "Spark", blocks = listOf(BlockDefinition.ChangeNumber("sparksRemoved"))),
            EventDefinition(EventType.ACTOR_ADDED, otherActorType = "Dud", blocks = listOf(BlockDefinition.ChangeNumber("dudsAdded"))),
            EventDefinition(EventType.ACTOR_REMOVED, otherActorType = "Dud", blocks = listOf(BlockDefinition.ChangeNumber("dudsRemoved"))),
        ),
    )

    /**
     * Sends [CALL] to everyone (order 1), to the [listener]s (2), to the nearest listener as the other Actor (3), and to
     * itself (4), with a `loudness` of 5 but for the first, and to the listeners right after removing the nearest (5). It
     * counts the calls it hears, and the answers.
     */
    val crier = ActorTypeDefinition(
        name = "Crier",
        properties = numbers("order", "heard", "answers"),
        events = listOf(
            EventDefinition(
                EventType.EVERY_FRAME,
                blocks = order(1, BlockDefinition.SendEvent(CALL)) +
                    order(2, loudCall(EventReceivers.ACTORS_OF_TYPE, "Listener")) +
                    order(3, BlockDefinition.WithActors("Listener", WhichActors.NEAREST), loudCall(EventReceivers.OTHER), BlockDefinition.End) +
                    order(4, loudCall(EventReceivers.THIS)) +
                    order(
                        5,
                        BlockDefinition.WithActors("Listener", WhichActors.NEAREST),
                        BlockDefinition.RemoveOther,
                        loudCall(EventReceivers.OTHER),
                        BlockDefinition.End,
                        loudCall(EventReceivers.ACTORS_OF_TYPE, "Listener"),
                    ),
            ),
            EventDefinition(EventType.CUSTOM_EVENT, customEvent = CALL, blocks = listOf(BlockDefinition.ChangeNumber("heard", NumberValue.Property("loudness")))),
            EventDefinition(EventType.CUSTOM_EVENT, customEvent = ANSWER, blocks = listOf(BlockDefinition.ChangeNumber("answers"))),
        ),
    )

    /**
     * Adds up how loud the calls it hears are, and answers whoever called.
     */
    val listener = ActorTypeDefinition(
        name = "Listener",
        properties = numbers("heard"),
        events = listOf(
            EventDefinition(
                EventType.CUSTOM_EVENT,
                customEvent = CALL,
                blocks = listOf(BlockDefinition.ChangeNumber("heard", NumberValue.Property("loudness")), BlockDefinition.SendEvent(ANSWER, EventReceivers.OTHER)),
            ),
        ),
    )

    /**
     * Works its `coins` out on every frame through custom Blocks with a result of each kind: `doubled`, at most 100, its
     * `mood`, and whether it is rich.
     */
    val merchant = ActorTypeDefinition(
        name = "Merchant",
        properties = numbers("coins", "twice", "defaults", "riches") + PropertyDefinition.Text("feels"),
        events = listOf(
            EventDefinition(
                EventType.EVERY_FRAME,
                blocks = listOf(
                    BlockDefinition.SetNumber("twice", NumberValue.Result("doubled", arguments = listOf(BlockArgument.Number("amount", NumberValue.Property("coins"))))),
                    BlockDefinition.SetNumber("defaults", NumberValue.Result("doubled")),
                    BlockDefinition.SetText("feels", TextValue.Result("mood")),
                    BlockDefinition.SetNumber("riches"),
                    BlockDefinition.If(ConditionDefinition.Result("hasPlenty")),
                    BlockDefinition.SetNumber("riches", NumberValue.Fixed(1f)),
                    BlockDefinition.End,
                ),
            ),
            EventDefinition(
                EventType.CUSTOM_BLOCK,
                name = "doubled",
                parameters = listOf(PropertyDefinition.Number("amount", initialValue = 7f)),
                result = CustomBlockResult.NUMBER,
                locals = listOf(PropertyDefinition.Number("total")),
                blocks = listOf(
                    BlockDefinition.ChangeNumber("total", NumberValue.Property("amount")),
                    BlockDefinition.ChangeNumber("total", NumberValue.Property("amount")),
                    BlockDefinition.If(ConditionDefinition.Number("total", Comparison.GREATER, NumberValue.Fixed(100f))),
                    BlockDefinition.ResultNumber(NumberValue.Fixed(100f)),
                    BlockDefinition.End,
                    BlockDefinition.ResultNumber(NumberValue.Property("total")),
                ),
            ),
            EventDefinition(
                EventType.CUSTOM_BLOCK,
                name = "mood",
                result = CustomBlockResult.TEXT,
                blocks = listOf(
                    BlockDefinition.If(ConditionDefinition.Result("hasPlenty")),
                    BlockDefinition.ResultText(TextValue.Fixed("glad")),
                    BlockDefinition.End,
                    BlockDefinition.ResultText(TextValue.Fixed("sad")),
                ),
            ),
            EventDefinition(
                EventType.CUSTOM_BLOCK,
                name = "hasPlenty",
                result = CustomBlockResult.TOGGLE,
                blocks = listOf(
                    BlockDefinition.If(ConditionDefinition.Number("coins", Comparison.GREATER, NumberValue.Fixed(50f))),
                    BlockDefinition.ResultToggle(ToggleValue.Fixed(true)),
                    BlockDefinition.End,
                    BlockDefinition.ResultToggle(ToggleValue.Fixed(false)),
                ),
            ),
        ),
    )

    /**
     * Changes its two lists as each [ListChange] does, by orders 1 to 5 (adding or removing its `coin` and `thing`), and
     * reads them on every frame.
     */
    val collector = ActorTypeDefinition(
        name = "Collector",
        properties = numbers("order", "coin", "count", "second", "hasCoin", "hasThing") +
            PropertyDefinition.Text("thing") + PropertyDefinition.Text("lastThing") +
            PropertyDefinition.NumberList("coins", listOf(1f, 2f)) + PropertyDefinition.TextList("things", listOf("key")),
        events = listOf(
            EventDefinition(
                EventType.EVERY_FRAME,
                blocks = ListChange.entries.flatMapIndexed { index, change ->
                    order(
                        index + 1,
                        ListBlock.ChangeNumberList("coins", value = NumberValue.Property("coin")).withChange(change),
                        ListBlock.ChangeTextList("things", value = TextValue.Property("thing")).withChange(change),
                    )
                } + listOf(
                    BlockDefinition.SetNumber("count", NumberValue.Count("things")),
                    BlockDefinition.SetNumber("second", NumberValue.Item("coins", NumberValue.Fixed(1f))),
                    BlockDefinition.SetText("lastThing", TextValue.Item("things", NumberValue.Fixed(1f))),
                    BlockDefinition.SetNumber("hasCoin"),
                    BlockDefinition.If(ConditionDefinition.NumberList("coins", NumberValue.Property("coin"))),
                    BlockDefinition.SetNumber("hasCoin", NumberValue.Fixed(1f)),
                    BlockDefinition.End,
                    BlockDefinition.SetNumber("hasThing"),
                    BlockDefinition.If(ConditionDefinition.TextList("things", TextValue.Property("thing"))),
                    BlockDefinition.SetNumber("hasThing", NumberValue.Fixed(1f)),
                    BlockDefinition.End,
                ),
            ),
        ),
    )

    /**
     * Notes in its `steps` that it was called, that it was removed, and how often it ticked.
     */
    val elder = ActorTypeDefinition(
        name = "Elder",
        properties = numbers("ticks") + PropertyDefinition.TextList("steps"),
        events = listOf(
            EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.ChangeNumber("ticks"))),
            EventDefinition(EventType.CUSTOM_EVENT, customEvent = CALL, blocks = listOf(step("elder"))),
            EventDefinition(EventType.REMOVED_FROM_SCENE, blocks = listOf(step("elder leaves"))),
        ),
    )

    /**
     * A child running its parent's Event amid its own Blocks, or, as it is removed, not running it, and taking over ticking
     * whole.
     */
    val junior = ActorTypeDefinition(
        name = "Junior",
        parent = "Elder",
        properties = numbers("ownTicks"),
        events = listOf(
            EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.ChangeNumber("ownTicks"))),
            EventDefinition(EventType.CUSTOM_EVENT, customEvent = CALL, blocks = listOf(step("before"), BlockDefinition.RunParentEvent, step("after"))),
            EventDefinition(EventType.REMOVED_FROM_SCENE, blocks = listOf(BlockDefinition.RunParentEvent, step("junior leaves"))),
        ),
    )

    /**
     * Adds [spark]s from its own place (order 1), from the center of the Scene (2), of a type read from its `kind` (3), and
     * with a `heat` (4), and a [dud] (5); removes every spark (6), and any it touches.
     */
    val smith = ActorTypeDefinition(
        name = "Smith",
        properties = numbers("order") + PropertyDefinition.ActorType("kind", "Spark"),
        events = listOf(
            EventDefinition(
                EventType.EVERY_FRAME,
                blocks = order(1, BlockDefinition.AddActor(ActorTypeValue.Fixed("Spark"), NumberValue.Fixed(500f), NumberValue.Fixed(5f))) +
                    order(2, BlockDefinition.AddActor(ActorTypeValue.Fixed("Spark"), NumberValue.Fixed(500f), NumberValue.Fixed(5f), isRelative = false)) +
                    order(3, BlockDefinition.AddActor(ActorTypeValue.Property("kind"), NumberValue.Fixed(500f))) +
                    order(4, BlockDefinition.AddActor(ActorTypeValue.Fixed("Spark"), NumberValue.Fixed(500f), arguments = listOf(BlockArgument.Number("heat", NumberValue.Fixed(3f))))) +
                    order(5, BlockDefinition.AddActor(ActorTypeValue.Fixed("Dud"))) +
                    order(6, BlockDefinition.WithActors("Spark"), BlockDefinition.RemoveOther, BlockDefinition.RemoveOther, BlockDefinition.End),
            ),
            EventDefinition(EventType.COLLISION, otherActorType = "Spark", blocks = listOf(BlockDefinition.RemoveOther)),
        ),
    )

    /**
     * A child that runs its parent's Event of touching a [spark] once for each spark there is.
     */
    val foreman = ActorTypeDefinition(
        name = "Foreman",
        parent = "Smith",
        events = listOf(EventDefinition(EventType.COLLISION, otherActorType = "Spark", blocks = listOf(BlockDefinition.WithActors("Spark"), BlockDefinition.RunParentEvent, BlockDefinition.End))),
    )

    /**
     * Notes the `heat` it was added with, removes itself (order 1), or fades away over [TIMER_SECONDS] (2), and says farewell to
     * the [bureau] when it is removed.
     */
    val spark = ActorTypeDefinition(
        name = "Spark",
        properties = listOf(PropertyDefinition.Number("heat", initialValue = 1f)) + numbers("order", "bornAt"),
        events = listOf(
            EventDefinition(EventType.ADDED_TO_SCENE, blocks = listOf(BlockDefinition.SetNumber("bornAt", NumberValue.Property("heat")))),
            EventDefinition(
                EventType.EVERY_FRAME,
                blocks = order(1, BlockDefinition.RemoveSelf) +
                    order(2, BlockDefinition.Animate(AnimatedValue.Opacity(), NumberValue.Fixed(TIMER_SECONDS), removesActor = true)),
            ),
            farewell,
        ),
    )

    /**
     * Removes itself as it is added.
     */
    val dud = ActorTypeDefinition(name = "Dud", events = listOf(EventDefinition(EventType.ADDED_TO_SCENE, blocks = listOf(BlockDefinition.RemoveSelf)), farewell))

    /**
     * Restarts the Scene (order 1), or goes to [ScenesTypes.FIELD] (2).
     */
    val usher = ActorTypeDefinition(
        name = "Usher",
        properties = numbers("order"),
        events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = order(1, BlockDefinition.RestartScene) + order(2, BlockDefinition.GoToScene(ScenesTypes.FIELD)))),
    )

    val all: List<BlockTypeDefinition> = listOf(alarm, bureau, crier, listener, merchant, collector, elder, junior, smith, foreman, spark, dud, usher)

    val customEvents: List<CustomEventDefinition> = listOf(
        CustomEventDefinition(CALL, parameters = listOf(PropertyDefinition.Number("loudness", initialValue = 2f)), hasSender = true),
        CustomEventDefinition(ANSWER),
    )

    private const val CALL = "Call"
    private const val ANSWER = "Answer"

    /**
     * How long an [alarm]'s Timers take, and a [spark] to fade, in seconds.
     */
    const val TIMER_SECONDS = 0.1f

    private val farewell get() = EventDefinition(EventType.REMOVED_FROM_SCENE, blocks = listOf(BlockDefinition.ChangeNumber("farewells", manager = "Bureau")))

    private fun start(timer: String, isRepeating: Boolean = false) = BlockDefinition.StartTimer(timer, NumberValue.Fixed(TIMER_SECONDS), isRepeating)

    private fun step(name: String) = ListBlock.ChangeTextList("steps", value = TextValue.Fixed(name))

    private fun loudCall(to: EventReceivers, actorType: String? = null) = BlockDefinition.SendEvent(CALL, to, actorType, listOf(BlockArgument.Number("loudness", NumberValue.Fixed(5f))))
}
