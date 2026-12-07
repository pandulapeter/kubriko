/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.actorTypes

import com.pandulapeter.kubrikoCreator.actors.GamepadButtonChoice
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.gamepad_button_dpad_down
import kubriko.creator.generated.resources.gamepad_button_dpad_left
import kubriko.creator.generated.resources.gamepad_button_dpad_right
import kubriko.creator.generated.resources.gamepad_button_dpad_up
import kubriko.creator.generated.resources.gamepad_button_east
import kubriko.creator.generated.resources.gamepad_button_left_shoulder
import kubriko.creator.generated.resources.gamepad_button_left_stick
import kubriko.creator.generated.resources.gamepad_button_left_trigger
import kubriko.creator.generated.resources.gamepad_button_none
import kubriko.creator.generated.resources.gamepad_button_north
import kubriko.creator.generated.resources.gamepad_button_right_shoulder
import kubriko.creator.generated.resources.gamepad_button_right_stick
import kubriko.creator.generated.resources.gamepad_button_right_trigger
import kubriko.creator.generated.resources.gamepad_button_select
import kubriko.creator.generated.resources.gamepad_button_south
import kubriko.creator.generated.resources.gamepad_button_start
import kubriko.creator.generated.resources.gamepad_button_west
import org.jetbrains.compose.resources.StringResource

/**
 * How a gamepad button reads, or that there is none, for null.
 */
internal val GamepadButtonChoice?.title: StringResource
    get() = when (this) {
        null -> Res.string.gamepad_button_none
        GamepadButtonChoice.SOUTH -> Res.string.gamepad_button_south
        GamepadButtonChoice.EAST -> Res.string.gamepad_button_east
        GamepadButtonChoice.WEST -> Res.string.gamepad_button_west
        GamepadButtonChoice.NORTH -> Res.string.gamepad_button_north
        GamepadButtonChoice.LEFT_SHOULDER -> Res.string.gamepad_button_left_shoulder
        GamepadButtonChoice.RIGHT_SHOULDER -> Res.string.gamepad_button_right_shoulder
        GamepadButtonChoice.LEFT_TRIGGER -> Res.string.gamepad_button_left_trigger
        GamepadButtonChoice.RIGHT_TRIGGER -> Res.string.gamepad_button_right_trigger
        GamepadButtonChoice.LEFT_STICK -> Res.string.gamepad_button_left_stick
        GamepadButtonChoice.RIGHT_STICK -> Res.string.gamepad_button_right_stick
        GamepadButtonChoice.DPAD_UP -> Res.string.gamepad_button_dpad_up
        GamepadButtonChoice.DPAD_DOWN -> Res.string.gamepad_button_dpad_down
        GamepadButtonChoice.DPAD_LEFT -> Res.string.gamepad_button_dpad_left
        GamepadButtonChoice.DPAD_RIGHT -> Res.string.gamepad_button_dpad_right
        GamepadButtonChoice.START -> Res.string.gamepad_button_start
        GamepadButtonChoice.SELECT -> Res.string.gamepad_button_select
    }
