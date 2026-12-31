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

import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SkikoComposeUiTest
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import com.pandulapeter.kubrikoCreator.ui.theme.DEFAULT_INTERFACE_SCALE

/**
 * A window [width] by [height] pixels, with the interface drawn at [interfaceScale] (Creator settings).
 */
internal data class OddWindow(val width: Int, val height: Int, val interfaceScale: Float = DEFAULT_INTERFACE_SCALE)

/**
 * Resizes the window shown to [window], as the user's drag of its edge does, without waiting for anything. Popups are still
 * placed as in the window it was at first, whose size Compose's test environment never changes.
 */
@OptIn(ExperimentalTestApi::class, InternalComposeUiApi::class)
internal fun ComposeUiTest.resize(window: OddWindow) = runOnUiThread {
    val scene = (this as SkikoComposeUiTest).scene
    scene.density = Density(window.interfaceScale / DEFAULT_INTERFACE_SCALE)
    scene.size = IntSize(window.width, window.height)
}

/**
 * Scrolls the lists shown until one has a node [matcher] fits, and that node is in view.
 */
@OptIn(ExperimentalTestApi::class)
internal fun ComposeUiTest.bringIntoView(matcher: SemanticsMatcher) {
    if (onAllNodes(matcher).fetchSemanticsNodes().isEmpty()) {
        val lists = onAllNodes(hasScrollToNodeAction())
        lists.fetchSemanticsNodes().indices.firstOrNull { runCatching { lists[it].performScrollToNode(matcher) }.isSuccess }
    }
    // What doesn't scroll is in view already, or can't be brought there.
    runCatching { onAllNodes(matcher).onFirst().performScrollTo() }
    waitForIdle()
}

/**
 * The controls shown which most of can't be seen, and no scrolling brings into view, and the lists with too little room to be
 * scrolled, whose rows may not even be composed.
 */
@OptIn(ExperimentalTestApi::class)
internal fun ComposeUiTest.controlsOutOfReach(): List<String> {
    val isControl = SemanticsMatcher("is a control") { node -> CONTROL_ACTIONS.any { it in node.config } }
    val isScrolled = SemanticsMatcher("has more to scroll to") { node -> node.config.getOrNull(SemanticsProperties.VerticalScrollAxisRange).let { it != null && it.maxValue() > 0f } }
    val lists = onAllNodes(isScrolled).fetchSemanticsNodes().filter { it.boundsInRoot.height < SMALLEST_LIST && !it.isInScrolledContent() }.map { "list (${it.size.width}x${it.size.height}, seen ${it.boundsInRoot})" }
    return lists + onAllNodes(isControl).fetchSemanticsNodes().filter { node ->
        val seen = node.boundsInRoot
        val isTiny = node.size.width < SMALLEST_CONTROL || node.size.height < SMALLEST_CONTROL
        val isCutAcross = seen.width < SMALLEST_CONTROL || seen.width < node.size.width / 2
        val isCutDown = seen.height < SMALLEST_CONTROL || seen.height < node.size.height / 2
        isTiny || ((isCutAcross || isCutDown) && !node.isInScrolledContent())
    }.map { "${it.label()} (${it.size.width}x${it.size.height}, seen ${it.boundsInRoot})" }
}

/**
 * Whether this is in something that scrolls, of which enough can be seen to scroll it.
 */
private fun SemanticsNode.isInScrolledContent() = generateSequence(parent) { it.parent }.any { ancestor ->
    val scrolls = SemanticsProperties.VerticalScrollAxisRange in ancestor.config || SemanticsProperties.HorizontalScrollAxisRange in ancestor.config
    scrolls && ancestor.boundsInRoot.let { it.width >= SMALLEST_CONTROL && it.height >= SMALLEST_CONTROL }
}

private fun SemanticsNode.label() = config.getOrNull(SemanticsProperties.ContentDescription)?.joinToString()
    ?: config.getOrNull(SemanticsProperties.Text)?.joinToString()
    ?: config.getOrNull(SemanticsProperties.EditableText)?.text?.let { "field \"$it\"" }
    ?: "unnamed ${config.getOrNull(SemanticsProperties.Role) ?: "control"}"

private val CONTROL_ACTIONS = listOf(SemanticsActions.OnClick, SemanticsActions.SetText, SemanticsActions.SetProgress)
private const val SMALLEST_CONTROL = 8f
private const val SMALLEST_LIST = 48f
