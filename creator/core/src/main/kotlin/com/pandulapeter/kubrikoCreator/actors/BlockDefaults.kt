/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.actors

internal const val PROPERTY_DESCRIPTION = "The name of one of the Properties of this kind, of the type itself or of the type in manager."
internal const val VOLUME_DESCRIPTION = "How loud, from 0 (silent) to 100 percent (as recorded). Not an edge."

/**
 * The volume an audio Block plays at unless it says otherwise, in percent.
 */
public const val FULL_VOLUME: Float = 100f

/**
 * The width and height a Set the size Block starts as, in scene units, those of a new Actor type.
 */
public const val DEFAULT_SIZE: Float = 80f

/**
 * The zoom that shows a Scene at its size, in percent: what a Zoom the camera Block starts as.
 */
public const val FULL_ZOOM: Float = 100f

/**
 * The smallest zoom a Zoom the camera Block takes, in percent, since the camera can't zoom to nothing.
 */
public const val MINIMUM_ZOOM: Float = 1f

/**
 * How far a new Shake the camera Block moves the camera at most, in scene units.
 */
public const val DEFAULT_SHAKE_STRENGTH: Float = 8f

/**
 * How long a new Shake the camera Block shakes it, in milliseconds.
 */
public const val DEFAULT_SHAKE_DURATION: Float = 300f

internal const val SOUND_DESCRIPTION = "The sound: a .wav file's path from composeResources, like files/sounds/hit.wav, or a property sound value."
/**
 * How a music field is described to the AI, which the command that changes a Scene's settings uses too.
 */
public const val MUSIC_DESCRIPTION: String = "The music: an .mp3 file's path from composeResources, like files/music/theme.mp3, or a property music value."
internal const val MANAGER_DESCRIPTION = "The Manager type, or the other Actor's type, whose Property it uses. Left out for the type's own."
