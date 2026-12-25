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

import kotlin.test.Test
import kotlin.test.assertEquals

class StoryFactsTest {

    @Test
    fun eachComparisonSetsTheNearestValueItIsTrueOf() {
        mapOf(
            Comparison.LESS to 2f,
            Comparison.LESS_OR_EQUAL to 3f,
            Comparison.EQUAL to 3f,
            Comparison.NOT_EQUAL to 5f,
            Comparison.GREATER_OR_EQUAL to 5f,
            Comparison.GREATER to 5f,
        ).forEach { (comparison, expected) -> assertEquals(expected, coinsAfter(start = 5f, comparison), "$comparison from above") }
        mapOf(
            Comparison.LESS to 0f,
            Comparison.LESS_OR_EQUAL to 0f,
            Comparison.EQUAL to 3f,
            Comparison.NOT_EQUAL to 0f,
            Comparison.GREATER_OR_EQUAL to 3f,
            Comparison.GREATER to 4f,
        ).forEach { (comparison, expected) -> assertEquals(expected, coinsAfter(start = 0f, comparison), "$comparison from below") }
        assertEquals(4f, coinsAfter(start = 3f, Comparison.NOT_EQUAL))
    }

    @Test
    fun whatEveryBeatBeforeItWaitsForIsSo() {
        val story = story(
            waiting("First", ConditionDefinition.Toggle("isMet")),
            waiting("Second", ConditionDefinition.Combined(listOf(ConditionDefinition.Text("title", TextValue.Fixed("Smith")), ConditionDefinition.Toggle("isMet", ToggleValue.Fixed(false), manager = "Story")))),
            waiting("Third", ConditionDefinition.Text("title", TextValue.Fixed("Smith"), isEqual = false)),
        )
        assertEquals(StoryFacts(facts(), emptyList()), StoryFacts.before("First", story))
        assertEquals(StoryFacts(facts(isMet = true), emptyList()), StoryFacts.before("Second", story))
        assertEquals(StoryFacts(facts(title = "Smith"), emptyList()), StoryFacts.before("Third", story))
    }

    @Test
    fun whatCantBeToldIsLeftToTheUser() {
        val beats = arrayOf(
            waiting("Count", ConditionDefinition.ActorCount("Cow")),
            waiting("Elsewhere", ConditionDefinition.Toggle("isMet", manager = "SideStory")),
            waiting("NotSmith", ConditionDefinition.Text("title", TextValue.Fixed(""), isEqual = false)),
            waiting("Either", ConditionDefinition.Combined(listOf(ConditionDefinition.ActorCount("Cow"), ConditionDefinition.Toggle("isMet")), isAll = false)),
            EventDefinition(EventType.BEAT, name = "Event", blocks = listOf(TimeBlock.WaitForEvent("Harvest"))),
            EventDefinition(EventType.BEAT, name = "Inside", blocks = listOf(BlockDefinition.If(ConditionDefinition.Toggle("isMet")), TimeBlock.WaitUntil(ConditionDefinition.ActorCount("Cow")), BlockDefinition.End)),
            EventDefinition(EventType.BEAT, name = "Last"),
        )
        assertEquals(StoryFacts(facts(isMet = true), listOf("Count", "Elsewhere", "NotSmith")), StoryFacts.before("Last", story(*beats)))
    }

    @Test
    fun theFactsABeatSaysItselfAreWhatTheNextOnesGoOnFrom() {
        val story = story(
            waiting("First", ConditionDefinition.ActorCount("Cow")),
            waiting("Second", ConditionDefinition.Number("coins", Comparison.GREATER, NumberValue.Fixed(3f))).copy(startingFacts = listOf(PropertyDefinition.Text("title", "Miller"), PropertyDefinition.Number("gone", 1f), PropertyDefinition.Number("isMet", 1f))),
            EventDefinition(EventType.BEAT, name = "Third"),
        )
        assertEquals(StoryFacts(facts(title = "Miller"), emptyList()), StoryFacts.at("Second", story), "What isn't the storyline's any more is left out.")
        assertEquals(StoryFacts(facts(), listOf("First")), StoryFacts.before("Second", story))
        assertEquals(StoryFacts(facts(title = "Miller", coins = 4f), emptyList()), StoryFacts.at("Third", story))
    }

    private fun coinsAfter(start: Float, comparison: Comparison): Float {
        val story = story(waiting("First", ConditionDefinition.Number("coins", comparison, NumberValue.Fixed(3f))), EventDefinition(EventType.BEAT, name = "Second")).copy(properties = listOf(PropertyDefinition.Number("coins", start)))
        return (StoryFacts.before("Second", story).facts.single() as PropertyDefinition.Number).initialValue
    }

    private fun waiting(name: String, condition: ConditionDefinition) = EventDefinition(EventType.BEAT, name = name, blocks = listOf(TimeBlock.WaitUntil(condition)))

    private fun story(vararg beats: EventDefinition) = ManagerTypeDefinition("Story", properties = facts(), events = beats.toList())

    private fun facts(coins: Float = 0f, title: String = "", isMet: Boolean = false) = listOf(PropertyDefinition.Number("coins", coins), PropertyDefinition.Text("title", title), PropertyDefinition.Toggle("isMet", isMet))
}
