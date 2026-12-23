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

import kotlinx.coroutines.CompletableDeferred

/**
 * A clipboard of the test's own, so that no test reads or changes the one of the machine it runs on.
 */
internal class FakeTextClipboard(var text: String? = null) : TextClipboard {
    var isBusy = false

    /**
     * What reading it waits for, as the app that owns its content may take its time.
     */
    var gate: CompletableDeferred<Unit>? = null

    override fun copy(text: String): Boolean {
        if (!isBusy) this.text = text
        return !isBusy
    }

    override suspend fun <T> read(parse: (String) -> T?): T? {
        gate?.await()
        return text?.let(parse)
    }
}
