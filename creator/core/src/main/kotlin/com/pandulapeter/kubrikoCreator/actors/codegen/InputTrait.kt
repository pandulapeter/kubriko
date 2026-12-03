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

import com.pandulapeter.kubrikoCreator.actors.KotlinParent
import com.pandulapeter.kubrikoCreator.actors.codegen.ActorClassCode.REMOVED_GUARD
import com.pandulapeter.kubrikoCreator.actors.codegen.BlockCodeGenerator.SCENES_FIELD

/**
 * The Traits a hand-written parent may hear input with, whose Managers the game then has.
 *
 * @param trait Its name in the library, in [packageName].
 * @param functions What each of its functions takes, with the packages of the types, which its file may not import.
 */
internal enum class InputTrait(
    val trait: String,
    val packageName: String,
    val managerName: String,
    private val functions: Map<String, List<Pair<String, String>>>,
) {
    KEYBOARD(
        trait = "KeyboardInputAware",
        packageName = "com.pandulapeter.kubriko.keyboardInput",
        managerName = "KeyboardInputManager",
        functions = mapOf(
            "handleActiveKeys" to listOf("activeKeys" to "kotlinx.collections.immutable.ImmutableSet<androidx.compose.ui.input.key.Key>"),
            "onKeyPressed" to listOf("key" to "androidx.compose.ui.input.key.Key"),
            "onKeyReleased" to listOf("key" to "androidx.compose.ui.input.key.Key"),
        ),
    ),
    POINTER(
        trait = "PointerInputAware",
        packageName = "com.pandulapeter.kubriko.pointerInput",
        managerName = "PointerInputManager",
        functions = mapOf(
            "handleActivePointers" to listOf("pointers" to "kotlinx.collections.immutable.PersistentMap<$POINTER_ID, $OFFSET>"),
            "onPointerPressed" to listOf("pointerId" to POINTER_ID, "screenOffset" to OFFSET),
            "onPointerReleased" to listOf("pointerId" to POINTER_ID, "screenOffset" to OFFSET),
            "onPointerOffsetChanged" to listOf("pointerId" to "$POINTER_ID?", "screenOffset" to OFFSET),
            "onPointerDrag" to listOf("screenOffset" to OFFSET),
            "onPointerZoom" to listOf("position" to OFFSET, "factor" to "Float"),
            "onPointerEnteringTheViewport" to emptyList(),
            "onPointerLeavingTheViewport" to emptyList(),
        ),
    ),
    GAMEPAD(
        trait = "GamepadInputAware",
        packageName = "com.pandulapeter.kubriko.gamepadInput",
        managerName = "GamepadInputManager",
        functions = mapOf(
            "handleGamepadState" to listOf("gamepad" to GAMEPAD_STATE),
            "onGamepadButtonPressed" to listOf("gamepad" to GAMEPAD_STATE, "button" to GAMEPAD_BUTTON),
            "onGamepadButtonReleased" to listOf("gamepad" to GAMEPAD_STATE, "button" to GAMEPAD_BUTTON),
            "onGamepadConnected" to listOf("gamepad" to GAMEPAD_STATE),
            "onGamepadDisconnected" to listOf("gamepad" to GAMEPAD_STATE),
        ),
    ),
    ;

    val functionNames get() = functions.keys

    /**
     * Its Manager's full name, for where a type of the project may have the short one.
     */
    val qualifiedManagerName get() = "$packageName.$managerName"

    companion object {
        /**
         * Whether [parent] hears input, which the Scene editor has too and no Actor may react to there.
         */
        fun isHeardBy(parent: KotlinParent?) = parent != null && entries.any { input -> input.functionNames.any { it in parent.overrides } }

        /**
         * The line running what [parent] does in [function], if anything, outside the Scene editor.
         */
        fun callOf(parent: KotlinParent?, function: String, arguments: String): List<String> =
            if (parent == null || function !in parent.overrides) emptyList() else listOf("        if (!this.$SCENES_FIELD.isInSceneEditor) super<${KotlinParentCode.NAME}>.$function($arguments)")

        /**
         * Keeps the input functions of [parent] from running in the Scene editor and once a Block removed the Actor, other than
         * those in [written], which the class overrides for its Events.
         */
        fun StringBuilder.appendInputOverrides(parent: KotlinParent?, written: Set<String>) = entries.forEach { input ->
            input.functions.filterKeys { it !in written }.forEach { (function, parameters) ->
                callOf(parent, function, parameters.joinToString { it.first }).forEach { call ->
                    appendLine()
                    appendLine("    override fun $function(${parameters.joinToString { (name, type) -> "$name: $type" }}) {")
                    appendLine(REMOVED_GUARD)
                    appendLine(call)
                    appendLine("    }")
                }
            }
        }
    }
}

private const val OFFSET = "androidx.compose.ui.geometry.Offset"
private const val POINTER_ID = "androidx.compose.ui.input.pointer.PointerId"
private const val GAMEPAD_STATE = "com.pandulapeter.kubriko.gamepadInput.GamepadState"
private const val GAMEPAD_BUTTON = "com.pandulapeter.kubriko.gamepadInput.GamepadButton"
