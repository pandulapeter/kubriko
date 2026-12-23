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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.template.GameTarget
import com.pandulapeter.kubrikoCreator.template.NewProjectForm
import com.pandulapeter.kubrikoCreator.template.TargetHost
import com.pandulapeter.kubrikoCreator.template.TemplateProblem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.action_browse
import kubriko.creator.generated.resources.action_cancel
import kubriko.creator.generated.resources.action_create_project
import kubriko.creator.generated.resources.choose_parent_folder
import kubriko.creator.generated.resources.new_project_fewer_options
import kubriko.creator.generated.resources.new_project_folder
import kubriko.creator.generated.resources.new_project_location
import kubriko.creator.generated.resources.new_project_more_options
import kubriko.creator.generated.resources.new_project_name
import kubriko.creator.generated.resources.new_project_package
import kubriko.creator.generated.resources.new_project_package_hint
import kubriko.creator.generated.resources.new_project_title
import kubriko.creator.generated.resources.new_project_version_control
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import java.io.File

/**
 * The form a new project is made from. It scrolls when the window is shorter than it is, starts with the name focused,
 * and is sent by Enter in any of its fields and left by Escape, with every change told to [onFormChange], so that leaving
 * it loses nothing.
 */
@Composable
internal fun NewProjectScreen(
    initialForm: NewProjectForm?,
    error: StringResource?,
    errorArguments: List<String>,
    defaultParentDirectory: File,
    onFormChange: (NewProjectForm) -> Unit,
    onCreate: (NewProjectForm) -> Unit,
    onCancel: () -> Unit,
) {
    var filledIn by remember(initialForm) { mutableStateOf(initialForm ?: NewProjectForm(parentDirectory = defaultParentDirectory)) }
    val form = filledIn.followingDefaultFolder(defaultParentDirectory)
    val change = { changed: NewProjectForm ->
        filledIn = changed
        onFormChange(changed)
    }
    var areMoreOptionsShown by remember(initialForm) { mutableStateOf(form.isPackageNameEdited) }
    val pickerTitle = stringResource(Res.string.choose_parent_folder)
    val fileChoosing = LocalFileChoosing.current
    val create = { if (form.request != null) onCreate(form) }
    val nameFocus = remember { FocusRequester() }
    LaunchedEffect(nameFocus) { nameFocus.requestFocus() }
    Box(
        modifier = Modifier.fillMaxSize().onPreviewKeyEvent { event -> event.isPressOf(Key.Escape).also { if (it) onCancel() } },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier.verticalScroll(rememberScrollState()).padding(24.dp).widthIn(max = 560.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                text = stringResource(Res.string.new_project_title),
                style = MaterialTheme.typography.headlineSmall,
            )
            ProjectStartChoice(form = form, onFormChange = change)
            NewProjectTargets(form = form, canBuild = rememberBuildableTargets(form.parentDirectory), onFormChange = change)
            ValidatedTextField(
                modifier = Modifier.fillMaxWidth().focusRequester(nameFocus),
                label = Res.string.new_project_name,
                value = form.name,
                error = form.nameError,
                onValueChange = { change(form.withName(it)) },
                onSubmit = create,
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ValidatedTextField(
                    modifier = Modifier.weight(1f),
                    label = Res.string.new_project_location,
                    value = form.parentDirectory.path,
                    error = null,
                    onValueChange = { change(form.withLocation(File(it))) },
                    onSubmit = create,
                )
                OutlinedButton(
                    onClick = { fileChoosing.folder(pickerTitle, form.parentDirectory)?.let { change(form.withLocation(it)) } },
                ) {
                    Text(stringResource(Res.string.action_browse))
                }
            }
            VersionControlChoice(isOn = form.isUnderVersionControl, onChange = { change(form.copy(isUnderVersionControl = it)) })
            TextButton(
                onClick = { areMoreOptionsShown = !areMoreOptionsShown },
            ) {
                Text(stringResource(if (areMoreOptionsShown) Res.string.new_project_fewer_options else Res.string.new_project_more_options))
            }
            if (areMoreOptionsShown || form.packageNameError != null) {
                ValidatedTextField(
                    label = Res.string.new_project_package,
                    value = form.packageName,
                    error = form.packageNameError,
                    onValueChange = { change(form.withPackageName(it)) },
                    onSubmit = create,
                )
                Text(
                    text = stringResource(Res.string.new_project_package_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            form.request?.let { formRequest ->
                Text(
                    text = stringResource(Res.string.new_project_folder, formRequest.directory.path),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            if (error != null) {
                Text(
                    text = stringResource(error, *errorArguments.toTypedArray()),
                    color = MaterialTheme.colorScheme.error,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End),
            ) {
                TextButton(onClick = onCancel) {
                    Text(stringResource(Res.string.action_cancel))
                }
                Button(
                    enabled = form.request != null,
                    onClick = create,
                ) {
                    Text(stringResource(Res.string.action_create_project))
                }
            }
        }
    }
}

@Composable
private fun VersionControlChoice(isOn: Boolean, onChange: (Boolean) -> Unit) = Row(
    modifier = Modifier.toggleable(value = isOn, role = Role.Checkbox, onValueChange = onChange),
    horizontalArrangement = Arrangement.spacedBy(4.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    Checkbox(
        checked = isOn,
        onCheckedChange = null,
    )
    Text(
        text = stringResource(Res.string.new_project_version_control),
        style = MaterialTheme.typography.bodyMedium,
    )
}

private fun KeyEvent.isPressOf(key: Key) = type == KeyEventType.KeyDown && this.key == key

@Composable
private fun ValidatedTextField(
    label: StringResource,
    value: String,
    error: TemplateProblem?,
    onValueChange: (String) -> Unit,
    onSubmit: () -> Unit,
    modifier: Modifier = Modifier.fillMaxWidth(),
) = OutlinedTextField(
    modifier = modifier.onPreviewKeyEvent { event -> (event.isPressOf(Key.Enter) || event.isPressOf(Key.NumPadEnter)).also { if (it) onSubmit() } },
    value = value,
    onValueChange = onValueChange,
    label = { Text(stringResource(label)) },
    isError = error != null,
    supportingText = error?.let { { Text(it.text()) } },
    singleLine = true,
)

/**
 * Which targets this computer can build a new project in [parentDirectory] for, read off the main thread; none but the
 * desktop and the web until that is known.
 */
@Composable
private fun rememberBuildableTargets(parentDirectory: File): (GameTarget) -> Boolean {
    val buildable = produceState(setOf(GameTarget.DESKTOP, GameTarget.WEB), parentDirectory) {
        value = withContext(Dispatchers.IO) {
            setOfNotNull(
                GameTarget.DESKTOP,
                GameTarget.WEB,
                GameTarget.ANDROID.takeIf { TargetHost.System.androidSdk(parentDirectory) != null },
                GameTarget.IOS.takeIf { TargetHost.System.canBuildIos },
            )
        }
    }.value
    return { it in buildable }
}
