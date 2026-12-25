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

import com.pandulapeter.kubrikoCreator.project.BuildFiles
import com.pandulapeter.kubrikoCreator.project.FileCheckpoint
import com.pandulapeter.kubrikoCreator.project.OwnWrites
import com.pandulapeter.kubrikoCreator.screenplay.PageNaming
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.IOException

/**
 * The project at the moments [RunApprovals] compares, and what an agent changed between two of them.
 *
 * @param changes The change lock, held while the files are looked at, so none is caught half changed.
 */
internal class RunMoments(
    private val context: CommandContext,
    private val changes: Mutex,
    private val work: AgentWork,
    private val uncoveredEdits: UncoveredEdits,
) {
    /**
     * The files at an approval, or at the start of the session's first turn; null if they couldn't even be listed. Only
     * compared ([FileCheckpoint.forComparing]).
     *
     * @param edit The last of the [uncoveredEdits] made by then.
     * @param work What [AgentWork.count] was then.
     * @param reportedEdits What [AgentWork.reportedEdits] was then.
     * @param generation What [OwnWrites.generation] was then.
     * @param isApproved Whether the user allowed the files to run as they were then.
     */
    class Moment(
        val files: FileCheckpoint?,
        val edit: Long,
        val work: Long,
        val reportedEdits: Long,
        val generation: Long,
        val isApproved: Boolean = false,
    ) {
        fun approved() = Moment(files, edit, work, reportedEdits, generation, isApproved = true)
    }

    /**
     * What would run, and so what is compared: everything, the build files ([BuildFiles]), or, where building runs modules of
     * the project too ([BuildFiles.runModules]), everything again, though allowing it doesn't allow running the game.
     */
    enum class Scope { RUN, BUILD, BUILD_WITH_MODULES }

    /**
     * What each file is compared with: the build files, the others where a build runs them, and the others where the game
     * does, which allowing a build leaves to approve.
     */
    class Baselines(
        val build: Moment,
        val builtModules: Moment,
        val code: Moment,
    ) {
        constructor(all: Moment) : this(all, all, all)

        /**
         * What the files that [scope] runs are compared with, but the build files where it runs others too.
         */
        fun of(scope: Scope) = when (scope) {
            Scope.RUN -> code
            Scope.BUILD -> build
            Scope.BUILD_WITH_MODULES -> builtModules
        }

        fun with(now: Moment, scope: Scope) = Baselines(
            build = now,
            builtModules = if (scope == Scope.BUILD) builtModules else now,
            code = if (scope == Scope.RUN) now else code,
        )
    }

    /**
     * @param unread The files and folders that can't be told to be as they were, since they couldn't be read.
     */
    class Changes(
        val covered: List<String>,
        val uncovered: List<String>,
        val unread: List<String> = emptyList(),
    ) {
        val all get() = covered + uncovered
        val isEmpty get() = all.isEmpty() && unread.isEmpty()
    }

    suspend fun now(): Moment = of(null)

    /**
     * The files at [files], a checkpoint taken before, or as they are if it is null.
     */
    suspend fun of(files: FileCheckpoint?): Moment {
        // Nothing tells how much of the work a checkpoint taken before missed, so all of it counts as done later.
        if (files != null) return Moment(files.forComparing(), uncoveredEdits.latest, work = 0, reportedEdits = 0, files.ownWritesGeneration)
        // Read first, so that what is done while the files are looked at counts as done later.
        val edit = uncoveredEdits.latest
        val count = work.count
        val reportedEdits = work.reportedEdits
        val generation = context.scenes.ownWrites.generation
        val now = lookAtFiles()
        return Moment(now, edit, count, reportedEdits, now?.ownWritesGeneration ?: generation)
    }

    private suspend fun lookAtFiles(): FileCheckpoint? = changes.withLock {
        context.awaitWrites {
            // A run compiles the files as they are too, and what is written later counts as changed then, by whoever changed it.
        }
        withContext(context.ioDispatcher) {
            try {
                context.checkpoints.takeForComparing()
            } catch (_: IOException) {
                null
            }
        }
    }

    suspend fun scopeOf(isBuildOnly: Boolean, now: Moment): Scope = when {
        !isBuildOnly -> Scope.RUN
        now.files != null && withContext(context.ioDispatcher) { BuildFiles(context.project.rootDirectory).runModules(now.files.paths + now.files.unreadPaths) } -> Scope.BUILD_WITH_MODULES
        else -> Scope.BUILD
    }

    /**
     * Whether an agent wrote something since [moment] through Kubriko Creator, or said it edits something itself.
     */
    fun hasAgentWrittenSince(moment: Moment): Boolean =
        work.reportedEdits != moment.reportedEdits || context.scenes.ownWrites.isWrittenByOthersSince(moment.generation)

    /**
     * What an agent changed between [from] and [now], or null if that can't be told.
     *
     * @param isAllowedAsSuch Whether what can't be told at both, all the files or what is in a folder that can't be listed,
     *   doesn't count, since the user allowed it at [from].
     */
    suspend fun changesBetween(from: Baselines, now: Moment, scope: Scope, isAllowedAsSuch: Boolean = false): Changes? {
        val edit = (if (scope == Scope.RUN) from.code else from.build).edit
        val buildFrom = from.build.files
        val codeFrom = from.of(scope).files
        val files = now.files
        if (buildFrom == null || codeFrom == null || files == null) {
            return if (isAllowedAsSuch && files == null && codeFrom == null) Changes(covered = emptyList(), uncovered = uncoveredSince(edit)) else null
        }
        return withContext(context.ioDispatcher) {
            val buildFiles = BuildFiles(context.project.rootDirectory)
            val (changedBuild, others) = context.agentChangesBetween(buildFrom, files).partition { it in buildFiles }
            val changedCode = when {
                scope == Scope.BUILD -> emptyList()
                codeFrom === buildFrom -> others
                else -> context.agentChangesBetween(codeFrom, files).filter { it !in buildFiles }
            }
            val unread = buildFrom.unreadChangesUntil(files) + codeFrom.unreadChangesUntil(files) + if (isAllowedAsSuch) emptySet<String>() else files.unknownPaths
            val configurations = buildFrom.runConfigurationChangesUntil(files)
            Changes(changedBuild + configurations + changedCode, uncoveredSince(edit) - configurations.toSet(), unread.distinct().filter { PageNaming.nameOf(it) == null })
        }
    }

    private suspend fun uncoveredSince(edit: Long) = withContext(context.ioDispatcher) { uncoveredEdits.since(edit) }
}
