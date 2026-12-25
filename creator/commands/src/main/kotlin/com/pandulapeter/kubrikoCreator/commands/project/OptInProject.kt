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
import com.pandulapeter.kubrikoCreator.commands.CommandTarget
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.WriteCommand
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import com.pandulapeter.kubrikoCreator.foundation.englishWith
import com.pandulapeter.kubrikoCreator.template.FileChangeException
import com.pandulapeter.kubrikoCreator.template.OptInChange
import com.pandulapeter.kubrikoCreator.template.OptInProblem
import com.pandulapeter.kubrikoCreator.template.OptInStep
import com.pandulapeter.kubrikoCreator.template.ProjectOptIn
import kotlinx.coroutines.withContext
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.putJsonArray
import java.io.IOException

/**
 * Lets a project made without Kubriko Creator have types built from Blocks, which join the game through the Kubriko instance the
 * input names. It changes files that belong to the user, so it can't be undone from the history; the project has its types once
 * it is opened again, which the workspace asks for.
 */
@OptIn(EditorMutation::class)
public object OptInProject : WriteCommand<OptInProject.Input> {
    override val name: String = "opt_in_project"
    override val inputSerializer: KSerializer<Input> = Input.serializer()
    override val isDestructive: Boolean = true

    override fun target(context: CommandContext, input: Input): CommandTarget? = CommandTarget.Project

    override fun validate(context: CommandContext, input: Input): Rejection? = if (context.buildFiles.optIn == null) Rejection(OptInProblem.ALREADY_OPTED_IN) else null

    override fun retainedBytes(input: Input): Long = 0

    override suspend fun apply(context: CommandContext, input: Input): Applied {
        val optIn = context.buildFiles.optIn ?: return Applied.failed(Rejection(OptInProblem.ALREADY_OPTED_IN))
        val applied = withContext(context.ioDispatcher) {
            try {
                context.optingIn(optIn, input)
            } catch (exception: FileChangeException) {
                Applied.failed(Rejection(OptInProblem.NOT_WRITTEN, exception.path, exception.reason))
            } catch (exception: IOException) {
                Applied.failed(exception)
            }
        }
        context.buildFiles.onUpgraded()
        return applied
    }

    private fun CommandContext.optingIn(optIn: ProjectOptIn, input: Input): Applied {
        if (optIn.isOptedIn) return Applied.failed(OptInProblem.ALREADY_OPTED_IN)
        val instance = optIn.findInstances().firstOrNull { it.path == input.path && it.line == input.line }
            ?: return Applied.failed(if (input.changeId == null) OptInProblem.NO_KUBRIKO_INSTANCE else OptInProblem.CHANGED_SINCE_SHOWN)
        return when (val change = optIn.changeFor(instance)) {
            is OptInChange.Refused -> Applied.failed(Rejection(change.problem, change.arguments))
            is OptInChange.Proposed -> when {
                input.changeId != null && input.changeId != change.id -> Applied.failed(OptInProblem.CHANGED_SINCE_SHOWN)
                !editing(change.changes.map { it.path }) { optIn.apply(change) } -> Applied.failed(OptInProblem.CHANGED_SINCE_SHOWN)
                else -> Applied(inverse = null, isRewritingFiles = true, details = detailsOf(change.byHand))
            }
        }
    }

    /**
     * What is left to do by hand, or null if nothing is.
     */
    private fun detailsOf(byHand: List<Pair<OptInStep, String>>) = if (byHand.isEmpty()) {
        null
    } else {
        buildJsonObject { putJsonArray("leftToDo") { byHand.forEach { (step, path) -> add(step.englishWith(listOf(path))) } } }
    }

    /**
     * @param path The Kotlin file that creates the Kubriko instance, relative to the project's root.
     * @param line The line of its `Kubriko.newInstance`, counted from 1.
     * @param changeId The change the user confirmed (`OptInChange.Proposed.id`), or null to make whatever it takes now.
     */
    @Serializable
    public data class Input(
        @SerialName("path") val path: String,
        @SerialName("line") val line: Int,
        @SerialName("changeId") val changeId: String? = null,
    )
}
