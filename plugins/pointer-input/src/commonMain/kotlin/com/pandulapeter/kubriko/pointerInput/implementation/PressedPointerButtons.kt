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

import androidx.compose.ui.input.pointer.PointerButtons
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.isBackPressed
import androidx.compose.ui.input.pointer.isForwardPressed
import androidx.compose.ui.input.pointer.isPrimaryPressed
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.isTertiaryPressed
import com.pandulapeter.kubriko.pointerInput.PointerButton
import com.pandulapeter.kubriko.pointerInput.PointerButtonSet

/**
 * The buttons [this] change's pointer holds, from the [eventButtons] of the event it arrived in. Only a mouse reports
 * buttons; a touch or a stylus, and a mouse whose platform reports no button for it, holds [PointerButton.Primary].
 */
internal fun PointerInputChange.pressedButtons(eventButtons: PointerButtons): PointerButtonSet {
    if (!pressed) return PointerButtonSet.Empty
    val buttons = if (type == PointerType.Mouse) eventButtons.toPointerButtonSet() else PointerButtonSet.Empty
    return if (buttons.isEmpty) PointerButtonSet.of(PointerButton.Primary) else buttons
}

internal fun PointerButtons.toPointerButtonSet(): PointerButtonSet {
    var buttons = PointerButtonSet.Empty
    if (isPrimaryPressed) buttons += PointerButton.Primary
    if (isSecondaryPressed) buttons += PointerButton.Secondary
    if (isTertiaryPressed) buttons += PointerButton.Tertiary
    if (isBackPressed) buttons += PointerButton.Back
    if (isForwardPressed) buttons += PointerButton.Forward
    return buttons
}
