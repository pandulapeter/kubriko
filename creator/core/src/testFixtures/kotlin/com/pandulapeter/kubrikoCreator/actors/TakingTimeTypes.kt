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
 * The types the behavior tests of what takes time play: the routines of states and named ones, the Blocks that wait in
 * them, custom Blocks and hand-written functions that take time, and local values kept across frames. Most have an
 * `order` Property that starts and stops their routines.
 */
object TakingTimeTypes {

    /**
     * Sleeps through two waits of [WAIT_SECONDS] while `asleep`, then switches to `awake` in the middle of its Blocks
     * (`stirs` is changed after that, `oversleeps` after one more wait), whose own routine counts its `mornings`.
     */
    val sleeper = ActorTypeDefinition(
        name = "Sleeper",
        states = listOf("awake", "asleep"),
        properties = numbers("order", "mornings", "dozes", "dreams", "rests", "stirs", "oversleeps"),
        events = listOf(
            EventDefinition(EventType.EVERY_FRAME, blocks = order(1, BlockDefinition.SwitchState("asleep")) + order(2, BlockDefinition.SwitchState("awake"))),
            EventDefinition(EventType.STATE_ROUTINE, state = "awake", blocks = listOf(BlockDefinition.ChangeNumber("mornings"))),
            EventDefinition(
                EventType.STATE_ROUTINE,
                state = "asleep",
                blocks = listOf(
                    BlockDefinition.ChangeNumber("dozes"),
                    TimeBlock.Wait(NumberValue.Fixed(WAIT_SECONDS)),
                    BlockDefinition.ChangeNumber("dreams"),
                    TimeBlock.Wait(NumberValue.Fixed(WAIT_SECONDS)),
                    BlockDefinition.ChangeNumber("rests"),
                    BlockDefinition.SwitchState("awake"),
                    BlockDefinition.ChangeNumber("stirs"),
                    TimeBlock.Wait(NumberValue.Fixed(0f)),
                    BlockDefinition.ChangeNumber("oversleeps"),
                ),
            ),
        ),
    )

    /**
     * Named routines noting the frame they began on: `middle`, started, started again, and stopped by orders, starts one
     * named before it and one named after it, `quitting` stops itself, and `counting` counts in a local value.
     */
    val juggler = ActorTypeDefinition(
        name = "Juggler",
        properties = numbers("order", "frames", "middleAt", "middleEnds", "alphaAt", "zuluAt", "quits", "lingers", "counted"),
        events = listOf(
            EventDefinition(
                EventType.EVERY_FRAME,
                blocks = listOf(BlockDefinition.ChangeNumber("frames")) +
                    order(1, RoutineBlock.StartRoutine("middle")) +
                    order(2, RoutineBlock.StartRoutine("middle", restarts = true)) +
                    order(3, RoutineBlock.StopRoutine("middle")) +
                    order(4, RoutineBlock.StartRoutine("quitting")) +
                    order(5, RoutineBlock.StartRoutine("counting")) +
                    order(6, RoutineBlock.StopRoutine("counting")),
            ),
            EventDefinition(
                EventType.ROUTINE,
                routine = "middle",
                blocks = listOf(
                    BlockDefinition.SetNumber("middleAt", NumberValue.Property("frames")),
                    RoutineBlock.StartRoutine("alpha"),
                    RoutineBlock.StartRoutine("zulu"),
                    TimeBlock.Wait(NumberValue.Fixed(WAIT_SECONDS)),
                    BlockDefinition.ChangeNumber("middleEnds"),
                ),
            ),
            EventDefinition(EventType.ROUTINE, routine = "alpha", blocks = listOf(BlockDefinition.SetNumber("alphaAt", NumberValue.Property("frames")))),
            EventDefinition(EventType.ROUTINE, routine = "zulu", blocks = listOf(BlockDefinition.SetNumber("zuluAt", NumberValue.Property("frames")))),
            EventDefinition(
                EventType.ROUTINE,
                routine = "quitting",
                blocks = listOf(
                    RoutineBlock.StopRoutine("quitting"),
                    BlockDefinition.ChangeNumber("quits"),
                    TimeBlock.Wait(NumberValue.Fixed(0f)),
                    BlockDefinition.ChangeNumber("lingers"),
                ),
            ),
            EventDefinition(
                EventType.ROUTINE,
                routine = "counting",
                locals = listOf(PropertyDefinition.Number("count", initialValue = 10f)),
                blocks = listOf(
                    TimeBlock.RepeatForever,
                    BlockDefinition.ChangeNumber("count"),
                    BlockDefinition.SetNumber("counted", NumberValue.Property("count")),
                    TimeBlock.Wait(NumberValue.Fixed(SHORT_WAIT_SECONDS)),
                    BlockDefinition.End,
                ),
            ),
        ),
    )

