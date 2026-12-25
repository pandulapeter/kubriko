/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands.storylines

import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.ConditionDefinition
import com.pandulapeter.kubrikoCreator.actors.CustomEventDefinition
import com.pandulapeter.kubrikoCreator.actors.DefinitionKinds
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.KeyChoice
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.NameProblem
import com.pandulapeter.kubrikoCreator.actors.PlacementProblem
import com.pandulapeter.kubrikoCreator.actors.StoryBlock
import com.pandulapeter.kubrikoCreator.actors.TimeBlock
import com.pandulapeter.kubrikoCreator.actors.sentences.SentenceWriter
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.LookupProblem
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.actorTypes.AddBlock
import com.pandulapeter.kubrikoCreator.commands.actorTypes.AddEvent
import com.pandulapeter.kubrikoCreator.commands.actorTypes.InsertEvent
import com.pandulapeter.kubrikoCreator.commands.actorTypes.WrittenPageReader
import com.pandulapeter.kubrikoCreator.commands.actorTypes.scopeOf
import com.pandulapeter.kubrikoCreator.commands.assertRoundTrip
import com.pandulapeter.kubrikoCreator.commands.commandContext
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import com.pandulapeter.kubrikoCreator.foundation.english
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

@OptIn(EditorMutation::class)
class StorylineCommandsTest {
    private val story = ManagerTypeDefinition(
        "Story",
        events = listOf(
            EventDefinition(EventType.BEAT, name = "Opening", blocks = listOf(StoryBlock.GoToBeat("Closing"))),
            EventDefinition(EventType.BEAT, name = "Closing"),
        ),
    )
    private val side = ManagerTypeDefinition("SideStory", events = listOf(EventDefinition(EventType.BEAT, name = "FindTheCat")))
    private val villager = ActorTypeDefinition("Villager", events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.If(ConditionDefinition.Beat("Closing")), BlockDefinition.RemoveSelf, BlockDefinition.End))))

    private fun TestScope.context(): CommandContext = commandContext(story, side, villager).also { it.blockTypes!!.replaceDefinitions(DefinitionKinds.CUSTOM_EVENTS, put = listOf(CustomEventDefinition("News"))) }

    private fun CommandContext.beats(storyline: String = "Story") = blockTypes!![storyline]!!.events

    @Test
    fun aBeatIsAddedUnderANameNoStorylineHas() = runTest {
        val context = context()
        assertEquals("Beat", context.assertRoundTrip(Invocation(AddEvent, AddEvent.Input("SideStory", EventType.BEAT))) { context.beats("SideStory").last().name })
        assertEquals(Rejection(NameProblem.BEAT_TAKEN), AddEvent.validate(context, AddEvent.Input("SideStory", EventType.BEAT, name = "OPENING")))
        assertEquals(Rejection(PlacementProblem.EVENT_BEAT_IN_ACTOR_TYPE), AddEvent.validate(context, AddEvent.Input("Villager", EventType.BEAT, name = "Middle")))
        val copied = context.assertRoundTrip(Invocation(InsertEvent, InsertEvent.Input("Story", 1, story.events[0].copy(journal = "Begin")))) { context.beats()[1] }
        assertEquals("Opening2" to "Begin", copied.name to copied.journal)
        assertEquals(Rejection(PlacementProblem.JOURNAL_NOT_ALLOWED), InsertEvent.validate(context, InsertEvent.Input("Story", 0, EventDefinition(EventType.EVERY_FRAME, journal = "Hm"))))
    }

    @Test
    fun renamingABeatReachesWhatNamesIt() = runTest {
        val context = context()
        val (names, blocks) = context.assertRoundTrip(Invocation(RenameBeat, RenameBeat.Input("Closing", "Epilogue"))) { context.beats().map { it.name } to listOf(context.beats()[0].blocks.single(), context.beats("Villager")[0].blocks.first()) }
        assertEquals(listOf<String?>("Opening", "Epilogue"), names)
        assertEquals(listOf(StoryBlock.GoToBeat("Epilogue"), BlockDefinition.If(ConditionDefinition.Beat("Epilogue"))), blocks)
        assertEquals(Rejection(NameProblem.BEAT_TAKEN), RenameBeat.validate(context, RenameBeat.Input("Epilogue", "FindTheCat")))
        assertEquals(LookupProblem.BEAT_UNKNOWN, RenameBeat.validate(context, RenameBeat.Input("Middle", "Center"))?.reason)
    }

    @Test
    fun deletingABeatTakesTheBlocksNamingItWithIt() = runTest {
        val context = context()
        val (beats, blocks) = context.assertRoundTrip(Invocation(DeleteBeat, DeleteBeat.Input("Closing"))) { context.beats().map { it.name to it.blocks } to context.beats("Villager")[0].blocks }
        assertEquals(listOf<Pair<String?, List<BlockDefinition>>>("Opening" to emptyList()), beats)
        assertEquals(emptyList(), blocks)
    }

    @Test
    fun aBeatIsDescribedAndBlankTextsAreNone() = runTest {
        val context = context()
        fun texts() = context.beats()[0].let { it.description to it.journal }
        assertEquals<Pair<String?, String?>>("It begins" to "Get ready.", context.assertRoundTrip(Invocation(SetBeatTexts, SetBeatTexts.Input("Opening", "It begins", "Get ready."))) { texts() })
        assertEquals<Pair<String?, String?>>(null to null, context.assertRoundTrip(Invocation(SetBeatTexts, SetBeatTexts.Input("Opening", " ", ""))) { texts() })
    }

    @Test
    fun aBlockThatCantWorkInTheStorylineIsRefused() = runTest {
        val context = context()
        fun problemOf(typeName: String, eventIndex: Int, block: BlockDefinition, index: Int = 0) = AddBlock.validate(context, AddBlock.Input(typeName, eventIndex, block, index))?.reason
        assertNull(problemOf("Story", 1, StoryBlock.GoToBeat("Opening")))
        assertNull(problemOf("Story", 1, StoryBlock.GoToBeat()), "What isn't chosen yet is allowed.")
        assertEquals(PlacementProblem.BEAT_OF_ANOTHER_STORYLINE, problemOf("Story", 1, StoryBlock.GoToBeat("FindTheCat")))
        assertEquals(LookupProblem.BEAT_UNKNOWN_SIMILAR, problemOf("Story", 1, StoryBlock.GoToBeat("Openin")))
        assertEquals(PlacementProblem.BLOCK_OUTSIDE_BEAT, problemOf("Villager", 0, StoryBlock.EndStory))
        assertEquals(LookupProblem.BEAT_UNKNOWN, problemOf("Villager", 0, BlockDefinition.If(ConditionDefinition.Beat("Middle"))))
        assertNull(problemOf("Story", 1, TimeBlock.WaitForEvent("News")))
        assertEquals(LookupProblem.CUSTOM_EVENT_UNKNOWN, problemOf("Story", 1, TimeBlock.WaitForEvent("Harvest")))
        assertEquals(PlacementProblem.BLOCK_TAKES_TIME_OUTSIDE_ROUTINE, problemOf("Villager", 0, TimeBlock.WaitForEvent("News")))
    }

    @Test
    fun aPastedStoryGoesOnWithTheBeatsWrittenWithIt() = runTest {
        val context = context()
        val beats = listOf(EventDefinition(EventType.BEAT, name = "Middle", blocks = listOf(StoryBlock.GoToBeat("Ending"))), EventDefinition(EventType.BEAT, name = "Ending"))
        val scope = context.scopeOf(story)
        val writer = SentenceWriter(scope.forEvent(beats[0]).copy(managerTypes = listOf(story.copy(events = story.events + beats))))
        val text = listOf(writer.headingOf(beats[0]).english, "    " + writer.sentenceOf(beats[0].blocks.single()).english, writer.headingOf(beats[1]).english).joinToString("\n")
        val page = WrittenPageReader(story, scope, KeyChoice::composeKeyName).read(text, into = null, gap = 0)
        assertEquals(beats, page.parts.map { it.event }, text)
    }
}
