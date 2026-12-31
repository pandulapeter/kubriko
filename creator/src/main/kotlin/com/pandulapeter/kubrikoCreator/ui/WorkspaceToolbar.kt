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

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.commands.CommandHistory
import com.pandulapeter.kubrikoCreator.commands.PlayTarget
import com.pandulapeter.kubrikoCreator.commands.PlayTargets
import com.pandulapeter.kubrikoCreator.git.GitState
import com.pandulapeter.kubrikoCreator.gradle.EntryPoint
import com.pandulapeter.kubrikoCreator.ui.components.IconActionButton
import com.pandulapeter.kubrikoCreator.ui.components.LocalIsAiEnabled
import com.pandulapeter.kubrikoCreator.ui.components.MenuIconButton
import com.pandulapeter.kubrikoCreator.ui.components.Spinner
import com.pandulapeter.kubrikoCreator.ui.components.WithTooltip
import com.pandulapeter.kubrikoCreator.ui.theme.CreatorMotion
import com.pandulapeter.kubrikoCreator.workspace.EntryPoints
import com.pandulapeter.kubrikoCreator.workspace.SessionState
import com.pandulapeter.kubrikoCreator.workspace.playTarget
import kotlinx.coroutines.flow.StateFlow
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.action_hide_states
import kubriko.creator.generated.resources.action_open_creator_settings
import kubriko.creator.generated.resources.action_open_project_settings
import kubriko.creator.generated.resources.action_open_settings
import kubriko.creator.generated.resources.action_play
import kubriko.creator.generated.resources.action_redo
import kubriko.creator.generated.resources.action_redo_named
import kubriko.creator.generated.resources.action_show_states
import kubriko.creator.generated.resources.action_stop
import kubriko.creator.generated.resources.action_toggle_ai
import kubriko.creator.generated.resources.action_toggle_search
import kubriko.creator.generated.resources.action_toggle_version_control
import kubriko.creator.generated.resources.action_undo
import kubriko.creator.generated.resources.action_undo_named
import kubriko.creator.generated.resources.assistant_attention_needs_answer
import kubriko.creator.generated.resources.assistant_attention_working
import kubriko.creator.generated.resources.ic_ai
import kubriko.creator.generated.resources.ic_branch
import kubriko.creator.generated.resources.ic_play
import kubriko.creator.generated.resources.ic_redo
import kubriko.creator.generated.resources.ic_search
import kubriko.creator.generated.resources.ic_settings
import kubriko.creator.generated.resources.ic_stop
import kubriko.creator.generated.resources.ic_toggle
import kubriko.creator.generated.resources.ic_undo
import kubriko.creator.generated.resources.version_control_on_branch
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun WorkspaceToolbar(
    sessionState: SessionState,
    isBuilding: Boolean,
    history: StateFlow<CommandHistory>,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    editorHistory: EditorHistory? = null,
    gitState: StateFlow<GitState>,
    isAiConnected: Boolean,
    assistantAttention: AssistantAttention = AssistantAttention.NONE,
    openPanel: SidePanel?,
    onPanelToggled: (SidePanel) -> Unit,
    playTargets: PlayTargets,
    onPlayTargetsOpened: () -> Unit,
    onPlayTargetChosen: (PlayTarget) -> Unit,
    entryPoints: EntryPoints?,
    onEntryPointChosen: (EntryPoint) -> Unit,
    runningTools: List<EntryPoint>,
    onRunTool: (EntryPoint) -> Unit,
    onStopTool: (EntryPoint) -> Unit,
    onPlay: () -> Unit,
    onStop: () -> Unit,
    onOpenProjectSettings: () -> Unit,
    onOpenTargets: () -> Unit,
    onSetUpMoreDevices: (PlayTarget.Kind) -> Unit,
    statesSetting: StatesSetting,
    beats: Map<String, List<String>> = emptyMap(),
    onOpenSettings: () -> Unit,
) = ToolbarRow(
    modifier = Modifier.fillMaxWidth().height(44.dp).padding(horizontal = 12.dp),
) {
    if (!LocalAppActions.current.hasSystemMenuBar) AppMenuButton()
    if (sessionState == SessionState.Idle) {
        WithTooltip(
            label = stringResource(Res.string.action_play),
            shortcut = AppAction.PLAY.shortcut?.label(),
        ) {
            Button(
                modifier = ToolbarButtonModifier,
                contentPadding = ToolbarButtonPadding,
                colors = playColors(),
                enabled = !isBuilding,
                onClick = onPlay,
            ) {
                ButtonContent(Res.drawable.ic_play, Res.string.action_play, isBusy = isBuilding)
            }
        }
        if (entryPoints != null && entryPoints.games.size > 1) {
            GameModuleMenu(
                modifier = Modifier.layoutId(ToolbarRoom.NAME),
                entryPoints = entryPoints,
                onChosen = onEntryPointChosen,
            )
        }
        PlayTargetMenu(
            modifier = Modifier.layoutId(ToolbarRoom.NAME),
            targets = playTargets,
            onOpened = onPlayTargetsOpened,
            onChosen = onPlayTargetChosen,
            onConfigurePlatforms = onOpenTargets,
            onSetUpMore = onSetUpMoreDevices,
            statesSetting = statesSetting,
            entryPoints = entryPoints,
            onEntryPointChosen = onEntryPointChosen,
            beats = beats,
            onPlayFromBeat = LocalBeatPlaying.current ?: {},
        )
    } else {
        StopButton(onStop)
        if (sessionState.playTarget == PlayTarget.DESKTOP) StatesButton(statesSetting)
    }
    val tools = entryPoints?.tools.orEmpty()
    if (tools.isNotEmpty() || runningTools.isNotEmpty()) {
        ToolsMenu(
            tools = tools,
            running = runningTools,
            onRun = onRunTool,
            onStop = onStopTool,
        )
    }
    Row(
        modifier = Modifier.layoutId(ToolbarRoom.REST),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SessionStatus(sessionState)
    }
    HistoryButtons(
        history = history,
        editorHistory = editorHistory,
        onUndo = onUndo,
        onRedo = onRedo,
    )
    PanelToggles(
        openPanel = openPanel,
        onPanelToggled = onPanelToggled,
        isAiConnected = isAiConnected,
        assistantAttention = assistantAttention,
        gitState = gitState,
    )
    MenuIconButton(
        icon = Res.drawable.ic_settings,
        label = Res.string.action_open_settings,
        options = listOf(
            Res.string.action_open_project_settings to onOpenProjectSettings,
            Res.string.action_open_creator_settings to onOpenSettings,
        ),
        optionText = { stringResource(it.first) },
        optionIcon = { null },
        onSelected = { it.second() },
    )
}