    /**
     * Waits until its `door` is open, serves three times, [SHORT_WAIT_SECONDS] apart, lingers for its `patience` or
     * hurries on without any, and then goes round forever, with nothing that waits.
     */
    val waiter = ActorTypeDefinition(
        name = "Waiter",
        states = listOf("working"),
        properties = numbers("door", "patience", "openings", "servings", "lingers", "hurries", "rounds"),
        events = listOf(
            EventDefinition(
                EventType.STATE_ROUTINE,
                state = "working",
                blocks = listOf(
                    TimeBlock.WaitUntil(ConditionDefinition.Number("door", Comparison.GREATER)),
                    BlockDefinition.ChangeNumber("openings"),
                    BlockDefinition.Repeat(NumberValue.Fixed(3f)),
                    TimeBlock.Wait(NumberValue.Fixed(SHORT_WAIT_SECONDS)),
                    BlockDefinition.ChangeNumber("servings"),
                    BlockDefinition.End,
                    BlockDefinition.If(ConditionDefinition.Number("patience", Comparison.GREATER)),
                    TimeBlock.Wait(NumberValue.Property("patience")),
                    BlockDefinition.ChangeNumber("lingers"),
                    BlockDefinition.Else,
                    BlockDefinition.ChangeNumber("hurries"),
                    BlockDefinition.End,
                    TimeBlock.RepeatForever,
                    BlockDefinition.ChangeNumber("rounds"),
                    BlockDefinition.End,
                ),
            ),
        ),
    )

    /**
     * A custom Block that takes time (`twirl`, for [WAIT_SECONDS]), changing its parameter and a local value on both sides
     * of its wait, which three routines call: `solo` and `duet` once, `encore` again and again.
     */
    val dancer = ActorTypeDefinition(
        name = "Dancer",
        properties = numbers("order", "twirls", "lastPace", "lastTurns", "solos", "duets", "encores"),
        events = listOf(
            EventDefinition(
                EventType.EVERY_FRAME,
                blocks = order(1, RoutineBlock.StartRoutine("solo")) + order(2, RoutineBlock.StartRoutine("duet")) + order(3, RoutineBlock.StartRoutine("encore")),
            ),
            EventDefinition(
                EventType.CUSTOM_BLOCK,
                name = "twirl",
                parameters = listOf(PropertyDefinition.Number("pace", initialValue = 1f)),
                locals = listOf(PropertyDefinition.Number("turns")),
                blocks = listOf(
                    BlockDefinition.ChangeNumber("twirls"),
                    BlockDefinition.ChangeNumber("turns"),
                    BlockDefinition.ChangeNumber("pace"),
                    TimeBlock.Wait(NumberValue.Fixed(WAIT_SECONDS)),
                    BlockDefinition.ChangeNumber("turns"),
                    BlockDefinition.SetNumber("lastTurns", NumberValue.Property("turns")),
                    BlockDefinition.SetNumber("lastPace", NumberValue.Property("pace")),
                ),
            ),
            EventDefinition(EventType.ROUTINE, routine = "solo", blocks = listOf(twirl(pace = 5f), BlockDefinition.ChangeNumber("solos"))),
            EventDefinition(EventType.ROUTINE, routine = "duet", blocks = listOf(twirl(pace = 7f), BlockDefinition.ChangeNumber("duets"))),
            EventDefinition(
                EventType.ROUTINE,
                routine = "encore",
                blocks = listOf(TimeBlock.RepeatForever, BlockDefinition.CallBlock("twirl"), BlockDefinition.ChangeNumber("encores"), BlockDefinition.End),
            ),
        ),
    )

