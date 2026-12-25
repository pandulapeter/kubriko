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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.pressKey
import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.KotlinParent
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.NameProblem
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.testing.saveSnapshot
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import com.pandulapeter.kubrikoCreator.ui.KotlinCodeOpener
import com.pandulapeter.kubrikoCreator.ui.LocalKotlinCodeOpener
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class BlockTypeHeaderTest {

    @Test
    fun theChildrenPastTheFirstFewAreChosenFromASearchableList() = uiTest(width = 900, height = 500) {
        val children = (1..30).map { "Enemy$it" } + "Vampire"
        var selected: String? = null
        showing {
            BlockTypeHeader(
                definition = ActorTypeDefinition(name = "Enemy"),
                inheritance = Inheritance(children = children),
                flashKey = null,
                onRename = { null },
                onParentChange = {},
                onOnlyParentChange = {},
                onTypeSelected = { selected = it },
                onConvertToCode = {},
                onDelete = {},
            )
        }
        onNodeWithText("28 more").performClick()
        onNode(hasSetTextAction() and isFocused()).performTextInput("vamp")
        onNodeWithText("Enemy4").assertDoesNotExist()
        saveSnapshot("type-header-children-search")
        onNode(hasSetTextAction() and isFocused()).performKeyInput { pressKey(Key.Enter) }
        assertEquals("Vampire", selected)
        onNodeWithText("28 more").performClick()
        onNode(hasSetTextAction() and isFocused()).performTextInput("Enemy2")
        onNode(hasSetTextAction() and isFocused()).performKeyInput { pressKey(Key.Enter) }
        assertEquals("Enemy2", selected, "a child shown by name is found too")
    }

    @Test
    fun aHandWrittenParentIsOpenedFromBesideItsName() = uiTest(width = 900, height = 120) {
        val opened = mutableListOf<Pair<String, Int?>>()
        var parent by mutableStateOf<String?>("game.Walker")
        showing {
            CompositionLocalProvider(LocalKotlinCodeOpener provides KotlinCodeOpener { path, lineIn -> opened += path to lineIn("fun Walker.stop() = Unit\nabstract class Walker") }) {
                BlockTypeHeader(
                    definition = ActorTypeDefinition(name = "Enemy", parent = parent),
                    inheritance = Inheritance(parentChoices = listOf("game.Walker"), kotlinParent = KotlinParent("game.Walker", "src/Walker.kt")),
                    flashKey = null,
                    onRename = { null },
                    onParentChange = {},
                    onOnlyParentChange = {},
                    onTypeSelected = {},
                    onConvertToCode = {},
                    onDelete = {},
                )
            }
        }
        saveSnapshot("type-header-kotlin-parent")
        onNodeWithContentDescription("Open its code").performClick()
        assertEquals(listOf<Pair<String, Int?>>("src/Walker.kt" to 2), opened)
        parent = "Monster"
        waitForIdle()
        onNodeWithContentDescription("Open its code").assertDoesNotExist()
    }

    @Test
    fun theTypeIsRenamedByAClickOnItsName() = uiTest(width = 900, height = 120) {
        var definition by mutableStateOf(ActorTypeDefinition(name = "Enemy"))
        showing {
            BlockTypeHeader(
                definition = definition,
                inheritance = Inheritance(),
                flashKey = null,
                onRename = { name -> if (name == "Vampire") Rejection(NameProblem.TYPE_TAKEN) else null.also { definition = definition.copy(name = name) } },
                onParentChange = {},
                onOnlyParentChange = {},
                onTypeSelected = {},
                onConvertToCode = {},
                onDelete = {},
            )
        }
        saveSnapshot("type-header")
        onNodeWithText("Enemy").performClick()
        onNode(hasSetTextAction()).performTextReplacement("Vampire")
        onNode(hasSetTextAction()).performKeyInput { pressKey(Key.Enter) }
        saveSnapshot("type-header-renaming-refused")
        onNode(hasSetTextAction() and hasText("Vampire")).performTextReplacement("Bat")
        onNode(hasSetTextAction()).performKeyInput { pressKey(Key.Enter) }
        waitForIdle()
        onNode(hasSetTextAction()).assertDoesNotExist()
        onNodeWithText("Bat").assertExists()
    }

    @Test
    fun onlyAnActorTypeOffersToBeConvertedToCode() = uiTest(width = 900, height = 200) {
        var definition by mutableStateOf<BlockTypeDefinition>(ActorTypeDefinition(name = "Spark"))
        var convertedCount = 0
        showing {
            BlockTypeHeader(
                definition = definition,
                inheritance = Inheritance(),
                flashKey = null,
                onRename = { null },
                onParentChange = {},
                onOnlyParentChange = {},
                onTypeSelected = {},
                onConvertToCode = { convertedCount++ },
                onDelete = {},
            )
        }
        onNodeWithContentDescription("More options").performClick()
        saveSnapshot("type-header-menu")
        onNodeWithText("Convert to code").performClick()
        assertEquals(1, convertedCount)
        definition = ManagerTypeDefinition(name = "Hud")
        waitForIdle()
        onNodeWithContentDescription("More options").performClick()
        onNodeWithText("Delete Manager type").assertExists()
        onNodeWithText("Convert to code").assertDoesNotExist()
    }

    @Test
    fun aManagerTypeHasAParentOnceThereIsAHandWrittenOne() = uiTest(width = 900, height = 300) {
        var definition by mutableStateOf(ManagerTypeDefinition(name = "Hud"))
        var choices by mutableStateOf(emptyList<String>())
        showing {
            BlockTypeHeader(
                definition = definition,
                inheritance = Inheritance(parentChoices = choices),
                flashKey = null,
                onRename = { null },
                onParentChange = { definition = definition.copy(parent = it) },
                onOnlyParentChange = {},
                onTypeSelected = {},
                onConvertToCode = {},
                onDelete = {},
            )
        }
        onNodeWithText("None").assertDoesNotExist()
        choices = listOf("game.Record")
        waitForIdle()
        onNodeWithText("None").performClick()
        onNodeWithText("game.Record").performClick()
        assertEquals("game.Record", definition.parent)
        choices = emptyList()
        waitForIdle()
        onNodeWithText("game.Record").assertExists("A parent that is gone stays shown.")
        saveSnapshot("type-header-manager-parent")
    }

    @Test
    fun aTypeWithChildrenCanBeOnlyAParent() = uiTest(width = 900, height = 120) {
        var definition by mutableStateOf(ActorTypeDefinition(name = "Enemy"))
        var children by mutableStateOf(emptyList<String>())
        showing {
            BlockTypeHeader(
                definition = definition,
                inheritance = Inheritance(children = children),
                flashKey = null,
                onRename = { null },
                onParentChange = {},
                onOnlyParentChange = { definition = definition.copy(isOnlyParent = it) },
                onTypeSelected = {},
                onConvertToCode = {},
                onDelete = {},
            )
        }
        onNodeWithText("Only a parent").assertDoesNotExist()
        children = listOf("Bat")
        waitForIdle()
        onNodeWithText("Only a parent").performClick()
        assertEquals(true, definition.isOnlyParent)
        saveSnapshot("type-header-only-parent")
        children = emptyList()
        waitForIdle()
        onNodeWithText("Only a parent").performClick()
        assertEquals(false, definition.isOnlyParent)
    }
}
