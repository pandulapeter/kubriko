/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.actors.codegen

import com.pandulapeter.kubrikoCreator.actors.codegen.BlockCodeGenerator.ANIMATION_LOOPING_FIELD
import com.pandulapeter.kubrikoCreator.actors.codegen.BlockCodeGenerator.ANIMATION_SPEED_FIELD
import com.pandulapeter.kubrikoCreator.actors.codegen.BlockCodeGenerator.SET_FRAME_FUNCTION
import com.pandulapeter.kubrikoCreator.actors.codegen.BlockCodeGenerator.STEP_ANIMATION_FUNCTION

/**
 * What an Actor type's class declares when its sprite is cut into frames.
 */
internal object AnimationMembersCode {

    /**
     * What plays the frames of the sprite: how fast and whether looping, which the Blocks set, and, in a family's base
     * class, the hooks a member drawn as a sprite cut into frames overrides ([ActorTypeCodeGenerator.appendLook]), since
     * the base class runs every member's Blocks and frames while only each member's final class knows its sprite.
     */
    fun StringBuilder.appendAnimationMembers(isFamilyRoot: Boolean) {
        appendLine()
        appendLine("    /**")
        appendLine("     * How fast its sprite's frames play: 1 for their own pace, 0 to stop, and below 0 backwards.")
        appendLine("     */")
        appendLine("    var $ANIMATION_SPEED_FIELD = 1f")
        appendLine()
        appendLine("    /**")
        appendLine("     * Whether its sprite's frames start over after the last one.")
        appendLine("     */")
        appendLine("    var $ANIMATION_LOOPING_FIELD = true")
        if (!isFamilyRoot) return
        appendLine()
        appendLine("    /**")
        appendLine("     * Shows [frame] of its sprite, when it is cut into frames.")
        appendLine("     */")
        appendLine("    protected open fun $SET_FRAME_FUNCTION(frame: Int) = Unit")
        appendLine()
        appendLine("    /**")
        appendLine("     * Plays its sprite's frames for [deltaTimeInMilliseconds], when it is cut into frames.")
        appendLine("     */")
        appendLine("    protected open fun $STEP_ANIMATION_FUNCTION(deltaTimeInMilliseconds: Int) = Unit")
    }
}
