/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.audioPlayback.implementation

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import java.io.ByteArrayInputStream
import kotlin.test.Test
import kotlin.test.assertFalse

class DesktopMusicPlayerTest {

    @Test
    fun aDisposedTrackDoesNotStart() {
        val scope = CoroutineScope(Job())
        try {
            val player = DesktopMusicPlayer(ByteArrayInputStream(ByteArray(0)))
            player.dispose()

            player.play(scope, shouldLoop = true, shouldRestart = false)

            assertFalse(player.isPlaying)
        } finally {
            scope.cancel()
        }
    }
}
