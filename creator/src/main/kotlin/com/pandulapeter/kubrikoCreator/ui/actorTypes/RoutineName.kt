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

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.actors.RoutineNaming
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.foundation.DomainText
import com.pandulapeter.kubrikoCreator.ui.components.NewNameField
import com.pandulapeter.kubrikoCreator.ui.components.WithTooltip
import com.pandulapeter.kubrikoCreator.ui.toFieldError
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.action_rename
import kubriko.creator.generated.resources.ic_edit
import kubriko.creator.generated.resources.routine_name_placeholder
import kubriko.creator.generated.resources.routine_rename
import kubriko.creator.generated.resources.routine_unnamed
import org.jetbrains.compose.resources.painterResource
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
) {
    var isRenaming by remember { mutableStateOf(false) }
    if (isRenaming) {
        Box(
            modifier = Modifier.width(280.dp),
        ) {
            NewNameField(
                placeholder = Res.string.routine_name_placeholder,
                initialName = routine,
                indent = 0.dp,
                confirmLabel = Res.string.action_rename,
                onCancel = { isRenaming = false },
                onCreate = { name ->
                    routineNameError(name, routine, routineNames).also { error ->
                        if (error == null) {
                            isRenaming = false
                            if (name != routine) onRename(name)
                        }
                    }?.toFieldError(listOf(name, typeName))
                },
            )
        }
    } else {
        WithTooltip(stringResource(Res.string.routine_rename)) {
            OutlinedButton(
                modifier = Modifier.heightIn(min = 32.dp),
                contentPadding = PaddingValues(start = 12.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
                onClick = { isRenaming = true },
            ) {
                Text(
                    modifier = Modifier.weight(1f, fill = false),
                    text = routine.ifEmpty { stringResource(Res.string.routine_unnamed) },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Icon(
                    modifier = Modifier.padding(start = 6.dp).size(14.dp),
                    painter = painterResource(Res.drawable.ic_edit),
                    contentDescription = null,
                )
            }
        }
    }
}

/**
 * Why [routine] can't be renamed to [name] among [routineNames], or null if it can.
 */
internal fun routineNameError(name: String, routine: String, routineNames: List<String>): DomainText? = RoutineNaming.validate(name) ?: when {
    name != routine && name in routineNames -> CommandProblem.ROUTINE_NAME_TAKEN
    else -> null
}
