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
        val observer = WindowFocusObserver(activity, lifecycle) { currentOnFocusChanged(it) }
        observer.start()
        onDispose(observer::stop)
    }
}

private class WindowFocusObserver(
    private val activity: Activity,
    private val lifecycle: Lifecycle,
    onFocusChanged: (Boolean) -> Unit,
) : ActivityFocusObserver<View>(onFocusChanged) {
    private val lifecycleObserver = LifecycleEventObserver { _, _ -> update() }
    private val windowFocusListener = ViewTreeObserver.OnWindowFocusChangeListener { update() }
    private val check = Runnable { update() }

    override val isResumed get() = lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
    override val isInMultiWindowMode get() = activity.isInMultiWindowMode

    override fun start() {
        lifecycle.addObserver(lifecycleObserver)
        super.start()
    }

    override fun stop() {
        lifecycle.removeObserver(lifecycleObserver)
        super.stop()
    }

    override fun getWindows(): List<View> = WindowInspector.getGlobalWindowViews()

    override fun hasFocus(window: View) = window.hasWindowFocus()

    override fun listenTo(window: View) = window.viewTreeObserver.addOnWindowFocusChangeListener(windowFocusListener)

    override fun stopListeningTo(window: View) = window.viewTreeObserver.removeOnWindowFocusChangeListener(windowFocusListener)

    override fun scheduleCheck(delayInMilliseconds: Long) {
        activity.window.decorView.postDelayed(check, delayInMilliseconds)
    }

    override fun cancelCheck() {
        activity.window.decorView.removeCallbacks(check)
    }
}
