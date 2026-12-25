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
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.Storylines
import com.pandulapeter.kubrikoCreator.ui.components.SearchableChoiceButton
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.beat_choose
import kubriko.creator.generated.resources.custom_event_choose
import org.jetbrains.compose.resources.stringResource

/**
 * Which of the beats of every storyline a condition is about.
 */
@Composable
internal fun BeatChoice(beat: String, scope: BlockScope, onSelected: (String) -> Unit) = NameChoice(beat, Storylines.beatNamesOf(scope.managerTypes), stringResource(Res.string.beat_choose), onSelected)

/**
 * Which of the beats of the storyline [scope] is about it goes on with.
 */
@Composable
internal fun OwnBeatChoice(beat: String, scope: BlockScope, onSelected: (String) -> Unit) =
    NameChoice(beat, scope.managerTypes.firstOrNull { it.name == scope.typeName }?.let(Storylines::beatNamesOf).orEmpty(), stringResource(Res.string.beat_choose), onSelected)

/**
 * Which of the project's custom Events a Block waits for.
 */
@Composable
internal fun AwaitedEventChoice(event: String, scope: BlockScope, onSelected: (String) -> Unit) = NameChoice(event, scope.customEvents.keys.sorted(), stringResource(Res.string.custom_event_choose), onSelected)

@Composable
private fun NameChoice(name: String, names: List<String>, chooseLabel: String, onSelected: (String) -> Unit) = SearchableChoiceButton(
    label = if (isMissingChoice(name, names)) missingChoiceLabel(name) else name.ifEmpty { chooseLabel },
    options = names,
    optionText = { it },
    onSelected = onSelected,
    isMissing = isMissingChoice(name, names),
)