    /**
     * Winds the hand-written `Clockwork` ([PlayableKotlin]) by its `turns`, which takes as many frames, once its `order` says so.
     */
    val winder = ActorTypeDefinition(
        name = "Winder",
        properties = numbers("order", "turns", "finishes"),
        events = listOf(
            EventDefinition(EventType.EVERY_FRAME, blocks = order(1, RoutineBlock.StartRoutine("winding"))),
            EventDefinition(
                EventType.ROUTINE,
                routine = "winding",
                blocks = listOf(
                    BlockDefinition.CallBlock("${PlayableKotlin.PACKAGE}.Clockwork.wind", arguments = listOf(BlockArgument.Number("turns", NumberValue.Property("turns")))),
                    BlockDefinition.ChangeNumber("finishes"),
                ),
            ),
        ),
    )

    /**
     * Goes round forever, a Kotlin Block between two others leaving them by a `break`, a `continue`, or a `return` when
     * its `mode` is 1, 2, or 3.
     */
    val tinkerer = ActorTypeDefinition(
        name = "Tinkerer",
        states = listOf("tinkering"),
        properties = numbers("mode", "tries", "successes", "waits"),
        events = listOf(
            EventDefinition(
                EventType.STATE_ROUTINE,
                state = "tinkering",
                blocks = listOf(
                    TimeBlock.RepeatForever,
                    BlockDefinition.ChangeNumber("tries"),
                    BlockDefinition.Kotlin("if (mode == 1f) break\nif (mode == 2f) continue\nif (mode == 3f) return"),
                    BlockDefinition.ChangeNumber("successes"),
                    TimeBlock.Wait(NumberValue.Fixed(SHORT_WAIT_SECONDS)),
                    BlockDefinition.ChangeNumber("waits"),
                    BlockDefinition.End,
                ),
            ),
        ),
    )

    /**
     * The parent of a family: its state's routine calls a custom Block that takes [WAIT_SECONDS], and it has a named one.
     */
    val pupil = ActorTypeDefinition(
        name = "Pupil",
        states = listOf("studying"),
        properties = numbers("order", "pages", "lessons", "breaks", "skips"),
        events = listOf(
            EventDefinition(EventType.EVERY_FRAME, blocks = order(1, RoutineBlock.StartRoutine("pause"))),
            EventDefinition(EventType.STATE_ROUTINE, state = "studying", blocks = listOf(BlockDefinition.CallBlock("study"), BlockDefinition.ChangeNumber("lessons"))),
            EventDefinition(EventType.CUSTOM_BLOCK, name = "study", blocks = listOf(TimeBlock.Wait(NumberValue.Fixed(WAIT_SECONDS)), BlockDefinition.ChangeNumber("pages"))),
            EventDefinition(EventType.ROUTINE, routine = "pause", blocks = listOf(BlockDefinition.ChangeNumber("breaks"))),
        ),
    )

    /**
     * A child replacing the custom Block its parent's routine calls, with one taking [SHORT_WAIT_SECONDS], and its
     * parent's named routine.
     */
    val prodigy = ActorTypeDefinition(
        name = "Prodigy",
        parent = "Pupil",
        events = listOf(
            EventDefinition(EventType.CUSTOM_BLOCK, name = "study", blocks = listOf(TimeBlock.Wait(NumberValue.Fixed(SHORT_WAIT_SECONDS)), BlockDefinition.ChangeNumber("pages", NumberValue.Fixed(10f)))),
            EventDefinition(EventType.ROUTINE, routine = "pause", blocks = listOf(BlockDefinition.ChangeNumber("breaks", NumberValue.Fixed(10f)))),
        ),
    )

