/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.project.SetProjectSettings
import com.pandulapeter.kubrikoCreator.foundation.FieldEdits
import com.pandulapeter.kubrikoCreator.gradle.EntryPoint
import com.pandulapeter.kubrikoCreator.project.GameIdentity
import com.pandulapeter.kubrikoCreator.project.ProjectSettingsSnapshot
import com.pandulapeter.kubrikoCreator.template.GameTarget
import com.pandulapeter.kubrikoCreator.template.TargetState
import com.pandulapeter.kubrikoCreator.ui.components.CompactTextField
import com.pandulapeter.kubrikoCreator.ui.components.DialogPage
import com.pandulapeter.kubrikoCreator.ui.components.MasterDetailDialog
import com.pandulapeter.kubrikoCreator.ui.components.followingFocus
import com.pandulapeter.kubrikoCreator.ui.components.rememberFieldDraft
import com.pandulapeter.kubrikoCreator.ui.text
import com.pandulapeter.kubrikoCreator.workspace.EntryPoints
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.action_review_upgrade
import kubriko.creator.generated.resources.ic_block
import kubriko.creator.generated.resources.ic_code
import kubriko.creator.generated.resources.ic_desktop
import kubriko.creator.generated.resources.ic_edit
import kubriko.creator.generated.resources.ic_module
import kubriko.creator.generated.resources.ic_page
import kubriko.creator.generated.resources.ic_play
import kubriko.creator.generated.resources.project_settings_creator_description
import kubriko.creator.generated.resources.project_settings_entry_points_description
import kubriko.creator.generated.resources.project_settings_game_description
import kubriko.creator.generated.resources.project_settings_identity_description
import kubriko.creator.generated.resources.project_settings_libraries_description
import kubriko.creator.generated.resources.project_settings_screenplay_description
import kubriko.creator.generated.resources.project_settings_screenplay_reminders
import kubriko.creator.generated.resources.project_settings_screenplay_reminders_description
import kubriko.creator.generated.resources.project_settings_section_creator
import kubriko.creator.generated.resources.project_settings_section_entry_points
import kubriko.creator.generated.resources.project_settings_section_game
import kubriko.creator.generated.resources.project_settings_section_identity
import kubriko.creator.generated.resources.project_settings_section_libraries
import kubriko.creator.generated.resources.project_settings_section_screenplay
import kubriko.creator.generated.resources.project_settings_section_targets
import kubriko.creator.generated.resources.project_settings_targets_description
import kubriko.creator.generated.resources.project_settings_title
import kubriko.creator.generated.resources.project_settings_unreadable
import org.jetbrains.compose.resources.stringResource

/**
 * Project settings: the game's, kept in the project where its build reads them.
 *
 * @param settings The project's settings, or null while they are being read, or if they couldn't be ([failure]).
 * @param failure Why the settings couldn't be read, if they couldn't.
 * @param targets The platforms the game is built for, or null if they can't be changed here.
 * @param entryPoints What the project can start, or null until its build has named it.
 * @param onDefaultEntryPointChosen Makes an entry point the one of its kind everyone plays.
 * @param onEntryPointRoleChosen Says whether an entry point is a tool.
 * @param onToggleTarget Asks to turn a target on or off, which is shown before it is made.
 * @param onReviewUpgrade Opens the template upgrade that makes the build read the settings, if there is one.
 * @param onReviewOptIn Shows what letting the project have types built from Blocks takes, or null if it can have them already.
 * @param initialPage The page it opens on, or null for the first one.
 * @param onScreenplayRemindersChange Turns the screenplay's reminders on or off.
 */
