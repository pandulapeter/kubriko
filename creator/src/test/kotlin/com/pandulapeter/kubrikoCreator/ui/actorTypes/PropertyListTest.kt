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

import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.rightClick
import com.pandulapeter.kubrikoCreator.actors.BlockTypeKind
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.PropertyNaming
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.testing.saveSnapshot
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import com.pandulapeter.kubrikoCreator.ui.components.ListItemKeys
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.actor_type_properties_empty
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class PropertyListTest {

    @Test
    fun removingAPropertyAboveTheOneBeingTypedIntoKeepsEachRowsText() = uiTest {
        var properties by mutableStateOf<List<PropertyDefinition>>(
            listOf(
                PropertyDefinition.Text(name = "first", initialValue = "A"),
                PropertyDefinition.Text(name = "second", initialValue = "B"),
                PropertyDefinition.Text(name = "third", initialValue = "C"),
            ),
        )
        showing {
            val itemKeys = remember { ListItemKeys<PropertyDefinition>() }
            val keys = remember(itemKeys, properties) { itemKeys.update(properties) }
            LazyColumn {
                propertyListItems(
                    properties = properties,
                    propertyKeys = keys,
                    typeKind = BlockTypeKind.ACTOR,
                    emptyHint = Res.string.actor_type_properties_empty,
                    onAdded = {},
                    onChanged = { name, property -> properties = properties.map { if (it.name == name) property else it } },
                    onRenamed = { _, _ -> null },
                    onRemoved = { name -> properties = properties.filter { it.name != name } },
                )
            }
        }
        val field = onNode(hasSetTextAction() and hasText("B"))
        field.requestFocus()
        field.performTextReplacement("B2")
        waitForIdle()
        properties = properties.drop(1)
        waitForIdle()
        val typedField = onNode(hasSetTextAction() and hasText("B2"))
        typedField.assertIsFocused()
        onAllNodes(hasSetTextAction() and hasText("B2")).assertCountEquals(1)
        onAllNodes(hasSetTextAction() and hasText("C")).assertCountEquals(1)
        typedField.performTextReplacement("B3")
        waitForIdle()
        assertEquals(listOf("B3", "C"), properties.map { (it as PropertyDefinition.Text).initialValue })
    }

    @Test
    fun findUsagesIsOfferedForOwnAndInheritedPropertiesAlike() = uiTest {
        val found = mutableListOf<String>()
        showing {
            LazyColumn {
                propertyListItems(
                    properties = listOf(PropertyDefinition.Number("speed")),
                    propertyKeys = listOf(1L),
                    typeKind = BlockTypeKind.ACTOR,
                    emptyHint = Res.string.actor_type_properties_empty,
                    onAdded = {},
                    onChanged = { _, _ -> },
                    onRenamed = { _, _ -> null },
                    onRemoved = {},
                    inheritedProperties = listOf(InheritedProperty(PropertyDefinition.Toggle("isHot"), "Enemy")),
                    onFindUsages = { found += it },
                )
            }
        }
        onNodeWithText("isHot (from Enemy)").performMouseInput { rightClick() }
        onNodeWithText("Find usages").performClick()
        assertEquals(listOf("isHot"), found)
        onNodeWithContentDescription("Number").performMouseInput { rightClick() }
        onNodeWithText("Find usages").performClick()
        assertEquals(listOf("isHot", "speed"), found)
    }

    @Test
    fun anInheritedPropertysValueIsChangedInItsRowAndGoesBackToTheParents() = uiTest(height = 260) {
        val hp = PropertyDefinition.Number("hp", 3f)
        var own by mutableStateOf<List<PropertyDefinition>>(listOf(PropertyDefinition.Number("speed", 7f)))
        showing {
            val itemKeys = remember { ListItemKeys<PropertyDefinition>() }
            val keys = remember(itemKeys, own) { itemKeys.update(own) }
            LazyColumn {
                propertyListItems(
                    properties = own,
                    propertyKeys = keys,
                    typeKind = BlockTypeKind.ACTOR,
                    emptyHint = Res.string.actor_type_properties_empty,
                    onAdded = {},
                    onChanged = { name, property -> own = own.filter { it.name != name } + property },
                    onRenamed = { _, _ -> null },
                    onRemoved = { name -> own = own.filter { it.name != name } },
                    inheritedProperties = own.firstOrNull { it.name == "hp" }.let { listOf(InheritedProperty(it ?: hp, "Enemy", hasOwnValue = it != null)) },
                )
            }
        }
        onNodeWithContentDescription("Start as in Enemy").assertDoesNotExist()
        val field = onNode(hasSetTextAction() and hasText("3"))
        field.requestFocus()
        field.performTextReplacement("12")
        waitForIdle()
        onNode(hasSetTextAction() and hasText("12")).assertIsFocused()
        assertEquals(listOf(PropertyDefinition.Number("speed", 7f), PropertyDefinition.Number("hp", 12f)), own)
        onAllNodes(hasSetTextAction() and hasText("hp")).assertCountEquals(0)
        saveSnapshot("inherited-property")
        onNodeWithContentDescription("Start as in Enemy").performClick()
        waitForIdle()
        assertEquals(listOf("speed"), own.map { it.name })
    }

    @Test
    fun aPropertyIsRenamedOnlyOnceItsNameIsDone() = uiTest {
        val renames = mutableListOf<String>()
        var properties by mutableStateOf<List<PropertyDefinition>>(listOf(PropertyDefinition.Number(name = "speed"), PropertyDefinition.Text(name = "cry")))
        var isShown by mutableStateOf(true)
        showing {
            if (isShown) {
                val itemKeys = remember { ListItemKeys<PropertyDefinition>() }
                val keys = remember(itemKeys, properties) { itemKeys.update(properties) }
                LazyColumn {
                    propertyListItems(
                        properties = properties,
                        propertyKeys = keys,
                        typeKind = BlockTypeKind.ACTOR,
                        emptyHint = Res.string.actor_type_properties_empty,
                        onAdded = {},
                        onChanged = { _, _ -> },
                        onRenamed = { name, property ->
                            if (property.name == "refused") {
                                Rejection(CommandProblem.PROPERTY_KIND_CHANGED)
                            } else {
                                renames += property.name
                                properties = properties.map { if (it.name == name) property else it }
                                null
                            }
                        },
                        onRemoved = {},
                    )
                }
            }
        }
        fun field(text: String) = onNode(hasSetTextAction() and hasText(text))
        fun typeInto(text: String, newText: String) = field(text).run {
            requestFocus()
            performTextReplacement(newText)
        }
        fun focusTheInitialValue() = field("0").requestFocus().also { waitForIdle() }
        typeInto("speed", "s")
        field("s").performTextReplacement("sp")
        field("sp").performTextReplacement("agility")
        waitForIdle()
        assertEquals(emptyList(), renames)
        field("agility").performKeyInput { pressKey(Key.Enter) }
        waitForIdle()
        assertEquals(listOf("agility"), renames)

        typeInto("agility", "cry")
        focusTheInitialValue()
        assertEquals(listOf("agility"), renames)
        field("agility").assertExists()

        typeInto("agility", "refused")
        field("refused").performKeyInput { pressKey(Key.Enter) }
        waitForIdle()
        onNodeWithText("A Property's kind can't change. Remove it and add a new one instead.").assertExists()
        saveSnapshot("property-rename-refused")
        focusTheInitialValue()
        field("agility").assertExists()
        assertEquals(listOf("agility"), renames)
        typeInto("agility", "refused")
        field("refused").performKeyInput { pressKey(Key.Enter) }
        field("refused").performKeyInput { pressKey(Key.Escape) }
        waitForIdle()
        field("agility").assertExists()
        onNodeWithText("A Property's kind can't change. Remove it and add a new one instead.").assertDoesNotExist()

        typeInto("agility", "pace")
        field("pace").performKeyInput { pressKey(Key.Escape) }
        waitForIdle()
        field("agility").assertExists()

        typeInto("agility", "pace")
        focusTheInitialValue()
        assertEquals(listOf("agility", "pace"), renames)

        typeInto("pace", "tempo")
        isShown = false
        waitForIdle()
        assertEquals(listOf("agility", "pace", "tempo"), renames)
    }

    @Test
    fun aNameIsRenamedToOnlyWhenItIsNewAndValid() {
        val isPropertyName = { name: String -> PropertyNaming.validate(name, listOf("cry"), BlockTypeKind.ACTOR) == null }
        assertEquals("pace", renamedName("pace", "speed", isPropertyName))
        assertEquals(null, renamedName("speed", "speed", isPropertyName))
        assertEquals(null, renamedName("cry", "speed", isPropertyName))
        assertEquals(null, renamedName("", "speed", isPropertyName))
    }
}
