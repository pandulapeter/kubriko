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

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import com.pandulapeter.kubrikoCreator.template.CreationProgress
import com.pandulapeter.kubrikoCreator.ui.components.ProgressScreen
import kotlinx.coroutines.delay
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.creating_project
import kubriko.creator.generated.resources.creating_project_download
import kubriko.creator.generated.resources.waiting_for_previous_project
import org.jetbrains.compose.resources.stringResource
import kotlin.time.TimeMark

/**
 * Shows what creating a project does now ([progress]), and for how long it has been going on since [startedAt].
 */
@Composable
internal fun CreatingProjectScreen(
    directoryName: String,
    progress: CreationProgress?,
    startedAt: TimeMark?,
    isWaitingForPreviousProject: Boolean,
    onCancel: () -> Unit,
) = ProgressScreen(
    text = stringResource(Res.string.creating_project, directoryName),
    onCancel = onCancel,
    detail = if (isWaitingForPreviousProject) stringResource(Res.string.waiting_for_previous_project) else progress?.text(),
    fraction = progress?.fraction,
    elapsedSeconds = startedAt?.let { elapsedSecondsSince(it) },
)

@Composable
private fun CreationProgress.text() = detail.let { file ->
    if (file == null) step.text() else stringResource(Res.string.creating_project_download, step.text(), file)
}

@Composable
private fun elapsedSecondsSince(startedAt: TimeMark): Int {
    val seconds by produceState(startedAt.elapsedNow().inWholeSeconds.toInt(), startedAt) {
        while (true) {
            val elapsed = startedAt.elapsedNow()
            value = elapsed.inWholeSeconds.toInt()
            delay(MILLISECONDS_IN_A_SECOND - elapsed.inWholeMilliseconds % MILLISECONDS_IN_A_SECOND)
        }
    }
    return seconds
}

private const val MILLISECONDS_IN_A_SECOND = 1_000L
