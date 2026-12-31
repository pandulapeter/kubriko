/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.story

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.rightClick
import androidx.compose.ui.test.withKeyDown
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.StorylineTypes
import com.pandulapeter.kubrikoCreator.commands.actorTypes.AddEvent
import com.pandulapeter.kubrikoCreator.commands.actorTypes.MoveEvent
import com.pandulapeter.kubrikoCreator.commands.storylines.DeleteBeat
import com.pandulapeter.kubrikoCreator.commands.storylines.RenameBeat
import com.pandulapeter.kubrikoCreator.context.RelationSubject
import com.pandulapeter.kubrikoCreator.context.StorylineWays
import com.pandulapeter.kubrikoCreator.testing.saveSnapshot
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import com.pandulapeter.kubrikoCreator.ui.LocalBeatPlaying
import com.pandulapeter.kubrikoCreator.ui.LocalPlaceOpening
import com.pandulapeter.kubrikoCreator.ui.LocalUsageFinder
import com.pandulapeter.kubrikoCreator.ui.OddWindow
import com.pandulapeter.kubrikoCreator.ui.PlaceOpening
import com.pandulapeter.kubrikoCreator.ui.actorTypes.ActorTypeHighlight
import com.pandulapeter.kubrikoCreator.ui.actorTypes.EditedType
import com.pandulapeter.kubrikoCreator.ui.components.PanelLayout
import com.pandulapeter.kubrikoCreator.ui.resize
import com.pandulapeter.kubrikoCreator.ui.theme.ThemeChoice
import com.pandulapeter.kubrikoCreator.ui.withSelection
import com.pandulapeter.kubrikoCreator.workspace.Reveal
import com.pandulapeter.kubrikoCreator.workspace.RevealedPlace
import com.pandulapeter.kubrikoCreator.workspace.WorkspaceSelection
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The Story overview, rendered offscreen as the center shows it.
 */
@OptIn(ExperimentalTestApi::class)
class StoryOverviewTest {
    private var types by mutableStateOf<List<BlockTypeDefinition>>(listOf(StorylineTypes.chronicle.describing("Listening", "The town talks about the dragon", page = "story/town")))
    private val inputs = mutableListOf<Any?>()
    private val played = mutableListOf<String>()
    private val usagesAskedFor = mutableListOf<RelationSubject>()
    private var timesAsked = 0
    private val story = StoryOverviewState()
    private var isShown by mutableStateOf(true)

    private fun ManagerTypeDefinition.describing(beat: String, description: String, page: String) =
        copy(events = events.map { if (it.name == beat) it.copy(description = description, page = page) else it })

    private fun showingStory(
        width: Int = 1100,
        height: Int = 700,
        theme: ThemeChoice = ThemeChoice.DARK,
        places: PlaceOpening = PlaceOpening(),
        revealed: Reveal? = null,
        checks: ComposeUiTest.() -> Unit,
    ) = uiTest(width, height) { showStory(theme, places, revealed, checks) }

    private fun ComposeUiTest.showStory(theme: ThemeChoice, places: PlaceOpening, revealed: Reveal?, checks: ComposeUiTest.() -> Unit) {
        showing(theme) {
            CompositionLocalProvider(
                LocalPlaceOpening provides places,
                LocalBeatPlaying provides { played += it },
                LocalUsageFinder provides { usagesAskedFor += it },
                LocalStorylineCreation provides StorylineCreation(ask = { timesAsked++ }, create = { null }),
            ) {
                if (isShown) StoryOverview(
                    state = story,
                    modifier = Modifier.fillMaxSize(),
                    types = types,
                    onCommand = { invocation, onSuccess ->
                        inputs += invocation.input
                        (invocation.input as? AddEvent.Input)?.let(::add)
                        (invocation.input as? DeleteBeat.Input)?.let(::delete)
                        onSuccess()
                    },
                    onCommandIfValid = { invocation ->
                        inputs += invocation.input
                        (invocation.input as? RenameBeat.Input)?.let(::rename)
                        null
                    },
                    panelLayout = PanelLayout(emptyMap(), onSizeChange = { _, _ -> }, onSizeReset = {}),
                    revealed = revealed,
                )
            }
        }
        waitForIdle()
        checks()
    }

    private fun changeEvents(storyline: (ManagerTypeDefinition) -> Boolean = { true }, change: (List<EventDefinition>) -> List<EventDefinition>) {
        types = types.map { if (it is ManagerTypeDefinition && storyline(it)) it.copy(events = change(it.events)) else it }
    }

