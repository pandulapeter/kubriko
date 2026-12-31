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
 * The types of the behavior tests about sleeping far off screen, and the one that nudges and calls them wherever they are.
 */
object SleepingTypes {

    /**
     * Counts what it does: its `frames`, `naps` of [NAP_SECONDS] in its state's routine, the `rings` of a Timer order 1 starts,
     * the times it is bumped, called, and hears Space pressed, and those it came into and left the reach of what interacts.
     */
    val dreamer = ActorTypeDefinition(
        name = "Dreamer",
        shape = ActorShape.RECTANGLE,
        width = SIZE,
        height = SIZE,
        sleepsFarAway = true,
        states = listOf("dreaming"),
        properties = numbers("order", "frames", "naps", "rings", "bumps", "calls", "presses", "releases", "arrivals", "departures"),
        events = listOf(
            EventDefinition(EventType.EVERY_FRAME, blocks = counting("frames") + order(1, BlockDefinition.StartTimer("ring", NumberValue.Fixed(NAP_SECONDS)))),
            EventDefinition(EventType.STATE_ROUTINE, state = "dreaming", blocks = listOf(TimeBlock.RepeatForever, TimeBlock.Wait(NumberValue.Fixed(NAP_SECONDS))) + counting("naps") + BlockDefinition.End),
            EventDefinition(EventType.TIMER_FINISHED, timer = "ring", blocks = counting("rings")),
            EventDefinition(EventType.COLLISION, otherActorType = "Rouser", blocks = counting("bumps")),
            EventDefinition(EventType.CUSTOM_EVENT, customEvent = CALL, blocks = counting("calls")),
            EventDefinition(EventType.KEY_PRESSED, key = KeyChoice.SPACE, blocks = counting("presses")),
            EventDefinition(EventType.KEY_RELEASED, key = KeyChoice.SPACE, blocks = counting("releases")),
            EventDefinition(EventType.OFFER_INTERACTION, blocks = listOf(OfferInteraction(TextValue.Fixed("Wake"), NumberValue.Fixed(REACH)))),
            EventDefinition(EventType.IN_REACH, blocks = counting("arrivals")),
            EventDefinition(EventType.OUT_OF_REACH, blocks = counting("departures")),
        ),
    )

    /**
     * Solid, with nothing to do but count the frames a [rouser] hits it, so only its sleeping makes it updated.
     */
    val stone = ActorTypeDefinition(name = "Stone", shape = ActorShape.RECTANGLE, width = SIZE, height = SIZE, isSolid = true, sleepsFarAway = true, properties = numbers("bumps"), events = listOf(EventDefinition(EventType.COLLISION, otherActorType = "Rouser", blocks = counting("bumps"))))

    /**
     * Never sleeps, counting the dreamers there are and the frames it hits one, and calls them all on order 1.
     */
    val rouser = ActorTypeDefinition(
        name = "Rouser",
        shape = ActorShape.RECTANGLE,
        width = SIZE,
        height = SIZE,
        properties = numbers("order", "dreamers", "bumps"),
        events = listOf(
            EventDefinition(
                EventType.EVERY_FRAME,
                blocks = listOf(BlockDefinition.SetNumber("dreamers", NumberValue.ActorsWithin("Dreamer", NumberValue.Fixed(REACH)))) + order(1, BlockDefinition.SendEvent(CALL, EventReceivers.ACTORS_OF_TYPE, "Dreamer")),
            ),
            EventDefinition(EventType.COLLISION, otherActorType = "Dreamer", blocks = counting("bumps")),
        ),
    )

    /**
     * A family of which only the child sleeps.
     */
    val watchman = ActorTypeDefinition(name = "Watchman", properties = numbers("frames"), events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = counting("frames"))))
    val dozer = ActorTypeDefinition(name = "Dozer", parent = "Watchman", sleepsFarAway = true)

    /**
     * Comes to the middle of the Scene as it starts, wherever it was placed, and counts its `frames` and the times it hears Space.
     */
    val swallow = ActorTypeDefinition(
        name = "Swallow",
        sleepsFarAway = true,
        properties = numbers("frames", "presses"),
        events = listOf(
            EventDefinition(EventType.ADDED_TO_SCENE, blocks = listOf(BlockDefinition.JumpTo(NumberValue.Fixed(0f), NumberValue.Fixed(0f)))),
            EventDefinition(EventType.EVERY_FRAME, blocks = counting("frames")),
            EventDefinition(EventType.KEY_PRESSED, key = KeyChoice.SPACE, blocks = counting("presses")),
        ),
    )

    val all = listOf(dreamer, stone, rouser, watchman, dozer, swallow)

    val customEvents = listOf(CustomEventDefinition(CALL))

    private fun counting(property: String): List<BlockDefinition> = listOf(BlockDefinition.ChangeNumber(property))

    private const val CALL = "Rouse"
    const val SIZE = 40f
    const val NAP_SECONDS = 0.5f
    const val REACH = 10_000f
}
