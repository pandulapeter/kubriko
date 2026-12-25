/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.story

import androidx.compose.runtime.Composable
import com.pandulapeter.kubrikoCreator.context.RelationSubject
import com.pandulapeter.kubrikoCreator.ui.ListShortcut
import com.pandulapeter.kubrikoCreator.ui.LocalBeatPlaying
import com.pandulapeter.kubrikoCreator.ui.LocalUsageFinder
import com.pandulapeter.kubrikoCreator.ui.components.ContextAction
import com.pandulapeter.kubrikoCreator.ui.renameAction
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.action_delete_manager_type
import kubriko.creator.generated.resources.action_find_usages
import kubriko.creator.generated.resources.action_new_beat
import kubriko.creator.generated.resources.action_new_beat_after
import kubriko.creator.generated.resources.action_open_beat
import kubriko.creator.generated.resources.action_open_manager_type
import kubriko.creator.generated.resources.action_play_from_this_beat
import kubriko.creator.generated.resources.action_remove_beat
import kubriko.creator.generated.resources.ic_add
import kubriko.creator.generated.resources.ic_delete
import kubriko.creator.generated.resources.ic_move_down
import kubriko.creator.generated.resources.ic_move_up
import kubriko.creator.generated.resources.ic_open_in_new
import kubriko.creator.generated.resources.ic_play
import kubriko.creator.generated.resources.ic_search
import org.jetbrains.compose.resources.stringResource

/**
 * What the menu of [row] offers.
 *
 * @param onChosen Does what a key pressed in the row does too.
 */
@Composable
internal fun storyRowActions(
    row: StoryRow,
    onOpen: () -> Unit,
    onNewBeat: () -> Unit,
    onRename: () -> Unit,
    onChosen: (ListShortcut) -> Unit,
): List<ContextAction> {
    val usageFinder = LocalUsageFinder.current
    val beatPlaying = LocalBeatPlaying.current
    val beat = row.beat
    val index = row.beatIndex
    return if (beat == null || index == null) {
        listOfNotNull(
            ContextAction(stringResource(Res.string.action_open_manager_type), Res.drawable.ic_open_in_new, onClick = onOpen),
            ContextAction(stringResource(Res.string.action_new_beat), Res.drawable.ic_add, onClick = onNewBeat),
            usageFinder?.let { find -> ContextAction(stringResource(Res.string.action_find_usages), Res.drawable.ic_search) { find(RelationSubject.Type(row.storyline.name)) } },
            renameAction(onRename),
            ListShortcut.REMOVE.action(Res.drawable.ic_delete, Res.string.action_delete_manager_type, isDestructive = true) { onChosen(ListShortcut.REMOVE) },
        )
    } else {
        listOfNotNull(
            ContextAction(stringResource(Res.string.action_open_beat), Res.drawable.ic_open_in_new, onClick = onOpen),
            beatPlaying?.let { play -> ContextAction(stringResource(Res.string.action_play_from_this_beat), Res.drawable.ic_play) { play(beat.name) } },
            usageFinder?.let { find -> ContextAction(stringResource(Res.string.action_find_usages), Res.drawable.ic_search) { find(RelationSubject.Beat(beat.name)) } },
            renameAction(onRename),
            ContextAction(stringResource(Res.string.action_new_beat_after), Res.drawable.ic_add, isSeparated = true, onClick = onNewBeat),
            ListShortcut.MOVE_UP.action(Res.drawable.ic_move_up, isEnabled = index > 0) { onChosen(ListShortcut.MOVE_UP) },
            ListShortcut.MOVE_DOWN.action(Res.drawable.ic_move_down, isEnabled = index < row.storyline.beats.lastIndex) { onChosen(ListShortcut.MOVE_DOWN) },
            ListShortcut.REMOVE.action(Res.drawable.ic_delete, Res.string.action_remove_beat, isDestructive = true, isSeparated = true) { onChosen(ListShortcut.REMOVE) },
        )
    }
}
