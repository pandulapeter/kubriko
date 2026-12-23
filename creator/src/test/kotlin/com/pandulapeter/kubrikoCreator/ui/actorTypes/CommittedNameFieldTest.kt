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
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import com.pandulapeter.kubrikoCreator.foundation.FieldEdits
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import com.pandulapeter.kubrikoCreator.ui.LocalOpenEdits
import com.pandulapeter.kubrikoCreator.workspace.OpenEdits
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.action_save
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class CommittedNameFieldTest {

    @Test
    fun aNameBeingTypedIsCommittedOnceWhenTheProjectCloses() = uiTest {
        val openEdits = OpenEdits()
        val renames = mutableListOf<String>()
        var isShown by mutableStateOf(true)
        showing {
            CompositionLocalProvider(LocalOpenEdits provides openEdits) {
                if (isShown) {
                    CommittedNameField(
                        name = "speed",
                        label = Res.string.action_save,
                        isValid = { it.isNotEmpty() },
                        onRename = {
                            renames += it
                            null
                        },
                        rejection = null,
                        onRejectionChange = {},
                    )
                }
            }
        }
        onNode(hasSetTextAction()).requestFocus()
        onNode(hasSetTextAction()).performTextReplacement("pace")
        waitForIdle()
        assertEquals(emptyList(), renames)
        runOnIdle(openEdits::commitAll)
        assertEquals(listOf("pace"), renames)
        isShown = false
        waitForIdle()
        assertEquals(listOf("pace"), renames)
    }

    @Test
    fun aRenameRefusedAfterItWaitedPutsTheNameBackAndCanBeAskedForAgain() = uiTest {
        val outcomes = mutableListOf<(Boolean) -> Unit>()
        showing {
            CommittedNameField(
                name = "speed",
                label = Res.string.action_save,
                isValid = { it.isNotEmpty() },
                onRename = {
                    outcomes += FieldEdits.holding()
                    null
                },
                rejection = null,
                onRejectionChange = {},
            )
        }
        val field = onNode(hasSetTextAction())
        repeat(2) { round ->
            field.requestFocus()
            field.performTextReplacement("pace")
            field.performKeyInput { pressKey(Key.Enter) }
            waitForIdle()
            assertEquals(round + 1, outcomes.size)
            onNodeWithText("pace").assertExists()
            runOnIdle { outcomes.last()(false) }
            waitForIdle()
            onNodeWithText("speed").assertExists()
        }
    }
}
