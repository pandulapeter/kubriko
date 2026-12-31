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
import com.pandulapeter.kubrikoCreator.actors.codegen.BlockCodeGenerator.SCENES_FIELD

/**
 * The Traits a hand-written parent may hear input with, whose Managers the game then has.
 *
 * @param trait Its name in the library, in [packageName].
 * @param functions Those a hand-written parent may override, overloads included.
 */
internal enum class InputTrait(
    val trait: String,
    val packageName: String,
    val managerName: String,
    private val functions: List<InputFunction>,
) {
    KEYBOARD(
        trait = "KeyboardInputAware",
        packageName = "com.pandulapeter.kubriko.keyboardInput",
        managerName = "KeyboardInputManager",
        functions = listOf(
            InputFunction("handleActiveKeys", listOf("activeKeys" to "kotlinx.collections.immutable.ImmutableSet<androidx.compose.ui.input.key.Key>"), isPolled = true),
            InputFunction("onKeyPressed", listOf("key" to "androidx.compose.ui.input.key.Key")),
            InputFunction("onKeyReleased", listOf("key" to "androidx.compose.ui.input.key.Key")),
        ),
    ),
    POINTER(
        trait = "PointerInputAware",
        packageName = "com.pandulapeter.kubriko.pointerInput",
        managerName = "PointerInputManager",
        functions = listOf(
            InputFunction("handleActivePointers", listOf("pointers" to "kotlinx.collections.immutable.PersistentMap<$POINTER_ID, $OFFSET>"), isPolled = true),
            InputFunction("onPointerPressed", listOf("pointerId" to POINTER_ID, "screenOffset" to OFFSET)),
            InputFunction("onPointerPressed", BUTTON_PARAMETERS, key = "onPointerPressed(button)"),
            InputFunction("onPointerReleased", listOf("pointerId" to POINTER_ID, "screenOffset" to OFFSET)),
            InputFunction("onPointerReleased", BUTTON_PARAMETERS, key = "onPointerReleased(button)"),
            InputFunction("onPointerOffsetChanged", listOf("pointerId" to "$POINTER_ID?", "screenOffset" to OFFSET)),
            InputFunction("onPointerDrag", listOf("screenOffset" to OFFSET)),
            InputFunction("onPointerZoom", listOf("position" to OFFSET, "factor" to "Float")),
            InputFunction("onPointerEnteringTheViewport", emptyList()),
            InputFunction("onPointerLeavingTheViewport", emptyList()),
        ),
    ),
    GAMEPAD(
        trait = "GamepadInputAware",
        packageName = "com.pandulapeter.kubriko.gamepadInput",
        managerName = "GamepadInputManager",
        functions = listOf(
            InputFunction("handleGamepadState", listOf("gamepad" to GAMEPAD_STATE), isPolled = true),
            InputFunction("onGamepadButtonPressed", listOf("gamepad" to GAMEPAD_STATE, "button" to GAMEPAD_BUTTON)),
            InputFunction("onGamepadButtonReleased", listOf("gamepad" to GAMEPAD_STATE, "button" to GAMEPAD_BUTTON)),
            InputFunction("onGamepadConnected", listOf("gamepad" to GAMEPAD_STATE)),
            InputFunction("onGamepadDisconnected", listOf("gamepad" to GAMEPAD_STATE)),
        ),
    ),
    ;

    val functionNames get() = functions.mapTo(LinkedHashSet()) { it.name }

    /**
     * The key of the function called [name] taking [parameterCount] parameters, which a parent's overrides name it by, or
     * null when the Trait has none such.
     */
    fun keyOf(name: String, parameterCount: Int) = functions.firstOrNull { it.name == name && it.parameters.size == parameterCount }?.key

    /**
     * Its Manager's full name, for where a type of the project may have the short one.
     */
    val qualifiedManagerName get() = "$packageName.$managerName"

    companion object {
        /**
         * Whether [parent] hears input, which the Scene editor has too and no Actor may react to there.
         */
        fun isHeardBy(parent: KotlinParent?) = parent != null && entries.any { input -> input.functions.any { it.key in parent.overrides } }

        /**
         * Whether [parent] hears input on every frame, which it doesn't while the next Scene is on its way ([SceneHoldCode]).
         */
        fun isPolledBy(parent: KotlinParent?) = parent != null && entries.any { input -> input.functions.any { it.isPolled && it.key in parent.overrides } }

        /**
         * The line running what [parent] does in [function], an input function without overloads, if anything, outside the
         * Scene editor.
         */
        fun callOf(parent: KotlinParent?, function: String, arguments: String): List<String> =
            if (parent == null || function !in parent.overrides) emptyList() else listOf(callLine(function, arguments))

        private fun callLine(function: String, arguments: String) = "        if (!this.$SCENES_FIELD.isInSceneEditor) super<${KotlinParentCode.NAME}>.$function($arguments)"

        /**
         * Keeps the input functions of [parent] from running in the Scene editor and once a Block removed the Actor, other than
         * those in [written], which the class overrides for its Events.
         */
        fun StringBuilder.appendInputOverrides(parent: KotlinParent?, written: Set<String>) {
            if (parent == null) return
            entries.forEach { input ->
                input.functions.filter { it.key !in written && it.key in parent.overrides }.forEach { function ->
                    appendLine()
                    appendLine("    override fun ${function.name}(${function.parameters.joinToString { (name, type) -> "$name: $type" }}) {")
                    appendLine(if (function.isPolled) SceneHoldCode.UPDATE_GUARD else StartsCode.IDLE_GUARD)
                    appendLine(callLine(function.name, function.parameters.joinToString { it.first }))
                    appendLine("    }")
                }
            }
        }
    }
}

private const val OFFSET = "androidx.compose.ui.geometry.Offset"
private const val POINTER_ID = "androidx.compose.ui.input.pointer.PointerId"
private val BUTTON_PARAMETERS = listOf(
    "pointerId" to POINTER_ID,
    "screenOffset" to OFFSET,
    "button" to "com.pandulapeter.kubriko.pointerInput.PointerButton",
    "pressedButtons" to "com.pandulapeter.kubriko.pointerInput.PointerButtonSet",
)
private const val GAMEPAD_STATE = "com.pandulapeter.kubriko.gamepadInput.GamepadState"
private const val GAMEPAD_BUTTON = "com.pandulapeter.kubriko.gamepadInput.GamepadButton"
