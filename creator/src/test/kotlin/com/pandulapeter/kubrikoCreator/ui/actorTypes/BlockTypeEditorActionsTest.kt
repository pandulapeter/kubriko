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

import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ExperimentalTestApi
import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockKind
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.CustomBlockResult
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.KeyChoice
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.ScreenTextDefinition
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.actorTypes.AddBlock
import com.pandulapeter.kubrikoCreator.commands.actorTypes.AddEvent
import com.pandulapeter.kubrikoCreator.commands.actorTypes.DeleteActorType
import com.pandulapeter.kubrikoCreator.commands.actorTypes.EditBlock
import com.pandulapeter.kubrikoCreator.commands.actorTypes.EditParameter
import com.pandulapeter.kubrikoCreator.commands.actorTypes.EditProperty
import com.pandulapeter.kubrikoCreator.commands.actorTypes.MoveBlock
import com.pandulapeter.kubrikoCreator.commands.actorTypes.RemoveEvent
import com.pandulapeter.kubrikoCreator.commands.actorTypes.RenameActorType
import com.pandulapeter.kubrikoCreator.commands.actorTypes.ReplaceBlocks
import com.pandulapeter.kubrikoCreator.commands.actorTypes.SetAppearance
import com.pandulapeter.kubrikoCreator.commands.actorTypes.SetEventKey
import com.pandulapeter.kubrikoCreator.commands.actorTypes.SetEventOtherActorType
import com.pandulapeter.kubrikoCreator.commands.actorTypes.SetEventTimer
import com.pandulapeter.kubrikoCreator.commands.actorTypes.SetLocalValue
import com.pandulapeter.kubrikoCreator.commands.managerTypes.AddText
import com.pandulapeter.kubrikoCreator.commands.managerTypes.CreateComposable
import com.pandulapeter.kubrikoCreator.commands.managerTypes.DeleteManagerType
import com.pandulapeter.kubrikoCreator.commands.managerTypes.EditText
import com.pandulapeter.kubrikoCreator.commands.managerTypes.RenameManagerType
import com.pandulapeter.kubrikoCreator.commands.managerTypes.SetComposable
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import com.pandulapeter.kubrikoCreator.ui.components.TypedEdits
import kotlin.test.Test
import kotlin.test.assertEquals

class BlockTypeEditorActionsTest {

    private val ball = ActorTypeDefinition("Ball")
    private val dispatched = mutableListOf<Invocation<*>>()

    private val successes = mutableListOf<() -> Unit>()

    private val validDispatches = mutableListOf<Invocation<*>>()

    private fun actionsOf(definition: BlockTypeDefinition) = BlockTypeEditorActions(
        definition = definition,
        onCommand = { invocation, onSuccess ->
            dispatched += invocation
            successes += onSuccess
        },
        onCommandIfValid = { invocation -> null.also { validDispatches += invocation } },
    )

    @Test
    fun deletingUsesTheCommandOfTheKind() {
        actionsOf(ball).delete()
        actionsOf(ManagerTypeDefinition("Game")).delete()

        assertEquals<List<Invocation<*>>>(
            listOf(
                Invocation(DeleteActorType, DeleteActorType.Input("Ball")),
                Invocation(DeleteManagerType, DeleteManagerType.Input("Game")),
            ),
            dispatched,
        )
    }

    @Test
    fun eventCommandsNameTheTypeAndEvent() {
        val actions = actionsOf(ball)

        actions.setEventKey(2, KeyChoice.A)
        actions.setEventTimer(1, "spawnBrick")
        actions.setEventOtherActorType(3, "Brick")
        actions.removeEvent(1, BlockScope("Ball"))

        assertEquals<List<Invocation<*>>>(
            listOf(
                Invocation(SetEventKey, SetEventKey.Input("Ball", 2, KeyChoice.A)),
                Invocation(SetEventTimer, SetEventTimer.Input("Ball", 1, "spawnBrick")),
                Invocation(SetEventOtherActorType, SetEventOtherActorType.Input("Ball", 3, "Brick")),
                Invocation(RemoveEvent, RemoveEvent.Input("Ball", 1)),
            ),
            dispatched,
        )
    }

