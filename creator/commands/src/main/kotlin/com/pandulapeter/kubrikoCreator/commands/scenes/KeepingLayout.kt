/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands.scenes

import com.pandulapeter.kubrikoCreator.commands.Applied
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CompositeCommand
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.ReplaceScenes
import kotlinx.coroutines.withContext

/**
 * Runs [change], which changes Actors of the Scene [scene], and whose undo then also puts back the text of a Scene that
 * Kubriko Creator would write otherwise: one laid out by hand, by an agent, or by a merge, or one with Windows line breaks
 * that is left without any Actor, and so without a line break to follow. The text goes last, so that the undo still says
 * which Actors it brought back. The undo of any other Scene stays as small as the change.
 */
internal suspend fun CommandContext.keepingLayoutOf(scene: String, change: suspend () -> Applied): Applied {
    val (textBefore, textLaidOutElsewhere) = withContext(ioDispatcher) { scenes.read(scene) to scenes.textLaidOutElsewhere(scene) }
    val applied = change()
    val inverse = applied.inverse ?: return applied
    val previousText = textLaidOutElsewhere
        ?: withContext(ioDispatcher) { textBefore?.takeIf { scenes.actors(scene)?.isEmpty() == true && "\r\n" in it } }
        ?: return applied
    val restoring = Invocation(ReplaceScenes, ReplaceScenes.Input(mapOf(scene to previousText)))
    return applied.copy(inverse = Invocation(CompositeCommand, CompositeCommand.Input(listOf(inverse.copy(isRestoring = true), restoring))))
}
