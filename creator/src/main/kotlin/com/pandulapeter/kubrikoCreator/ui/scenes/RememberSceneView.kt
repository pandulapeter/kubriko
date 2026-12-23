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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import com.pandulapeter.kubrikoCreator.sceneRuntime.SceneClasses
import com.pandulapeter.kubrikoCreator.sceneRuntime.SceneEditingState
import com.pandulapeter.kubrikoCreator.sceneRuntime.SceneView
import com.pandulapeter.kubrikoCreator.sceneRuntime.createDisposingIfCancelled
import com.pandulapeter.kubrikoCreator.sceneRuntime.disposeLeftOver
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * The view that draws [state]'s Scene, or null while the first one is being created. Creating a view runs the project's
 * code (its Managers' constructors), so it happens off the main thread, and what that code throws goes to [onFailed]
 * instead of out of composition, with whether a view of older classes is still shown.
 *
 * When the Scene gets other classes ([SceneEditingState.Open.revision]), the view of the new ones creates its Actors
 * while the old one is still shown, and takes over its camera once it is ready, so that swapping classes looks like
 * nothing more than the Actors changing. Each view is disposed once it is gone, and holds its classes until then
 * ([SceneEditingState.Open.classes]), as an older one stays on screen when the newer one can't be created.
 *
 * [onShown] is called with the revision of a view that was on the screen for [SETTLING_TIME_IN_MILLISECONDS], which one
 * whose Actors hang or keep throwing as they are drawn never is, since that is counted on the thread drawing them.
 *
 * Call it before the Composables that draw the view, so that their viewport is torn down before the instance it draws.
 */
@Composable
internal fun rememberSceneView(
    state: SceneEditingState.Open,
    onShown: (revision: Int) -> Unit = {},
    onFailed: (exception: Throwable, isShowingOlderClasses: Boolean) -> Unit,
): SceneView? {
    val slot = remember(state.scene.file) { mutableStateOf<HeldSceneView?>(null) }
    var shown by slot
    val currentOnFailed by rememberUpdatedState(onFailed)
    val currentOnShown by rememberUpdatedState(onShown)
    val preparing = remember { Mutex() }
    LaunchedEffect(state.scene.file, state.revision) {
        // An effect cancelled by a newer revision still disposes its view, which the newer one waits for.
        preparing.withLock {
            // Classes already released aren't the Scene's any more, and the state with the newer ones is on its way.
            if (!state.classes.retain()) return@LaunchedEffect
            val next = try {
                createDisposingIfCancelled(Dispatchers.Default, create = { SceneView(state.entryPoint) }, dispose = SceneView::dispose)
            } catch (throwable: Throwable) {
                state.classes.release()
                currentOnFailed.reportUnlessFatal(throwable, isShowingOlderClasses = shown != null)
                return@LaunchedEffect
            }
            try {
                shown?.let { previous ->
                    next.load(state.actors, state.previews)
                    next.camera = previous.view.camera
                }
            } catch (throwable: Throwable) {
                // Never shown, so no viewport ticks it on the main thread, which the shown one is disposed on.
                disposeLeftOver(throwable, Dispatchers.Default, listOf(next), SceneView::dispose)
                state.classes.release()
                currentOnFailed.reportUnlessFatal(throwable, isShowingOlderClasses = true)
                return@LaunchedEffect
            }
            shown = HeldSceneView(next, state.classes, state.revision)
        }
    }
    DisposableEffect(slot) {
        // A view created just as this leaves composition was never composed, so the effect below doesn't know it.
        onDispose { slot.value?.dispose() }
    }
    val held = shown
    DisposableEffect(held) {
        onDispose { held?.dispose() }
    }
    LaunchedEffect(held) {
        if (held == null) return@LaunchedEffect
        delay(SETTLING_TIME_IN_MILLISECONDS)
        currentOnShown(held.revision)
    }
    return held?.view
}

/**
 * A [view] and the classes of [revision] it was created from, which it holds until it is disposed, on the main thread.
 */
private class HeldSceneView(val view: SceneView, private val classes: SceneClasses, val revision: Int) {
    private var isDisposed = false

    fun dispose() {
        if (isDisposed) return
        isDisposed = true
        try {
            view.dispose()
        } finally {
            classes.release()
        }
    }
}

/**
 * Hands [throwable] to this failure callback, or throws it on if it is a cancellation or a [VirtualMachineError],
 * which no notice can help with.
 */
private fun ((Throwable, Boolean) -> Unit).reportUnlessFatal(throwable: Throwable, isShowingOlderClasses: Boolean) {
    if (throwable is CancellationException || throwable is VirtualMachineError) throw throwable
    invoke(throwable, isShowingOlderClasses)
}

/**
 * How long a view has to be on the screen before its Actors are taken to draw as they should.
 */
internal const val SETTLING_TIME_IN_MILLISECONDS = 2_000L
