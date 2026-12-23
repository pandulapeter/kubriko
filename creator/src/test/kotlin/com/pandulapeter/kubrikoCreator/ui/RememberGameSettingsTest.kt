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

import androidx.compose.material3.Text
import androidx.compose.ui.test.ExperimentalTestApi
import com.pandulapeter.kubrikoCreator.commands.CommandHistory
import com.pandulapeter.kubrikoCreator.project.GameIdentity
import com.pandulapeter.kubrikoCreator.project.GameSettings
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.testDirectory
import com.pandulapeter.kubrikoCreator.testing.uiTest
import kotlinx.coroutines.flow.MutableStateFlow
import java.io.File
import kotlin.test.Test

@OptIn(ExperimentalTestApi::class)
class RememberGameSettingsTest {

    @Test
    fun aChangeMadeOutsideIsReadWhileTheWindowKeepsTheFocus() = uiTest {
        val root = testDirectory()
        File(root, GameIdentity.BUILD_FILE).apply { parentFile.mkdirs() }.writeText("val key = \"${GameSettings.FIRST_SCENE}\"\n")
        val properties = File(root, "gradle.properties").apply { writeText("${GameSettings.FIRST_SCENE}=cave\n") }
        val history = MutableStateFlow(CommandHistory())
        val outsideChanges = MutableStateFlow(0)
        showing { Text(rememberGameSettings(root, history, outsideChanges)?.firstScene ?: "Nothing") }
        awaitText("cave")
        properties.writeText("${GameSettings.FIRST_SCENE}=forest\n")
        outsideChanges.value++
        awaitText("forest")
    }
}
