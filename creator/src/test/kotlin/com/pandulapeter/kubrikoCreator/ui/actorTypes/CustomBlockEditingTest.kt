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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.rightClick
import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.ActorValue
import com.pandulapeter.kubrikoCreator.actors.BlockArgument
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockKind
import com.pandulapeter.kubrikoCreator.actors.BlockNesting
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockTypeKind
import com.pandulapeter.kubrikoCreator.actors.CustomBlockResult
import com.pandulapeter.kubrikoCreator.actors.CustomBlockSignature
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.KotlinWord
import com.pandulapeter.kubrikoCreator.actors.KotlinWordHistory
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.NumberValue
import com.pandulapeter.kubrikoCreator.actors.OtherActor
import com.pandulapeter.kubrikoCreator.actors.PlaceValue
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.TextValue
import com.pandulapeter.kubrikoCreator.actors.ToggleValue
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.actorTypes.DeleteCustomBlock
import com.pandulapeter.kubrikoCreator.commands.actorTypes.RemoveEvent
import com.pandulapeter.kubrikoCreator.commands.actorTypes.RenameCustomBlock
import com.pandulapeter.kubrikoCreator.context.RelationSubject
import com.pandulapeter.kubrikoCreator.testing.saveSnapshot
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import com.pandulapeter.kubrikoCreator.ui.KotlinCodeOpener
import com.pandulapeter.kubrikoCreator.ui.LocalKotlinCodeOpener
import com.pandulapeter.kubrikoCreator.ui.LocalKotlinWordHistory
import com.pandulapeter.kubrikoCreator.ui.LocalUsageFinder
import com.pandulapeter.kubrikoCreator.ui.components.ContextAction
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class CustomBlockEditingTest {
    private val strength = PropertyDefinition.Number("strength", 3f)
    private val isLoud = PropertyDefinition.Toggle("isLoud", true)
    private val explode = EventDefinition(EventType.CUSTOM_BLOCK, name = "explode", description = "Blows it up", parameters = listOf(strength, isLoud))
    private val game = ManagerTypeDefinition("Game", events = listOf(EventDefinition(EventType.CUSTOM_BLOCK, name = "reset")))
    private val enemy = ActorTypeDefinition("Enemy", properties = listOf(PropertyDefinition.Number("health")), events = listOf(explode))
    private val scope = BlockScope.of(enemy, listOf(enemy, game))

    @Test
    fun aCustomBlockIsRenamedByAClickOnItsName() = uiTest(width = 640, height = 420) {
        val commands = mutableListOf<Invocation<*>>()
        showing { CustomBlockSection(explode, scope, BlockTypeEditorActions(enemy, { _, _ -> }, { invocation -> null.also { commands += invocation.copy(asked = null) } })) }
        onNodeWithText("explode").performClick()
        saveSnapshot("custom-block-renaming")
        onNode(hasSetTextAction() and hasText("explode")).performTextReplacement("burst")
        onNode(hasSetTextAction() and hasText("burst")).performKeyInput { pressKey(Key.Enter) }
        assertEquals(listOf<Any?>(RenameCustomBlock.Input("Enemy", "explode", "burst")), commands.map { it.input })
    }

    @Test
    fun aFunctionsOwnDefaultIsUsedUntilTheCallGivesAValue() = uiTest(width = 640) {
        val walk = KotlinWord("game.walk", null, "Words.kt", listOf(KotlinWord.Parameter(PropertyDefinition.Number("speed"), "Float", hasDefault = true)), "Walk at {speed}")
        var block by mutableStateOf(BlockDefinition.CallBlock("game.walk"))
        showing { CallBlockParameters(block, BlockScope.of(enemy, listOf(enemy, game), words = listOf(walk))) { block = it as BlockDefinition.CallBlock } }
        onNodeWithText("walk").assertExists()
        onNodeWithText("speed: its own default").performClick()
        waitForIdle()
        assertEquals(listOf<BlockArgument>(BlockArgument.Number("speed")), block.arguments)
        onNodeWithText("speed: its own default").assertDoesNotExist()
    }

    @Test
    fun aCallOfAFunctionThatIsGoneShowsItsLastSentence() = uiTest(width = 640) {
        val history = KotlinWordHistory().after(listOf(KotlinWord("game.walk", null, "Words.kt", emptyList(), "Walk home"))).after(emptyList())
        showing { CompositionLocalProvider(LocalKotlinWordHistory provides history) { CallBlockParameters(BlockDefinition.CallBlock("game.walk"), scope) {} } }
        onNodeWithText("Walk home no longer exists").assertExists()
        saveSnapshot("missingWord")
    }

    @Test
    fun aFunctionInThePaletteOffersItsUsagesAndItsKotlin() = uiTest(width = 320) {
        val walk = KotlinWord("game.walk", null, "Words.kt", emptyList(), "Walk home")
        val asked = mutableListOf<Any>()
        showing {
            CompositionLocalProvider(LocalUsageFinder provides { asked += it }, LocalKotlinCodeOpener provides KotlinCodeOpener { path, lineIn -> asked += path to lineIn(WORDS) }) {
                BlockPalette(EventType.EVERY_FRAME, null, BlockTypeKind.ACTOR, callableCustomBlocks(BlockScope.of(enemy, listOf(enemy), words = listOf(walk))), BlockDragState(onDrop = { _, _ -> }), onBlockSelected = { asked += it })
            }
        }
        onNodeWithContentDescription("Custom Blocks").performClick()
        listOf("Find usages", "Open its code").forEach { action ->
            onNodeWithText("Walk home").performMouseInput { rightClick() }
            waitForIdle()
            saveSnapshot("wordActions")
            onNodeWithText(action).performClick()
            waitForIdle()
        }
        assertEquals(listOf(RelationSubject.CustomBlock(KotlinWord.OWNER, "game.walk"), "Words.kt" to 5), asked)
    }

    @Test
    fun aBlockCallingAFunctionOpensItsKotlin() = uiTest(width = 320) {
        val walk = KotlinWord("game.walk", null, "Words.kt", emptyList(), "Walk home")
        val called = BlockScope.of(enemy, listOf(enemy), words = listOf(walk))
        var offered = emptyList<ContextAction>()
        var offeredByAnother = emptyList<ContextAction>()
        val opened = mutableListOf<Pair<String, Int?>>()
        showing {
            CompositionLocalProvider(LocalKotlinCodeOpener provides KotlinCodeOpener { path, lineIn -> opened += path to lineIn(WORDS) }) {
                offered = calledWordActions(BlockDefinition.CallBlock("game.walk"), called)
                offeredByAnother = calledWordActions(BlockDefinition.Stop(), called)
            }
        }
        assertEquals(listOf("Open its code"), offered.map { it.label })
        assertEquals(emptyList(), offeredByAnother)
        offered.single().onClick()
        assertEquals(listOf<Pair<String, Int?>>("Words.kt" to 5), opened)
    }

    @Test
    fun anEnumParameterIsChosenFromItsEntries() = uiTest(width = 640) {
        val gait = KotlinWord.Parameter(PropertyDefinition.Text("gait", "WALK"), "game.Gait", choices = listOf("WALK", "RUN"))
        val move = KotlinWord("game.move", null, "Words.kt", listOf(gait), "Move at a {gait}")
        var block by mutableStateOf(BlockDefinition.CallBlock("game.move"))
        showing { CallBlockParameters(block, BlockScope.of(enemy, listOf(enemy, game), words = listOf(move))) { block = it as BlockDefinition.CallBlock } }
        saveSnapshot("enumParameter")
        onNodeWithText("WALK").performClick()
        waitForIdle()
        onNodeWithText("RUN").performClick()
        waitForIdle()
        assertEquals(listOf<BlockArgument>(BlockArgument.Text("gait", TextValue.Fixed("RUN"))), block.arguments)
    }

    @Test
    fun anActorParameterIsChosenFromTheActorsThere() = uiTest(width = 640) {
        val who = KotlinWord.Parameter(PropertyDefinition.Actor("who"), "Positionable")
        val greet = KotlinWord("game.greet", null, "Words.kt", listOf(who), "Greet {who}")
        var block by mutableStateOf(BlockDefinition.CallBlock("game.greet"))
        val scope = BlockScope.of(enemy, listOf(enemy, game), words = listOf(greet)).copy(otherActor = OtherActor("Enemy"))
        showing { CallBlockParameters(block, scope) { block = it as BlockDefinition.CallBlock } }
        saveSnapshot("actorParameter")
        onNodeWithText("The other Actor").performClick()
        waitForIdle()
        onNodeWithText("This Actor").performClick()
        waitForIdle()
        assertEquals(listOf<BlockArgument>(BlockArgument.Actor("who", ActorValue.THIS)), block.arguments)
    }

    @Test
    fun aPlaceParameterTakesAnyPlaceAnActorTypeHas() = uiTest(width = 900) {
        val at = KotlinWord.Parameter(PropertyDefinition.Place("at"), "SceneOffset")
        val look = KotlinWord("game.look", null, "Words.kt", listOf(at), "Look at {at}")
        var block by mutableStateOf(BlockDefinition.CallBlock("game.look"))
        showing { CallBlockParameters(block, BlockScope.of(enemy, listOf(enemy, game), words = listOf(look))) { block = it as BlockDefinition.CallBlock } }
        saveSnapshot("placeParameter")
        onNodeWithText("A point").performClick()
        onNodeWithText("Where it started").performClick()
        waitForIdle()
        assertEquals(listOf<BlockArgument>(BlockArgument.Place("at", PlaceValue.Start)), block.arguments)
    }

    @Test
    fun aCallNeedingAnotherActorGoesIntoTheSectionWithOne() {
        val greet = KotlinWord("game.greet", null, "Words.kt", listOf(KotlinWord.Parameter(PropertyDefinition.Actor("who"), "Positionable")), "Greet {who}")
        val event = EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.WithActors("Enemy"), BlockDefinition.End))
        fun gapIn(type: BlockTypeDefinition) = BlockScope.of(type, listOf(enemy, game), words = listOf(greet)).gapFor(BlockDefinition.CallBlock("game.greet"), event)
        assertEquals(1, gapIn(game))
        assertEquals(null, gapIn(enemy))
    }

    @Test
    fun aCallGoesIntoTheSectionWhoseActorItTakes() {
        val wall = ActorTypeDefinition("Wall")
        val adopt = KotlinWord("game.adopt", null, "Words.kt", listOf(KotlinWord.Parameter(PropertyDefinition.Actor("who"), "Enemy")), "Adopt {who}")
        val event = EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.WithActors("Enemy"), BlockDefinition.End, BlockDefinition.WithActors("Wall"), BlockDefinition.End))
        val scope = BlockScope.of(game, listOf(enemy, wall, game), words = listOf(adopt))
        assertEquals(1, scope.gapFor(BlockDefinition.CallBlock("game.adopt"), event))
        fun dropped(on: EventDefinition) = BlockDefinition.CallBlock("game.adopt").let { blockDropOf(DraggedBlock.New(it), 0, listOf(it), 1, on, scope) }
        assertEquals(listOf(BlockDrop.ACCEPTED, BlockDrop.REFUSED), listOf(dropped(event), dropped(event.copy(blocks = emptyList()))))
    }

    @Test
    fun aHandWrittenPropertyIsNoBlock() {
        val height = KotlinWord("game.height", null, "Words.kt", emptyList(), "the height", result = CustomBlockResult.NUMBER, isProperty = true)
        val callable = callableCustomBlocks(BlockScope.of(enemy, listOf(enemy, game), words = listOf(height))).single { it.signature.word != null }
        assertEquals(false, callable.isBlock)
    }

    @Test
    fun aCallShowsWhatItCallsAndAValueForEachParameter() = uiTest(width = 640) {
        var block by mutableStateOf(BlockDefinition.CallBlock("explode", arguments = listOf(BlockArgument.Number("strength", NumberValue.Fixed(8f)))))
        showing {
            BlockRow(
                block = block,
                nesting = BlockNesting(0, BlockNesting.Role.PLAIN),
                scope = scope,
                index = 0,
                dragState = BlockDragState(onDrop = { _, _ -> }),
                onBlockChange = { block = it as BlockDefinition.CallBlock },
                onRemove = {},
            )
        }
        onNodeWithText("Run a custom Block").assertExists()
        onNodeWithText("explode").assertExists()
        onNodeWithText("strength").assertExists()
        onNodeWithText("8").assertExists()
        onNodeWithText("isLoud").assertExists()
        saveSnapshot("call-block")
        onNodeWithText("explode").performClick()
        onNodeWithText("reset of Game").performClick()
        waitForIdle()
        assertEquals(BlockDefinition.CallBlock("reset", manager = "Game"), block)
    }

    @Test
    fun aCallOfACustomBlockThatIsGoneSaysSo() = uiTest(width = 520) {
        showing {
            CallBlockParameters(BlockDefinition.CallBlock("vanish"), scope) {}
        }
        onNodeWithText("vanish no longer exists").assertExists()
    }

    @Test
    fun theSectionShowsTheNameDescriptionAndParameters() = uiTest(width = 520) {
        showing {
            CustomBlockSection(
                event = explode,
                scope = scope,
                actions = BlockTypeEditorActions(enemy, onCommand = { _, _ -> }, onCommandIfValid = { null }),
            )
        }
        onNodeWithText("Blows it up").assertExists()
        onNodeWithText("Parameters").assertExists()
        onNodeWithText("3").assertExists()
        onNodeWithText("If not given").assertExists()
        onNodeWithText("On if not given").assertExists()
        saveSnapshot("custom-block-section")
    }

    @Test
    fun theSectionSaysWhatTheOtherActorOfACustomBlockIs() = uiTest(width = 520) {
        var event by mutableStateOf(explode)
        showing { CustomBlockSection(event, scope, BlockTypeEditorActions(enemy, onCommand = { _, _ -> }, onCommandIfValid = { null })) }
        onNodeWithText("Its Blocks reach only the Actor it runs in.").assertExists()
        event = explode.copy(otherActorType = "Enemy")
        waitForIdle()
        onNodeWithText("Its Blocks can use the Enemy it meets.", substring = true).assertExists()
        saveSnapshot("custom-block-section-other-actor")
    }

    @Test
    fun aParameterlessCustomBlockSaysWhatParametersAreFor() = uiTest(width = 520) {
        showing {
            CustomBlockSection(
                event = explode.copy(parameters = emptyList()),
                scope = scope,
                actions = BlockTypeEditorActions(enemy, onCommand = { _, _ -> }, onCommandIfValid = { null }),
            )
        }
        onNodeWithText("No parameters yet", substring = true).assertExists()
    }

    @Test
    fun thePaletteOffersSendEventAndACallOfEveryCustomBlockButTheOneItIsIn() {
        val callables = callableCustomBlocks(scope)
        assertEquals(
            listOf(CallableCustomBlock(CustomBlockSignature("Enemy", "explode", listOf(strength, isLoud), "Blows it up"), null), CallableCustomBlock(CustomBlockSignature("Game", "reset", emptyList(), null), "Game")),
            callables,
        )
        assertEquals(
            listOf(BlockDefinition.SendEvent(), BlockDefinition.CallBlock("explode"), BlockDefinition.CallBlock("reset", manager = "Game")),
            paletteEntriesOf(PaletteTab.BuiltIn(BlockCategory.CUSTOM), EventType.EVERY_FRAME, BlockTypeKind.ACTOR, callables),
        )
        assertTrue(callables.first().isCalledFrom(explode))
        assertTrue(BlockKind.STOP.createDefault() in paletteEntriesOf(PaletteTab.BuiltIn(BlockCategory.MOVEMENT), EventType.EVERY_FRAME, BlockTypeKind.ACTOR, callables))
    }

    @Test
    fun aChosenCustomBlockKeepsTheValuesItsParametersStillTake() {
        val call = BlockDefinition.CallBlock("explode", arguments = listOf(BlockArgument.Number("strength", NumberValue.Fixed(8f)), BlockArgument.Toggle("isLoud", ToggleValue.Fixed(false))))
        val other = CallableCustomBlock(CustomBlockSignature("Boss", "explode", listOf(PropertyDefinition.Text("strength"), isLoud), null), "Boss")
        assertEquals(BlockDefinition.CallBlock("explode", manager = "Boss", arguments = listOf(BlockArgument.Toggle("isLoud", ToggleValue.Fixed(false)))), call.calling(other))
    }

    @Test
    fun removingACustomBlockFromTheListDeletesItWithItsCallsUnlessItReplacesAnInheritedOne() {
        val dispatched = mutableListOf<Invocation<*>>()
        BlockTypeEditorActions(enemy, onCommand = { invocation, _ -> dispatched += invocation.copy(asked = null) }, onCommandIfValid = { null }).removeEvent(0, scope)
        val boss = ActorTypeDefinition("Boss", parent = "Enemy", events = listOf(explode))
        val bossScope = BlockScope.of(boss, listOf(enemy, boss, game))
        BlockTypeEditorActions(boss, onCommand = { invocation, _ -> dispatched += invocation.copy(asked = null) }, onCommandIfValid = { null }).removeEvent(0, bossScope)
        assertEquals<List<Invocation<*>>>(
            listOf(Invocation(DeleteCustomBlock, DeleteCustomBlock.Input("Enemy", "explode")), Invocation(RemoveEvent, RemoveEvent.Input("Boss", 0))),
            dispatched,
        )
    }

    @Test
    fun aCallWithASentenceReadsAsItWithItsParametersAsFields() = uiTest(width = 640) {
        val shake = explode.copy(sentence = "Blow up with {strength}", category = "camera")
        val shakeScope = BlockScope.of(enemy.copy(events = listOf(shake)), listOf(enemy.copy(events = listOf(shake)), game))
        showing {
            BlockRow(
                block = BlockDefinition.CallBlock("explode", arguments = listOf(BlockArgument.Number("strength", NumberValue.Fixed(8f)))),
                nesting = BlockNesting(0, BlockNesting.Role.PLAIN),
                scope = shakeScope,
                index = 0,
                dragState = BlockDragState(onDrop = { _, _ -> }),
                onBlockChange = {},
                onRemove = {},
            )
        }
        onNodeWithText("Blow up with").assertExists()
        onNodeWithText("8").assertExists()
        onNodeWithText("strength").assertDoesNotExist()
        onNodeWithText("isLoud").assertExists()
        saveSnapshot("call-block-sentence")
    }

    @Test
    fun customBlocksShowInTheirCategoryAndTheProjectsOwnCategoriesAreTabs() {
        val moving = CallableCustomBlock(CustomBlockSignature("Enemy", "dash", emptyList(), null, category = "movement"), null)
        val combat = CallableCustomBlock(CustomBlockSignature("Enemy", "hit", emptyList(), null, category = "Combat"), null)
        val plain = CallableCustomBlock(CustomBlockSignature("Enemy", "wait", emptyList(), null), null)
        val callables = listOf(moving, combat, plain)
        val tabs = PaletteTab.availableIn(EventType.EVERY_FRAME, BlockTypeKind.MANAGER, callables)
        assertTrue(PaletteTab.BuiltIn(BlockCategory.MOVEMENT) in tabs)
        assertEquals(tabs.indexOf(PaletteTab.BuiltIn(BlockCategory.CUSTOM)) + 1, tabs.indexOf(PaletteTab.Own("Combat")))
        assertEquals(listOf(BlockDefinition.CallBlock("hit")), paletteEntriesOf(PaletteTab.Own("Combat"), EventType.EVERY_FRAME, BlockTypeKind.ACTOR, callables))
        assertEquals(BlockDefinition.CallBlock("dash"), paletteEntriesOf(PaletteTab.BuiltIn(BlockCategory.MOVEMENT), EventType.EVERY_FRAME, BlockTypeKind.ACTOR, callables).last())
        assertEquals(listOf(BlockDefinition.SendEvent()) + callables.map { it.toCall() }, paletteEntriesOf(PaletteTab.BuiltIn(BlockCategory.CUSTOM), EventType.EVERY_FRAME, BlockTypeKind.ACTOR, callables))
    }

    @Test
    fun theSectionShowsHowItReadsAndOffersEveryCategory() = uiTest(width = 520) {
        showing {
            CustomBlockSection(
                event = explode.copy(sentence = "Blow up with {strength}", category = "Combat"),
                scope = scope,
                actions = BlockTypeEditorActions(enemy, onCommand = { _, _ -> }, onCommandIfValid = { null }),
            )
        }
        onNodeWithText("Blow up with {strength}").assertExists()
        onNodeWithText("Combat").assertExists()
        saveSnapshot("custom-block-section-reading")
        assertEquals(listOf("movement", "actors", "properties", "flow", "timers", "story", "scenes", "audio", "camera", "custom", "code", "Combat", null), categoryChoicesOf(listOf("Combat")))
    }

    @Test
    fun aValueCanReadACustomBlocksResultAndTheSectionSaysWhatItGivesBack() = uiTest(width = 640) {
        val half = EventDefinition(EventType.CUSTOM_BLOCK, name = "half", parameters = listOf(strength), result = CustomBlockResult.NUMBER, sentence = "Half of {strength}")
        val withResult = enemy.copy(events = listOf(explode, half))
        val resultScope = BlockScope.of(withResult, listOf(withResult, game))
        showing {
            Column {
                BlockRow(
                    block = BlockDefinition.SetNumber("health", NumberValue.Result("half", arguments = listOf(BlockArgument.Number("strength", NumberValue.Fixed(6f))))),
                    nesting = BlockNesting(0, BlockNesting.Role.PLAIN),
                    scope = resultScope,
                    index = 0,
                    dragState = BlockDragState(onDrop = { _, _ -> }),
                    onBlockChange = {},
                    onRemove = {},
                )
                CustomBlockSection(half, resultScope, BlockTypeEditorActions(withResult, onCommand = { _, _ -> }, onCommandIfValid = { null }))
            }
        }
        assertEquals(2, onAllNodesWithText("half").fetchSemanticsNodes().size, "The call names it, and so does its section.")
        onNodeWithText("Half of").assertExists()
        onNodeWithText("6").assertExists()
        onNodeWithText("Gives back").assertExists()
        onNodeWithText("A number").assertExists()
        saveSnapshot("custom-block-result")
        assertEquals(
            listOf(BlockDefinition.ResultNumber()),
            paletteEntriesOf(PaletteTab.BuiltIn(BlockCategory.FLOW), EventType.CUSTOM_BLOCK, BlockTypeKind.ACTOR, emptyList(), CustomBlockResult.NUMBER).filter { BlockKind.of(it).name.startsWith("RESULT") },
        )
        assertEquals(emptyList(), paletteEntriesOf(PaletteTab.BuiltIn(BlockCategory.FLOW), EventType.CUSTOM_BLOCK, BlockTypeKind.ACTOR, emptyList()).filter { BlockKind.of(it).name.startsWith("RESULT") })
    }

    @Test
    fun anEventShowsItsLocalValuesAndOffersToAddOne() = uiTest(width = 520) {
        val event = EventDefinition(EventType.EVERY_FRAME, locals = listOf(PropertyDefinition.Number("count", 2f), PropertyDefinition.Toggle("isDone")))
        showing {
            LocalValuesSection(event, 0, scope, BlockTypeEditorActions(enemy, onCommand = { _, _ -> }, onCommandIfValid = { null }))
        }
        onNodeWithText("Local values").assertExists()
        onNodeWithText("count").assertExists()
        onNodeWithText("isDone").assertExists()
        onNodeWithText("Starts as").assertExists()
        onNodeWithText("If not given").assertDoesNotExist()
        saveSnapshot("local-values")
    }

    @Test
    fun anEventWithoutLocalValuesOffersOnlyAQuietButtonForTheFirst() = uiTest(width = 520, height = 200) {
        val dispatched = mutableListOf<Invocation<*>>()
        showing {
            LocalValuesSection(EventDefinition(EventType.EVERY_FRAME), 0, scope, BlockTypeEditorActions(enemy, onCommand = { invocation, _ -> dispatched += invocation.copy(asked = null) }, onCommandIfValid = { null }))
        }
        onNodeWithText("Local values").assertDoesNotExist()
        saveSnapshot("local-values-none")
        onNodeWithText("Local value").performClick()
        waitForIdle()
        onNodeWithText("Toggle").performClick()
        waitForIdle()
        assertEquals(1, dispatched.size)
    }

    private companion object {
        const val WORDS = "package game\n\nfun walk(steps: Int) = Unit\n@BlockSentence(\"Walk home\")\nfun walk() = Unit\n"
    }
}