    private fun add(input: AddEvent.Input) = changeEvents({ it.name == input.actorType }) { events ->
        events.toMutableList().apply { add(input.index ?: size, EventDefinition(input.type, name = input.name)) }
    }

    private fun delete(input: DeleteBeat.Input) = changeEvents { events -> events.filter { it.name != input.beat } }

    private fun rename(input: RenameBeat.Input) = changeEvents { events -> events.map { if (it.name == input.oldName) it.copy(name = input.newName) else it } }

    /**
     * The row of [name] in the outline, which comes before the map.
     */
    private fun ComposeUiTest.rowOf(name: String): SemanticsNodeInteraction = onAllNodes(hasClickAction() and (hasText(name) or hasAnyDescendant(hasText(name)))).onFirst()

    /**
     * Presses [key] wherever the focus is.
     */
    private fun ComposeUiTest.press(key: Key, modifier: Key? = null) {
        onAllNodes(isRoot()).onFirst().performKeyInput { if (modifier == null) pressKey(key) else withKeyDown(modifier) { pressKey(key) } }
        waitForIdle()
    }

    /**
     * Leaves the overview for something else, and comes back to it.
     */
    private fun ComposeUiTest.leaveAndComeBack() {
        isShown = false
        waitForIdle()
        isShown = true
        waitForIdle()
    }

    private fun ComposeUiTest.chooseInMenuOf(row: String, entry: String) {
        rowOf(row).performMouseInput { rightClick() }
        waitForIdle()
        onAllNodesWithText(entry).onLast().performClick()
        waitForIdle()
    }

    @Test
    fun aGameWithoutAStorySaysWhatOneIsAndStartsOne() {
        types = listOf(ManagerTypeDefinition("Score", events = listOf(EventDefinition(EventType.EVERY_FRAME))))
        showingStory {
            onNodeWithText("No story yet.", substring = true).assertExists()
            saveSnapshot("story-empty")
            onNodeWithText("New storyline").performClick()
            assertEquals(1, timesAsked)
        }
    }

    @Test
    fun aStorylineShowsItsFactsAndItsBeatsWithWhereEachGoesOn() = showingStory {
        onNodeWithText("Facts it remembers: ready, opened, heard, path, detours, closed").assertExists()
        onNodeWithText("The town talks about the dragon").assertExists()
        onNodeWithText("Never reached").assertExists()
        onNodeWithText("End of the story").assertExists()
        rowOf("Crossroads").performClick()
        waitForIdle()
        saveSnapshot("story-branching")
        onNodeWithText("Goes on with one of these, as its Blocks decide: Listening, Closing").assertExists()
        onNodeWithText("It can end the story too").assertExists()
        rowOf("Passing").performClick()
        waitForIdle()
        onNodeWithText("Goes on with Crossroads").assertExists()
        rowOf("Closing").performClick()
        waitForIdle()
        onNodeWithText("Ends the story").assertExists()
    }

    @Test
    fun aBeatChosenOnTheMapIsTheOneChosen() = showingStory {
        onAllNodesWithText("Opening").onLast().performClick()
        waitForIdle()
        onNodeWithText("Goes on with Listening").assertExists()
        onNodeWithText("The story starts with this beat", substring = true).assertExists()
    }

    @Test
    fun severalStorylinesAreListedTogetherAndTheOneAskedForIsShown() {
        types = listOf(StorylineTypes.chronicle, StorylineTypes.fable)
        showingStory(revealed = Reveal(RevealedPlace.Storyline("Fable"))) {
            onNodeWithText("Facts it remembers: told").assertExists()
            assertEquals(2, onAllNodesWithText("Tale").fetchSemanticsNodes().size, "in the outline and on the map")
            assertEquals(1, onAllNodesWithText("Crossroads").fetchSemanticsNodes().size, "in the outline only")
            assertEquals(2, onAllNodesWithContentDescription("New beat").fetchSemanticsNodes().size)
            saveSnapshot("story-two-storylines")
        }
    }

    @Test
    fun theBeatAskedForIsSelected() = showingStory(revealed = Reveal(RevealedPlace.Storyline("Chronicle", "Crossroads"))) {
        rowOf("Crossroads").assertIsSelected()
        onNodeWithText("Goes on with one of these, as its Blocks decide: Listening, Closing").assertExists()
    }

    @Test
    fun theMapGoesUnderTheOutlineInANarrowWindow() = showingStory(width = 460, height = 900) {
        val outline = rowOf("Chronicle").fetchSemanticsNode().boundsInRoot
        val end = onNodeWithText("End of the story").fetchSemanticsNode().positionInRoot
        assertTrue(outline.width > 400f)
        assertTrue(end.y > outline.bottom)
        saveSnapshot("story-narrow")
    }

