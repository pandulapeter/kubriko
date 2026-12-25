/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.texts

import com.pandulapeter.kubrikoCreator.commands.myBlocks.MyBlockProblem
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.error_my_block_already_here
import kubriko.creator.generated.resources.error_my_block_busy
import kubriko.creator.generated.resources.error_my_block_called
import kubriko.creator.generated.resources.error_my_block_called_differently
import kubriko.creator.generated.resources.error_my_block_called_in_kotlin
import kubriko.creator.generated.resources.error_my_block_called_is_older
import kubriko.creator.generated.resources.error_my_block_called_missing
import kubriko.creator.generated.resources.error_my_block_changed_here
import kubriko.creator.generated.resources.error_my_block_changed_meanwhile
import kubriko.creator.generated.resources.error_my_block_differs
import kubriko.creator.generated.resources.error_my_block_name_differs_only_in_case
import kubriko.creator.generated.resources.error_my_block_names_project
import kubriko.creator.generated.resources.error_my_block_newer
import kubriko.creator.generated.resources.error_my_block_not_a_copy
import kubriko.creator.generated.resources.error_my_block_not_shared
import kubriko.creator.generated.resources.error_my_block_not_written
import kubriko.creator.generated.resources.error_my_block_older_here
import kubriko.creator.generated.resources.error_my_block_takes_time_now
import kubriko.creator.generated.resources.error_my_block_unknown
import kubriko.creator.generated.resources.error_my_block_unknown_similar
import kubriko.creator.generated.resources.error_my_block_unreadable
import org.jetbrains.compose.resources.StringResource

/**
 * The string the user is shown for this [MyBlockProblem].
 */
internal fun MyBlockProblem.toResource(): StringResource = when (this) {
    MyBlockProblem.NAMES_PROJECT -> Res.string.error_my_block_names_project
    MyBlockProblem.NOT_SHARED -> Res.string.error_my_block_not_shared
    MyBlockProblem.DIFFERS -> Res.string.error_my_block_differs
    MyBlockProblem.NAME_DIFFERS_ONLY_IN_CASE -> Res.string.error_my_block_name_differs_only_in_case
    MyBlockProblem.CALLED_DIFFERENTLY -> Res.string.error_my_block_called_differently
    MyBlockProblem.TAKES_TIME_NOW -> Res.string.error_my_block_takes_time_now
    MyBlockProblem.CALLED_IS_OLDER -> Res.string.error_my_block_called_is_older
    MyBlockProblem.OLDER_HERE -> Res.string.error_my_block_older_here
    MyBlockProblem.UNREADABLE -> Res.string.error_my_block_unreadable
    MyBlockProblem.NEWER -> Res.string.error_my_block_newer
    MyBlockProblem.UNKNOWN -> Res.string.error_my_block_unknown
    MyBlockProblem.UNKNOWN_SIMILAR -> Res.string.error_my_block_unknown_similar
    MyBlockProblem.CALLED_MISSING -> Res.string.error_my_block_called_missing
    MyBlockProblem.CALLED -> Res.string.error_my_block_called
    MyBlockProblem.ALREADY_HERE -> Res.string.error_my_block_already_here
    MyBlockProblem.NOT_A_COPY -> Res.string.error_my_block_not_a_copy
    MyBlockProblem.CHANGED_MEANWHILE -> Res.string.error_my_block_changed_meanwhile
    MyBlockProblem.CHANGED_HERE -> Res.string.error_my_block_changed_here
    MyBlockProblem.CALLED_IN_KOTLIN -> Res.string.error_my_block_called_in_kotlin
    MyBlockProblem.BUSY -> Res.string.error_my_block_busy
    MyBlockProblem.NOT_WRITTEN -> Res.string.error_my_block_not_written
}
