/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui

/**
 * How a child of a [ToolbarRow] gives way (its layout ID) once the row has no room for all of them as wide as they are. One without
 * any never does.
 */
internal enum class ToolbarRoom {
    /**
     * Takes what the others leave, or nothing.
     */
    REST,

    /**
     * Names something of the project's, however long, which is cut short first.
     */
    NAME,

    /**
     * An icon with a text, which is left out once cutting the names short isn't enough.
     */
    LABELED,
}
