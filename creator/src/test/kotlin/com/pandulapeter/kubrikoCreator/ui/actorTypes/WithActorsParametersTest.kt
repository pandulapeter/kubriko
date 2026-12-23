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

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.BlockTypeKind
import com.pandulapeter.kubrikoCreator.actors.ConditionDefinition
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.NumberValue
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.TextValue
import com.pandulapeter.kubrikoCreator.actors.WhichActors
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.actorTypes.AddBlock
import com.pandulapeter.kubrikoCreator.testing.saveSnapshot
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class WithActorsParametersTest {
    private val enemy = ActorTypeDefinition("Enemy", properties = listOf(PropertyDefinition.Number("hp", 3f)))
    private val blocks = listOf(
        BlockDefinition.WithActors("Enemy", WhichActors.NEAREST),
        BlockDefinition.ChangeNumber("hp", by = NumberValue.Fixed(-1f), manager = "Enemy"),
        BlockDefinition.If(ConditionDefinition.Number("hp", manager = "Enemy")),
        BlockDefinition.RemoveOther,
        BlockDefinition.End,
        BlockDefinition.End,
        BlockDefinition.Stop(),
    )
    private val dispatched = mutableListOf<Invocation<*>>()

    private fun showingBomb(blocks: List<BlockDefinition>, checks: ComposeUiTest.() -> Unit) = uiTest(width = 1300, height = 800) {
        val bomb = ActorTypeDefinition("Bomb", events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = blocks)))
        showing {
            BlockTypeEditor(
                definition = bomb,
                scope = BlockScope.of(bomb, listOf(bomb, enemy)),
                sprites = SpriteChoices(),
                inheritance = Inheritance(),
                isChangedByHand = false,
                onCommand = { invocation, _ -> dispatched += invocation.copy(expected = null) },
                currentDefinition = { bomb },
                onCommandIfValid = { null },
                onTypeSelected = {},
            )
        }
        checks()
    }

    @Test
    fun aSectionSaysWhichActorsItRunsForAndItsBlocksReachTheirProperties() = showingBomb(blocks) {
        onNodeWithText("the nearest Actor of").assertIsDisplayed()
        onNodeWithText("This does nothing", substring = true).assertDoesNotExist()
        onNodeWithText("no longer exists", substring = true).assertDoesNotExist()
        saveSnapshot("with-actors")
    }

    @Test
    fun aSectionForNamedActorsTakesTheirName() = showingBomb(listOf(BlockDefinition.WithActors("Enemy", WhichActors.NAMED, TextValue.Fixed("Gate")), BlockDefinition.End)) {
        onNodeWithText("the named Actors of").assertIsDisplayed()
        onNodeWithText("Gate").assertIsDisplayed()
        saveSnapshot("with-named-actors")
    }

    @Test
    fun aBlockAboutTheOtherActorSaysWhenThereIsNone() = showingBomb(listOf(BlockDefinition.RemoveOther)) {
        onNodeWithText("This does nothing: there's no other Actor here.", substring = true).assertIsDisplayed()
        saveSnapshot("other-actor-missing")
    }

    @Test
    fun aBlockAboutTheOtherActorClickedInThePaletteGoesIntoTheSection() = showingBomb(listOf(BlockDefinition.WithActors("Enemy"), BlockDefinition.End, BlockDefinition.Stop())) {
        onNodeWithContentDescription("Actors").performClick()
        onNodeWithText("Remove the other Actor").performClick()
        waitForIdle()
        assertEquals<List<Invocation<*>>>(listOf(Invocation(AddBlock, AddBlock.Input("Bomb", 0, BlockDefinition.RemoveOther, index = 1))), dispatched)
    }

    @Test
    fun onlyAnActorIsOfferedItsNearest() {
        assertEquals(WhichActors.entries, whichActorsOffered(BlockScope("Bomb"), WhichActors.EVERY))
        val game = BlockScope("Game", BlockTypeKind.MANAGER)
        assertEquals(listOf(WhichActors.EVERY, WhichActors.RANDOM, WhichActors.NAMED), whichActorsOffered(game, WhichActors.EVERY))
        assertEquals(WhichActors.entries, whichActorsOffered(game, WhichActors.NEAREST))
    }
}
