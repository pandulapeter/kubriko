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

import com.pandulapeter.kubrikoCreator.ui.theme.ThemeChoice
import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CreatorSettingsStoreTest {
    private val directory = createTempDirectory().toFile()
    private val file = File(directory, "settings/settings.json")
    private val store = CreatorSettingsStore(file)

    @AfterTest
    fun tearDown() {
        directory.deleteRecursively()
    }

    @Test
    fun theFirstLoadHasAiOnTheSystemThemeAndCampfiresScale() {
        assertEquals(CreatorSettings(isAiEnabled = true, theme = ThemeChoice.SYSTEM, interfaceScale = 0.85f, defaultProjectFolder = null), store.load())
    }

    @Test
    fun savedSettingsAreLoadedAgain() {
        val settings = CreatorSettings(isAiEnabled = false, theme = ThemeChoice.DARK, interfaceScale = 1.15f, defaultProjectFolder = File(directory, "games").absolutePath)
        store.save(settings)
        assertEquals(settings, CreatorSettingsStore(file).load())
    }

    @Test
    fun unreadableSettingsAreTheDefaults() {
        listOf("{ nope", "[1]").forEach { content ->
            file.parentFile.mkdirs()
            file.writeText(content)
            assertEquals(CreatorSettings(), store.load())
        }
    }

    @Test
    fun aThemeThisVersionDoesNotKnowIsTheDefaultAndKeepsTheOtherSettings() {
        file.parentFile.mkdirs()
        file.writeText("""{"isAiEnabled": false, "theme": "SEPIA", "sceneGridSize": 32}""")
        assertEquals(CreatorSettings(isAiEnabled = false, sceneGridSize = 32), store.load())
    }

    @Test
    fun aSettingOfTheWrongTypeIsItsDefaultAndKeepsTheOtherSettings() {
        file.parentFile.mkdirs()
        file.writeText("""{"isAiEnabled": "maybe", "theme": "DARK", "sceneGridSize": 32, "panelWidths": {"sidebar": "wide"}, "isSnappingToGrid": null}""")
        assertEquals(CreatorSettings(theme = ThemeChoice.DARK, sceneGridSize = 32), store.load())
        store.save(store.load().copy(isFollowingAi = false))
        assertEquals(CreatorSettings(theme = ThemeChoice.DARK, sceneGridSize = 32, isFollowingAi = false), CreatorSettingsStore(file).load())
    }

    @Test
    fun aPanelSizeThatCantBeReadResetsOnlyThatPanel() {
        file.parentFile.mkdirs()
        file.writeText("""{"theme": "DARK", "panelWidths": {"sidebar": "wide", "assistant": 420, "console": null, "inspector": 280.5}}""")
        assertEquals(CreatorSettings(theme = ThemeChoice.DARK, panelWidths = mapOf("assistant" to 420f, "inspector" to 280.5f)), store.load())
    }

    @Test
    fun aFileWithoutAnInterfaceScaleHasCampfiresScale() {
        file.parentFile.mkdirs()
        file.writeText("""{"theme":"DARK"}""")
        assertEquals(0.85f, store.load().interfaceScale)
    }

    @Test
    fun anInterfaceScaleNotOfferedBecomesTheClosestOne() {
        file.parentFile.mkdirs()
        file.writeText("""{"interfaceScale":0.98,"someLaterSetting":3}""")
        assertEquals(1f, store.load().interfaceScale)
    }

    @Test
    fun panelWidthsAreKeptAndAnOlderFileWithoutThemLoads() {
        val settings = CreatorSettings(panelWidths = mapOf("sidebar" to 320f))
        store.save(settings)
        assertEquals(settings, CreatorSettingsStore(file).load())
        file.writeText("""{"isAiEnabled":false,"theme":"DARK","interfaceScale":0.85,"defaultProjectFolder":null}""")
        assertEquals(emptyMap(), store.load().panelWidths)
    }

    @Test
    fun aWindowThatCannotBeReadInFullIsNoneAndResetsNothingElse() {
        file.parentFile.mkdirs()
        listOf("""{"x":10,"y":"top","width":1000,"height":700,"isMaximized":false}""", """{"x":10}""", "3").forEach { window ->
            file.writeText("""{"theme":"DARK","window":$window}""")
            assertEquals(CreatorSettings(theme = ThemeChoice.DARK), store.load(), window)
        }
    }

    @Test
    fun theAiIsFollowedWithAShortDelayAndKeepAndUndoAreHiddenUntilChanged() {
        val defaults = store.load()
        assertTrue(defaults.isFollowingAi)
        assertEquals(300, defaults.aiFollowDelayInMillis)
        assertFalse(defaults.isTurnReviewShown)
        val settings = CreatorSettings(isFollowingAi = false, aiFollowDelayInMillis = 1_000, isTurnReviewShown = true)
        store.save(settings)
        assertEquals(settings, CreatorSettingsStore(file).load())
    }

    @Test
    fun anAiFollowDelayNotOfferedBecomesTheClosestOne() {
        file.parentFile.mkdirs()
        file.writeText("""{"aiFollowDelayInMillis":550}""")
        assertEquals(600, store.load().aiFollowDelayInMillis)
        file.writeText("""{"aiFollowDelayInMillis":-20}""")
        assertEquals(0, store.load().aiFollowDelayInMillis)
    }

    @Test
    fun fiftyProjectsConversationsAreKeptUntilChangedAndANumberNotOfferedBecomesTheClosestOne() {
        assertEquals(50, store.load().conversationProjectsKept)
        store.save(CreatorSettings(conversationProjectsKept = 200))
        assertEquals(200, CreatorSettingsStore(file).load().conversationProjectsKept)
        file.writeText("{}")
        assertEquals(50, store.load().conversationProjectsKept)
        mapOf(0 to 10, -5 to 10, Int.MIN_VALUE to 10, 37 to 25, 10_000 to 200).forEach { (saved, read) ->
            file.writeText("""{"conversationProjectsKept":$saved}""")
            assertEquals(read, store.load().conversationProjectsKept, saved.toString())
        }
    }

    @Test
    fun theSceneGridSnapsBySixteenUntilChangedAndASizeNotOfferedBecomesTheClosestOne() {
        assertEquals(16, store.load().sceneGridSize)
        assertEquals(true, store.load().isSnappingToGrid)
        file.parentFile.mkdirs()
        file.writeText("""{"sceneGridSize":30,"isSnappingToGrid":false}""")
        assertEquals(32, store.load().sceneGridSize)
        assertEquals(false, store.load().isSnappingToGrid)
    }

    @Test
    fun theScenesEdgesAreShownUntilTheyAreHidden() {
        assertEquals(true, store.load().isShowingSceneEdges)
        file.parentFile.mkdirs()
        file.writeText("""{"isShowingSceneEdges":false}""")
        assertEquals(false, store.load().isShowingSceneEdges)
    }

    @Test
    fun typesAreCardsUntilTheyAreShownAsPages() {
        assertEquals(false, store.load().isShowingTypesAsPages)
        file.parentFile.mkdirs()
        file.writeText("""{"isShowingTypesAsPages":true}""")
        assertEquals(true, store.load().isShowingTypesAsPages)
    }

    @Test
    fun theStatesAreHiddenUntilTheyAreShown() {
        assertEquals(false, store.load().isShowingStates)
        file.parentFile.mkdirs()
        file.writeText("""{"isShowingStates":true}""")
        assertEquals(true, store.load().isShowingStates)
    }
}
