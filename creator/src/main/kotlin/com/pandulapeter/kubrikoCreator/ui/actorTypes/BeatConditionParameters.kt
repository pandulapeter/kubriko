/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.actorTypes

import androidx.compose.runtime.Composable
import com.pandulapeter.kubrikoCreator.actors.BeatCheck
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.ConditionDefinition
import com.pandulapeter.kubrikoCreator.ui.components.MenuButton
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.beat_check_at
import kubriko.creator.generated.resources.beat_check_finished
import kubriko.creator.generated.resources.beat_check_not_at
import kubriko.creator.generated.resources.beat_check_not_finished
import kubriko.creator.generated.resources.beat_check_not_reached
import kubriko.creator.generated.resources.beat_check_reached
import org.jetbrains.compose.resources.stringResource

/**
 * The parts of a condition about where a storyline is: which beat, and what is checked of it.
 */
@Composable
internal fun BeatConditionParameters(
    condition: ConditionDefinition.Beat,
    scope: BlockScope,
    onConditionChange: (ConditionDefinition) -> Unit,
) {
    MenuButton(
        label = stringResource(condition.check.title(condition.isSo)),
        options = BeatCheck.entries.flatMap { listOf(it to true, it to false) },
        optionText = { (check, isSo) -> stringResource(check.title(isSo)) },
        onSelected = { (check, isSo) -> onConditionChange(condition.copy(check = check, isSo = isSo)) },
    )
    BeatChoice(condition.beat, scope) { onConditionChange(condition.copy(beat = it)) }
}

private fun BeatCheck.title(isSo: Boolean) = when (this) {
    BeatCheck.AT -> if (isSo) Res.string.beat_check_at else Res.string.beat_check_not_at
    BeatCheck.REACHED -> if (isSo) Res.string.beat_check_reached else Res.string.beat_check_not_reached
    BeatCheck.FINISHED -> if (isSo) Res.string.beat_check_finished else Res.string.beat_check_not_finished
}
