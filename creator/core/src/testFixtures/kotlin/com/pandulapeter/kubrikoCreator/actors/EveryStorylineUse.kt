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
 * Every way of telling a story: storylines of beats with every Block a beat has, unfinished ones too, with and without a journal text and
 * Blocks; and every condition about them, about one that doesn't exist too, in a type of its own, in a Manager type, and in the
 * storylines themselves.
 */
object EveryStorylineUse {
    private const val FIRST = "Opening"
    private const val LAST = "Epilogue"
    private const val OTHER = "FindTheCat"
    private const val NOBEAT = "NoSuchBeat"

    private val checks = listOf(FIRST, OTHER, NOBEAT, "").flatMap { beat ->
        BeatCheck.entries.flatMap { check -> listOf(true, false).flatMap { listOf(BlockDefinition.If(ConditionDefinition.Beat(beat, check, it)), BlockDefinition.End) } }
    }

    private val waiting = listOf("Hit", "Unheard", "NoSuchEvent", "", "Hit").map { TimeBlock.WaitForEvent(it) }

    private val going = listOf(LAST, OTHER, NOBEAT, "").flatMap { beat ->
        listOf(BlockDefinition.If(ConditionDefinition.Chance()), StoryBlock.GoToBeat(beat), BlockDefinition.End, BlockDefinition.WithActors("EveryParent"), StoryBlock.GoToBeat(beat), StoryBlock.EndStory, BlockDefinition.End)
    }

    private val main = ManagerTypeDefinition(
        name = "EveryStory",
        properties = listOf(PropertyDefinition.Number("ore"), PropertyDefinition.Toggle("isForged")),
        events = listOf(
            EventDefinition(EventType.BEAT, name = FIRST, description = "It begins", page = "story", startingScene = "main", journal = "Bring {ore} \"ore\" to {EveryManager.title}, 100%", locals = listOf(PropertyDefinition.Number("rounds")), blocks = waiting + checks + going),
            EventDefinition(EventType.BEAT, name = "Empty"),
            EventDefinition(EventType.BEAT, name = "Endless", journal = "Wait", blocks = listOf(TimeBlock.RepeatForever, TimeBlock.Wait(), BlockDefinition.End)),
            EventDefinition(EventType.BEAT, name = LAST, journal = " ", blocks = listOf(BlockDefinition.SetToggle("isForged"), StoryBlock.EndStory)),
            // One beside its beats, reacting to them.
            EventDefinition(EventType.EVERY_FRAME, blocks = checks),
        ),
    )

    private val side = ManagerTypeDefinition(name = "EverySideStory", events = listOf(EventDefinition(EventType.BEAT, name = OTHER, blocks = listOf(TimeBlock.WaitUntil(ConditionDefinition.Beat(LAST, BeatCheck.REACHED))))))

    val types: List<BlockTypeDefinition> = listOf(main, side)

    /**
     * The Events of the type of its own.
     */
    val events: List<EventDefinition> = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = checks), EventDefinition(EventType.ROUTINE, routine = "listen", blocks = waiting + BlockDefinition.WithActors("EveryParent") + waiting + BlockDefinition.End))

    val managerEvents: List<EventDefinition> = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = checks), EventDefinition(EventType.ROUTINE, routine = "listen", blocks = waiting))
}
