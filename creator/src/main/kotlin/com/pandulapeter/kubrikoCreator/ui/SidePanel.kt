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
 * A panel the workspace can show on its right side, one at a time. A project keeps the open one by its name
 * ([KeepingTheOpenPanel]).
 */
internal enum class SidePanel {
    AI,
    VERSION_CONTROL,
    SEARCH,
}