    @Test
    fun itIsReadableInTheLightTheme() = showingStory(theme = ThemeChoice.LIGHT) {
        rowOf("Listening").performClick()
        waitForIdle()
        saveSnapshot("story-light")
        onNodeWithText("Described on").assertExists()
    }

    @Test
    fun theMenuOfABeatPlaysFindsMovesAndDeletesIt() = showingStory {
        chooseInMenuOf("Listening", "Play from this beat")
        assertEquals(listOf("Listening"), played)
        chooseInMenuOf("Listening", "Find usages")
        assertEquals(listOf<RelationSubject>(RelationSubject.Beat("Listening")), usagesAskedFor)
        chooseInMenuOf("Listening", "Move up")
        chooseInMenuOf("Listening", "Move down")
        chooseInMenuOf("Listening", "Delete the beat")
        assertEquals(listOf<Any?>(MoveEvent.Input("Chronicle", 1, 0), MoveEvent.Input("Chronicle", 1, 2), DeleteBeat.Input("Listening")), inputs)
    }

    @Test
    fun aBeatsNameBeingTypedStaysWhenTheMapFoldsUnderTheOutline() = showingStory {
        rowOf("Crossroads").performClick()
        press(Key.F2)
        onNode(hasSetTextAction() and isFocused()).performTextReplacement("Waiting")
        resize(OddWindow(460, 700))
        waitForIdle()
        onNode(hasSetTextAction() and hasText("Waiting")).assertExists()
    }

    @Test
    fun theKeysMoveRenameAndDeleteTheBeatTheyAreAt() = showingStory {
        rowOf("Passing").performClick()
        press(Key.DirectionUp, Key.AltLeft)
        press(Key.Delete)
        assertEquals(listOf<Any?>(MoveEvent.Input("Chronicle", 2, 1), DeleteBeat.Input("Passing")), inputs)
        rowOf("Crossroads").assertIsSelected().assertIsFocused()
        press(Key.F2)
        onNode(hasSetTextAction() and isFocused()).performTextReplacement("Waiting")
        onNode(hasSetTextAction() and isFocused()).performKeyInput { pressKey(Key.Enter) }
        waitForIdle()
        assertEquals<Any?>(RenameBeat.Input("Crossroads", "Waiting"), inputs.last())
        rowOf("Waiting").assertIsSelected().assertIsFocused()
        press(Key.DirectionDown)
        rowOf("Detour").assertIsSelected().assertIsFocused()
    }

    @Test
    fun theKeysWalkTheOutlineAndOpenTheBeatTheyAreAt() = uiTest(width = 1100, height = 700) {
        withSelection(types) { selection ->
            showStory(ThemeChoice.DARK, PlaceOpening(selection), revealed = null) {
                rowOf("Chronicle").performClick()
                waitForIdle()
                press(Key.DirectionUp)
                rowOf("Chronicle").assertIsSelected().assertIsFocused()
                press(Key.DirectionDown)
                rowOf("Opening").assertIsSelected().assertIsFocused()
                saveSnapshot("story-walked")
                press(Key.MoveEnd)
                rowOf("Closing").assertIsSelected()
                press(Key.MoveHome)
                rowOf("Chronicle").assertIsSelected()
                press(Key.DirectionDown)
                press(Key.DirectionDown)
                press(Key.Enter)
                assertEquals<Any?>(RevealedPlace.InType("Chronicle", eventIndex = 1), selection.revealed.value?.place)
            }
        }
    }

    @Test
    fun aStorylineWhoseLastBeatIsDeletedStaysForAnotherUntilStoryIsLeft() {
        types = listOf(ManagerTypeDefinition("Quest", events = listOf(EventDefinition(EventType.BEAT, name = "Start"))))
        showingStory {
            rowOf("Start").performClick()
            press(Key.Delete)
            rowOf("Quest").assertIsSelected()
            onNodeWithText("No beats left.", substring = true).assertExists()
            saveSnapshot("story-without-beats")
            onNodeWithText("New beat").performClick()
            waitForIdle()
            assertEquals<Any?>(AddEvent.Input("Quest", EventType.BEAT, name = "Beat"), inputs.last())
            onNode(hasSetTextAction() and isFocused()).performKeyInput { pressKey(Key.Escape) }
            waitForIdle()
            rowOf("Beat").assertIsSelected().assertIsFocused()
            press(Key.Delete)
            leaveAndComeBack()
            onNodeWithText("No story yet.", substring = true).assertExists()
        }
    }

