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

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * A gamepad button, as the gamepad plugin names it: the face buttons by where they are, so one layout covers every pad.
 */
@Serializable
public enum class GamepadButtonChoice {
    @SerialName("south")
    SOUTH,

    @SerialName("east")
    EAST,

    @SerialName("west")
    WEST,

    @SerialName("north")
    NORTH,

    @SerialName("leftShoulder")
    LEFT_SHOULDER,

    @SerialName("rightShoulder")
    RIGHT_SHOULDER,

    @SerialName("leftTrigger")
    LEFT_TRIGGER,

    @SerialName("rightTrigger")
    RIGHT_TRIGGER,

    @SerialName("leftStick")
    LEFT_STICK,

    @SerialName("rightStick")
    RIGHT_STICK,

    @SerialName("dpadUp")
    DPAD_UP,

    @SerialName("dpadDown")
    DPAD_DOWN,

    @SerialName("dpadLeft")
    DPAD_LEFT,

    @SerialName("dpadRight")
    DPAD_RIGHT,

    @SerialName("start")
    START,

    @SerialName("select")
    SELECT,
    ;

    public companion object {
        /**
         * How the AI is told what the buttons are.
         */
        public const val DESCRIPTION: String = "one of south (A on Xbox, Cross on PlayStation), east, west, north, leftShoulder, rightShoulder, leftTrigger, rightTrigger, leftStick, rightStick (the sticks pressed in), dpadUp, dpadDown, dpadLeft, dpadRight, start, or select"
    }
}
