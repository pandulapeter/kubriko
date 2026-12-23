/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.settings

import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.ui.components.PanelWidths.Panel
import com.pandulapeter.kubrikoCreator.ui.theme.ThemeChoice
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class CreatorSettingsControllerTest {
    private val directory = createTempDirectory().toFile()
    private val file = File(directory, "settings.json")

    @AfterTest
    fun tearDown() {
        directory.deleteRecursively()
    }

    @Test
    fun changesShowAtOnceAndAreSaved() = runTest {
        val controller = CreatorSettingsController(CreatorSettingsStore(file), backgroundScope, StandardTestDispatcher(testScheduler))
        val folder = File(directory, "games")
        controller.setAiEnabled(false)
        controller.setTheme(ThemeChoice.LIGHT)
        controller.setInterfaceScale(1.3f)
        controller.setDefaultProjectFolder(folder)
        controller.setFollowingAi(false)
        controller.setAiFollowDelay(600)
        controller.setTurnReviewShown(true)
        controller.setConversationProjectsKept(130)
        controller.setWindow(SavedWindow(x = -20, y = 40, width = 1100, height = 700, isMaximized = true))
        assertFalse(controller.isAiEnabled.value)
        val expected = CreatorSettings(
            isAiEnabled = false,
            theme = ThemeChoice.LIGHT,
            interfaceScale = 1.3f,
            defaultProjectFolder = folder.absolutePath,
            isFollowingAi = false,
            aiFollowDelayInMillis = 600,
            isTurnReviewShown = true,
            conversationProjectsKept = 100,
            window = SavedWindow(x = -20, y = 40, width = 1100, height = 700, isMaximized = true),
        )
        assertEquals(expected, controller.settings.value)
        runCurrent()
        assertEquals(expected, CreatorSettingsStore(file).load())
    }

    @Test
    fun turningAiBackOnAndForgettingTheFolderAreSavedToo() = runTest {
        CreatorSettingsStore(file).save(CreatorSettings(isAiEnabled = false, defaultProjectFolder = directory.absolutePath))
        val controller = CreatorSettingsController(CreatorSettingsStore(file), backgroundScope, StandardTestDispatcher(testScheduler))
        assertFalse(controller.isAiEnabled.value)
        controller.setAiEnabled(true)
        controller.setDefaultProjectFolder(null)
        runCurrent()
        val saved = CreatorSettingsStore(file).load()
        assertTrue(saved.isAiEnabled)
        assertNull(saved.defaultProjectFolder)
    }

    @Test
    fun aSettingChangedJustBeforeQuittingIsSaved() = runTest {
        val controller = CreatorSettingsController(CreatorSettingsStore(file), backgroundScope, StandardTestDispatcher(testScheduler))
        controller.setTheme(ThemeChoice.DARK)
        controller.awaitSaves()
        assertEquals(ThemeChoice.DARK, CreatorSettingsStore(file).load().theme)
    }

    @Test
    fun aChangeThatCouldNotBeSavedIsSavedWithTheNextOne() = runTest {
        val parent = File(directory, "settings")
        val controller = CreatorSettingsController(CreatorSettingsStore(File(parent, "settings.json")), backgroundScope, StandardTestDispatcher(testScheduler))
        parent.writeText("In the way of the folder.")
        controller.setAiEnabled(false)
        controller.setTheme(ThemeChoice.LIGHT)
        runCurrent()
        parent.delete()
        CreatorSettingsStore(File(parent, "settings.json")).save(CreatorSettings(isFollowingAi = false))
        controller.setTheme(ThemeChoice.DARK)
        runCurrent()
        assertEquals(CreatorSettings(isAiEnabled = false, isFollowingAi = false, theme = ThemeChoice.DARK), CreatorSettingsStore(File(parent, "settings.json")).load())
    }

    @Test
    fun aScaleOrDelayNotOfferedIsTheClosestOne() = runTest {
        val controller = CreatorSettingsController(CreatorSettingsStore(file), backgroundScope, StandardTestDispatcher(testScheduler))
        controller.setInterfaceScale(0.7f)
        assertEquals(0.75f, controller.settings.value.interfaceScale)
        controller.setAiFollowDelay(250)
        assertEquals(300, controller.settings.value.aiFollowDelayInMillis)
    }

    @Test
    fun settingAndResettingAPanelWidth() = runTest {
        val controller = CreatorSettingsController(CreatorSettingsStore(file), backgroundScope, StandardTestDispatcher(testScheduler))
        controller.setPanelSize(Panel.SIDEBAR, 300.dp)
        assertEquals(mapOf("sidebar" to 300f), controller.settings.value.panelWidths)
        runCurrent()
        assertEquals(mapOf("sidebar" to 300f), CreatorSettingsStore(file).load().panelWidths)
        controller.resetPanelSize(Panel.SIDEBAR)
        assertEquals(emptyMap(), controller.settings.value.panelWidths)
    }

    @Test
    fun aSaveKeepsWhatAnotherProcessWroteToOtherSettings() = runTest {
        val controller = CreatorSettingsController(CreatorSettingsStore(file), backgroundScope, StandardTestDispatcher(testScheduler))
        CreatorSettingsStore(file).save(CreatorSettings(theme = ThemeChoice.LIGHT))
        controller.setSceneGridSize(32)
        runCurrent()
        val saved = CreatorSettingsStore(file).load()
        assertEquals(ThemeChoice.LIGHT, saved.theme)
        assertEquals(32, saved.sceneGridSize)
    }

    @Test
    fun aSaveToADeletedFileKeepsThisProcessesSettings() = runTest {
        CreatorSettingsStore(file).save(CreatorSettings(theme = ThemeChoice.DARK))
        val controller = CreatorSettingsController(CreatorSettingsStore(file), backgroundScope, StandardTestDispatcher(testScheduler))
        file.delete()
        controller.setAiEnabled(false)
        runCurrent()
        val saved = CreatorSettingsStore(file).load()
        assertEquals(ThemeChoice.DARK, saved.theme)
        assertFalse(saved.isAiEnabled)
    }

    @Test
    fun changesSavedTogetherKeepTheirOrder() = runTest {
        val controller = CreatorSettingsController(CreatorSettingsStore(file), backgroundScope, StandardTestDispatcher(testScheduler))
        controller.setPanelSize(Panel.SIDEBAR, 300.dp)
        controller.setPanelSize(Panel.SIDEBAR, 320.dp)
        controller.resetPanelSize(Panel.SIDEBAR)
        controller.setPanelSize(Panel.SIDEBAR, 340.dp)
        controller.awaitSaves()
        assertEquals(mapOf("sidebar" to 340f), CreatorSettingsStore(file).load().panelWidths)
    }

    @Test
    fun quittingTriesAChangeThatCouldNotBeSavedOnceMore() = runTest {
        val parent = File(directory, "settings")
        val controller = CreatorSettingsController(CreatorSettingsStore(File(parent, "settings.json")), backgroundScope, StandardTestDispatcher(testScheduler))
        parent.writeText("In the way of the folder.")
        controller.setTheme(ThemeChoice.DARK)
        runCurrent()
        controller.awaitSaves()
        parent.delete()
        controller.awaitSaves()
        assertEquals(ThemeChoice.DARK, CreatorSettingsStore(File(parent, "settings.json")).load().theme)
    }
}