@Composable
internal fun ProjectSettingsDialog(
    settings: ProjectSettingsSnapshot?,
    failure: Throwable? = null,
    targets: List<TargetState>? = null,
    onChange: (SetProjectSettings.Input) -> Unit,
    onToggleTarget: (GameTarget, Boolean) -> Unit = { _, _ -> },
    onReviewUpgrade: (() -> Unit)?,
    onDismiss: () -> Unit,
    initialPage: ProjectSettingsPage? = null,
    onScreenplayRemindersChange: (Boolean) -> Unit = {},
    onReviewOptIn: (() -> Unit)? = null,
    entryPoints: EntryPoints? = null,
    onDefaultEntryPointChosen: (EntryPoint) -> Unit = {},
    onEntryPointRoleChosen: (EntryPoint, Boolean) -> Unit = { _, _ -> },
) = MasterDetailDialog(
    title = stringResource(Res.string.project_settings_title),
    onDismiss = onDismiss,
    initialPageKey = initialPage?.key,
    pages = when {
        failure != null -> listOf(
            DialogPage(
                key = ProjectSettingsPage.IDENTITY.key,
                icon = Res.drawable.ic_edit,
                title = stringResource(Res.string.project_settings_section_identity),
            ) {
                Text(
                    text = stringResource(Res.string.project_settings_unreadable, failure.message ?: failure.toString()),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                )
            },
        )
        settings != null -> listOfNotNull(onReviewOptIn?.let { creatorPage(it) }) + projectSettingsPages(settings, targets, onChange, onToggleTarget, onReviewUpgrade) +
            listOfNotNull(entryPoints?.takeIf { it.available.isNotEmpty() }?.let { entryPointsPage(it, onDefaultEntryPointChosen, onEntryPointRoleChosen) }) + screenplayPage(settings, onScreenplayRemindersChange)
        else -> emptyList()
    },
)

/**
 * What Kubriko Creator can do with a project that has no types built from Blocks yet, and how it gets them.
 */
@Composable
private fun creatorPage(onReviewOptIn: () -> Unit) = DialogPage(
    key = ProjectSettingsPage.CREATOR.key,
    icon = Res.drawable.ic_block,
    title = stringResource(Res.string.project_settings_section_creator),
    description = stringResource(Res.string.project_settings_creator_description),
) {
    CreatorLevelsPage(onReviewOptIn = onReviewOptIn)
}

@Composable
private fun entryPointsPage(
    entryPoints: EntryPoints,
    onDefaultChosen: (EntryPoint) -> Unit,
    onRoleChosen: (EntryPoint, Boolean) -> Unit,
) = DialogPage(
    key = ProjectSettingsPage.ENTRY_POINTS.key,
    icon = Res.drawable.ic_module,
    title = stringResource(Res.string.project_settings_section_entry_points),
    description = stringResource(Res.string.project_settings_entry_points_description),
) {
    EntryPointsPage(
        entryPoints = entryPoints,
        onDefaultChosen = onDefaultChosen,
        onRoleChosen = onRoleChosen,
    )
}

@Composable
private fun projectSettingsPages(
    settings: ProjectSettingsSnapshot,
    targets: List<TargetState>?,
    onChange: (SetProjectSettings.Input) -> Unit,
    onToggleTarget: (GameTarget, Boolean) -> Unit,
    onReviewUpgrade: (() -> Unit)?,
) = listOfNotNull(
    DialogPage(
        key = ProjectSettingsPage.IDENTITY.key,
        icon = Res.drawable.ic_edit,
        title = stringResource(Res.string.project_settings_section_identity),
        description = stringResource(Res.string.project_settings_identity_description),
    ) {
        when (val identity = settings.identity) {
            null -> UnavailableNotice(CommandProblem.PROJECT_SETTINGS_UNAVAILABLE, onReviewUpgrade)
            else -> IdentityFields(identity = identity, onChange = onChange)
        }
    },
    DialogPage(
        key = ProjectSettingsPage.GAME.key,
        icon = Res.drawable.ic_play,
        title = stringResource(Res.string.project_settings_section_game),
        description = stringResource(Res.string.project_settings_game_description),
    ) {
        when (val game = settings.game) {
            null -> UnavailableNotice(
                problem = if (settings.identity == null) CommandProblem.PROJECT_SETTINGS_UNAVAILABLE else CommandProblem.GAME_SETTINGS_UNAVAILABLE,
                onReviewUpgrade = onReviewUpgrade,
            )
            else -> GameSettingsPage(reading = game, scenes = settings.scenes, onChange = onChange)
        }
    },
    targets?.let {
        DialogPage(
            key = ProjectSettingsPage.TARGETS.key,
            icon = Res.drawable.ic_desktop,
            title = stringResource(Res.string.project_settings_section_targets),
            description = stringResource(Res.string.project_settings_targets_description),
        ) {
            TargetsPage(targets = it, onToggle = onToggleTarget)
        }
    },
    DialogPage(
        key = ProjectSettingsPage.LIBRARIES.key,
        icon = Res.drawable.ic_code,
        title = stringResource(Res.string.project_settings_section_libraries),
        description = stringResource(Res.string.project_settings_libraries_description),
    ) {
        LibrariesPage(libraries = settings.libraries)
    },
)

