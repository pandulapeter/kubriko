/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator

import com.pandulapeter.kubrikoCreator.ui.AppAction
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

class WindowActionsTest {

    private fun actionsOn(screen: AppScreen, isQuitting: Boolean = false) =
        windowActions(screen, isQuitting, onNewProject = {}, onPickProject = {}, onCloseProject = {}, onOpenSettings = {}).keys

    @Test
    fun theWelcomeScreenOffersProjectsButNothingToClose() =
        assertEquals(setOf(AppAction.NEW_PROJECT, AppAction.OPEN_PROJECT, AppAction.SETTINGS), actionsOn(AppScreen.Welcome()))

    @Test
    fun aFormOrAProjectOnItsWayIsNotThrownAwayByAMenu() {
        assertEquals(setOf(AppAction.SETTINGS), actionsOn(AppScreen.NewProject()))
        assertEquals(setOf(AppAction.SETTINGS), actionsOn(AppScreen.Opening(File("Breakout"))))
    }

    @Test
    fun nothingIsOfferedWhileTheAppQuits() = assertEquals(emptySet(), actionsOn(AppScreen.Welcome(), isQuitting = true))
}
