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

import com.pandulapeter.kubrikoCreator.AppScreen
import com.pandulapeter.kubrikoCreator.template.NewProjectForm
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.app_name
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

class AppScreenTransitionTest {

    @Test
    fun aScreenThatOnlySaysSomethingNewIsNotFadedInAgain() {
        assertEquals(AppScreen.Welcome().transitionKey(isQuitting = false), AppScreen.Welcome(error = Res.string.app_name).transitionKey(isQuitting = false))
        assertEquals(AppScreen.NewProject().transitionKey(isQuitting = false), AppScreen.NewProject(form = NewProjectForm(parentDirectory = File("projects"))).transitionKey(isQuitting = false))
        assertEquals(AppScreen.Opening(File("one")).transitionKey(isQuitting = false), AppScreen.Opening(File("two")).transitionKey(isQuitting = false))
    }

    @Test
    fun everyKindOfScreenAndQuittingFadeIn() {
        val screens = listOf(AppScreen.Welcome(), AppScreen.NewProject(), AppScreen.Opening(File("one")))
        val keys = screens.map { it.transitionKey(isQuitting = false) } + AppScreen.Welcome().transitionKey(isQuitting = true)
        assertEquals(keys.size, keys.toSet().size)
        assertEquals(1, screens.map { it.transitionKey(isQuitting = true) }.toSet().size)
    }
}
