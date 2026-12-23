/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.scenes

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import com.pandulapeter.kubriko.helpers.extensions.sceneUnit
import com.pandulapeter.kubriko.types.SceneOffset
import com.pandulapeter.kubrikoCreator.sceneRuntime.SceneView
import com.pandulapeter.kubrikoCreator.scenes.SceneSettingsState
import com.pandulapeter.kubrikoCreator.ui.LocalGameSettings
import com.pandulapeter.kubrikoCreator.ui.theme.LocalDisplayDensity
import kotlinx.coroutines.flow.first
import java.io.File

/**
 * The edges of the Scene in [view], following it as it is loaded again, and the game's settings.
 */
@Composable
internal fun rememberSceneEdges(view: SceneView): SceneEdges {
    val loadRevision by view.loadRevision.collectAsState()
    val game = LocalGameSettings.current
    val pixelsPerDp = LocalDisplayDensity.current
    val settings = remember(view, loadRevision) { view.entries.getOrNull(SceneSettingsState.indexIn(view.entries))?.let { SceneSettingsState.read(it.state) } }
    return remember(settings, game, pixelsPerDp) { sceneEdgesOf(settings, game, pixelsPerDp) }
}

/**
 * Moves and zooms the camera to show the whole Scene ([SceneView.zoomToFit]), or for one with nothing in it, its [edges].
 */
internal fun SceneView.showWhole(edges: SceneEdges) {
    if (entries.any { boundsOf(it.id) != null }) return zoomToFit()
    val framed = edges.framed ?: return
    val size = viewportManager.size.value
    if (size.isEmpty() || framed.isEmpty) return
    viewportManager.setCameraPosition(SceneOffset(framed.center.x.sceneUnit, framed.center.y.sceneUnit))
    // The aspect ratio mode may scale the factor that is set further.
    val adjustment = viewportManager.scaleFactor.value.horizontal / viewportManager.rawScaleFactor.value.horizontal
    viewportManager.setScaleFactor(minOf(size.width / framed.width, size.height / framed.height) * FILL / adjustment)
}

/**
 * Shows a Scene without Actors whole once it is opened, since its [edges] are all there is to see, and they are usually larger
 * than the canvas. One the user moved or zoomed meanwhile stays where it is.
 */
@Composable
internal fun ShowingEmptySceneWhole(file: File, view: SceneView, edges: SceneEdges) {
    val currentView by rememberUpdatedState(view)
    val currentEdges by rememberUpdatedState(edges)
    LaunchedEffect(file) {
        val opened = currentView.camera
        currentView.loadRevision.first { it > 0 }
        currentView.viewportManager.size.first { !it.isEmpty() }
        snapshotFlow { currentEdges }.first { it.framed != null }
        val isEmpty = currentView.entries.all { currentView.isBackground(it.id) || currentView.boundsOf(it.id) == null }
        if (isEmpty && currentView.camera == opened) currentView.showWhole(currentEdges)
    }
}

private const val FILL = 0.9f