@Composable
private fun StopButton(onStop: () -> Unit) {
    WithTooltip(
        label = stringResource(Res.string.action_stop),
        shortcut = AppAction.STOP.shortcut?.label(),
    ) {
        FilledTonalButton(
            modifier = ToolbarButtonModifier,
            contentPadding = ToolbarButtonPadding,
            colors = ButtonDefaults.filledTonalButtonColors(
                containerColor = MaterialTheme.colorScheme.errorContainer,
                contentColor = MaterialTheme.colorScheme.onErrorContainer,
            ),
            onClick = onStop,
        ) {
            ButtonContent(Res.drawable.ic_stop, Res.string.action_stop)
        }
    }
}

/**
 * Shows and hides the Actors' states in the game that plays, which Play's menu does before it starts.
 */
@Composable
private fun StatesButton(setting: StatesSetting) = IconActionButton(
    icon = Res.drawable.ic_toggle,
    label = if (setting.isShown) Res.string.action_hide_states else Res.string.action_show_states,
    tint = if (setting.isShown) MaterialTheme.colorScheme.primary else LocalContentColor.current,
    onClick = { setting.onShownChange(!setting.isShown) },
)

/**
 * Undo and redo, which take the steps of [editorHistory] (the sprite editor's draft) first while it has some, named after
 * the command each would undo or redo otherwise.
 */
