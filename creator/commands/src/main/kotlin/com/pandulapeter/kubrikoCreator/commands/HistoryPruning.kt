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

import com.pandulapeter.kubrikoCreator.scenes.SceneDescriptions

/**
 * [steps] without the newest, which is dropped, and without the older ones that change what it or another step dropped
 * with it changes: what they remember of it is from before the dropped step changed it, so it would only make them
 * pass for changed outside Kubriko Creator, one Undo at a time.
 */
internal fun withoutNewestAndItsTargets(steps: List<HistoryEntry>): List<HistoryEntry> =
    steps.dropLast(1).withoutStepsTouching(HashSet(steps.last().contentHashes.keys)) { it.contentHashes.keys }

/**
 * [this] history without the steps that touch what the files at [paths] (from the project's root) hold, since those
 * files were rewritten without them, and, as [withoutNewestAndItsTargets] does, without the steps touching what a dropped
 * one touches. Steps name what they touch with Event and Block indexes or Actor IDs, so they are matched by the type,
 * Scene, page, or file alone; one touching what every other file follows ([CommandTarget.Project]) may have written any of
 * them, so it is dropped too. The Scenes' descriptions share a file, so rewriting it only counts for those that aren't what
 * the newest step touching them left.
 */
internal suspend fun CommandHistory.withoutStepsTouchingPaths(context: CommandContext, paths: Set<String>): CommandHistory {
    val rewritten = paths.mapTo(HashSet()) { context.targetOfPath(it).withoutDetails() }
    fun touched(step: HistoryEntry) = step.touched(context)
    suspend fun rewrittenIn(steps: List<HistoryEntry>) = HashSet(rewritten).apply { if (SceneDescriptions.FILE in paths) addAll(steps.descriptionsChanged(context)) }
    return CommandHistory(undoable.withoutStepsTouching(rewrittenIn(undoable), ::touched), redoable.withoutStepsTouching(rewrittenIn(redoable), ::touched))
}

/**
 * Whether the step touches what one of the files at [paths] holds, or what every other file follows.
 */
internal fun HistoryEntry.touchesAnyOf(context: CommandContext, paths: Set<String>): Boolean =
    touched(context).any { it == CommandTarget.Project || context.isInAnyOf(it, paths) }

private fun HistoryEntry.touched(context: CommandContext): Set<CommandTarget> =
    (contentHashes.keys + revert.targets(context) + reapply.targets(context)).mapTo(HashSet()) { it.withoutDetails() }

/**
 * The Scene descriptions that aren't what the newest of these steps, newest last, to touch them left.
 */
private suspend fun List<HistoryEntry>.descriptionsChanged(context: CommandContext): Set<CommandTarget> {
    val left = HashMap<CommandTarget, Int>()
    forEach { step -> left += step.contentHashes.filterKeys { it is CommandTarget.SceneDescription } }
    val now = context.contentHashesOf(left.keys)
    return left.keys.filterTo(HashSet()) { target -> now[target].let { it != null && it != left[target] } }
}

/**
 * These steps, newest last, without those touching any of [targets], walking from the newest, each dropped one adding
 * what it touches to [targets].
 */
private fun List<HistoryEntry>.withoutStepsTouching(targets: MutableSet<CommandTarget>, touched: (HistoryEntry) -> Set<CommandTarget>): List<HistoryEntry> {
    val kept = ArrayList<HistoryEntry>(size)
    for (index in lastIndex downTo 0) {
        val step = this[index]
        val stepTargets = touched(step)
        if (CommandTarget.Project in stepTargets || stepTargets.any(targets::contains)) targets += stepTargets else kept += step
    }
    return kept.asReversed()
}

/**
 * [this] without the Event, Block, or Actors it names within its type or Scene, and a document as the file it is.
 */
internal fun CommandTarget.withoutDetails(): CommandTarget = when (this) {
    is CommandTarget.BlockType -> CommandTarget.BlockType(name)
    is CommandTarget.Scene -> CommandTarget.Scene(name)
    is CommandTarget.Document -> CommandTarget.File(path)
    is CommandTarget.SceneDescription, is CommandTarget.Page, is CommandTarget.File, is CommandTarget.CustomEvent, is CommandTarget.CastMember, CommandTarget.VersionControl, CommandTarget.Game, CommandTarget.Project -> this
}
