/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.manager

/**
 * Where a [Manager] is between its initialization and its disposal, which may be asked for on different threads. One that is disposed is
 * [IDLE] again, since another instance it is shared with may still start.
 */
internal enum class ManagerLifecycle {
    IDLE,
    INITIALIZING,
    DISPOSED_WHILE_INITIALIZING,
    INITIALIZED,
    DISPOSING,
}
