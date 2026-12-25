/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.actorTypes

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.ProjectCustomBlocks
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.TimeBlock
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.myBlocks.AddToMyBlocks
import com.pandulapeter.kubrikoCreator.commands.myBlocks.CallMyBlock
import com.pandulapeter.kubrikoCreator.commands.myBlocks.MyBlockProblem
import com.pandulapeter.kubrikoCreator.commands.myBlocks.MyBlockStatus
import com.pandulapeter.kubrikoCreator.commands.myBlocks.UpdateFromMyBlocks
import com.pandulapeter.kubrikoCreator.myBlocks.MyBlock
import com.pandulapeter.kubrikoCreator.myBlocks.MyBlocks
import com.pandulapeter.kubrikoCreator.testing.saveSnapshot
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class MyBlocksUiTest {
    private val spin = EventDefinition(EventType.CUSTOM_BLOCK, name = "spin", sentence = "Spin {turns} times", parameters = listOf(PropertyDefinition.Number("turns", 2f)), blocks = listOf(BlockDefinition.Log("Spinning")))
    private val blink = EventDefinition(EventType.CUSTOM_BLOCK, name = "blink", blocks = listOf(TimeBlock.Wait()))
    private val library = MyBlocks(listOf(blink, spin).map { MyBlock.of(it) }, listOf(MyBlocks.Unreadable("broken", "/settings/blocks/broken.json", isNewer = false)))
    private val ball = ActorTypeDefinition("Ball", events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.Stop()))))
    private val changes = mutableListOf<Any?>()
    private val dispatched = mutableListOf<Any?>()

    private fun access(status: MyBlockStatus? = null, adding: AddToMyBlocks.Preview = AddToMyBlocks.Preview(rejection = null), refusing: Rejection? = null, library: MyBlocks = this.library) = MyBlocksAccess(
        library = library,
        statusOf = { status },
        addingOf = { adding },
        change = { invocation ->
            changes += invocation.input
            refusing
        },
    )

    private fun ComposeUiTest.showingEditor(definition: BlockTypeDefinition, access: MyBlocksAccess) = showing {
        CompositionLocalProvider(LocalMyBlocks provides access) {
            BlockTypeEditor(
                definition = definition,
                scope = BlockScope.of(definition, listOfNotNull(definition.takeIf { it.name != ProjectCustomBlocks.TYPE_NAME })),
                sprites = SpriteChoices(),
                inheritance = Inheritance(),
                isChangedByHand = false,
                onCommand = { invocation: Invocation<*>, _ -> dispatched += invocation.input },
                currentDefinition = { definition },
                onCommandIfValid = { null },
                onTypeSelected = {},
            )
        }
    }

    @Test
    fun thePaletteOffersThoseThatCanGoInTheEvent() = uiTest(width = 1200, height = 800) {
        showingEditor(ball, access())
        onNodeWithContentDescription("My Blocks").performClick()
        onNodeWithText("Spin turns times").assertExists()
        onNodeWithText("blink").assertDoesNotExist()
        onNodeWithText("broken isn't offered, since Kubriko Creator can't read its file: /settings/blocks/broken.json.").assertExists()
        saveSnapshot("my-blocks-palette")
        onNodeWithText("Spin turns times").performClick()
        waitForIdle()
        assertEquals(listOf<Any?>(CallMyBlock.Input("Ball", 0, "spin")), dispatched)
    }

    @Test
    fun whatTakesTimeGoesOnlyWhereSomethingWaitsForIt() {
        fun offeredIn(event: EventDefinition) = library.callableFrom(event, BlockScope.of(ball, listOf(ball))).map { it.signature.name }
        val scope = BlockScope.of(ball, listOf(ball))
        val call = library.callableFrom(EventDefinition(EventType.ROUTINE, routine = "patrol"), scope).first { it.signature.name == "blink" }.toCall()
        assertEquals(listOf("blink", "spin"), offeredIn(EventDefinition(EventType.ROUTINE, routine = "patrol")))
        assertEquals(listOf("spin"), offeredIn(EventDefinition(EventType.EVERY_FRAME)))
        assertEquals(true, scope.allows(listOf(call), EventDefinition(EventType.ROUTINE, routine = "patrol"), library))
        assertEquals(false, scope.allows(listOf(call), EventDefinition(EventType.EVERY_FRAME), library))
        assertEquals(0, scope.gapFor(call, EventDefinition(EventType.ROUTINE, routine = "patrol", blocks = listOf(BlockDefinition.WithActors())), library))
    }

    @Test
    fun aManagerTypeAndTheCopyItselfAreOfferedNone() {
        val game = ManagerTypeDefinition("Game")
        val copy = spin.copy(name = "whirl", origin = MyBlock.of(spin).origin)
        val standIn = ProjectCustomBlocks.standIn(listOf(copy))
        assertEquals(emptyList(), library.callableFrom(EventDefinition(EventType.EVERY_FRAME), BlockScope.of(game, listOf(game))))
        assertEquals(false, "spin" in library.callableFrom(copy, BlockScope.of(standIn, emptyList())).map { it.signature.name })
    }

    @Test
    fun aSharedBlockIsAddedOrSaysWhyItCantBe() = uiTest(width = 1200, height = 800) {
        val refusal = Rejection(MyBlockProblem.NAMES_PROJECT, "spin", "Enemy")
        showingEditor(ProjectCustomBlocks.standIn(listOf(spin)), access(MyBlockStatus(MyBlock.of(spin), there = null, isChangedHere = false, isChangedThere = false), refusing = refusal))
        onNodeWithText("Add to My Blocks").performClick()
        waitForIdle()
        assertEquals(listOf<Any?>(AddToMyBlocks.Input("spin")), changes)
        onNodeWithText("spin uses Enemy, which only this project has. Take it as a parameter of the Block instead, and then add it to My Blocks.").assertExists()
        saveSnapshot("my-blocks-refused")
    }

    @Test
    fun aNewerOneIsTakenOnlyAfterItsDifferenceIsShown() = uiTest(width = 1200, height = 800) {
        val here = MyBlock.of(spin.copy(blocks = listOf(BlockDefinition.Log("Before"))))
        showingEditor(ProjectCustomBlocks.standIn(listOf(here.definition)), access(MyBlockStatus(here, library["spin"], isChangedHere = false, isChangedThere = true)))
        onNodeWithText("Add to My Blocks").assertDoesNotExist()
        onNodeWithText("See the newer one…").performClick()
        waitForIdle()
        assertEquals(emptyList(), changes)
        saveSnapshot("my-blocks-newer")
        onNodeWithText("Use the newer one").performClick()
        waitForIdle()
        assertEquals(listOf<Any?>(UpdateFromMyBlocks.Input("spin", MyBlock.of(spin).version, here.version)), changes)
        onNodeWithText("Use the newer Block").assertDoesNotExist()
    }

    @Test
    fun oneChangedHereReplacesTheOneThereOnlyAfterItsDifferenceIsShown() = uiTest(width = 1200, height = 800) {
        val here = MyBlock.of(spin.copy(description = "Turns it around."))
        val there = MyBlock.of(spin)
        showingEditor(
            ProjectCustomBlocks.standIn(listOf(here.definition)),
            access(MyBlockStatus(here, there, isChangedHere = true, isChangedThere = false), AddToMyBlocks.Preview(rejection = null, added = listOf(here), replaced = listOf(there))),
        )
        onNodeWithText("Update My Blocks…").performClick()
        waitForIdle()
        onNodeWithText("+ Turns it around.", substring = false).assertExists()
        assertEquals(emptyList(), changes)
        onNodeWithText("Cancel").performClick()
        waitForIdle()
        assertEquals(emptyList(), changes)
        saveSnapshot("my-blocks-changed-here")
        onNodeWithText("Add as a new Block").performClick()
        waitForIdle()
        assertEquals(listOf<Any?>(AddToMyBlocks.Input("spin", isNew = true)), changes)
    }

    @Test
    fun theirTabStaysWhereNoneCanGoAndTheSearchBringsARoutine() = uiTest(width = 1200, height = 800) {
        showingEditor(ball, access(library = MyBlocks(listOf(MyBlock.of(blink)))))
        onNodeWithContentDescription("My Blocks").performClick()
        onNodeWithText("None of My Blocks can go here.").assertExists()
        onNodeWithText("Find a Block").performTextInput("blink")
        waitForIdle()
        onNode(hasText("blink") and !hasSetTextAction()).performClick()
        waitForIdle()
        assertEquals(listOf<Any?>(CallMyBlock.Input("Ball", eventIndex = null, "blink")), dispatched)
    }
}
