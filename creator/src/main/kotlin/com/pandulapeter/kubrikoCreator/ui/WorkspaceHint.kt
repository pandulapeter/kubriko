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

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.actors.FolderPaths
import com.pandulapeter.kubrikoCreator.commands.folders.FolderGroup
import com.pandulapeter.kubrikoCreator.ui.components.Accent
import com.pandulapeter.kubrikoCreator.ui.components.AccentIcon
import com.pandulapeter.kubrikoCreator.ui.components.LocalIsAiEnabled
import com.pandulapeter.kubrikoCreator.ui.components.WithTooltip
import com.pandulapeter.kubrikoCreator.workspace.WorkspaceSelection
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.action_new_actor_type
import kubriko.creator.generated.resources.action_new_manager_type
import kubriko.creator.generated.resources.action_new_scene
import kubriko.creator.generated.resources.action_play
import kubriko.creator.generated.resources.ic_actor_type
import kubriko.creator.generated.resources.ic_ai
import kubriko.creator.generated.resources.ic_manager_type
import kubriko.creator.generated.resources.ic_play
import kubriko.creator.generated.resources.ic_scene
import kubriko.creator.generated.resources.ic_search
import kubriko.creator.generated.resources.workspace_hint_actors
import kubriko.creator.generated.resources.workspace_hint_actors_title
import kubriko.creator.generated.resources.workspace_hint_assistant
import kubriko.creator.generated.resources.workspace_hint_crew
import kubriko.creator.generated.resources.workspace_hint_crew_title
import kubriko.creator.generated.resources.workspace_hint_open
import kubriko.creator.generated.resources.workspace_hint_play
import kubriko.creator.generated.resources.workspace_hint_quick_open
import kubriko.creator.generated.resources.workspace_hint_scenes
import kubriko.creator.generated.resources.workspace_hint_scenes_title
import kubriko.creator.generated.resources.workspace_hint_subtitle
import kubriko.creator.generated.resources.workspace_hint_title
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * What the center shows while nothing is open: the film the project is, told as its actors, its crew, and its scenes, each
 * in the color it has in the sidebar and leading to the first of its kind or a new one ([LocalWorkspaceStart]), then Play,
 * what opens anything by its name, and, while AI features are on, the assistant.
 */
