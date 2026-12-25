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

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.rightClick
import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.ActorTypeValue
import com.pandulapeter.kubrikoCreator.actors.AudioFiles
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockNesting
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.CameraBlock
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.NumberValue
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.SoundValue
import com.pandulapeter.kubrikoCreator.testing.saveSnapshot
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class BlockRowTest {
    private val ball = ActorTypeDefinition(name = "Ball")

    @Test
    fun clickingASwitchLabelTogglesIt() = uiTest(width = 520) {
        var block by mutableStateOf(BlockDefinition.StartTimer())
        showing {
            BlockRow(
                block = block,
                nesting = BlockNesting(0, BlockNesting.Role.PLAIN),
                scope = BlockScope.of(ball, listOf(ball)),
                index = 0,
                dragState = BlockDragState(onDrop = { _, _ -> }),
                onBlockChange = { block = it as BlockDefinition.StartTimer },
                onRemove = {},
            )
        }
        onNodeWithText("Repeating").assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Switch)).performClick()
        waitForIdle()
        assertEquals(true, block.isRepeating)
        saveSnapshot("block-row-repeating")
        onNodeWithText("Repeating").performClick()
        waitForIdle()
        assertEquals(false, block.isRepeating)
    }

    @Test
    fun aKotlinBlockOpensInTheCodeEditorWithWhatItCanName() = uiTest(width = 760, height = 620) {
        val fast = ball.copy(properties = listOf(PropertyDefinition.Number("speed")))
        var block by mutableStateOf<BlockDefinition>(BlockDefinition.Kotlin("speed"))
        showing {
            BlockRow(
                block = block,
                nesting = BlockNesting(0, BlockNesting.Role.PLAIN),
                scope = BlockScope.of(fast, listOf(fast)),
                index = 0,
                dragState = BlockDragState(onDrop = { _, _ -> }),
                onBlockChange = { block = it },
                onRemove = {},
            )
        }
        onNodeWithContentDescription("Edit in the code editor").performClick()
        waitForIdle()
        onNodeWithText("velocity: SceneOffset").performClick()
        onNodeWithText("Done").performClick()
        waitForIdle()
        assertEquals<BlockDefinition>(BlockDefinition.Kotlin("velocityspeed"), block)
    }

    @Test
    fun aShakeTheCameraBlockShowsItsNumbersWhole() = uiTest(width = 520) {
        showing {
            BlockRow(
                block = CameraBlock.ShakeCamera(durationInMilliseconds = NumberValue.Fixed(1500f)),
                nesting = BlockNesting(0, BlockNesting.Role.PLAIN),
                scope = BlockScope.of(ball, listOf(ball)),
                index = 0,
                dragState = BlockDragState(onDrop = { _, _ -> }),
                onBlockChange = {},
                onRemove = {},
            )
        }
        val duration = onNodeWithText("1500").assertExists().getBoundsInRoot()
        val text = onNodeWithText("1500", useUnmergedTree = true).getBoundsInRoot()
        assertTrue(text.right <= duration.right, "The duration's text ends past its field")
        saveSnapshot("block-row-shake-camera")
    }

    @Test
    fun aBlockNamingWhatNoLongerExistsSaysSo() = uiTest(width = 520, height = 360) {
        val game = ManagerTypeDefinition(name = "Game", properties = listOf(PropertyDefinition.Number("score")))
        val scope = BlockScope.of(ball, listOf(ball, game), sceneNames = listOf("level"), audioFiles = AudioFiles(sounds = listOf("files/sounds/hit.wav")))
        val blocks = listOf(
            BlockDefinition.AddActor(ActorTypeValue.Fixed("Brick")),
            BlockDefinition.GoToScene("cave"),
            BlockDefinition.PlaySound(SoundValue.Fixed("files/sounds/gone.wav")),
            BlockDefinition.SetNumber("lives", manager = "Game"),
            BlockDefinition.AddActor(ActorTypeValue.Fixed("Ball")),
            BlockDefinition.GoToScene("level"),
            BlockDefinition.SetNumber("score", manager = "Game"),
        )
        showing {
            Column {
                blocks.forEachIndexed { index, block ->
                    BlockRow(block = block, nesting = BlockNesting(0, BlockNesting.Role.PLAIN), scope = scope, index = index, dragState = BlockDragState(onDrop = { _, _ -> }), onBlockChange = {}, onRemove = {})
                }
            }
        }
        listOf("Brick", "cave", "sounds/gone.wav").forEach { onNodeWithText("$it no longer exists").assertExists() }
        onAllNodesWithText("no longer exists", substring = true).assertCountEquals(4)
        saveSnapshot("block-rows-missing")
    }

    @Test
    fun aManagerTypesOwnPropertyNamedByItsTypeIsNotMissing() = uiTest(width = 520) {
        val game = ManagerTypeDefinition(name = "Game", properties = listOf(PropertyDefinition.Number("score")))
        showing {
            BlockRow(
                block = BlockDefinition.SetNumber("score", manager = "Game"),
                nesting = BlockNesting(0, BlockNesting.Role.PLAIN),
                scope = BlockScope.of(game, listOf(game)),
                index = 0,
                dragState = BlockDragState(onDrop = { _, _ -> }),
                onBlockChange = {},
                onRemove = {},
            )
        }
        onAllNodesWithText("no longer exists", substring = true).assertCountEquals(0)
    }

    @Test
    fun anAudioMenuOfAProjectWithoutSuchFilesSaysHowToAddSome() = uiTest(width = 520, height = 360) {
        showAudioBlock(BlockDefinition.PlaySound(), AudioFiles(music = listOf("files/music/theme.mp3")))
        onNodeWithText("Choose a sound").performClick()
        onNodeWithText(SOUNDS_NONE_YET).assertExists()
        onNodeWithText("Nothing matches.").assertDoesNotExist()
        saveSnapshot("block-sound-menu-none-yet")
    }

    @Test
    fun anAudioMenuBeforeTheProjectIsReadSaysSoRatherThanThatThereAreNone() = uiTest(width = 520, height = 360) {
        showAudioBlock(BlockDefinition.PlayMusic(), audioFiles = null)
        onNodeWithText("Choose music").performClick()
        onNodeWithText("Kubriko Creator hasn't read the project's files yet.").assertExists()
        onNodeWithText("No music yet", substring = true).assertDoesNotExist()
    }

    @Test
    fun anAudioMenuWithFilesListsThemWithoutAHint() = uiTest(width = 520, height = 360) {
        showAudioBlock(BlockDefinition.PlaySound(), AudioFiles(sounds = listOf("files/sounds/hit.wav")))
        onNodeWithText("Choose a sound").performClick()
        onNodeWithText("sounds/hit.wav").assertExists()
        onNodeWithText(SOUNDS_NONE_YET).assertDoesNotExist()
    }

    @Test
    fun aRowsMenuMovesDuplicatesAndRemovesItsBlock() = uiTest(width = 1200, height = 700) {
        val edited = EditedType(ActorTypeDefinition("Ball", events = listOf(EventDefinition(EventType.ADDED_TO_SCENE, blocks = listOf(BlockDefinition.If(), BlockDefinition.Stop(), BlockDefinition.End)))))
        fun blocks() = edited.current.events.single().blocks
        fun openMenu(row: Int) {
            onAllNodesWithContentDescription("Drag to move")[row].performMouseInput { rightClick() }
            waitForIdle()
        }
        fun choose(entry: String) {
            onNodeWithText(entry).performClick()
            waitForIdle()
        }
        showing { edited.Editor() }

        openMenu(0)
        onNodeWithText("Move up").assertIsNotEnabled()
        onNodeWithText("Move down").assertIsNotEnabled()
        saveSnapshot("block-row-menu")
        choose("Duplicate")
        val section = listOf(BlockDefinition.If(), BlockDefinition.Stop(), BlockDefinition.End)
        assertEquals(section + section, blocks())
        assertEquals(1, edited.undoableSteps)
        edited.commands.undo()
        waitForIdle()

        openMenu(2)
        onNodeWithText("Duplicate").assertDoesNotExist()
        onNodeWithText("Move down").assertIsNotEnabled()
        choose("Move up")
        assertEquals(listOf(BlockDefinition.If(), BlockDefinition.End, BlockDefinition.Stop()), blocks())

        openMenu(0)
        choose("Move down")
        assertEquals(listOf(BlockDefinition.Stop(), BlockDefinition.If(), BlockDefinition.End), blocks())

        openMenu(1)
        choose("Remove")
        assertEquals(listOf<BlockDefinition>(BlockDefinition.Stop()), blocks())
        edited.commands.undo()
        waitForIdle()
        assertEquals(listOf(BlockDefinition.Stop(), BlockDefinition.If(), BlockDefinition.End), blocks())
    }

    private fun ComposeUiTest.showAudioBlock(block: BlockDefinition, audioFiles: AudioFiles?) = showing {
        BlockRow(
            block = block,
            nesting = BlockNesting(0, BlockNesting.Role.PLAIN),
            scope = BlockScope.of(ball, listOf(ball), audioFiles = audioFiles),
            index = 0,
            dragState = BlockDragState(onDrop = { _, _ -> }),
            onBlockChange = {},
            onRemove = {},
        )
    }

    private companion object {
        const val SOUNDS_NONE_YET = "No sounds yet. Put .wav files in the files folder of composeResources, like files/sounds/hit.wav, to play them."
    }
}