    @Test
    fun comingBackFindsTheBeatAndThePlaceItWasLeftAt() {
        types = listOf(ManagerTypeDefinition("Long", events = List(30) { EventDefinition(EventType.BEAT, name = "Beat${it + 1}") }))
        showingStory(height = 500) {
            rowOf("Long").performClick()
            press(Key.MoveEnd)
            repeat(3) { press(Key.DirectionUp) }
            rowOf("Beat27").assertIsSelected().assertIsDisplayed()
            val firstRow = story.outlineScroll.firstVisibleItemIndex
            val mapScroll = story.mapScrollDown.value
            assertTrue(firstRow > 0 && mapScroll > 0)
            leaveAndComeBack()
            rowOf("Beat27").assertIsSelected().assertIsDisplayed()
            assertEquals(firstRow, story.outlineScroll.firstVisibleItemIndex)
            assertEquals(mapScroll, story.mapScrollDown.value)
        }
    }

    @Test
    fun theDetailsOfABeatLeaveTheMapItsRoomInASmallWindow() {
        types = listOf(StorylineTypes.chronicle.describing("Listening", "The town talks about the dragon. ".repeat(12), page = "story/town"))
        showingStory(width = 460, height = 300) {
            story.select(StoryPlace("Chronicle", "Listening"))
            waitForIdle()
            saveSnapshot("story-small")
            onNodeWithText("Open the beat").assertIsDisplayed()
            val onMap = onAllNodes(hasClickAction() and hasText("Listening")).onLast().fetchSemanticsNode().boundsInRoot
            assertTrue(onMap.height > 20f, "What is seen of the beat on the map: $onMap")
        }
    }

    @Test
    fun aNewBeatGoesAfterTheOneItWasAskedForAndIsNamedAtOnce() = showingStory {
        chooseInMenuOf("Opening", "New beat after this one")
        assertEquals<Any?>(AddEvent.Input("Chronicle", EventType.BEAT, name = "Beat", index = 1), inputs.single())
        onNode(hasSetTextAction() and isFocused()).performTextReplacement("Meeting")
        onNode(hasSetTextAction() and isFocused()).performKeyInput { pressKey(Key.Enter) }
        waitForIdle()
        assertEquals<Any?>(RenameBeat.Input("Beat", "Meeting"), inputs.last())
        assertEquals(listOf("Opening", "Meeting", "Listening"), StorylineWays.of(types.single()).take(3).map { it.name })
        onNodeWithText("Goes on with Listening").assertExists()
    }

    @Test
    fun aBeatAndAStorylineOpenInTheManagerTypesEditor() = uiTest(width = 1100, height = 700) {
        withSelection(types) { selection ->
            showStory(ThemeChoice.DARK, PlaceOpening(selection), revealed = null) {
                onNodeWithText("Open the Manager type").performClick()
                waitForIdle()
                assertEquals<Any?>(WorkspaceSelection.BlockType("Chronicle"), selection.current.value)
                rowOf("Crossroads").performClick()
                waitForIdle()
                onNodeWithText("Open the beat").performClick()
                waitForIdle()
                assertEquals<Any?>(RevealedPlace.InType("Chronicle", eventIndex = 3), selection.revealed.value?.place)
            }
        }
    }

    @Test
    fun aManagerTypesEditorLeadsToItsStoryline() = uiTest(width = 700, height = 200) {
        withSelection(types) { selection ->
            var edited by mutableStateOf<BlockTypeDefinition>(types.single())
            showing { CompositionLocalProvider(LocalPlaceOpening provides PlaceOpening(selection)) { StorylineLink(edited, shownBeat = null) } }
            onNodeWithText("Show it in Story").performClick()
            waitForIdle()
            assertEquals<Any?>(WorkspaceSelection.Story, selection.current.value)
            assertEquals<Any?>(RevealedPlace.Storyline("Chronicle"), selection.revealed.value?.place)
            edited = ManagerTypeDefinition("Score")
            waitForIdle()
            onNodeWithText("Show it in Story").assertDoesNotExist()
        }
    }

    @Test
    fun aManagerTypesEditorLeadsToTheBeatItShows() = uiTest(width = 1280, height = 800) {
        withSelection(types) { selection ->
            val edited = EditedType(types.single())
            showing { CompositionLocalProvider(LocalPlaceOpening provides PlaceOpening(selection)) { edited.Editor(ActorTypeHighlight(key = 1, eventIndex = 1, blockIndex = null)) } }
            waitForIdle()
            onNodeWithText("Show it in Story").performClick()
            waitForIdle()
            assertEquals<Any?>(RevealedPlace.Storyline("Chronicle", "Listening"), selection.revealed.value?.place)
        }
    }
}
