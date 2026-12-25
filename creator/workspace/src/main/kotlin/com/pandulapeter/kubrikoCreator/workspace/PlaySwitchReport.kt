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

import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.GameStart
import com.pandulapeter.kubrikoCreator.actors.ProjectModel
import com.pandulapeter.kubrikoCreator.actors.codegen.ManagerTypeCodeGenerator
import com.pandulapeter.kubrikoCreator.commands.PlayTarget
import com.pandulapeter.kubrikoCreator.console.ConsoleEntry
import com.pandulapeter.kubrikoCreator.gradle.EntryPoint
import com.pandulapeter.kubrikoCreator.template.TemplateUpgrade
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException

/**
 * Says in the console, as the game is played, what the game can't be told since its code doesn't ask ([PlaySwitches]): where to
 * start each time, and once per entry point, that its Log Blocks stay silent. Used from the main thread only.
 *
 * @param projectUpgrade What the project's template files need: older ones may not ask, which upgrading them fixes.
 * @param model The project's types, or null if it has none built from Blocks, so that no wiring is generated for it either.
 */
internal class PlaySwitchReport(
    private val switches: PlaySwitches,
    private val projectUpgrade: () -> TemplateUpgrade,
    private val model: () -> ProjectModel?,
    private val console: ConsoleLog,
    private val scope: CoroutineScope,
    private val ioDispatcher: CoroutineDispatcher,
) {

    /**
     * The entry points whose Log Blocks were looked at, or are being.
     */
    private val lookedAt = mutableSetOf<String>()

    /**
     * Says what a game started on [kind] from [entryPoint], or the one that is chosen, won't do of what was asked for with [start].
     */
    fun onPlayed(start: GameStart, kind: PlayTarget.Kind, entryPoint: EntryPoint? = null) {
        val model = model()
        when {
            projectUpgrade() is TemplateUpgrade.Needed -> {
                start.scene?.let { append(WorkspaceStatus.PLAY_FROM_SCENE_NEEDS_UPGRADE, it) }
                start.beat?.let { append(WorkspaceStatus.PLAY_FROM_BEAT_NEEDS_UPGRADE, it) }
            }
            model == null -> start.scene?.let { append(WorkspaceStatus.PLAY_FROM_SCENE_NOT_OPTED_IN, it) }
            else -> scope.launch { reportUnset(start, kind, entryPoint, hasLogs = model.hasLogBlocks()) }
        }
    }

    private suspend fun reportUnset(start: GameStart, kind: PlayTarget.Kind, started: EntryPoint?, hasLogs: Boolean) {
        val entryPoint = started?.id ?: switches.entryPointOn(kind)
        val looksAtLogs = hasLogs && lookedAt.add(entryPoint)
        val needed = setOfNotNull(
            ManagerTypeCodeGenerator.FIRST_SCENE_FLAG.takeIf { start.scene != null },
            ManagerTypeCodeGenerator.FIRST_BEAT_FLAG.takeIf { start.beat != null },
            ManagerTypeCodeGenerator.LOGGING_FLAG.takeIf { looksAtLogs },
        )
        if (needed.isEmpty()) return
        val unset = withContext(ioDispatcher) {
            try {
                switches.unsetOn(kind, needed, started)
            } catch (_: IOException) {
                null
            } catch (_: IllegalArgumentException) {
                // Settings holding something else than they should are told of as the project opens.
                null
            }
        }
        if (unset == null) {
            if (looksAtLogs) lookedAt -= entryPoint
            return
        }
        if (ManagerTypeCodeGenerator.FIRST_SCENE_FLAG in unset.switches) append(WorkspaceStatus.PLAY_FROM_SCENE_NOT_READ, start.scene.orEmpty(), unset.by)
        if (ManagerTypeCodeGenerator.FIRST_BEAT_FLAG in unset.switches) append(WorkspaceStatus.PLAY_FROM_BEAT_NOT_READ, start.beat.orEmpty(), unset.by)
        if (ManagerTypeCodeGenerator.LOGGING_FLAG in unset.switches) append(WorkspaceStatus.LOG_BLOCKS_NOT_READ, unset.by)
    }

    private fun append(status: WorkspaceStatus, vararg arguments: String) = console.append(ConsoleEntry.Status(status, arguments = arguments.toList()))

    private fun ProjectModel.hasLogBlocks() = typesWithStandIns.any { type -> type.events.any { event -> event.blocks.any { it is BlockDefinition.Log } } }
}