@Composable
private fun HistoryButtons(
    history: StateFlow<CommandHistory>,
    editorHistory: EditorHistory? = null,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
) {
    val history by history.collectAsState()
    val canUndoInEditor = editorHistory?.canUndo == true
    val canRedoInEditor = editorHistory?.canRedo == true
    IconActionButton(
        icon = Res.drawable.ic_undo,
        label = history.nextUndoCommandName?.takeUnless { canUndoInEditor }?.let { stringResource(Res.string.action_undo_named, commandTitleText(it)) } ?: stringResource(Res.string.action_undo),
        onClick = onUndo,
        isEnabled = canUndoInEditor || history.nextUndoCommandName != null,
        shortcut = AppAction.UNDO.shortcut?.label(),
    )
    IconActionButton(
        icon = Res.drawable.ic_redo,
        label = history.nextRedoCommandName?.takeUnless { canRedoInEditor }?.let { stringResource(Res.string.action_redo_named, commandTitleText(it)) } ?: stringResource(Res.string.action_redo),
        onClick = onRedo,
        isEnabled = canRedoInEditor || history.nextRedoCommandName != null,
        shortcut = AppAction.REDO.shortcut?.label(),
    )
}

/**
 * Opens and closes a side panel: its [icon] and [label], or without room for that ([ToolbarRoom.LABELED]) the icon alone, whose
 * tooltip reads the label then unless it has something else to say ([description]).
 */
