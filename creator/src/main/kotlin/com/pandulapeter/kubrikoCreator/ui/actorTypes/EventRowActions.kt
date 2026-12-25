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
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.ui.ListShortcut
import com.pandulapeter.kubrikoCreator.ui.LocalUsageFinder
import com.pandulapeter.kubrikoCreator.ui.components.ContextAction
import com.pandulapeter.kubrikoCreator.ui.renameAction
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.action_find_usages
import kubriko.creator.generated.resources.action_paste_after
import kubriko.creator.generated.resources.ic_close
import kubriko.creator.generated.resources.ic_copy
import kubriko.creator.generated.resources.ic_duplicate
import kubriko.creator.generated.resources.ic_move_down
import kubriko.creator.generated.resources.ic_move_up
import kubriko.creator.generated.resources.ic_search
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * What the menu of [event], the one at [index] of [count], offers to do ([onChosen]). One the project knows by its name, a
 * conversation or a beat, can be renamed ([onRename]) and its usages found there too.
 *
 * @param isOrdered Whether the Events can be moved.
 */
@Composable
internal fun eventRowActions(
    event: EventDefinition,
    index: Int,
    count: Int,
    isOrdered: Boolean,
    pasteProblem: StringResource?,
    onRename: () -> Unit,
    onChosen: (ListShortcut) -> Unit,
): List<ContextAction> = listOfNotNull(
    event.storySubject?.let { renameAction(onRename) },
    event.storySubject?.let { subject -> LocalUsageFinder.current?.let { find -> ContextAction(stringResource(Res.string.action_find_usages), Res.drawable.ic_search) { find(subject) } } },
    ListShortcut.COPY.action(Res.drawable.ic_copy) { onChosen(ListShortcut.COPY) },
    pasteAction(pasteProblem, label = Res.string.action_paste_after) { onChosen(ListShortcut.PASTE) },
    ListShortcut.DUPLICATE.action(Res.drawable.ic_duplicate) { onChosen(ListShortcut.DUPLICATE) },
    if (isOrdered) ListShortcut.MOVE_UP.action(Res.drawable.ic_move_up, isEnabled = index > 0, isSeparated = true) { onChosen(ListShortcut.MOVE_UP) } else null,
    if (isOrdered) ListShortcut.MOVE_DOWN.action(Res.drawable.ic_move_down, isEnabled = index < count - 1) { onChosen(ListShortcut.MOVE_DOWN) } else null,
    ListShortcut.REMOVE.action(Res.drawable.ic_close, label = event.type.removeLabel, isDestructive = true, isSeparated = true) { onChosen(ListShortcut.REMOVE) },
)
