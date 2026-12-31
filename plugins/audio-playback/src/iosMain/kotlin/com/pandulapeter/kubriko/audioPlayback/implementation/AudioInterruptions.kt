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

import platform.AVFAudio.AVAudioSessionInterruptionNotification
import platform.AVFAudio.AVAudioSessionInterruptionTypeBegan
import platform.AVFAudio.AVAudioSessionInterruptionTypeEnded
import platform.AVFAudio.AVAudioSessionInterruptionTypeKey
import platform.AVFAudio.AVAudioSessionInterruptionWasSuspendedKey
import platform.Foundation.NSNotificationCenter
import platform.Foundation.NSNumber
import kotlin.concurrent.Volatile

/**
 * Tells when the system takes the audio away from the app, for an alarm or a call, and when it gives it back. The end
 * counts whether or not the system suggests to resume, which is meant for apps the user starts the playback in. That the app was
 * suspended is told as a beginning too, once it is back and with no end to come, so that doesn't count.
 */
internal class AudioInterruptions(onBegan: () -> Unit, onEnded: () -> Unit) {

    @Volatile
    var isInterrupted = false
        private set

    private val observer = NSNotificationCenter.defaultCenter.addObserverForName(
        name = AVAudioSessionInterruptionNotification,
        `object` = null,
        queue = null,
    ) { notification ->
        fun valueOf(key: String?) = notification?.userInfo?.get(key) as? NSNumber
        when (valueOf(AVAudioSessionInterruptionTypeKey)?.unsignedLongValue) {
            AVAudioSessionInterruptionTypeBegan -> if (valueOf(AVAudioSessionInterruptionWasSuspendedKey)?.boolValue != true) {
                isInterrupted = true
                onBegan()
            }

            AVAudioSessionInterruptionTypeEnded -> if (isInterrupted) {
                isInterrupted = false
                onEnded()
            }
        }
    }

    fun dispose() = NSNotificationCenter.defaultCenter.removeObserver(observer)
}
