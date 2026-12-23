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
 * The types the behavior tests of states and rules play: each has number Properties its rules read, which a test sets,
 * and an `order` an every-frame Event obeys by switching the state with a Block, as anything but a rule would.
 */
object StatesAndRulesTypes {

    /**
     * Rules read top to bottom, the last one outside every section, with a state no rule names (`stunned`): it counts
     * how often `alert` started and ended, and keeps the seconds it has been in its state.
     */
    val guard = ActorTypeDefinition(
        name = "Guard",
        states = listOf("idle", "alert", "fleeing", "stunned"),
        properties = numbers("danger", "noise", "order", "alertStarts", "alertEnds", "seconds"),
        events = listOf(
            EventDefinition(
                EventType.DECIDE_STATE,
                blocks = rule("danger", Comparison.GREATER, 5f, "fleeing") + rule("noise", Comparison.GREATER, 0f, "alert") + BlockDefinition.SwitchState("idle"),
            ),
            EventDefinition(
                EventType.EVERY_FRAME,
                blocks = order(1, "alert") + order(2, "stunned") + order(3, "fleeing") + BlockDefinition.SetNumber("seconds", NumberValue.TimeInState()),
            ),
            EventDefinition(EventType.STATE_STARTED, state = "alert", blocks = listOf(BlockDefinition.ChangeNumber("alertStarts"))),
            EventDefinition(EventType.STATE_ENDED, state = "alert", blocks = listOf(BlockDefinition.ChangeNumber("alertEnds"))),
        ),
    )

    /**
     * A rule keeping its state for [MINIMUM_SECONDS], between one above it and one below.
     */
    val sentry = ActorTypeDefinition(
        name = "Sentry",
        states = listOf("calm", "alert", "fleeing"),
        properties = numbers("danger", "noise", "order"),
        events = listOf(
            EventDefinition(
                EventType.DECIDE_STATE,
                blocks = rule("danger", Comparison.GREATER, 5f, "fleeing") +
                    rule("noise", Comparison.GREATER, 0f, "alert", MINIMUM_SECONDS) +
                    BlockDefinition.SwitchState("calm"),
            ),
            EventDefinition(EventType.EVERY_FRAME, blocks = order(1, "calm")),
        ),
    )

