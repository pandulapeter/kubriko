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
import com.pandulapeter.kubrikoCreator.sceneRuntime.SceneProblem
import com.pandulapeter.kubrikoCreator.ui.components.LocalIsAiEnabled
import com.pandulapeter.kubrikoCreator.ui.components.LocalSystemOpening
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.action_ask_to_set_up_scenes
import kubriko.creator.generated.resources.action_how_to_set_up_scenes
import kubriko.creator.generated.resources.assistant_prompt_entry_point
import org.jetbrains.compose.resources.stringResource

/**
 * What can be done about [problem] besides trying again: a game that isn't set up for the Scene editor can be set up by
 * the assistant, while it takes prompts, or by hand, as the documentation tells.
 */
@Composable
internal fun sceneProblemActions(problem: SceneProblem): List<NoticeAction> {
    if (problem != SceneProblem.ENTRY_POINT_MISSING) return emptyList()
    val writer = LocalDescriptionWriter.current?.takeIf { LocalIsAiEnabled.current }
    val systemOpening = LocalSystemOpening.current
    val prompt = stringResource(Res.string.assistant_prompt_entry_point)
    return listOfNotNull(
        writer?.let {
            NoticeAction(label = stringResource(Res.string.action_ask_to_set_up_scenes), isPrimary = true, isEnabled = !it.isBusy) { it.write(prompt) }
        },
        NoticeAction(label = stringResource(Res.string.action_how_to_set_up_scenes), isPrimary = writer == null) { systemOpening.openAddress(ENTRY_POINT_GUIDE_URL) },
    )
}

private const val ENTRY_POINT_GUIDE_URL = "https://github.com/pandulapeter/kubriko/blob/main/tools/creator-api/README.md"