    /**
     * A child replacing its parent's routine of the state.
     */
    val truant = ActorTypeDefinition(
        name = "Truant",
        parent = "Pupil",
        events = listOf(EventDefinition(EventType.STATE_ROUTINE, state = "studying", blocks = listOf(BlockDefinition.ChangeNumber("skips")))),
    )

    /**
     * A Manager type whose routine calls a custom Block of its own that takes [WAIT_SECONDS], once its `order` says so.
     */
    val conductor = ManagerTypeDefinition(
        name = "Conductor",
        properties = numbers("order", "beats", "performances"),
        events = listOf(
            EventDefinition(EventType.EVERY_FRAME, blocks = order(1, RoutineBlock.StartRoutine("perform"))),
            EventDefinition(EventType.CUSTOM_BLOCK, name = "beat", blocks = listOf(TimeBlock.Wait(NumberValue.Fixed(WAIT_SECONDS)), BlockDefinition.ChangeNumber("beats"))),
            EventDefinition(EventType.ROUTINE, routine = "perform", blocks = listOf(BlockDefinition.CallBlock("beat"), BlockDefinition.ChangeNumber("performances"))),
        ),
    )

    /**
     * Shared custom Blocks that take time: `settle` takes [SHORT_WAIT_SECONDS], and `rest` as long as it is told to and then what
     * `settle` does.
     */
    val projectBlocks: List<EventDefinition> = listOf(
        EventDefinition(
            EventType.CUSTOM_BLOCK,
            name = "rest",
            parameters = listOf(PropertyDefinition.Number("length", initialValue = WAIT_SECONDS)),
            blocks = listOf(TimeBlock.Wait(NumberValue.Property("length")), BlockDefinition.CallBlock("settle")),
        ),
        EventDefinition(EventType.CUSTOM_BLOCK, name = "settle", blocks = listOf(TimeBlock.Wait(NumberValue.Fixed(SHORT_WAIT_SECONDS)))),
    )

    /**
     * The parent of a family whose routine waits for the shared `rest`.
     */
    val napper = ActorTypeDefinition(
        name = "Napper",
        states = listOf("napping"),
        properties = numbers("wakes", "snoozes"),
        events = listOf(EventDefinition(EventType.STATE_ROUTINE, state = "napping", blocks = listOf(BlockDefinition.CallBlock("rest"), BlockDefinition.ChangeNumber("wakes")))),
    )

    /**
     * A child waiting for the shared `settle` in place of its parent's routine.
     */
    val snoozer = ActorTypeDefinition(
        name = "Snoozer",
        parent = "Napper",
        events = listOf(EventDefinition(EventType.STATE_ROUTINE, state = "napping", blocks = listOf(BlockDefinition.CallBlock("settle"), BlockDefinition.ChangeNumber("snoozes")))),
    )

    /**
     * In no family, with a custom Block of its own that takes time only because the shared `settle` it calls does.
     */
    val lodger = ActorTypeDefinition(
        name = "Lodger",
        states = listOf("lodging"),
        properties = numbers("unpacks", "stays"),
        events = listOf(
            EventDefinition(EventType.STATE_ROUTINE, state = "lodging", blocks = listOf(BlockDefinition.CallBlock("unpack"), BlockDefinition.ChangeNumber("stays"))),
            EventDefinition(EventType.CUSTOM_BLOCK, name = "unpack", blocks = listOf(BlockDefinition.CallBlock("settle"), BlockDefinition.ChangeNumber("unpacks"))),
        ),
    )

    val all: List<BlockTypeDefinition> = listOf(sleeper, juggler, waiter, dancer, winder, tinkerer, pupil, prodigy, truant, conductor, napper, snoozer, lodger)

    /**
     * How long most waits are, of 6 frames of 16 ms and a part of the seventh.
     */
    const val WAIT_SECONDS = 0.1f

    /**
     * How long the short ones are, of 2 frames of 16 ms.
     */
    const val SHORT_WAIT_SECONDS = 0.032f

    private fun twirl(pace: Float) = BlockDefinition.CallBlock("twirl", arguments = listOf(BlockArgument.Number("pace", NumberValue.Fixed(pace))))
}
