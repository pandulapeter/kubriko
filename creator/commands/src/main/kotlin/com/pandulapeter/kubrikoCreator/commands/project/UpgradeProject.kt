/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands.project

import com.pandulapeter.kubrikoCreator.commands.Applied
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.CommandTarget
import com.pandulapeter.kubrikoCreator.commands.NoInput
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.WriteCommand
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import com.pandulapeter.kubrikoCreator.template.FileChangeException
import com.pandulapeter.kubrikoCreator.template.ProjectUpgrader
import com.pandulapeter.kubrikoCreator.template.TemplateUpgrade
import kotlinx.coroutines.withContext
import kotlinx.serialization.KSerializer

/**
 * Changes files that belong to the user, so it can't be undone from the history; committing first (or git) brings
 * them back.
 */
@OptIn(EditorMutation::class)
public object UpgradeProject : WriteCommand<NoInput> {
    override val name: String = "upgrade_project"
    override val inputSerializer: KSerializer<NoInput> = NoInput.serializer()
    override val isDestructive: Boolean = true

    override fun target(context: CommandContext, input: NoInput): CommandTarget? = CommandTarget.Project

    override fun validate(context: CommandContext, input: NoInput): Rejection? = rejectionOf(context.buildFiles.current())

    override fun retainedBytes(input: NoInput): Long = 0

    /**
     * Makes the upgrade the last check found, which is the one the user was shown, rather than one checked again here.
     */
    override suspend fun apply(context: CommandContext, input: NoInput): Applied {
        val upgrade = context.buildFiles.current()
        rejectionOf(upgrade)?.let { return Applied.failed(it) }
        val failure = withContext(context.ioDispatcher) {
            try {
                val upgrader = ProjectUpgrader(context.project.rootDirectory)
                val isMade = context.editing(upgrader.pathsOf(upgrade as TemplateUpgrade.Needed)) { upgrader.apply(upgrade) }
                if (isMade) null else Rejection(CommandProblem.UPGRADE_CHANGED_SINCE_SHOWN)
            } catch (exception: FileChangeException) {
                Rejection(CommandProblem.UPGRADE_NOT_WRITTEN, exception.path, exception.reason)
            }
        }
        context.buildFiles.onUpgraded()
        return if (failure == null) Applied(inverse = null, isRewritingFiles = true) else Applied.failed(failure)
    }

    private fun rejectionOf(upgrade: TemplateUpgrade) = when (upgrade) {
        TemplateUpgrade.UpToDate -> Rejection(CommandProblem.UPGRADE_NOT_NEEDED)
        is TemplateUpgrade.Needed -> if (upgrade.changes.isEmpty()) Rejection(CommandProblem.UPGRADE_BY_HAND, upgrade.byHand.joinToString()) else null
    }
}
