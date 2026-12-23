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

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class MarkdownTextTest {
    private val opened = mutableListOf<String>()
    private val opening = object : SystemOpening {
        override fun openAddress(address: String) {
            opened += address
        }

        override fun openFile(file: File) = error("Not asked for")

        override fun tellUnopened(target: String) = error("Not asked for")
    }

    /**
     * Shows a link to each of [destinations], labeled with its number, and clicks them all, letting [links] follow them.
     */
    private fun clickLinksTo(vararg destinations: String, links: MarkdownLinks? = null) = uiTest {
        showing {
            CompositionLocalProvider(LocalSystemOpening provides opening) {
                MarkdownText(destinations.withIndex().joinToString("\n\n") { (index, destination) -> "[link$index]($destination)" }, links = links)
            }
        }
        destinations.indices.forEach { index -> onNodeWithText("link$index").performTouchInput { click(centerLeft.copy(x = 4f)) } }
        waitForIdle()
    }

    @Test
    fun aLinkOpensInTheBrowserAndOneThatIsNoAddressIsOnlyText() {
        clickLinksTo("https://kubriko.com", "C:\\game\\Ball.kt", "</my games/Ball.kt>", "src/Ball.kt")
        assertEquals(listOf("https://kubriko.com"), opened)
    }

    @Test
    fun everyLinkIsFollowedByWhatKnowsThem() {
        val followed = mutableListOf<String>()
        val links = object : MarkdownLinks {
            override fun chipOf(destination: String): MarkdownChip? = null

            override fun onLinkClick(destination: String) {
                followed += destination
            }
        }
        clickLinksTo("https://kubriko.com", "C:\\game\\Ball.kt", "</my games/Ball.kt>", links = links)
        assertEquals(listOf("https://kubriko.com", "C:\\game\\Ball.kt", "/my games/Ball.kt"), followed)
        assertEquals(emptyList(), opened)
    }
}