@Composable
internal fun WorkspaceHint(
    modifier: Modifier,
) = Box(
    modifier = modifier.padding(32.dp),
    contentAlignment = Alignment.Center,
) {
    Column(
        modifier = Modifier.widthIn(max = 720.dp).verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = stringResource(Res.string.workspace_hint_title),
            style = MaterialTheme.typography.headlineSmall,
        )
        Text(
            modifier = Modifier.widthIn(max = 480.dp),
            text = stringResource(Res.string.workspace_hint_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        HintCards(Modifier.padding(top = 12.dp))
        val actions = LocalAppActions.current
        PlayLine(
            modifier = Modifier.padding(top = 12.dp),
            onPlay = actions[AppAction.PLAY],
        )
        HintLine(
            onClick = actions[AppAction.QUICK_OPEN],
            icon = Res.drawable.ic_search,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            text = stringResource(Res.string.workspace_hint_quick_open, AppAction.QUICK_OPEN.shortcut?.label().orEmpty()),
        )
        if (LocalIsAiEnabled.current) {
            HintLine(
                onClick = actions[AppAction.TOGGLE_AI],
                icon = Res.drawable.ic_ai,
                tint = MaterialTheme.colorScheme.primary,
                text = stringResource(Res.string.workspace_hint_assistant),
            )
        }
    }
}

/**
 * The actors, the crew, and the Scenes, side by side and sharing the width equally while each keeps room for its text,
 * and otherwise stacked as rows with the icon beside the text, so no card is ever squeezed narrower than the others.
 */
@Composable
private fun HintCards(
    modifier: Modifier = Modifier,
) = BoxWithConstraints(modifier) {
    val isSideBySide = maxWidth >= MINIMUM_CARD_WIDTH * HINTS.size + CARD_SPACING * (HINTS.size - 1)
    if (isSideBySide) {
        Row(
            modifier = Modifier.widthIn(max = MAXIMUM_CARD_WIDTH * HINTS.size + CARD_SPACING * (HINTS.size - 1)).height(IntrinsicSize.Max),
            horizontalArrangement = Arrangement.spacedBy(CARD_SPACING),
        ) {
            HINTS.forEach { hint ->
                HintCard(
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    hint = hint,
                    isStacked = false,
                )
            }
        }
    } else {
        Column(
            modifier = Modifier.widthIn(max = STACKED_WIDTH),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            HINTS.forEach { hint ->
                HintCard(
                    modifier = Modifier.fillMaxWidth(),
                    hint = hint,
                    isStacked = true,
                )
            }
        }
    }
}

@Composable
private fun HintCard(
    hint: Hint,
    isStacked: Boolean,
    modifier: Modifier = Modifier,
) {
    val content: @Composable () -> Unit = {
        Text(
            text = stringResource(hint.title),
            style = MaterialTheme.typography.titleMedium,
            color = hint.accent.color,
        )
        Text(
            text = stringResource(hint.text),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    val step = hint.stepOf(LocalWorkspaceStart.current)
    val cardModifier = modifier
        .background(MaterialTheme.colorScheme.surfaceContainerLow, MaterialTheme.shapes.large)
        .padding(if (isStacked) 12.dp else 16.dp)
    if (isStacked) {
        Row(
            modifier = cardModifier,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AccentIcon(icon = hint.icon, accent = hint.accent, size = 36.dp)
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                content()
                step?.let { HintButton(it, hint.accent) }
            }
        }
    } else {
        Column(
            modifier = cardModifier,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            AccentIcon(icon = hint.icon, accent = hint.accent, size = 44.dp)
            Spacer(Modifier.height(4.dp))
            content()
            if (step != null) {
                Spacer(Modifier.weight(1f))
                HintButton(step, hint.accent)
            }
        }
    }
}

/**
 * What a card leads to, lined up with its text.
 */
@Composable
private fun HintButton(
    step: HintStep,
    accent: Accent,
) = when (step) {
    is HintStep.Open -> HintButton(
        text = stringResource(Res.string.workspace_hint_open, FolderPaths.nameOf(step.name)),
        tooltip = stringResource(Res.string.workspace_hint_open, step.name),
        accent = accent,
        onClick = step.onClick,
    )
    is HintStep.New -> HintButton(
        text = stringResource(step.label),
        tooltip = null,
        accent = accent,
        onClick = step.onClick,
    )
}

@Composable
private fun HintButton(
    text: String,
    tooltip: String?,
    accent: Accent,
    onClick: () -> Unit,
) = WithTooltip(label = tooltip) {
    TextButton(
        modifier = Modifier.offset(x = -HINT_BUTTON_PADDING).height(32.dp),
        contentPadding = PaddingValues(horizontal = HINT_BUTTON_PADDING),
        colors = ButtonDefaults.textButtonColors(contentColor = accent.color),
        onClick = onClick,
    ) {
        Text(text = text, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/**
 * What a card of the hint offers to do.
 */
private sealed interface HintStep {
    val onClick: () -> Unit

    class Open(val name: String, override val onClick: () -> Unit) : HintStep

    class New(val label: StringResource, override val onClick: () -> Unit) : HintStep
}

/**
 * A card of the hint, about the things of a [group].
 *
 * @param newLabel Names making a new one.
 * @param firstOf The name of the first one there is.
 * @param selectionOf What shows the one of a name.
 */
private class Hint(
    val icon: DrawableResource,
    val accent: Accent,
    val title: StringResource,
    val text: StringResource,
    val group: FolderGroup,
    val newLabel: StringResource,
    val firstOf: (WorkspaceStart) -> String?,
    val selectionOf: (String) -> WorkspaceSelection,
) {
    /**
     * To open the first one, to make one while there is none, or null in a project that can't make any.
     */
    fun stepOf(start: WorkspaceStart): HintStep? {
        val first = firstOf(start)
        return when {
            first != null -> HintStep.Open(first) { start.open(selectionOf(first)) }
            group in start.newGroups -> HintStep.New(newLabel) { start.startNew(group) }
            else -> null
        }
    }
}

private val HINTS = listOf(
    Hint(
        icon = Res.drawable.ic_actor_type,
        accent = Accent.CAST,
        title = Res.string.workspace_hint_actors_title,
        text = Res.string.workspace_hint_actors,
        group = FolderGroup.ACTOR_TYPES,
        newLabel = Res.string.action_new_actor_type,
        firstOf = { it.firstActorType },
        selectionOf = { WorkspaceSelection.BlockType(it) },
    ),
    Hint(
        icon = Res.drawable.ic_manager_type,
        accent = Accent.CREW,
        title = Res.string.workspace_hint_crew_title,
        text = Res.string.workspace_hint_crew,
        group = FolderGroup.MANAGER_TYPES,
        newLabel = Res.string.action_new_manager_type,
        firstOf = { it.firstManagerType },
        selectionOf = { WorkspaceSelection.BlockType(it) },
    ),
    Hint(
        icon = Res.drawable.ic_scene,
        accent = Accent.SCENE,
        title = Res.string.workspace_hint_scenes_title,
        text = Res.string.workspace_hint_scenes,
        group = FolderGroup.SCENES,
        newLabel = Res.string.action_new_scene,
        firstOf = { it.firstScene },
        selectionOf = { WorkspaceSelection.Scene(it) },
    ),
)

private val MINIMUM_CARD_WIDTH = 176.dp
private val MAXIMUM_CARD_WIDTH = 216.dp
private val CARD_SPACING = 12.dp
private val STACKED_WIDTH = 480.dp
private val HINT_BUTTON_PADDING = 8.dp

/**
 * The toolbar's Play, disabled while there is nothing to run ([onPlay]), as during a build.
 */
@Composable
private fun PlayLine(
    onPlay: (() -> Unit)?,
    modifier: Modifier = Modifier,
) = Row(
    modifier = modifier,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    Button(
        modifier = Modifier.height(32.dp),
        contentPadding = PaddingValues(horizontal = 12.dp),
        colors = playColors(),
        enabled = onPlay != null,
        onClick = onPlay ?: {},
    ) {
        Icon(modifier = Modifier.size(16.dp), painter = painterResource(Res.drawable.ic_play), contentDescription = null)
        Text(modifier = Modifier.padding(start = 6.dp), text = stringResource(Res.string.action_play), maxLines = 1)
    }
    Text(
        modifier = Modifier.weight(1f, fill = false),
        text = stringResource(Res.string.workspace_hint_play, AppAction.PLAY.shortcut?.label().orEmpty()),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/**
 * What the [text] says can be done, which a click does while it can be ([onClick]).
 */
@Composable
private fun HintLine(
    icon: DrawableResource,
    tint: Color,
    text: String,
    onClick: (() -> Unit)?,
) = Row(
    modifier = Modifier
        .clip(RoundedCornerShape(6.dp))
        .then(if (onClick == null) Modifier else Modifier.clickable(role = Role.Button, onClick = onClick))
        .padding(horizontal = 8.dp, vertical = 4.dp),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    Icon(
        modifier = Modifier.size(16.dp),
        painter = painterResource(icon),
        contentDescription = null,
        tint = tint,
    )
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}
