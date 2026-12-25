/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.story

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * Where the user is in the Story overview, which coming back from what it led to keeps.
 */
@Stable
internal class StoryOverviewState {
    /**
     * What was selected last, which may be gone by now ([rowAmong]).
     */
    var selected by mutableStateOf<StoryPlace?>(null)
        private set
    val outlineScroll = LazyListState()
    val mapScrollAcross = ScrollState(0)
    val mapScrollDown = ScrollState(0)

    fun select(place: StoryPlace) {
        selected = place
    }
}
