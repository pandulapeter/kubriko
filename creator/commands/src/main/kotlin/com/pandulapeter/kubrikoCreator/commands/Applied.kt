/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands

import com.pandulapeter.kubrikoCreator.foundation.DomainText
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import java.io.IOException

/**
 * The result of applying a [WriteCommand].
 *
 * @param inverse The command that reverts the change, or null if it can't be undone (a git commit, for example).
 * @param result What the change produced, for the AI (the index of a placed Actor, for example).
 * @param failure Why the change couldn't be made after all, though it was valid (the disk or git failed, for example).
 * @param details What the AI hears about the change besides what it changed, in the summary a change without a [result]
 *   returns (what a delete cleaned up, for example).
 * @param isRewritingFiles Whether the change rewrote the project's files without an inverse (discarding changes through
 *   git, for example), which leaves the steps recorded against the files before it pointless or wrong, so they are
 *   dropped: those touching [rewrittenPaths], or the whole history.
 * @param isUnchanged Whether the change found nothing to change, so it has no [inverse] and no undo step, though it
 *   isn't one that can't be undone: a composite leaves it out of its undo and its rollback ([CompositeCommand]).
 *   With a [failure], whether everything is as it was before the change.
 * @param rewrittenPaths The files, by their paths from the project's root, a change [isRewritingFiles] rewrote, or null
 *   if it may have rewritten any.
 * @param broughtBack The Actors the change put back into a Scene, for following them in the editor.
 * @param target What the change turned out to be about, when its input can't say (the ID a placed Actor got), in place of
 *   the command's own [EditorCommand.target]; the Actors [broughtBack] are what it is about otherwise.
 * @param mergePart Which part of what [WriteCommand.mergeKey] names was changed, when the input can't say (the item typed
 *   into of a list): only changes of the same part merge.
 * @param completion What is left of a change that may wait for the user long (a commit for its signing program), run once
 *   the change lock is released, so that it holds back no other change, and stopped when its caller is cancelled. The change
 *   counts as made only once it returned null rather than why it couldn't be. Not run for the parts of a [CompositeCommand],
 *   nor for a restored change.
 */
public data class Applied(
    val inverse: Invocation<*>?,
    val result: JsonElement = JsonNull,
    val failure: Rejection? = null,
    val isRewritingFiles: Boolean = false,
    val isUnchanged: Boolean = false,
    val rewrittenPaths: Set<String>? = null,
    val details: JsonObject? = null,
    val broughtBack: ActorsBroughtBack? = null,
    val target: CommandTarget? = null,
    val mergePart: Any? = null,
    val completion: (suspend () -> Rejection?)? = null,
) {
    public companion object {

        internal fun failed(reason: DomainText) = failed(Rejection(reason))

        internal fun failed(rejection: Rejection) = Applied(inverse = null, failure = rejection)

        /**
         * What a change came to that [exception], thrown by [CommandContext.editing], stopped: every file is as it was unless
         * the exception suppressed why one couldn't be put back.
         */
        internal fun failed(exception: IOException) =
            Applied(inverse = null, failure = Rejection(CommandProblem.FAILED, exception.message ?: exception.toString()), isUnchanged = exception.suppressed.isEmpty())
    }
}
