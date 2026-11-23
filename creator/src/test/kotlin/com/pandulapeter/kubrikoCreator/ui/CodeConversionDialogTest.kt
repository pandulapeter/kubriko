/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.actorTypes.CodeConversion
import com.pandulapeter.kubrikoCreator.template.ProposedFileChange
import com.pandulapeter.kubrikoCreator.testing.saveSnapshot
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import kotlinx.coroutines.CompletableDeferred
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class CodeConversionDialogTest {
    private val proposed = CodeConversion.Proposed(
        actorType = "Spark",
        changes = listOf(
            ProposedFileChange("src/commonMain/kotlin/com/example/game/Spark.kt", before = "", after = "class Spark\n", isNew = true),
            ProposedFileChange(
                "src/commonMain/kotlin/com/example/game/GameSerialization.kt",
                before = "    *GeneratedActorTypes.metadata.toTypedArray(),\n)\n",
                after = "    *GeneratedActorTypes.metadata.toTypedArray(),\n    Spark.metadata,\n)\n",
            ),
            ProposedFileChange(".kubriko/actors/Spark.json", before = "{}", after = null),
        ),
        byHand = emptyList(),
    )

    @Test
    fun theChangesAreShownAndConvertingMakesTheOneShown() = uiTest(width = 800, height = 640) {
        val converted = mutableListOf<String>()
        showing {
            CodeConversionDialog(actorType = "Spark", conversionOf = { proposed }, onConvert = { converted += it }, onCommitFirst = {}, onDismiss = {})
        }
        onNodeWithText("New file: src/commonMain/kotlin/com/example/game/Spark.kt").assertExists()
        onNodeWithText("src/commonMain/kotlin/com/example/game/GameSerialization.kt").assertExists()
        onNodeWithText(".kubriko/actors/Spark.json (no longer needed, so it is deleted)").assertExists()
        onNodeWithText("Commit first", substring = true).assertExists()
        saveSnapshot("code-conversion")
        onNodeWithText("Convert to code").performClick()
        assertEquals(listOf(proposed.id), converted)
    }

    @Test
    fun whileItIsReadOrWhenItIsRefusedNothingCanBeConverted() = uiTest(width = 800, height = 400) {
        val reading = CompletableDeferred<CodeConversion>()
        showing {
            CodeConversionDialog(actorType = "Spark", conversionOf = { reading.await() }, onConvert = {}, onCommitFirst = {}, onDismiss = {})
        }
        onNodeWithText("Reading what converting Spark changes…").assertExists()
        onNodeWithText("Convert to code").assertIsNotEnabled()
        reading.complete(CodeConversion.Refused(Rejection(CommandProblem.CONVERT_IN_A_FAMILY, "Spark")))
        waitForIdle()
        onNodeWithText("Spark can't be converted to code while it is in a family", substring = true).assertExists()
        onNodeWithText("Convert to code").assertIsNotEnabled()
        onNodeWithText("Commit first", substring = true).assertDoesNotExist()
        saveSnapshot("code-conversion-refused")
    }
}
