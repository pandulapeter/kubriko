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
import com.pandulapeter.kubrikoCreator.actors.RoutineNaming
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.foundation.DomainText
import com.pandulapeter.kubrikoCreator.ui.toFieldError
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.routine_name_placeholder
import kubriko.creator.generated.resources.routine_rename
import kubriko.creator.generated.resources.routine_unnamed
import org.jetbrains.compose.resources.stringResource

/**
 * The name of a routine Event, which a click renames wherever it is named, among [routineNames] (the routines of the
 * family of [typeName]); one that isn't a name ("" for none) is given one.
 */
@Composable
internal fun RoutineName(
    routine: String,
    routineNames: List<String>,
    typeName: String,
    onRename: (String) -> Unit,
) = RenamableName(
    name = routine,
    placeholder = Res.string.routine_name_placeholder,
    renameLabel = Res.string.routine_rename,
    onRename = { name -> routineNameError(name, routine, routineNames).also { if (it == null) onRename(name) }?.toFieldError(listOf(name, typeName)) },
    shownName = routine.ifEmpty { stringResource(Res.string.routine_unnamed) },
)

/**
 * Why [routine] can't be renamed to [name] among [routineNames], or null if it can.
 */
internal fun routineNameError(name: String, routine: String, routineNames: List<String>): DomainText? = RoutineNaming.validate(name) ?: when {
    name != routine && name in routineNames -> CommandProblem.ROUTINE_NAME_TAKEN
    else -> null
}