    /**
     * Blocks switching the state from the Events a switch runs: the third time `alarmed` starts it hides at once, with
     * `nerves` it hides whenever `alarmed` ends, and with `stubbornness` it goes back to `hiding` as that ends. Its
     * first rule keeps its state for [MINIMUM_SECONDS], and it counts how often `hiding` started and ended.
     */
    val scout = ActorTypeDefinition(
        name = "Scout",
        states = listOf("idle", "alarmed", "hiding"),
        properties = numbers("danger", "noise", "nerves", "stubbornness", "alarms", "hides", "hidingEnds", "seconds"),
        events = listOf(
            EventDefinition(
                EventType.DECIDE_STATE,
                blocks = rule("danger", Comparison.GREATER, 5f, "hiding", MINIMUM_SECONDS) + rule("noise", Comparison.GREATER, 0f, "alarmed") + BlockDefinition.SwitchState("idle"),
            ),
            EventDefinition(
                EventType.STATE_STARTED,
                state = "alarmed",
                blocks = listOf(BlockDefinition.ChangeNumber("alarms")) + switchIf("alarms", Comparison.GREATER, 2f, "hiding"),
            ),
            EventDefinition(EventType.STATE_ENDED, state = "alarmed", blocks = switchIf("nerves", Comparison.GREATER, 0f, "hiding")),
            EventDefinition(EventType.STATE_STARTED, state = "hiding", blocks = listOf(BlockDefinition.ChangeNumber("hides"))),
            EventDefinition(
                EventType.STATE_ENDED,
                state = "hiding",
                blocks = listOf(BlockDefinition.ChangeNumber("hidingEnds")) + switchIf("stubbornness", Comparison.GREATER, 0f, "hiding"),
            ),
            EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.SetNumber("seconds", NumberValue.TimeInState()))),
        ),
    )

    /**
     * The parent of a family whose rules are in three groups, none deciding while its energy is between 1 and 5, and
     * the second keeping its state for [MINIMUM_SECONDS].
     */
    val animal = ActorTypeDefinition(
        name = "Animal",
        states = listOf("grazing", "fleeing", "resting"),
        properties = numbers("fear", "order") + PropertyDefinition.Number("energy", 10f),
        events = listOf(
            EventDefinition(EventType.DECIDE_STATE, group = "danger", blocks = rule("fear", Comparison.GREATER, 0f, "fleeing")),
            EventDefinition(EventType.DECIDE_STATE, group = "tired", blocks = rule("energy", Comparison.LESS, 1f, "resting", MINIMUM_SECONDS)),
            EventDefinition(EventType.DECIDE_STATE, blocks = rule("energy", Comparison.GREATER, 5f, "grazing")),
            EventDefinition(EventType.EVERY_FRAME, blocks = order(1, "resting")),
        ),
    )

    /**
     * A child replacing a group of its parent's rules with two of its own, so the rules after them sit one further down
     * than in its parent: it flees only a greater fear, and rests at a smaller one.
     */
    val deer = ActorTypeDefinition(
        name = "Deer",
        parent = "Animal",
        events = listOf(
            EventDefinition(
                EventType.DECIDE_STATE,
                group = "danger",
                blocks = rule("fear", Comparison.GREATER, 5f, "fleeing") + rule("fear", Comparison.GREATER, 2f, "resting"),
            ),
        ),
    )

    /**
     * A child putting rules of its own before and after its parent's in a group, so every rule after them sits further
     * down than in its parent, and adding a group, read after its parent's.
     */
    val fox = ActorTypeDefinition(
        name = "Fox",
        parent = "Animal",
        states = listOf("hunting"),
        properties = numbers("boldness", "hunger"),
        events = listOf(
            EventDefinition(
                EventType.DECIDE_STATE,
                group = "danger",
                blocks = rule("boldness", Comparison.GREATER, 0f, "hunting") + BlockDefinition.RunParentEvent + rule("hunger", Comparison.GREATER, 5f, "fleeing"),
            ),
            EventDefinition(EventType.DECIDE_STATE, group = "hungry", blocks = rule("hunger", Comparison.GREATER, 0f, "hunting")),
        ),
    )

    /**
     * What a [chaser] chases and a [stalker] stalks: it counts the frames it was chased for, and removes itself once it
     * has no `hp`.
     */
    val prey = ActorTypeDefinition(
        name = "Prey",
        properties = numbers("scares") + PropertyDefinition.Number("hp", 1f),
        events = listOf(
            EventDefinition(
                EventType.EVERY_FRAME,
                blocks = listOf(BlockDefinition.If(ConditionDefinition.Number("hp", Comparison.LESS_OR_EQUAL)), BlockDefinition.RemoveSelf, BlockDefinition.End),
            ),
        ),
    )

    /**
     * A state carrying an Actor: while it has an appetite, a rule hands `chasing` the nearest [prey], which the state's
     * Events reach as their other Actor, and it counts how often the state started and ended.
     */
    val chaser = ActorTypeDefinition(
        name = "Chaser",
        states = listOf("waiting", "chasing"),
        carriedActors = listOf(CarriedActor(state = "chasing", name = "prey", actorType = "Prey")),
        properties = numbers("appetite", "chasesStarted", "chasesEnded"),
        events = listOf(
            EventDefinition(
                EventType.DECIDE_STATE,
                blocks = listOf(
                    BlockDefinition.If(ConditionDefinition.Number("appetite")),
                    BlockDefinition.WithActors("Prey", which = WhichActors.NEAREST),
                    BlockDefinition.SwitchState("chasing"),
                    BlockDefinition.End,
                    BlockDefinition.End,
                    BlockDefinition.SwitchState("waiting"),
                ),
            ),
            EventDefinition(EventType.STATE_STARTED, state = "chasing", blocks = listOf(BlockDefinition.ChangeNumber("chasesStarted"))),
            EventDefinition(EventType.STATE_ENDED, state = "chasing", blocks = listOf(BlockDefinition.ChangeNumber("chasesEnded"), BlockDefinition.Stop())),
            EventDefinition(
                EventType.EVERY_FRAME,
                state = "chasing",
                blocks = listOf(BlockDefinition.ChangeNumber("scares", manager = "Prey"), BlockDefinition.MoveTowardsOther(NumberValue.Fixed(CHASING_SPEED))),
            ),
        ),
    )

    /**
     * A child whose Event limited to the carrying state runs its parent's and then its own, with the Actor carried.
     */
    val pouncer = ActorTypeDefinition(
        name = "Pouncer",
        parent = "Chaser",
        events = listOf(
            EventDefinition(
                EventType.EVERY_FRAME,
                state = "chasing",
                blocks = listOf(BlockDefinition.RunParentEvent, BlockDefinition.ChangeNumber("scares", NumberValue.Fixed(POUNCER_SCARES - 1f), manager = "Prey")),
            ),
        ),
    )

    /**
     * A carrying state its rule keeps for [MINIMUM_SECONDS], in a type keeping the seconds it has been in its state. It
     * also reads the state of the nearest [guard] and the time it has been in it, both as a Guard, which it is, and as a
     * [sentry], which it isn't.
     */
    val stalker = ActorTypeDefinition(
        name = "Stalker",
        states = listOf("waiting", "stalking"),
        carriedActors = listOf(CarriedActor(state = "stalking", actorType = "Prey")),
        properties = numbers("appetite", "seconds", "guardSeconds", "sentrySeconds", "alertFrames", "sentryAlertFrames"),
        events = listOf(
            EventDefinition(
                EventType.DECIDE_STATE,
                blocks = listOf(
                    BlockDefinition.If(ConditionDefinition.Number("appetite")),
                    BlockDefinition.WithActors("Prey", which = WhichActors.NEAREST),
                    BlockDefinition.SwitchState("stalking", NumberValue.Fixed(MINIMUM_SECONDS)),
                    BlockDefinition.End,
                    BlockDefinition.End,
                    BlockDefinition.SwitchState("waiting"),
                ),
            ),
            EventDefinition(EventType.EVERY_FRAME, state = "stalking", blocks = listOf(BlockDefinition.ChangeNumber("scares", manager = "Prey"))),
            EventDefinition(
                EventType.EVERY_FRAME,
                blocks = listOf(
                    BlockDefinition.SetNumber("seconds", NumberValue.TimeInState()),
                    BlockDefinition.WithActors("Guard", which = WhichActors.NEAREST),
                    BlockDefinition.SetNumber("guardSeconds", NumberValue.TimeInState("Guard")),
                    BlockDefinition.SetNumber("sentrySeconds", NumberValue.TimeInState("Sentry")),
                    BlockDefinition.If(ConditionDefinition.InState("alert", actorType = "Guard")),
                    BlockDefinition.ChangeNumber("alertFrames"),
                    BlockDefinition.End,
                    BlockDefinition.If(ConditionDefinition.InState("alert", actorType = "Sentry")),
                    BlockDefinition.ChangeNumber("sentryAlertFrames"),
                    BlockDefinition.End,
                    BlockDefinition.End,
                ),
            ),
        ),
    )

    /**
     * States switching to each other as they start until it is calm, the first of them as it is added.
     */
    val fidget = ActorTypeDefinition(
        name = "Fidget",
        states = listOf("left", "right"),
        properties = numbers("calm", "starts"),
        events = listOf(
            EventDefinition(EventType.STATE_STARTED, state = "left", blocks = listOf(BlockDefinition.ChangeNumber("starts")) + switchIf("calm", Comparison.EQUAL, 0f, "right")),
            EventDefinition(EventType.STATE_STARTED, state = "right", blocks = listOf(BlockDefinition.ChangeNumber("starts"), BlockDefinition.SwitchState("left"))),
        ),
    )

    /**
     * More states than may start after each other at first, each switching to the next as it starts, once ordered to begin.
     */
    val relay = ActorTypeDefinition(
        name = "Relay",
        states = List(RELAY_STATES) { "leg$it" },
        properties = numbers("order", "starts"),
        events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = order(1, "leg1"))) + (1 until RELAY_STATES).map { leg ->
            EventDefinition(
                EventType.STATE_STARTED,
                state = "leg$leg",
                blocks = listOf(BlockDefinition.ChangeNumber("starts")) + if (leg == RELAY_STATES - 1) emptyList() else listOf(BlockDefinition.SwitchState("leg${leg + 1}")),
            )
        },
    )

    val all: List<BlockTypeDefinition> = listOf(guard, sentry, scout, animal, deer, fox, prey, chaser, pouncer, stalker, fidget, relay)

    /**
     * How many states a [relay] has.
     */
    const val RELAY_STATES = 40

    /**
     * How long the rules that keep their state do.
     */
    const val MINIMUM_SECONDS = 0.5f

    /**
     * How fast a [chaser] goes after what it chases, in scene units per second.
     */
    const val CHASING_SPEED = 100f

    /**
     * By how much a [pouncer] raises the `scares` of what it chases each frame, where a [chaser] does by 1.
     */
    const val POUNCER_SCARES = 10f

    /**
     * The Blocks switching to [state] while the number Property called [property] compares to [value] as asked: a rule in
     * a Decide the state Event, which keeps the state for [minimumSeconds], if any.
     */
    private fun switchIf(property: String, comparison: Comparison, value: Float, state: String, minimumSeconds: Float? = null) = listOf(
        BlockDefinition.If(ConditionDefinition.Number(property, comparison, NumberValue.Fixed(value))),
        BlockDefinition.SwitchState(state, minimumSeconds?.let(NumberValue::Fixed)),
        BlockDefinition.End,
    )

    private fun rule(property: String, comparison: Comparison, value: Float, state: String, minimumSeconds: Float? = null) =
        switchIf(property, comparison, value, state, minimumSeconds)

    /**
     * The Blocks switching to [state] once the `order` Property is [number].
     */
    private fun order(number: Int, state: String) = order(number, BlockDefinition.SwitchState(state))
}
