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
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.StoryBlock
import com.pandulapeter.kubrikoCreator.actors.TimeBlock
import com.pandulapeter.kubrikoCreator.actors.sentences.SentenceWriter
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandExecutor
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.LookupProblem
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.actorTypes.AddBlock
import com.pandulapeter.kubrikoCreator.commands.actorTypes.AddEvent
import com.pandulapeter.kubrikoCreator.commands.actorTypes.EditProperty
import com.pandulapeter.kubrikoCreator.commands.actorTypes.InsertEvent
import com.pandulapeter.kubrikoCreator.commands.actorTypes.RemoveProperty
import com.pandulapeter.kubrikoCreator.commands.actorTypes.WrittenPageReader
import com.pandulapeter.kubrikoCreator.commands.actorTypes.scopeOf
import com.pandulapeter.kubrikoCreator.commands.assertRoundTrip
import com.pandulapeter.kubrikoCreator.commands.commandContext
import com.pandulapeter.kubrikoCreator.commands.folders.FolderGroup
import com.pandulapeter.kubrikoCreator.commands.folders.RenameFolder
import com.pandulapeter.kubrikoCreator.commands.scenes.DeleteScene
import com.pandulapeter.kubrikoCreator.commands.scenes.RenameScene
import com.pandulapeter.kubrikoCreator.commands.screenplay.CreatePage
import com.pandulapeter.kubrikoCreator.commands.screenplay.DeletePage
import com.pandulapeter.kubrikoCreator.commands.screenplay.MovePage
import com.pandulapeter.kubrikoCreator.commands.testScope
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
    fun eachTextOfABeatIsAStepOfItsOwnThatLeavesTheOther() = runTest {
        val context = context()
        val executor = CommandExecutor(context, testScope())
        fun texts() = context.beats()[0].let { it.description to it.journal }
        listOf("It", "It begins").forEach { executor.execute(Invocation(SetBeatTexts, SetBeatTexts.Input("Opening", description = it))) }
        listOf("Get", "Get ready.").forEach { executor.execute(Invocation(SetBeatTexts, SetBeatTexts.Input("Opening", journal = it))) }
        assertEquals<Pair<String?, String?>>("It begins" to "Get ready.", texts())
        assertEquals(2, executor.history.value.undoable.size)
        executor.step(isUndo = true)
        assertEquals<Pair<String?, String?>>("It begins" to null, texts())
    }

    @Test
    fun theFactsOfABeatChosenTwiceAreTwoSteps() = runTest {
        val context = commandContext(story.copy(properties = listOf(PropertyDefinition.Number("ore"))))
        val executor = CommandExecutor(context, testScope())
        listOf(1f, 2f).forEach { executor.execute(Invocation(SetBeatFacts, SetBeatFacts.Input("Closing", listOf(PropertyDefinition.Number("ore", it))))) }
        assertEquals(2, executor.history.value.undoable.size)
        executor.step(isUndo = true)
        assertEquals<List<PropertyDefinition>?>(listOf(PropertyDefinition.Number("ore", 1f)), context.beats()[1].startingFacts)
    }

    @Test
    fun aCopiedBeatMayShareItsNameWithACustomBlockOfItsStoryline() = runTest {
        val context = commandContext(story.copy(events = story.events + EventDefinition(EventType.CUSTOM_BLOCK, name = "middle")))
        val copied = Invocation(InsertEvent, InsertEvent.Input("Story", 1, EventDefinition(EventType.BEAT, name = "Middle")))
        assertEquals(listOf<String?>("Opening", "Middle", "Closing", "middle"), context.assertRoundTrip(copied) { context.beats().map { it.name } })
    }

    @Test
    fun aBeatNamesThePageThatDescribesItWhichItFollows() = runTest {
        val context = context()
        fun page() = context.beats()[0].page
        assertEquals(LookupProblem.PAGE_MISSING, SetBeatPage.validate(context, SetBeatPage.Input("Opening", "acts/first"))?.reason)
        CreatePage.apply(context, CreatePage.Input("acts/first", "# The first act\n\nIt begins.\n"))
        assertEquals<String?>("acts/first", context.assertRoundTrip(Invocation(SetBeatPage, SetBeatPage.Input("Opening", "acts/first"))) { page() })
        assertEquals<String?>("start", context.assertRoundTrip(Invocation(MovePage, MovePage.Input("acts/first", "start"))) { page() })
        MovePage.apply(context, MovePage.Input("start", "acts/first"))
        assertEquals<String?>("parts/first", context.assertRoundTrip(Invocation(RenameFolder, RenameFolder.Input(FolderGroup.PAGES, "acts", "parts"))) { page() })
        assertNull(context.assertRoundTrip(Invocation(DeletePage, DeletePage.Input("parts/first"))) { page() }, "Its page is gone.")
        SetBeatPage.apply(context, SetBeatPage.Input("Opening"))
        assertNull(page())
        assertEquals(Rejection(PlacementProblem.PAGE_NOT_ALLOWED), InsertEvent.validate(context, InsertEvent.Input("Story", 0, EventDefinition(EventType.EVERY_FRAME, page = "start"))))
    }

    @Test
    fun theFactsABeatStartsWithAreItsStorylinesAndFollowThem() = runTest {
        val context = commandContext(story.copy(properties = listOf(PropertyDefinition.Number("ore"), PropertyDefinition.Toggle("isMet"))), side)
        fun facts() = context.beats()[1].startingFacts
        val met = PropertyDefinition.Toggle("isMet", true)
        assertEquals<List<PropertyDefinition>?>(listOf(met), context.assertRoundTrip(Invocation(SetBeatFacts, SetBeatFacts.Input("Closing", listOf(PropertyDefinition.Number("ore"), met)))) { facts() }, "Only what differs is kept.")
        fun problemOf(vararg facts: PropertyDefinition) = SetBeatFacts.validate(context, SetBeatFacts.Input("Closing", facts.toList()))?.reason
        assertEquals(LookupProblem.ACTOR_PROPERTY_MISSING, problemOf(PropertyDefinition.Number("gold")))
        assertEquals(CommandProblem.PROPERTY_VALUE_INVALID, problemOf(PropertyDefinition.Number("isMet")))
        assertEquals(CommandProblem.PROPERTY_VALUE_INVALID, problemOf(met, met))
        assertEquals(CommandProblem.NUMBER_INVALID, problemOf(PropertyDefinition.Number("ore", Float.NaN)))
        assertEquals(Rejection(PlacementProblem.STARTING_FACTS_NOT_ALLOWED), InsertEvent.validate(context, InsertEvent.Input("Story", 0, EventDefinition(EventType.EVERY_FRAME, startingFacts = emptyList()))))
        assertEquals<List<PropertyDefinition>?>(listOf(PropertyDefinition.Toggle("knowsHim", true)), context.assertRoundTrip(Invocation(EditProperty, EditProperty.Input("Story", "isMet", PropertyDefinition.Toggle("knowsHim")))) { facts() })
        assertEquals<List<PropertyDefinition>?>(emptyList(), context.assertRoundTrip(Invocation(InsertEvent, InsertEvent.Input("SideStory", 0, context.beats()[1]))) { context.beats("SideStory")[0].startingFacts })
        assertEquals<List<PropertyDefinition>?>(emptyList(), context.assertRoundTrip(Invocation(RemoveProperty, RemoveProperty.Input("Story", "knowsHim"))) { facts() })
        assertNull(context.assertRoundTrip(Invocation(SetBeatFacts, SetBeatFacts.Input("Closing"))) { facts() })
    }

    @Test
    fun theSceneABeatIsPlayedInFollowsTheScene() = runTest {
        val context = context()
        context.scenes.write("forge", emptyList())
        fun scene() = context.beats()[1].startingScene
        assertEquals(LookupProblem.SCENE_MISSING, SetBeatFacts.validate(context, SetBeatFacts.Input("Closing", scene = "mill"))?.reason)
        assertEquals<String?>("forge", context.assertRoundTrip(Invocation(SetBeatFacts, SetBeatFacts.Input("Closing", scene = "forge"))) { scene() })
        assertEquals<String?>("smithy", context.assertRoundTrip(Invocation(RenameScene, RenameScene.Input("forge", "smithy"))) { scene() })
        assertNull(context.assertRoundTrip(Invocation(DeleteScene, DeleteScene.Input("smithy"))) { scene() }, "Its Scene is gone.")
        assertEquals(Rejection(PlacementProblem.STARTING_FACTS_NOT_ALLOWED), InsertEvent.validate(context, InsertEvent.Input("Story", 0, EventDefinition(EventType.EVERY_FRAME, startingScene = "forge"))))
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
