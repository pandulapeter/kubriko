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

/**
 * Follows the focus of every window of an Android app: the Activity's, and those of its dialogs, popups, and menus. The system
 * tells a window only about its own focus, and nobody about a new window, but one that takes the focus is listed before the
 * other loses it. So whatever is listed at a change is listened to from then on.
 *
 * A dialog that opens while no window of the app has the focus takes it from none, so nothing tells about it: until one has the focus
 * again, the list is looked at now and then.
 *
 * What asks the system is left to the subclass, so that this can be unit-tested.
 */
internal abstract class ActivityFocusObserver<Window>(
    private val onFocusChanged: (Boolean) -> Unit,
) {
    private var knownWindows = emptyList<Window>()

    protected abstract val isResumed: Boolean
    protected abstract val isInMultiWindowMode: Boolean

    open fun start() = update()

    open fun stop() {
        cancelCheck()
        knownWindows.forEach(::stopListeningTo)
    }

    /** To be called when the lifecycle or the focus of a window that is listened to changes, and by the scheduled check. */
    protected fun update() {
        cancelCheck()
        val windows = getWindows()
        windows.forEach { if (it !in knownWindows) listenTo(it) }
        knownWindows = windows
        val isResumed = isResumed
        val isFocused = isActivityActive(
            isResumed = isResumed,
            isInMultiWindowMode = isInMultiWindowMode,
            hasWindowFocus = windows.any(::hasFocus),
        )
        if (isResumed && !isFocused) {
            scheduleCheck(CHECK_INTERVAL_IN_MILLISECONDS)
        }
        onFocusChanged(isFocused)
    }

    protected abstract fun getWindows(): List<Window>

    protected abstract fun hasFocus(window: Window): Boolean

    protected abstract fun listenTo(window: Window)

    protected abstract fun stopListeningTo(window: Window)

    /** Calls [update] once after the delay, unless [cancelCheck] comes first. */
    protected abstract fun scheduleCheck(delayInMilliseconds: Long)

    protected abstract fun cancelCheck()

    private companion object {
        const val CHECK_INTERVAL_IN_MILLISECONDS = 1000L
    }
}
