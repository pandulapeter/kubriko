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
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.beat_choose
import kubriko.creator.generated.resources.custom_event_choose
import org.jetbrains.compose.resources.stringResource

/**
 * Which of the beats of every storyline a condition is about.
 */
@Composable
internal fun BeatChoice(beat: String, scope: BlockScope, onSelected: (String) -> Unit) = NameChoice(beat, Storylines.beatNamesOf(scope.managerTypes), stringResource(Res.string.beat_choose), onSelected = onSelected)

/**
 * Which of the beats of the storyline [scope] is about it goes on with.
 */
@Composable
internal fun OwnBeatChoice(beat: String, scope: BlockScope, onSelected: (String) -> Unit) = NameChoice(beat, scope.ownBeatNames, stringResource(Res.string.beat_choose), onSelected = onSelected)

/**
 * The beats of the storyline this scope is about, in the order they come after one another.
 */
internal val BlockScope.ownBeatNames: List<String> get() = managerTypes.firstOrNull { it.name == typeName }?.let(Storylines::beatNamesOf).orEmpty()

/**
 * Which of the project's custom Events a Block waits for.
 */
@Composable
internal fun AwaitedEventChoice(event: String, scope: BlockScope, onSelected: (String) -> Unit) = NameChoice(event, scope.customEvents.keys.sorted(), stringResource(Res.string.custom_event_choose), onSelected = onSelected)
