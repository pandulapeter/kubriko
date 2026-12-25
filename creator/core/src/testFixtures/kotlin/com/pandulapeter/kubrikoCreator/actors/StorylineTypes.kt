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
 * The types the behavior tests of storylines play: a story the test moves on with its facts and a custom Event ([chronicle]), and one who
 * watches it from outside and sends that Event ([bard]).
 */
object StorylineTypes {

    /**
     * Counts what each of its beats does. It waits for `ready` in its first, for [NEWS] in its second, goes through one without
     * Blocks, and in the fourth goes where `path` says: back to the second (1), past a beat to the last (2), or to the end (3).
     */
    val chronicle = ManagerTypeDefinition(
        name = "Chronicle",
        properties = numbers("ready", "opened", "heard", "path", "detours", "closed"),
        events = listOf(
            EventDefinition(EventType.BEAT, name = "Opening", journal = "Get ready.", blocks = listOf(BlockDefinition.ChangeNumber("opened"), TimeBlock.WaitUntil(ConditionDefinition.Number("ready", Comparison.EQUAL, NumberValue.Fixed(1f))))),
            EventDefinition(EventType.BEAT, name = "Listening", journal = "Heard so far: {heard}", blocks = listOf(TimeBlock.WaitForEvent(NEWS), BlockDefinition.ChangeNumber("heard"))),
            EventDefinition(EventType.BEAT, name = "Passing"),
            EventDefinition(
                EventType.BEAT,
                name = "Crossroads",
                blocks = listOf(
                    TimeBlock.WaitUntil(ConditionDefinition.Number("path", Comparison.GREATER)),
                    BlockDefinition.If(ConditionDefinition.Number("path", Comparison.EQUAL, NumberValue.Fixed(1f))),
                    BlockDefinition.SetNumber("path"),
                    StoryBlock.GoToBeat("Listening"),
                    BlockDefinition.End,
                    BlockDefinition.If(ConditionDefinition.Number("path", Comparison.EQUAL, NumberValue.Fixed(2f))),
                    StoryBlock.GoToBeat("Closing"),
                    BlockDefinition.End,
                    StoryBlock.EndStory,
                ),
            ),
            EventDefinition(EventType.BEAT, name = "Detour", blocks = listOf(BlockDefinition.ChangeNumber("detours"))),
            EventDefinition(EventType.BEAT, name = "Closing", journal = "It is told.", blocks = listOf(TimeBlock.Wait(NumberValue.Fixed(0.5f)), BlockDefinition.ChangeNumber("closed"))),
        ),
    )

    /**
     * A second story, whose first beat is over once `told` is anything, at once if it is so from the start.
     */
    val fable = ManagerTypeDefinition(
        name = "Fable",
        properties = numbers("told"),
        events = listOf(
            EventDefinition(EventType.BEAT, name = "Murmur", blocks = listOf(TimeBlock.WaitUntil(ConditionDefinition.Number("told", Comparison.GREATER)))),
            EventDefinition(EventType.BEAT, name = "Tale", blocks = listOf(TimeBlock.WaitUntil(ConditionDefinition.Number("told", Comparison.EQUAL, NumberValue.Fixed(9f))))),
        ),
    )

    /**
     * Notes on every frame what it can tell of the story's second beat, and sends [NEWS] on its order.
     */
    val bard = ActorTypeDefinition(
        name = "Bard",
        properties = numbers("order", "isListening", "hasListened", "isPast", "waited"),
        events = listOf(
            EventDefinition(
                EventType.EVERY_FRAME,
                blocks = noted("isListening", BeatCheck.AT) + noted("hasListened", BeatCheck.REACHED) + noted("isPast", BeatCheck.FINISHED) + order(1, BlockDefinition.SendEvent(NEWS)) + order(2, RoutineBlock.StartRoutine("listen")),
            ),
            EventDefinition(EventType.ROUTINE, routine = "listen", blocks = listOf(TimeBlock.WaitForEvent(NEWS), BlockDefinition.ChangeNumber("waited"))),
        ),
    )

    /**
     * A bard hearing [NEWS] itself too (`heard`), in place of its parent.
     */
    val skald = ActorTypeDefinition(
        name = "Skald",
        parent = bard.name,
        properties = numbers("heard"),
        events = listOf(EventDefinition(EventType.CUSTOM_EVENT, customEvent = NEWS, blocks = listOf(BlockDefinition.ChangeNumber("heard")))),
    )

    val all: List<BlockTypeDefinition> = listOf(chronicle, fable, bard, skald)

    val customEvents: List<CustomEventDefinition> = listOf(CustomEventDefinition(NEWS))

    /**
     * [TAVERN] gives the [chronicle] what it has heard, and the [fable] what it has told.
     */
    val scenes: Map<String, List<SceneActorEntry>> = mapOf(
        TAVERN to listOf(
            SceneActorEntry(typeId = chronicle.name, state = """{"heard":7.0}""", id = "chronicle"),
            SceneActorEntry(typeId = fable.name, state = """{"told":4.0}""", id = "fable"),
        ),
    )
    const val TAVERN = "Tavern"

    private fun noted(property: String, check: BeatCheck) = listOf(
        BlockDefinition.SetNumber(property),
        BlockDefinition.If(ConditionDefinition.Beat("Listening", check)),
        BlockDefinition.SetNumber(property, NumberValue.Fixed(1f)),
        BlockDefinition.End,
    )

    private const val NEWS = "News"
}
