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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import com.pandulapeter.kubrikoCreator.commands.Asked
import com.pandulapeter.kubrikoCreator.commands.AskedAndRefused
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.Rejection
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
import kotlin.test.assertSame

class BlockTypeEditorActionsTest {

    private val ball = ActorTypeDefinition("Ball")

    /**
     * The commands dispatched, whose [Asked] are in [asked].
     */
    private val dispatched = mutableListOf<Invocation<*>>()

    private val asked = mutableListOf<Asked?>()

    private val successes = mutableListOf<() -> Unit>()

    private val validDispatches = mutableListOf<Invocation<*>>()

    private fun actionsOf(definition: BlockTypeDefinition) = BlockTypeEditorActions(
        definition = definition,
        onCommand = { invocation, onSuccess ->
            dispatched += invocation.copy(asked = null)
            asked += invocation.asked
            successes += onSuccess
        },
        onCommandIfValid = { invocation ->
            validDispatches += invocation.copy(asked = null)
            asked += invocation.asked
            null
        },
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
    fun whatIsNamedByItsIndexSaysWhatItWasShownIn() {
        val shown = ball.copy(events = List(3) { EventDefinition(EventType.EVERY_FRAME, blocks = List(3) { index -> BlockDefinition.Log("$index") }) }, states = listOf("idle", "stuck"))
        val local = PropertyDefinition.Number("speed")
        listOf<BlockTypeEditorActions.() -> Unit>(
            { insertEvent(shown.events[0], 1) },
            { moveEvent(2, 0) },
            { removeEvent(1, BlockScope("Ball")) },
            { setEventKey(1, KeyChoice.A) },
            { setEventTimer(1, "spawn") },
            { setEventOtherActorType(1, "Brick") },
            { setEventCustomEvent(1, "explode") },
            { setEventState(1, "flying") },
            { setRuleGroup(1, "danger") },
            { addLocalValue(1, local) },
            { editLocalValue(1, "speed", local) },
            { renameLocalValue(1, local, "pace") },
            { removeLocalValue(1, "speed") },
            { moveRule(0, 1, 2, 0, isAfter = true) },
            { addBlock(0, BlockDefinition.Stop()) },
            { addBlock(0, BlockDefinition.WithActors()) },
            { moveBlock(0, index = 0, gap = 3) },
            { moveBlockToEvent(0, index = 1, targetEventIndex = 1) },
            { editBlock(0, 1, BlockDefinition.Log("other")) },
            { rangeActions(0).remove(shown.events[0].blocks, 0..1) },
            { moveState("stuck", 0) },
        ).forEachIndexed { index, change ->
            asked.clear()
            actionsOf(shown).change()
            assertSame(shown, asked.single()?.shown, "Change $index")
        }
        val hud = ManagerTypeDefinition("Hud", texts = listOf(ScreenTextDefinition("Score")))
        asked.clear()
        actionsOf(hud).editText(0, ScreenTextDefinition("Life"))
        actionsOf(hud).removeText(0)
        asked.forEach { assertSame(hud, it?.shown) }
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
    fun theCodeOfARefusedKotlinBlockIsKept() = uiTest {
        val type = ball.copy(events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.Kotlin("a()")))))
        val refusedEdits = RefusedEdits()
        lateinit var actions: BlockTypeEditorActions
        showing { actions = rememberBlockTypeEditorActions(type, onCommand = { invocation, _ -> asked += invocation.asked }, onCommandIfValid = { null }, refusedEdits) }
        waitForIdle()
        actions.editBlock(0, 0, BlockDefinition.Kotlin("b()"))
        checkNotNull(asked.single()).onRefused(AskedAndRefused("edit_block", Rejection(CommandProblem.PROJECT_CLOSED), changedBy = null))
        assertEquals("b()", refusedEdits.of(type, EditorArea.BLOCKS).single().typed)
    }

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun whatWasComposedBeforeAnEditGoesOnNamingItsPlacesInWhatItShowed() = uiTest {
        val before = ball.copy(events = listOf(EventDefinition(EventType.EVERY_FRAME)))
        var shown by mutableStateOf<BlockTypeDefinition>(before)
        var recompositions by mutableIntStateOf(0)
        val remembered = mutableListOf<BlockTypeEditorActions>()
        showing {
            recompositions
            val actions = rememberBlockTypeEditorActions(shown, onCommand = { invocation, _ -> asked += invocation.asked }, onCommandIfValid = { null }, remember { RefusedEdits() })
            SideEffect { remembered += actions }
        }
        waitForIdle()
        recompositions++
        waitForIdle()
        assertEquals(1, remembered.distinct().size, "the same while the type is")
        val after = before.copy(events = listOf(EventDefinition(EventType.ADDED_TO_SCENE)) + before.events)
        shown = after
        waitForIdle()
        listOf(remembered.first(), remembered.last()).forEach { it.setEventKey(0, KeyChoice.SPACE) }
        assertEquals(listOf<BlockTypeDefinition?>(before, after), asked.map { it?.shown })
    }
}
