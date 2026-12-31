/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.implementation

import android.app.Activity
import android.view.View
import android.view.ViewTreeObserver
import android.view.inspector.WindowInspector
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalConfiguration
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner

@Composable
internal fun ActivityFocusEffect(
    activity: Activity,
    onFocusChanged: (Boolean) -> Unit,
) {
    val currentOnFocusChanged by rememberUpdatedState(onFocusChanged)
    val lifecycle = LocalLifecycleOwner.current.lifecycle

    // Multi-window mode may come only after the focus went to the other app, and the configuration is what tells.
    DisposableEffect(activity, lifecycle, LocalConfiguration.current) {
        val observer = ActivityFocusObserver(activity, lifecycle) { currentOnFocusChanged(it) }
        observer.start()
        onDispose(observer::stop)
    }
}

/**
 * Follows the focus of every window of the process: the Activity's, and those of its dialogs, popups, and menus. The system
 * tells a window only about its own focus, and nobody about a new window, but one that takes the focus is listed before the
 * other loses it. So whatever is listed at a change is listened to from then on.
 */
private class ActivityFocusObserver(
    private val activity: Activity,
    private val lifecycle: Lifecycle,
    private val onFocusChanged: (Boolean) -> Unit,
) {
    private val lifecycleObserver = LifecycleEventObserver { _, _ -> onChanged() }
    private val windowFocusListener = ViewTreeObserver.OnWindowFocusChangeListener { onChanged() }
    private val lateWindowCheck = Runnable { updateFocus() }
    private var windows = emptyList<View>()

    fun start() {
        lifecycle.addObserver(lifecycleObserver)
        onChanged()
    }

    fun stop() {
        lifecycle.removeObserver(lifecycleObserver)
        windows.forEach { it.viewTreeObserver.removeOnWindowFocusChangeListener(windowFocusListener) }
        activity.window.decorView.removeCallbacks(lateWindowCheck)
    }

    private fun onChanged() {
        val decorView = activity.window.decorView
        decorView.removeCallbacks(lateWindowCheck)
        if (!updateFocus()) {
            decorView.postDelayed(lateWindowCheck, LATE_WINDOW_CHECK_DELAY_IN_MILLISECONDS)
        }
    }

    private fun updateFocus(): Boolean {
        val currentWindows = WindowInspector.getGlobalWindowViews()
        currentWindows.forEach { if (it !in windows) it.viewTreeObserver.addOnWindowFocusChangeListener(windowFocusListener) }
        windows = currentWindows
        val isFocused = isActivityActive(
            isResumed = lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED),
            isInMultiWindowMode = activity.isInMultiWindowMode,
            hasWindowFocus = currentWindows.any(View::hasWindowFocus),
        )
        onFocusChanged(isFocused)
        return isFocused
    }
}

/**
 * When to look for a dialog that the game opened because it lost the focus, which no window tells about, as none has any focus
 * to lose: once, after the default debounce of the focus and the time a dialog takes to open.
 */
private const val LATE_WINDOW_CHECK_DELAY_IN_MILLISECONDS = 1000L
