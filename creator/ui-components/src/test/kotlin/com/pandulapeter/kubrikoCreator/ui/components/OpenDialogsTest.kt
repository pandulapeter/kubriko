/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class OpenDialogsTest {

    private fun checkJoins(dialog: @Composable () -> Unit) = uiTest {
        var isShown by mutableStateOf(false)
        val openDialogs = OpenDialogs()
        showing { CompositionLocalProvider(LocalOpenDialogs provides openDialogs) { if (isShown) dialog() } }
        assertFalse(openDialogs.isAnyOpen)
        isShown = true
        waitForIdle()
        assertTrue(openDialogs.isAnyOpen)
        isShown = false
        waitForIdle()
        assertFalse(openDialogs.isAnyOpen)
    }

    @Test
    fun aDialogIsOpenForAsLongAsItShows() = checkJoins { CreatorDialog(title = "Sure?", maxWidth = 300.dp, onDismiss = {}, confirmButton = {}) {} }

    @Test
    fun aDialogOfPagesIsToo() = checkJoins { MasterDetailDialog(title = "Settings", pages = emptyList(), onDismiss = {}) }
}
