/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands

import com.pandulapeter.kubrikoCreator.actors.ActorShape
import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockArgument
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.NumberValue
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.ScreenPosition
import com.pandulapeter.kubrikoCreator.actors.ScreenTextDefinition
import com.pandulapeter.kubrikoCreator.commands.actorTypes.EditBlock
import com.pandulapeter.kubrikoCreator.commands.actorTypes.EditParameter
import com.pandulapeter.kubrikoCreator.commands.actorTypes.EditProperty
import com.pandulapeter.kubrikoCreator.commands.actorTypes.SetAppearance
import com.pandulapeter.kubrikoCreator.commands.actorTypes.SetCustomBlockDetails
import com.pandulapeter.kubrikoCreator.commands.actorTypes.SetLocalValue
import com.pandulapeter.kubrikoCreator.commands.customEvents.EditCustomEventParameter
import com.pandulapeter.kubrikoCreator.commands.customEvents.SetCustomEventDetails
import com.pandulapeter.kubrikoCreator.commands.managerTypes.EditText
import com.pandulapeter.kubrikoCreator.commands.project.SetProjectSettings
import com.pandulapeter.kubrikoCreator.commands.resources.SetSpriteSheet
import com.pandulapeter.kubrikoCreator.commands.scenes.ActorValueChanges
import com.pandulapeter.kubrikoCreator.commands.scenes.SetSceneSettings
import com.pandulapeter.kubrikoCreator.commands.scenes.SetSceneValues
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class FieldMergingTest {
    private fun merging(shown: BlockDefinition, changed: BlockDefinition, now: BlockDefinition) = withChangesOf(BlockDefinition.serializer(), shown, changed, now)

    private fun merged(shown: BlockDefinition, changed: BlockDefinition, now: BlockDefinition) = merging(shown, changed, now).also { assertNull(it.problem) }.value

    private fun problemOf(shown: BlockDefinition, changed: BlockDefinition, now: BlockDefinition) = merging(shown, changed, now).problem

    private fun call(vararg arguments: Pair<String, Float>, block: String = "hit", manager: String? = null) =
        BlockDefinition.CallBlock(block, manager, arguments.map { (name, value) -> BlockArgument.Number(name, NumberValue.Fixed(value)) })

    @Test
    fun argumentsAreMergedByTheParametersTheyAreFor() {
        assertEquals(call("b" to 5f, "a" to 3f), merged(call("a" to 1f, "b" to 2f), changed = call("a" to 3f, "b" to 2f), now = call("b" to 5f, "a" to 1f)))
        assertEquals(call("b" to 2f, "a" to 1f), merged(call(), changed = call("a" to 1f), now = call("b" to 2f)), "one added on either side")
        assertEquals(call("a" to 3f), merged(call("a" to 1f, "b" to 2f), changed = call("a" to 3f, "b" to 2f), now = call("a" to 1f)), "one removed meanwhile")
        assertEquals(CommandProblem.CHANGED_MEANWHILE, problemOf(call("a" to 1f, "b" to 2f), changed = call("a" to 3f, "b" to 2f), now = call("b" to 2f)), "the one that was changed is gone")
    }

    @Test
    fun itemsWithoutNamesAreMergedOnlyWhileEachIsWhereItWas() {
        fun names(vararg names: String) = PropertyDefinition.TextList("names", names.toList())
        fun merging(changed: PropertyDefinition, now: PropertyDefinition) = withChangesOf(PropertyDefinition.serializer(), names("a", "b"), changed, now)
        assertEquals(Merged<PropertyDefinition>(names("x", "y")), merging(changed = names("x", "b"), now = names("a", "y")))
        assertEquals(Merged<PropertyDefinition>(names("a", "y")), merging(changed = names("a", "b"), now = names("a", "y")), "nothing was changed")
        assertEquals(CommandProblem.CHANGED_MEANWHILE, merging(changed = names("x", "b"), now = names("b")).problem, "nobody can tell which is which")
        assertEquals(CommandProblem.CHANGED_MEANWHILE, merging(changed = names("x", "b"), now = names("b", "c")).problem, "the first one is gone")
    }

    @Test
    fun fieldsThatMeanSomethingOnlyTogetherAreNeverMixed() {
        val shown = BlockDefinition.SetNumber("score")
        val ofManager = shown.copy(property = "points", manager = "Game")
        assertEquals(CommandProblem.CHANGED_BESIDE, problemOf(shown, changed = shown.copy(property = "lives"), now = ofManager))
        assertEquals(shown.copy(property = "lives"), merged(shown, changed = shown.copy(property = "lives"), now = shown.copy(property = "points")), "only one field was changed")
        assertEquals(ofManager.copy(value = NumberValue.Fixed(5f)), merged(shown, changed = shown.copy(value = NumberValue.Fixed(5f)), now = ofManager), "the value stands for itself")
        assertEquals(CommandProblem.CHANGED_BESIDE, problemOf(call("a" to 1f), changed = call("a" to 2f), now = call("a" to 1f, block = "heal")), "the arguments of another call")
        val added = BlockDefinition.AddActor(x = NumberValue.Fixed(1f), isRelative = true)
        assertEquals(CommandProblem.CHANGED_BESIDE, problemOf(added, changed = added.copy(x = NumberValue.Fixed(9f)), now = added.copy(isRelative = false)))
    }

    @Test
    fun whatIsOfAnotherKindByThenIsLeft() =
        assertEquals(CommandProblem.CHANGED_MEANWHILE, problemOf(BlockDefinition.Log("a"), changed = BlockDefinition.Log("b"), now = BlockDefinition.Stop()))

    private val ball = ActorTypeDefinition(name = "Ball", events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = listOf(velocity(1f, 1f)))))
    private val game = ManagerTypeDefinition(name = "Game", texts = listOf(ScreenTextDefinition("Score")))

    @Test
    fun typingIntoOneFieldOfABlockIsOneStepButAnotherFieldOrAChoiceIsAnother() = runTest {
        val context = commandContext(ball)
        val executor = CommandExecutor(context, testScope())
        listOf(2f, 23f).forEach { executor.execute(editBlock(velocity(it, 1f))) }
        listOf(4f, 45f).forEach { executor.execute(editBlock(velocity(23f, it))) }
        assertEquals(2, executor.history.value.undoable.size)
        listOf(5f, 6f).forEach { executor.execute(editBlock(velocity(5f, it), isTyped = false)) }
        assertEquals(4, executor.history.value.undoable.size)
        executor.undo()
        executor.undo()
        executor.undo()
        assertEquals(velocity(23f, 1f), context.blockTypes!!.actorType("Ball")!!.events[0].blocks[0])
    }

    @Test
    fun typingIntoOneFieldOfATextIsOneStepButAnotherFieldOrAChoiceIsAnother() = runTest {
        val context = commandContext(game)
        val executor = CommandExecutor(context, testScope())
        listOf("Sc", "Scores").forEach { executor.execute(editText(ScreenTextDefinition(it))) }
        listOf(30f, 32f).forEach { executor.execute(editText(ScreenTextDefinition("Scores", size = it))) }
        assertEquals(2, executor.history.value.undoable.size)
        ScreenPosition.entries.take(2).forEach { executor.execute(editText(ScreenTextDefinition("Scores", it, size = 32f), isTyped = false)) }
        assertEquals(4, executor.history.value.undoable.size)
        executor.undo()
        executor.undo()
        executor.undo()
        assertEquals(ScreenTextDefinition("Scores"), context.blockTypes!!.managerType("Game")!!.texts.single())
    }

    @Test
    fun aSceneSettingIsMergedOnlyWhileTyped() {
        assertNotNull(SetSceneSettings.mergeKey(SetSceneSettings.Input("main", width = 10f)))
        assertNull(SetSceneSettings.mergeKey(SetSceneSettings.Input("main", music = "files/music/theme.mp3")), "Each music chosen is a step of its own.")
        assertNull(SetSceneSettings.mergeKey(SetSceneSettings.Input("main", fitsView = true)), "Each flip of a switch is a step of its own.")
    }

    @Test
    fun eachChoiceInOneFieldIsAStepOfItsOwnWhileTypingIntoItIsOne() = runTest {
        val player = ActorTypeDefinition(
            name = "Player",
            events = listOf(
                EventDefinition(EventType.EVERY_FRAME, locals = listOf(PropertyDefinition.Toggle("isNear"), PropertyDefinition.Number("count"))),
                EventDefinition(EventType.CUSTOM_BLOCK, name = "hit", parameters = listOf(PropertyDefinition.Toggle("isHard"), PropertyDefinition.Number("damage"))),
            ),
            properties = listOf(PropertyDefinition.Toggle("isFast"), PropertyDefinition.Number("speed")),
        )
        listOf(true, false).forEach { isTyped ->
            fun toggles(name: String) = listOf(PropertyDefinition.Toggle(name, true), PropertyDefinition.Toggle(name, false))
            fun numbers(name: String) = listOf(PropertyDefinition.Number(name, 1f), PropertyDefinition.Number(name, 12f))
            fun valuesOf(toggle: String, number: String) = if (isTyped) numbers(number) else toggles(toggle)
            val edits: Map<String, List<Invocation<*>>> = mapOf(
                "a Property" to valuesOf("isFast", "speed").map { Invocation(EditProperty, EditProperty.Input("Player", it.name, it, isTyped)) },
                "a local value" to valuesOf("isNear", "count").map { Invocation(SetLocalValue, SetLocalValue.Input("Player", 0, it.name, it, isTyped = isTyped)) },
                "a parameter" to valuesOf("isHard", "damage").map { Invocation(EditParameter, EditParameter.Input("Player", "hit", it.name, it, isTyped)) },
                "a color" to listOf(0xFFFF0000, 0xFF00FF00).map { Invocation(SetAppearance, SetAppearance.Input("Player", color = it, isTyped = isTyped)) },
                "what a custom Block is for" to listOf("H", "Hits").map { Invocation(SetCustomBlockDetails, if (isTyped) SetCustomBlockDetails.Input("Player", "hit", description = it) else SetCustomBlockDetails.Input("Player", "hit", category = it)) },
            )
            edits.forEach { (field, invocations) ->
                val executor = CommandExecutor(commandContext(player), testScope())
                invocations.forEach { assertIs<CommandOutcome.Success>(executor.execute(it), field) }
                assertEquals(if (isTyped) 1 else 2, executor.history.value.undoable.size, "Changing $field, typed: $isTyped")
            }
        }
    }

    @Test
    fun whatIsOnlyChosenIsAlwaysAStep() {
        assertNull(SetAppearance.mergeKey(SetAppearance.Input("Player", shape = ActorShape.RECTANGLE)))
        assertNull(SetAppearance.mergeKey(SetAppearance.Input("Player", sprite = "drawable/a.png")))
        assertNull(SetSpriteSheet.mergeKey(SetSpriteSheet.Input("drawable/a.png")), "Each cut the dialog saves is a step of its own.")
        assertNull(SetCustomEventDetails.mergeKey(SetCustomEventDetails.Input("hit", hasSender = true)))
        assertNotNull(SetCustomEventDetails.mergeKey(SetCustomEventDetails.Input("hit", description = "H")))
        assertNull(SetProjectSettings.mergeKey(SetProjectSettings.Input(frameRate = 30)))
        assertNotNull(SetProjectSettings.mergeKey(SetProjectSettings.Input(viewportWidth = 100f)))
        val toggle = ActorValueChanges.PropertyValue("isOn", toggle = true)
        assertNull(SetSceneValues.mergeKey(SetSceneValues.Input("main", "Game", values = listOf(toggle), isTyped = false)))
        assertNotNull(SetSceneValues.mergeKey(SetSceneValues.Input("main", "Game", values = listOf(toggle))))
        val parameter = PropertyDefinition.Toggle("isHard")
        assertNull(EditCustomEventParameter.mergeKey(EditCustomEventParameter.Input("hit", "isHard", parameter, isTyped = false)))
        assertNotNull(EditCustomEventParameter.mergeKey(EditCustomEventParameter.Input("hit", "isHard", parameter)))
    }

    @Test
    fun aRenameIsAStepBesideWhatIsTypedIntoTheSameValue() {
        val renamed = PropertyDefinition.Number("power")
        assertNull(EditParameter.mergeKey(EditParameter.Input("Player", "hit", "damage", renamed)))
        assertNull(EditCustomEventParameter.mergeKey(EditCustomEventParameter.Input("hit", "damage", renamed)))
        assertNull(SetLocalValue.mergeKey(SetLocalValue.Input("Player", 0, "damage", renamed)))
    }

    private fun velocity(x: Float, y: Float) = BlockDefinition.SetVelocity(NumberValue.Fixed(x), NumberValue.Fixed(y))

    private fun editBlock(block: BlockDefinition, isTyped: Boolean = true) = Invocation(EditBlock, EditBlock.Input("Ball", 0, 0, block, isTyped))

    private fun editText(text: ScreenTextDefinition, isTyped: Boolean = true) = Invocation(EditText, EditText.Input("Game", 0, text, isTyped))
}
