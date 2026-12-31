/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.actors

/**
 * Why Android doesn't play all of a sound ([SoundFormat.problems]).
 */
public enum class SoundProblem {
    /**
     * Its sample rate is above [SoundFormat.MAXIMUM_SAMPLE_RATE], so that Android 10 is silent instead.
     */
    SAMPLE_RATE,

    /**
     * It is longer than what every Android version keeps of a sound, its first megabyte once decoded.
     */
    LENGTH,
}
