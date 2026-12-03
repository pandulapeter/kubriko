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

import com.pandulapeter.kubrikoCreator.schema.Description
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * A Block that moves the camera.
 */
@Serializable
public sealed interface CameraBlock : BlockDefinition {

    @Serializable
    @SerialName("followWithCamera")
    @Description("Keeps the Actor in the center of the screen until a moveCamera Block, another Actor's followWithCamera, or another Scene.")
    public data object FollowWithCamera : CameraBlock

    @Serializable
    @SerialName("moveCamera")
    @Description("Centers the camera on a position in the Scene and stops it following an Actor.")
    public data class MoveCamera(
        @Description("The horizontal position, where 0 is the center of the Scene.")
        @SerialName("x") val x: NumberValue = NumberValue.Fixed(0f),
        @Description("The vertical position, where 0 is the center of the Scene, positive downwards.")
        @SerialName("y") val y: NumberValue = NumberValue.Fixed(0f),
    ) : CameraBlock

    @Serializable
    @SerialName("shakeCamera")
    @Description("Shakes the camera, less and less until it stops. A strength or duration of 0 or less stops a shake.")
    public data class ShakeCamera(
        @Description("How far it moves at most, in scene units.")
        @SerialName("strength") val strength: NumberValue = NumberValue.Fixed(DEFAULT_SHAKE_STRENGTH),
        @Description("In milliseconds.")
        @SerialName("duration") val durationInMilliseconds: NumberValue = NumberValue.Fixed(DEFAULT_SHAKE_DURATION),
    ) : CameraBlock

    @Serializable
    @SerialName("zoomCamera")
    @Description("Zooms the camera until another zoomCamera Block or a Scene that fits the view to its bounds.")
    public data class ZoomCamera(
        @Description("In percent, at least 1: 100 is the Scene's size. Kept within 20 to 500 unless the game's code sets other limits.")
        @SerialName("zoom") val zoom: NumberValue = NumberValue.Fixed(FULL_ZOOM),
    ) : CameraBlock
}
