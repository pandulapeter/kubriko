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

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.template.KubrikoInstance
import com.pandulapeter.kubrikoCreator.template.OptInChange
import com.pandulapeter.kubrikoCreator.template.OptInProblem
import com.pandulapeter.kubrikoCreator.ui.components.CreatorDialog
import com.pandulapeter.kubrikoCreator.ui.components.MenuButton
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.action_apply_upgrade
import kubriko.creator.generated.resources.action_commit_first
import kubriko.creator.generated.resources.action_not_now
import kubriko.creator.generated.resources.opt_in_by_hand
import kubriko.creator.generated.resources.opt_in_created
import kubriko.creator.generated.resources.opt_in_instance
import kubriko.creator.generated.resources.opt_in_instance_place
import kubriko.creator.generated.resources.opt_in_message
import kubriko.creator.generated.resources.opt_in_reading
import kubriko.creator.generated.resources.opt_in_title
import org.jetbrains.compose.resources.stringResource

/**
 * Shows the exact changes that let the project have types built from Blocks before they are made, what is left to the user, or
 * why it can't be done.
 *
 * @param instances The Kubriko instances the types can join, the first of which is chosen until the user chooses another, or null
 *   while they are looked for.
 * @param changeFor Reads what joining one takes.
 * @param onApply Makes the change that was shown.
 * @param onCommitFirst Commits the project as it is, or null if there is nothing to commit.
 */
@Composable
internal fun ProjectOptInDialog(
    instances: List<KubrikoInstance>?,
    changeFor: suspend (KubrikoInstance) -> OptInChange,
    onApply: (KubrikoInstance, OptInChange.Proposed) -> Unit,
    onCommitFirst: (() -> Unit)?,
    onDismiss: () -> Unit,
) {
    var chosen by remember { mutableStateOf<KubrikoInstance?>(null) }
    val instance = chosen?.takeIf { it in instances.orEmpty() } ?: instances?.firstOrNull()
    // Read again whenever the project's files may have changed the instances, and never shown for another instance.
    val read by produceState<Pair<KubrikoInstance, OptInChange>?>(null, instance, instances) { value = instance?.let { it to changeFor(it) } }
    val change = if (instances?.isEmpty() == true) OptInChange.Refused(OptInProblem.NO_KUBRIKO_INSTANCE) else read?.takeIf { it.first == instance }?.second
    val proposed = change as? OptInChange.Proposed
    CreatorDialog(
        title = stringResource(Res.string.opt_in_title),
        maxWidth = 760.dp,
        onDismiss = onDismiss,
        isTextScrolled = false,
        text = {
            Column(
                modifier = Modifier.heightIn(max = 480.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(stringResource(Res.string.opt_in_message))
                if (instance != null && instances.orEmpty().size > 1) InstanceChoice(instances.orEmpty(), instance, onChosen = { chosen = it })
                when (change) {
                    null -> Text(stringResource(Res.string.opt_in_reading))
                    is OptInChange.Refused -> Text(text = change.problem.text(change.arguments), color = MaterialTheme.colorScheme.error)
                    is OptInChange.Proposed -> ProposedOptIn(change)
                }
            }
        },
        confirmButton = {
            Button(onClick = { if (instance != null && proposed != null) onApply(instance, proposed) }, enabled = proposed != null) { Text(stringResource(Res.string.action_apply_upgrade)) }
        },
        dismissButton = {
            Row {
                if (onCommitFirst != null && proposed != null) TextButton(onClick = onCommitFirst) { Text(stringResource(Res.string.action_commit_first)) }
                TextButton(onClick = onDismiss) { Text(stringResource(Res.string.action_not_now)) }
            }
        },
    )
}

@Composable
private fun InstanceChoice(
    instances: List<KubrikoInstance>,
    chosen: KubrikoInstance,
    onChosen: (KubrikoInstance) -> Unit,
) = Row(
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    Text(stringResource(Res.string.opt_in_instance))
    MenuButton(
        label = chosen.place(),
        options = instances,
        optionText = { it.place() },
        onSelected = onChosen,
        isWrapping = true,
    )
}

/**
 * Where this instance is created: its file and the line.
 */
@Composable
private fun KubrikoInstance.place() = stringResource(Res.string.opt_in_instance_place, path, line)

@Composable
private fun ProposedOptIn(change: OptInChange.Proposed) {
    change.changes.filterNot { it.isNew }.forEach { FileDiff(it) }
    Text(
        text = stringResource(Res.string.opt_in_created, change.changes.filter { it.isNew }.joinToString("\n") { it.path }),
        style = MaterialTheme.typography.bodySmall,
    )
    if (change.byHand.isNotEmpty()) {
        Text(
            text = stringResource(Res.string.opt_in_by_hand),
            color = MaterialTheme.colorScheme.error,
        )
        change.byHand.forEach { (step, path) ->
            Text(
                text = step.text(listOf(path)),
                color = MaterialTheme.colorScheme.error,
            )
        }
    }
}
