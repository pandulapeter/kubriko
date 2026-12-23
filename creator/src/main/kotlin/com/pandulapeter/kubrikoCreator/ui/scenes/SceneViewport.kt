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

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import com.pandulapeter.kubriko.Kubriko
import com.pandulapeter.kubriko.KubrikoViewport
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.withContext

/**
 * The Scene as the game draws it, which [pictureHost] can take a picture of while it is shown: the next frame after a
 * picture is asked for is recorded into a layer on [background], so the picture shows what the editor does where the
 * Scene draws nothing rather than transparency, and every other frame draws as it would without it.
 *
 * @param awaitFrame Returns once the Scene is about to be drawn as it is now, for a Kubriko instance that isn't ticked on
 * every frame. A picture waiting for a Scene that is replaced waits for the new one's instead, since the old one's never
 * comes.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@Composable
internal fun SceneViewport(
    kubriko: Kubriko,
    pictureHost: ScenePictureHost?,
    background: Brush,
    modifier: Modifier = Modifier,
    awaitFrame: suspend () -> Unit = {},
) {
    val pictureLayer = rememberGraphicsLayer()
    val drawingScope = rememberCoroutineScope()
    val currentAwaitFrame by rememberUpdatedState(awaitFrame)
    val requests = remember { PictureRequests(awaitFrame = { snapshotFlow { currentAwaitFrame }.mapLatest { it() }.first() }) }
    DisposableEffect(pictureLayer, pictureHost) {
        val picture = ScenePicture {
            val bitmap = requests.take(drawingScope, pictureLayer) ?: return@ScenePicture null
            withContext(Dispatchers.Default) { ScenePicture.pngOf(bitmap) }
        }
        pictureHost?.provide(picture)
        onDispose { pictureHost?.withdraw(picture) }
    }
    KubrikoViewport(
        modifier = modifier
            .fillMaxSize()
            // A layer of its own, so that what is drawn over the Scene can change without drawing every Actor again.
            .graphicsLayer()
            .drawWithContent {
                if (requests.isPending) {
                    pictureLayer.record {
                        drawRect(background)
                        this@drawWithContent.drawContent()
                    }
                    drawLayer(pictureLayer)
                    requests.onRecorded()
                } else {
                    drawContent()
                }
            },
        kubriko = kubriko,
        windowInsets = WindowInsets(0),
    )
}
