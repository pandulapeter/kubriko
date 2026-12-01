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
 * The icon a custom Block is shown with in the palette and on its calls, so it reads like the built-in Blocks.
 */
@Serializable
@Description("The icon a custom Block is shown with; block is the default.")
public enum class CustomBlockIcon {
    @SerialName("block")
    BLOCK,

    @SerialName("move")
    MOVE,

    @SerialName("direction")
    DIRECTION,

    @SerialName("moveTowards")
    MOVE_TOWARDS,

    @SerialName("bounce")
    BOUNCE,

    @SerialName("actor")
    ACTOR,

    @SerialName("addActor")
    ADD_ACTOR,

    @SerialName("removeActor")
    REMOVE_ACTOR,

    @SerialName("collision")
    COLLISION,

    @SerialName("property")
    PROPERTY,

    @SerialName("number")
    NUMBER,

    @SerialName("text")
    TEXT,

    @SerialName("toggle")
    TOGGLE,

    @SerialName("condition")
    CONDITION,

    @SerialName("loop")
    LOOP,

    @SerialName("random")
    RANDOM,

    @SerialName("timer")
    TIMER,

    @SerialName("scene")
    SCENE,

    @SerialName("sound")
    SOUND,

    @SerialName("music")
    MUSIC,

    @SerialName("camera")
    CAMERA,

    @SerialName("shake")
    SHAKE,

    @SerialName("zoom")
    ZOOM,

    @SerialName("animation")
    ANIMATION,

    @SerialName("opacity")
    OPACITY,

    @SerialName("palette")
    PALETTE,

    @SerialName("sprite")
    SPRITE,

    @SerialName("keyboard")
    KEYBOARD,

    @SerialName("edge")
    EDGE,

    @SerialName("send")
    SEND,

    @SerialName("stop")
    STOP,

    @SerialName("play")
    PLAY,

    @SerialName("pause")
    PAUSE,

    @SerialName("code")
    CODE,
}
