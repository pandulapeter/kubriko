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
import com.pandulapeter.kubrikoCreator.ui.ListShortcut
import com.pandulapeter.kubrikoCreator.ui.components.ContextAction
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.action_paste
import kubriko.creator.generated.resources.ic_paste
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * The menu entry that pastes what was copied, or says why there is nothing to paste there ([problem]).
 */
@Composable
internal fun pasteAction(
    problem: StringResource?,
    label: StringResource = Res.string.action_paste,
    onClick: () -> Unit,
): ContextAction = ListShortcut.PASTE.action(
    icon = Res.drawable.ic_paste,
    label = label,
    description = problem?.let { stringResource(it) },
    isEnabled = problem == null,
    onClick = onClick,
)
