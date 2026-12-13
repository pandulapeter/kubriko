/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.pointerInput.implementation

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerButtons
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.PointerType
import com.pandulapeter.kubriko.pointerInput.PointerButton
import com.pandulapeter.kubriko.pointerInput.PointerButtonSet
import kotlin.test.Test
import kotlin.test.assertEquals

class PressedPointerButtonsTest {

    @Test
    fun aMouseHoldsTheButtonsItsEventReports() {
        val buttons = change(PointerType.Mouse).pressedButtons(PointerButtons(isSecondaryPressed = true, isForwardPressed = true))

        assertEquals(PointerButtonSet.of(PointerButton.Secondary) + PointerButton.Forward, buttons)
    }

    @Test
    fun everyButtonIsRecognized() {
        val buttons = PointerButtons(
            isPrimaryPressed = true,
            isSecondaryPressed = true,
            isTertiaryPressed = true,
            isBackPressed = true,
            isForwardPressed = true,
        ).toPointerButtonSet()

        assertEquals(
            PointerButtonSet.of(PointerButton.Primary) + PointerButton.Secondary + PointerButton.Tertiary + PointerButton.Back + PointerButton.Forward,
            buttons,
        )
    }

    @Test
    fun aTouchOrAStylusHoldsThePrimaryButtonWhateverTheEventReports() {
        val reported = PointerButtons(isSecondaryPressed = true)

        assertEquals(PointerButtonSet.of(PointerButton.Primary), change(PointerType.Touch).pressedButtons(reported))
        assertEquals(PointerButtonSet.of(PointerButton.Primary), change(PointerType.Stylus).pressedButtons(reported))
    }

    @Test
    fun aPressedMouseWithoutAReportedButtonHoldsThePrimaryOne() {
        assertEquals(PointerButtonSet.of(PointerButton.Primary), change(PointerType.Mouse).pressedButtons(PointerButtons()))
    }

    @Test
    fun aPointerThatIsNotPressedHoldsNoButton() {
        val buttons = change(PointerType.Mouse, isPressed = false).pressedButtons(PointerButtons(isPrimaryPressed = true))

        assertEquals(PointerButtonSet.Empty, buttons)
    }

    private fun change(type: PointerType, isPressed: Boolean = true) = PointerInputChange(
        id = PointerId(0L),
        uptimeMillis = 0L,
        position = Offset.Zero,
        pressed = isPressed,
        previousUptimeMillis = 0L,
        previousPosition = Offset.Zero,
        previousPressed = false,
        isInitiallyConsumed = false,
        type = type,
    )
}