@Composable
private fun IdentityFields(
    identity: GameIdentity,
    onChange: (SetProjectSettings.Input) -> Unit,
) = Column(
    verticalArrangement = Arrangement.spacedBy(12.dp),
) {
    IdentityField.entries.forEach { field ->
        IdentityTextField(
            field = field,
            identity = identity,
            onChange = onChange,
        )
    }
}

@Composable
private fun IdentityTextField(
    field: IdentityField,
    identity: GameIdentity,
    onChange: (SetProjectSettings.Input) -> Unit,
) = Column(
    verticalArrangement = Arrangement.spacedBy(2.dp),
) {
    val value = field.valueOf(identity)
    val draft = rememberFieldDraft(value, format = { it.orEmpty() }, shows = { text, shown -> text == shown })
    val text = draft.text
    val change = field.changeOf(text)
    val isChanged = text != value
    CompactTextField(
        modifier = Modifier.fillMaxWidth().followingFocus(draft),
        value = text,
        onValueChange = { typed ->
            val line = typed.replace('\n', ' ')
            val valid = field.changeOf(line) as? IdentityFieldChange.Valid
            draft.change(line, line.takeIf { valid != null }) { if (line != value || FieldEdits.isAskingBehindOthers) valid?.let { onChange(it.input) } }
        },
        label = stringResource(field.label),
        isError = isChanged && change is IdentityFieldChange.Invalid,
    )
    if (isChanged && change is IdentityFieldChange.Invalid) {
        Text(
            text = change.reason.text(change.arguments),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
        )
    }
}

/**
 * Says that the build doesn't read some of the settings yet ([problem]), offering the template upgrade if there is one.
 */
@Composable
private fun UnavailableNotice(
    problem: CommandProblem,
    onReviewUpgrade: (() -> Unit)?,
) = Column(
    verticalArrangement = Arrangement.spacedBy(8.dp),
) {
    Text(
        text = problem.text(),
        style = MaterialTheme.typography.bodyMedium,
    )
    if (onReviewUpgrade != null) {
        OutlinedButton(onClick = onReviewUpgrade) {
            Text(stringResource(Res.string.action_review_upgrade))
        }
    }
}

@Composable
private fun screenplayPage(
    settings: ProjectSettingsSnapshot,
    onRemindersChange: (Boolean) -> Unit,
) = DialogPage(
    key = ProjectSettingsPage.SCREENPLAY.key,
    icon = Res.drawable.ic_page,
    title = stringResource(Res.string.project_settings_section_screenplay),
    description = stringResource(Res.string.project_settings_screenplay_description),
) {
    SettingsSwitch(
        label = stringResource(Res.string.project_settings_screenplay_reminders),
        description = stringResource(Res.string.project_settings_screenplay_reminders_description),
        checked = settings.screenplay.areRemindersShown,
        onCheckedChange = onRemindersChange,
    )
}
