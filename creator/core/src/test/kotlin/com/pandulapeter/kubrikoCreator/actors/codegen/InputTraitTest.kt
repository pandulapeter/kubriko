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
import com.pandulapeter.kubrikoCreator.actors.codegen.InputTrait.Companion.appendInputOverrides
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class InputTraitTest {

    @Test
    fun theGeneratedClassOverridesThePointerCallbackOverloadTheParentOverrides() {
        assertEquals(
            listOf("onPointerPressed(pointerId: $POINTER_ID, screenOffset: $OFFSET)"),
            overridesFor(setOf("onPointerPressed")),
        )
        assertEquals(
            listOf("onPointerPressed(pointerId: $POINTER_ID, screenOffset: $OFFSET, button: $BUTTON, pressedButtons: $BUTTONS)"),
            overridesFor(setOf("onPointerPressed(button)")),
        )
        assertEquals(2, overridesFor(setOf("onPointerReleased", "onPointerReleased(button)")).size)
    }

    @Test
    fun theButtonOverloadCallsTheParentsWithEveryArgument() {
        val code = buildString { appendInputOverrides(parent(setOf("onPointerReleased(button)")), written = emptySet()) }

        assertTrue("super<${KotlinParentCode.NAME}>.onPointerReleased(pointerId, screenOffset, button, pressedButtons)" in code)
    }

    @Test
    fun aParentOverridingOnlyAButtonOverloadHearsInput() {
        assertTrue(InputTrait.isHeardBy(parent(setOf("onPointerPressed(button)"))))
        assertFalse(InputTrait.isHeardBy(parent(setOf("update"))))
    }

    @Test
    fun whatIsToldOnEveryFrameWaitsWhileTheNextSceneIsOnItsWay() {
        fun guardOf(function: String) = buildString { appendInputOverrides(parent(setOf(function)), written = emptySet()) }.lines().single { it.endsWith("return") }.trim()
        listOf("handleActiveKeys", "handleActivePointers", "handleGamepadState").forEach {
            assertEquals("if (_isIdle || _sceneHold?.isHeld(this) == true) return", guardOf(it))
            assertTrue(InputTrait.isPolledBy(parent(setOf(it))))
        }
        assertEquals("if (_isIdle) return", guardOf("onKeyReleased"))
        assertFalse(InputTrait.isPolledBy(parent(setOf("onKeyReleased"))))
    }

    @Test
    fun overloadsAreKnownByTheirParameterCount() {
        assertEquals("onPointerPressed", InputTrait.POINTER.keyOf("onPointerPressed", 2))
        assertEquals("onPointerPressed(button)", InputTrait.POINTER.keyOf("onPointerPressed", 4))
        assertEquals(null, InputTrait.POINTER.keyOf("onPointerPressed", 3))
        assertEquals("handleActivePointers", InputTrait.POINTER.keyOf("handleActivePointers", 1))
    }

    private fun overridesFor(overrides: Set<String>) = buildString { appendInputOverrides(parent(overrides), written = emptySet()) }
        .lines()
        .filter { it.startsWith("    override fun ") }
        .map { it.removePrefix("    override fun ").removeSuffix(" {") }

    private fun parent(overrides: Set<String>) = KotlinParent("game.Walker", "Walker.kt", overrides = overrides)

    private companion object {
        const val POINTER_ID = "androidx.compose.ui.input.pointer.PointerId"
        const val OFFSET = "androidx.compose.ui.geometry.Offset"
        const val BUTTON = "com.pandulapeter.kubriko.pointerInput.PointerButton"
        const val BUTTONS = "com.pandulapeter.kubriko.pointerInput.PointerButtonSet"
    }
}