    @Test
    fun aBlockThatOpensASectionComesWithItsEndBlock() {
        val actions = actionsOf(ball.copy(events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.Stop(), BlockDefinition.Stop())))))

        actions.addBlock(0, BlockKind.IF.createDefault())
        actions.addBlock(0, BlockKind.REPEAT.createDefault(), gap = 1)
        actions.addBlock(0, BlockDefinition.WithActors())

        assertEquals<List<Invocation<*>>>(
            listOf(
                Invocation(ReplaceBlocks, ReplaceBlocks.Input("Ball", 0, 2, blocks = listOf(BlockKind.IF.createDefault(), BlockDefinition.End))),
                Invocation(ReplaceBlocks, ReplaceBlocks.Input("Ball", 0, 1, blocks = listOf(BlockKind.REPEAT.createDefault(), BlockDefinition.End))),
                Invocation(ReplaceBlocks, ReplaceBlocks.Input("Ball", 0, 2, blocks = listOf(BlockDefinition.WithActors(), BlockDefinition.End))),
            ),
            dispatched,
        )
    }

    @Test
    fun blockCommandsNameTheEventAndBlock() {
        val actions = actionsOf(ball)

        actions.addBlock(0, BlockKind.STOP.createDefault())
        actions.addBlock(0, BlockKind.STOP.createDefault(), gap = 3)
        actions.moveBlock(0, index = 2, gap = 2)
        actions.moveBlock(0, index = 2, gap = 3)
        actions.moveBlock(0, index = 2, gap = 0)

        assertEquals<List<Invocation<*>>>(
            listOf(
                Invocation(AddBlock, AddBlock.Input("Ball", 0, BlockKind.STOP.createDefault())),
                Invocation(AddBlock, AddBlock.Input("Ball", 0, BlockKind.STOP.createDefault(), index = 3)),
                Invocation(MoveBlock, MoveBlock.Input("Ball", 0, 2, 0)),
            ),
            dispatched,
        )
    }

    @Test
    fun duplicatingAnIfCopiesItsWholeSection() {
        val section = listOf(BlockKind.IF.createDefault(), BlockDefinition.Stop(), BlockDefinition.Else, BlockDefinition.RemoveSelf, BlockDefinition.End)
        val actions = actionsOf(ball.copy(events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.Stop()) + section + BlockDefinition.Log("after")))))

        actions.duplicateBlock(0, 1)

        assertEquals<List<Invocation<*>>>(listOf(Invocation(ReplaceBlocks, ReplaceBlocks.Input("Ball", 0, 6, blocks = section))), dispatched)
    }

    @Test
    fun duplicatingASectionWithoutItsEndEndsItBeforeTheCopy() {
        val section = listOf(BlockKind.IF.createDefault(), BlockKind.REPEAT.createDefault(), BlockDefinition.Stop())
        val actions = actionsOf(ball.copy(events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = section))))

        actions.duplicateBlock(0, 0)

        assertEquals<List<Invocation<*>>>(listOf(Invocation(ReplaceBlocks, ReplaceBlocks.Input("Ball", 0, 3, blocks = listOf(BlockDefinition.End, BlockDefinition.End) + section))), dispatched)
    }

    @Test
    fun duplicatingAPlainBlockInsertsItAfterIt() {
        val actions = actionsOf(ball.copy(events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.Log("a"), BlockDefinition.Log("b"), BlockDefinition.End)))))

        actions.duplicateBlock(0, 0)
        actions.duplicateBlock(0, 2)
        actions.duplicateBlock(0, 3)
        actions.duplicateBlock(1, 0)

        assertEquals<List<Invocation<*>>>(listOf(Invocation(ReplaceBlocks, ReplaceBlocks.Input("Ball", 0, 1, blocks = listOf(BlockDefinition.Log("a"))))), dispatched)
    }

    @Test
    fun aChoiceIsDispatchedAsNotTyped() {
        actionsOf(ball).editBlock(0, 1, BlockDefinition.StartTimer("blink"))
        actionsOf(ManagerTypeDefinition("Hud")).editText(0, ScreenTextDefinition("Score", isBold = true))

        assertEquals<List<Invocation<*>>>(
            listOf(
                Invocation(EditBlock, EditBlock.Input("Ball", 0, 1, BlockDefinition.StartTimer("blink"), isTyped = false)),
                Invocation(EditText, EditText.Input("Hud", 0, ScreenTextDefinition("Score", isBold = true), isTyped = false)),
            ),
            dispatched,
        )
    }

    @Test
    fun anEditInsideTypingIsDispatchedAsTyped() {
        TypedEdits.typing {
            actionsOf(ball).editBlock(0, 1, BlockDefinition.Log("a"))
            actionsOf(ManagerTypeDefinition("Hud")).editText(0, ScreenTextDefinition("S"))
        }

        assertEquals<List<Invocation<*>>>(
            listOf(
                Invocation(EditBlock, EditBlock.Input("Ball", 0, 1, BlockDefinition.Log("a"), isTyped = true)),
                Invocation(EditText, EditText.Input("Hud", 0, ScreenTextDefinition("S"), isTyped = true)),
            ),
            dispatched,
        )
    }

    @Test
    fun whatIsChosenForAValueIsDispatchedAsAChoiceAndWhatIsTypedAsTyped() {
        val speed = PropertyDefinition.Number("speed")
        fun edits(isTyped: Boolean) = listOf<Invocation<*>>(
            Invocation(EditProperty, EditProperty.Input("Ball", "speed", speed, isTyped)),
            Invocation(SetLocalValue, SetLocalValue.Input("Ball", 0, "speed", speed, isTyped = isTyped)),
            Invocation(EditParameter, EditParameter.Input("Ball", "hit", "speed", speed, isTyped)),
            Invocation(SetAppearance, SetAppearance.Input("Ball", color = 0xFFFF0000, isTyped = isTyped)),
        )
        val actions = actionsOf(ball)
        fun edit() {
            actions.editProperty("speed", speed)
            actions.editLocalValue(0, "speed", speed)
            actions.editParameter("hit", "speed", speed)
            actions.setAppearance(SetAppearance.Input("Ball", color = 0xFFFF0000))
        }

        edit()
        TypedEdits.typing { edit() }

        assertEquals(edits(isTyped = false) + edits(isTyped = true), dispatched)
    }

    @Test
    fun aBlockDroppedOnAnotherEventGoesToItsEndAndReportsItsSuccess() {
        val actions = actionsOf(
            ball.copy(
                events = listOf(
                    EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.Stop())),
                    EventDefinition(EventType.ADDED_TO_SCENE, blocks = listOf(BlockDefinition.Stop(), BlockDefinition.RemoveSelf)),
                ),
            ),
        )
        var moved = 0

        actions.moveBlockToEvent(0, index = 0, targetEventIndex = 1) { moved++ }
        actions.moveBlockToEvent(0, index = 0, targetEventIndex = 5)

        assertEquals<List<Invocation<*>>>(listOf(Invocation(MoveBlock, MoveBlock.Input("Ball", 0, 0, 2, targetEventIndex = 1))), dispatched)
        assertEquals(0, moved)
        successes.single().invoke()
        assertEquals(1, moved)
    }

    @Test
    fun aComposableIsMadeAndNoLongerShownForTheType() {
        val actions = actionsOf(ManagerTypeDefinition("Hud"))

        actions.createComposable()
        actions.removeComposable()

        assertEquals<List<Invocation<*>>>(
            listOf(Invocation(CreateComposable, CreateComposable.Input("Hud")), Invocation(SetComposable, SetComposable.Input("Hud", ""))),
            dispatched,
        )
    }

    @Test
    fun overridingAnEventRunsTheParentsFirst() {
        val inherited = EventDefinition(EventType.COLLISION, otherActorType = "Brick", blocks = listOf(BlockDefinition.Stop()))

        var added = 0
        actionsOf(ball).overrideEvent(inherited) { added++ }

        assertEquals<List<Invocation<*>>>(
            listOf(Invocation(AddEvent, AddEvent.Input("Ball", EventType.COLLISION, otherActorType = "Brick", blocks = listOf(BlockDefinition.RunParentEvent)))),
            dispatched,
        )
        assertEquals(0, added)
        successes.single().invoke()
        assertEquals(1, added)
    }

    @Test
    fun overridingAnEventKeepsWhatMakesItHappen() {
        listOf(
            EventDefinition(EventType.DECIDE_STATE, group = "danger"),
            EventDefinition(EventType.CUSTOM_EVENT, customEvent = "explode"),
            EventDefinition(EventType.CUSTOM_BLOCK, name = "strength", result = CustomBlockResult.NUMBER),
        ).forEach { inherited ->
            dispatched.clear()
            actionsOf(ball).overrideEvent(inherited) {}
            val input = dispatched.single().input as AddEvent.Input
            assertEquals(inherited, EventDefinition(input.type, group = input.group, customEvent = input.customEvent, name = input.name, result = input.result))
        }
    }

    @Test
    fun addingAnEventReportsOnlyItsSuccess() {
        var added = 0
        actionsOf(ball).addEvent(EventType.GAME_STARTED) { added++ }

        assertEquals<List<Invocation<*>>>(listOf(Invocation(AddEvent, AddEvent.Input("Ball", EventType.GAME_STARTED, runsParentEvent = true))), dispatched)
        assertEquals(0, added)
        successes.single().invoke()
        assertEquals(1, added)
    }

    @Test
    fun aNewTextOnAManagerWithoutPropertiesShowsScore() {
        actionsOf(ManagerTypeDefinition("Game")).addText()

        assertEquals<List<Invocation<*>>>(listOf(Invocation(AddText, AddText.Input("Game", ScreenTextDefinition(text = "{score}")))), dispatched)
    }

    @Test
    fun renamesGoThroughTheValidatingDispatch() {
        actionsOf(ball).rename("Puck")
        actionsOf(ManagerTypeDefinition("Game")).rename("Match")
        actionsOf(ball).renameProperty("speed", PropertyDefinition.Number("pace"))
        assertEquals<List<Invocation<*>>>(
            listOf(
                Invocation(RenameActorType, RenameActorType.Input("Ball", "Puck")),
                Invocation(RenameManagerType, RenameManagerType.Input("Game", "Match")),
                Invocation(EditProperty, EditProperty.Input("Ball", "speed", PropertyDefinition.Number("pace"))),
            ),
            validDispatches,
        )
        assertEquals(emptyList<Invocation<*>>(), dispatched)
    }

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun theEditorsActionsOutliveAnEditAndActOnTheTypeAsItIsNow() = uiTest {
        var shown by mutableStateOf<BlockTypeDefinition>(ball)
        val remembered = mutableListOf<BlockTypeEditorActions>()
        showing {
            val actions = rememberBlockTypeEditorActions(shown, onCommand = { invocation, _ -> dispatched += invocation }, onCommandIfValid = { null })
            SideEffect { remembered += actions }
        }
        shown = ActorTypeDefinition("Bat")
        waitForIdle()
        remembered.last().setEventKey(0, KeyChoice.SPACE)
        assertEquals(1, remembered.distinct().size)
        assertEquals<List<Invocation<*>>>(listOf(Invocation(SetEventKey, SetEventKey.Input("Bat", 0, KeyChoice.SPACE))), dispatched)
    }
}