@Composable
private fun PanelToggle(
    isOpen: Boolean,
    onClick: () -> Unit,
    label: String,
    description: String? = null,
    icon: @Composable () -> Unit,
) {
    var isLabelShown by remember { mutableStateOf(true) }
    WithTooltip(
        modifier = Modifier.layoutId(ToolbarRoom.LABELED),
        label = description ?: label.takeUnless { isLabelShown },
    ) {
        Surface(
            checked = isOpen,
            onCheckedChange = { onClick() },
            modifier = ToolbarButtonModifier,
            shape = ButtonDefaults.shape,
            color = if (isOpen) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent,
            contentColor = if (isOpen) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.primary,
        ) {
            ProvideTextStyle(MaterialTheme.typography.labelLarge) {
                Row(
                    modifier = Modifier.padding(ToolbarButtonPadding),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    icon()
                    Text(
                        modifier = Modifier.weight(1f, fill = false).onSizeChanged { isLabelShown = it.width > 0 }.padding(start = 6.dp).widthIn(max = LABEL_MAXIMUM_WIDTH),
                        text = label,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/**
 * The AI panel's toggle, tinted while an outside AI client is connected, which also says what the assistant needs while
 * the panel may be closed: a dot while it waits for an answer, and a slow pulse while it works, each with its tooltip.
 */
@Composable
private fun AiToggle(
    isOpen: Boolean,
    onClick: () -> Unit,
    isAiConnected: Boolean,
    attention: AssistantAttention,
) {
    val description = when (attention) {
        AssistantAttention.NONE -> null
        AssistantAttention.WORKING -> stringResource(Res.string.assistant_attention_working)
        AssistantAttention.NEEDS_ANSWER -> stringResource(Res.string.assistant_attention_needs_answer)
    }
    PanelToggle(
        isOpen = isOpen,
        onClick = onClick,
        label = stringResource(Res.string.action_toggle_ai),
        description = description,
    ) {
        Box {
            Icon(
                modifier = Modifier.size(16.dp).pulsing(attention == AssistantAttention.WORKING, minimumAlpha = 0.4f, halfPeriodInMilliseconds = WORKING_PULSE_IN_MILLISECONDS),
                painter = painterResource(Res.drawable.ic_ai),
                contentDescription = description,
                tint = if (isAiConnected) MaterialTheme.colorScheme.primary else LocalContentColor.current,
            )
            AttentionDot(
                modifier = Modifier.align(Alignment.TopEnd).offset(x = 2.dp, y = (-2).dp),
                isShown = attention == AssistantAttention.NEEDS_ANSWER,
            )
        }
    }
}

@Composable
private fun AttentionDot(
    isShown: Boolean,
    modifier: Modifier,
) = AnimatedVisibility(
    modifier = modifier,
    visible = isShown,
    enter = fadeIn(CreatorMotion.medium()),
    exit = fadeOut(CreatorMotion.short()),
) {
    Box(Modifier.size(7.dp).background(MaterialTheme.colorScheme.tertiary, CircleShape))
}

/**
 * Version control's toggle, which shows the checked-out branch in place of its own name, and then says what it is in its
 * tooltip and to screen readers.
 */
@Composable
private fun VersionControlToggle(
    isOpen: Boolean,
    onClick: () -> Unit,
    gitState: StateFlow<GitState>,
) {
    val branch = (gitState.collectAsState().value as? GitState.Ready)?.branch
    val description = branch?.let { stringResource(Res.string.version_control_on_branch, it) }
    PanelToggle(
        isOpen = isOpen,
        onClick = onClick,
        label = branch ?: stringResource(Res.string.action_toggle_version_control),
        description = description,
    ) {
        Icon(
            modifier = Modifier.size(16.dp),
            painter = painterResource(Res.drawable.ic_branch),
            contentDescription = description,
        )
    }
}

@Composable
private fun ButtonContent(
    icon: DrawableResource,
    label: StringResource,
    isBusy: Boolean = false,
) {
    if (isBusy) {
        Spinner(
            modifier = Modifier.size(16.dp).padding(2.dp),
            color = LocalContentColor.current,
        )
    } else {
        Icon(
            modifier = Modifier.size(16.dp),
            painter = painterResource(icon),
            contentDescription = null,
        )
    }
    Text(
        modifier = Modifier.padding(start = 6.dp),
        text = stringResource(label),
    )
}

/**
 * Half of one breath of the AI toggle's pulse while the assistant works, slow enough to stay calm beside the editor.
 */
private const val WORKING_PULSE_IN_MILLISECONDS = 1_200

/**
 * How wide a toggle's label is before it is cut short, so that a branch's long name leaves the buttons after it their room.
 */
private val LABEL_MAXIMUM_WIDTH = 160.dp

/**
 * Shorter than Material's 40dp, so that a filled button (Play, Stop) keeps clear of the divider under the toolbar.
 */
private val ToolbarButtonModifier = Modifier.height(32.dp)
private val ToolbarButtonPadding = PaddingValues(start = 12.dp, end = 16.dp, top = 4.dp, bottom = 4.dp)

/**
 * The buttons opening and closing the side panels: the AI's (while AI features are on), Search, and Version control.
 */
@Composable
private fun PanelToggles(
    openPanel: SidePanel?,
    onPanelToggled: (SidePanel) -> Unit,
    isAiConnected: Boolean,
    assistantAttention: AssistantAttention,
    gitState: StateFlow<GitState>,
) {
    if (LocalIsAiEnabled.current) {
        AiToggle(
            isOpen = openPanel == SidePanel.AI,
            onClick = { onPanelToggled(SidePanel.AI) },
            isAiConnected = isAiConnected,
            attention = assistantAttention,
        )
    }
    PanelToggle(
        isOpen = openPanel == SidePanel.SEARCH,
        onClick = { onPanelToggled(SidePanel.SEARCH) },
        label = stringResource(Res.string.action_toggle_search),
    ) {
        Icon(
            modifier = Modifier.size(16.dp),
            painter = painterResource(Res.drawable.ic_search),
            contentDescription = null,
        )
    }
    VersionControlToggle(
        isOpen = openPanel == SidePanel.VERSION_CONTROL,
        onClick = { onPanelToggled(SidePanel.VERSION_CONTROL) },
        gitState = gitState,
    )
}
