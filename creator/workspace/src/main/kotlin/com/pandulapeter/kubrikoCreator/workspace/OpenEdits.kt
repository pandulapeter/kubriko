/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.workspace

import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/**
 * The [OpenEdit]s on the screen, which are applied before what they are in is left, however that happens: another thing is
 * shown, or the project closes, whose commands accept nothing more once the screen goes. Used on the main thread.
 */
public class OpenEdits {
    private val edits = LinkedHashSet<OpenEdit>()

    /**
     * Whether leaving any of them would ask the user first.
     */
    public val asksBeforeLeaving: Boolean get() = edits.any { it.asksBeforeLeaving }

    /**
     * Counts [edit] among them until what this returns is closed.
     */
    public fun register(edit: OpenEdit): AutoCloseable {
        edits += edit
        return AutoCloseable { edits -= edit }
    }

    /**
     * Applies what waits in each of them, without waiting for how that goes.
     */
    public fun commitAll(): Unit = edits.toList().forEach(OpenEdit::commit)

    /**
     * Runs [proceed] once each of them was left ([OpenEdit.leave]).
     */
    public fun leave(proceed: () -> Unit) {
        val leaving = edits.toList().foldRight(proceed) { edit, next -> { edit.leave(next) } }
        leaving()
    }

    /**
     * Returns once each of them applied what a build is to compile ([OpenEdit.saveForBuild]), or couldn't.
     */
    public suspend fun saveForBuild(): Unit = edits.toList().forEach { edit ->
        suspendCancellableCoroutine { continuation -> edit.saveForBuild { continuation.resume(Unit) } }
    }
}
