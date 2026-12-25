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
import com.pandulapeter.kubrikoCreator.template.KubrikoInstance
import com.pandulapeter.kubrikoCreator.template.OptInChange
import com.pandulapeter.kubrikoCreator.template.OptInProblem
import com.pandulapeter.kubrikoCreator.template.OptInStep
import com.pandulapeter.kubrikoCreator.template.ProposedFileChange
import com.pandulapeter.kubrikoCreator.testing.saveSnapshot
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class ProjectOptInDialogTest {
    private val world = KubrikoInstance("game/src/commonMain/kotlin/com/example/World.kt", 12, "game")
    private val menu = KubrikoInstance("game/src/commonMain/kotlin/com/example/Menu.kt", 30, "game")
    private val proposed = OptInChange.Proposed(
        changes = listOf(
            ProposedFileChange(world.path, before = "    Kubriko.newInstance(\n        clock,\n    )\n", after = "    Kubriko.newInstance(\n        *KubrikoWiring.createManagers().toTypedArray(),\n        clock,\n    )\n"),
            ProposedFileChange(".kubriko/project.json", before = "", after = "{}\n", isNew = true),
        ),
        byHand = listOf(OptInStep.APPLY_COMPOSE_PLUGIN to "game/build.gradle.kts"),
    )

    @Test
    fun theChangeOfTheChosenInstanceIsShownAndMade() = uiTest(width = 860, height = 720) {
        val applied = mutableListOf<Pair<KubrikoInstance, String>>()
        showing {
            ProjectOptInDialog(
                instances = listOf(menu, world),
                changeFor = { if (it == world) proposed else OptInChange.Refused(OptInProblem.CODE_WITHOUT_PACKAGE, listOf(it.path)) },
                onApply = { instance, change -> applied += instance to change.id },
                onCommitFirst = {},
                onDismiss = {},
            )
        }
        onNodeWithText("The code in ${menu.path} is in no package", substring = true).assertExists()
        onNodeWithText("Apply changes").assertIsNotEnabled()
        onNodeWithText("Commit first").assertDoesNotExist()
        onNodeWithText("${menu.path}, line 30").performClick()
        onNodeWithText("${world.path}, line 12").performClick()
        onNodeWithText("New files:\n.kubriko/project.json").assertExists()
        onNodeWithText("Apply the Gradle plugin org.jetbrains.compose in game/build.gradle.kts.").assertExists()
        onNodeWithText("Commit first").assertExists()
        saveSnapshot("opt-in")
        onNodeWithText("Apply changes").performClick()
        assertEquals(listOf(world to proposed.id), applied)
    }

    @Test
    fun aProjectWithoutAGameSaysSo() = uiTest(width = 860, height = 400) {
        showing { ProjectOptInDialog(instances = emptyList(), changeFor = { proposed }, onApply = { _, _ -> }, onCommitFirst = null, onDismiss = {}) }
        onNodeWithText("No Kotlin file of the project calls Kubriko.newInstance", substring = true).assertExists()
        onNodeWithText("Apply changes").assertIsNotEnabled()
        saveSnapshot("opt-in-refused")
    }
}
