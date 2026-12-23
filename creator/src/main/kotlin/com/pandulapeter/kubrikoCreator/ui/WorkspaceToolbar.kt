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
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubriko.creatorSession.protocol.SessionMode
import com.pandulapeter.kubrikoCreator.commands.CommandHistory
import com.pandulapeter.kubrikoCreator.commands.PlayTarget
import com.pandulapeter.kubrikoCreator.commands.PlayTargets
import com.pandulapeter.kubrikoCreator.git.GitState
import com.pandulapeter.kubrikoCreator.ui.components.Accent
import com.pandulapeter.kubrikoCreator.ui.components.IconActionButton
import com.pandulapeter.kubrikoCreator.ui.components.LocalIsAiEnabled
import com.pandulapeter.kubrikoCreator.ui.components.MenuIconButton
import com.pandulapeter.kubrikoCreator.ui.components.WithTooltip
import com.pandulapeter.kubrikoCreator.ui.theme.CreatorMotion
import com.pandulapeter.kubrikoCreator.workspace.GameModules
import com.pandulapeter.kubrikoCreator.workspace.SessionState
import kotlinx.coroutines.flow.StateFlow
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.action_open_creator_settings
import kubriko.creator.generated.resources.action_open_project_settings
import kubriko.creator.generated.resources.action_open_settings
import kubriko.creator.generated.resources.action_play
import kubriko.creator.generated.resources.action_redo
import kubriko.creator.generated.resources.action_redo_named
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
import kubriko.creator.generated.resources.ic_undo
import kubriko.creator.generated.resources.session_editing
import kubriko.creator.generated.resources.session_playing
import kubriko.creator.generated.resources.session_playing_in_browser
import kubriko.creator.generated.resources.session_playing_on_android
import kubriko.creator.generated.resources.session_playing_on_ios
import kubriko.creator.generated.resources.session_starting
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
    gameModules: GameModules?,
    onGameModuleChosen: (String) -> Unit,
    onPlay: () -> Unit,
    onStop: () -> Unit,
    onOpenProjectSettings: () -> Unit,
    onOpenTargets: () -> Unit,
    onSetUpMoreDevices: (PlayTarget.Kind) -> Unit,
    onOpenSettings: () -> Unit,
) = Row(
    modifier = Modifier.fillMaxWidth().height(44.dp).padding(horizontal = 12.dp),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalAlignment = Alignment.CenterVertically,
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
        if (gameModules?.isChoosable == true) {
            GameModuleMenu(
                modules = gameModules,
                onChosen = onGameModuleChosen,
            )
        }
        PlayTargetMenu(
            targets = playTargets,
            onOpened = onPlayTargetsOpened,
            onChosen = onPlayTargetChosen,
            onConfigurePlatforms = onOpenTargets,
            onSetUpMore = onSetUpMoreDevices,
        )
    } else {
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
    SessionStatus(sessionState)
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

/**
 * What the game is doing, taking the toolbar's free space so the buttons after it stay at its end however long it is.
 */
@Composable
private fun RowScope.SessionStatus(
    sessionState: SessionState,
) {
    val description = sessionState.description()
    if (sessionState is SessionState.Starting) {
        CircularProgressIndicator(
            modifier = Modifier.size(16.dp),
            strokeWidth = 2.dp,
        )
    }
    if (description == null) {
        Spacer(Modifier.weight(1f))
    } else {
        Text(
            modifier = Modifier.weight(1f),
            text = stringResource(description),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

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

@Composable
private fun PanelToggle(
    isOpen: Boolean,
    onClick: () -> Unit,
    content: @Composable RowScope.() -> Unit,
) = if (isOpen) {
    FilledTonalButton(
        modifier = ToolbarButtonModifier,
        contentPadding = ToolbarButtonPadding,
        onClick = onClick,
        content = content,
    )
} else {
    TextButton(
        modifier = ToolbarButtonModifier,
        contentPadding = ToolbarButtonPadding,
        onClick = onClick,
        content = content,
    )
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
    val toggle = @Composable {
        PanelToggle(
            isOpen = isOpen,
            onClick = onClick,
        ) {
            Box {
                Icon(
                    modifier = Modifier.size(16.dp).alpha(if (attention == AssistantAttention.WORKING) workingPulse() else 1f),
                    painter = painterResource(Res.drawable.ic_ai),
                    contentDescription = description,
                    tint = if (isAiConnected) MaterialTheme.colorScheme.primary else LocalContentColor.current,
                )
                AttentionDot(
                    modifier = Modifier.align(Alignment.TopEnd).offset(x = 2.dp, y = (-2).dp),
                    isShown = attention == AssistantAttention.NEEDS_ANSWER,
                )
            }
            Text(
                modifier = Modifier.padding(start = 6.dp),
                text = stringResource(Res.string.action_toggle_ai),
            )
        }
    }
    if (description == null) toggle() else WithTooltip(label = description, content = toggle)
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

@Composable
private fun workingPulse(): Float {
    val pulse by rememberInfiniteTransition().animateFloat(
        initialValue = 1f,
        targetValue = 0.4f,
        animationSpec = infiniteRepeatable(tween(WORKING_PULSE_IN_MILLISECONDS, easing = CreatorMotion.easing), RepeatMode.Reverse),
    )
    return pulse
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
    val toggle = @Composable {
        PanelToggle(
            isOpen = isOpen,
            onClick = onClick,
        ) {
            Icon(
                modifier = Modifier.size(16.dp),
                painter = painterResource(Res.drawable.ic_branch),
                contentDescription = description,
            )
            Text(
                modifier = Modifier.padding(start = 6.dp).widthIn(max = BRANCH_NAME_MAXIMUM_WIDTH),
                text = branch ?: stringResource(Res.string.action_toggle_version_control),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
    if (description == null) toggle() else WithTooltip(label = description, content = toggle)
}

@Composable
private fun ButtonContent(
    icon: DrawableResource,
    label: StringResource,
    isBusy: Boolean = false,
) {
    if (isBusy) {
        CircularProgressIndicator(
            modifier = Modifier.size(16.dp).padding(2.dp),
            strokeWidth = 2.dp,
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
 * Play's green, kept (faded) while it waits for a build, so it reads as busy rather than unavailable.
 */
@Composable
private fun playColors(): ButtonColors {
    val content = if (MaterialTheme.colorScheme.surface.luminance() < 0.5f) Color.Black else Color.White
    return ButtonDefaults.buttonColors(
        containerColor = Accent.ACTION.color,
        contentColor = content,
        disabledContainerColor = Accent.ACTION.color.copy(alpha = 0.4f),
        disabledContentColor = MaterialTheme.colorScheme.onSurface,
    )
}

/**
 * Half of one breath of the AI toggle's pulse while the assistant works, slow enough to stay calm beside the editor.
 */
private const val WORKING_PULSE_IN_MILLISECONDS = 1_200

/**
 * How wide the toolbar shows a branch's name before cutting it short, so a long one leaves the buttons after it their room.
 */
private val BRANCH_NAME_MAXIMUM_WIDTH = 160.dp

/**
 * Shorter than Material's 40dp, so that a filled button (Play, Stop) keeps clear of the divider under the toolbar.
 */
private val ToolbarButtonModifier = Modifier.height(32.dp)
private val ToolbarButtonPadding = PaddingValues(start = 12.dp, end = 16.dp, top = 4.dp, bottom = 4.dp)

internal fun SessionState.description() = when (this) {
    SessionState.Idle -> null
    is SessionState.Starting -> Res.string.session_starting
    is SessionState.Running -> when (mode) {
        SessionMode.EDIT -> Res.string.session_editing
        SessionMode.PLAY -> when (target.kind) {
            PlayTarget.Kind.DESKTOP -> Res.string.session_playing
            PlayTarget.Kind.WEB -> Res.string.session_playing_in_browser
            PlayTarget.Kind.ANDROID -> Res.string.session_playing_on_android
            PlayTarget.Kind.IOS -> Res.string.session_playing_on_ios
        }
    }
}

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
    ) {
        Icon(
            modifier = Modifier.size(16.dp),
            painter = painterResource(Res.drawable.ic_search),
            contentDescription = null,
        )
        Text(
            modifier = Modifier.padding(start = 6.dp),
            text = stringResource(Res.string.action_toggle_search),
        )
    }
    VersionControlToggle(
        isOpen = openPanel == SidePanel.VERSION_CONTROL,
        onClick = { onPanelToggled(SidePanel.VERSION_CONTROL) },
        gitState = gitState,
    )
}
