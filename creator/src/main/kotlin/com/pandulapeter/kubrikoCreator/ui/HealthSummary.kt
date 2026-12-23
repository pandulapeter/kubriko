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
import com.pandulapeter.kubrikoCreator.context.HealthFinding
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.health_hints_count
import kubriko.creator.generated.resources.health_problems_and_hints
import kubriko.creator.generated.resources.health_problems_count
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/**
 * The findings of one place, its [problems] before its [hints], each in the checks' order.
 */
internal data class HealthSummary(
    val problems: List<HealthFinding>,
    val hints: List<HealthFinding>,
) {
    val isEmpty: Boolean get() = problems.isEmpty() && hints.isEmpty()
}

/**
 * [this] as what a line or a marker counts.
 */
internal fun List<HealthFinding>.summary(): HealthSummary = partition { it.isProblem }.let { (problems, hints) -> HealthSummary(problems, hints) }

/**
 * How many problems and hints there are, those there are any of: `1 problem, 2 hints`.
 */
@Composable
internal fun HealthSummary.countsText(): String {
    val problemsText = pluralStringResource(Res.plurals.health_problems_count, problems.size, problems.size)
    val hintsText = pluralStringResource(Res.plurals.health_hints_count, hints.size, hints.size)
    return when {
        problems.isEmpty() -> hintsText
        hints.isEmpty() -> problemsText
        else -> stringResource(Res.string.health_problems_and_hints, problemsText, hintsText)
    }
}
