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
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.Conversations
import com.pandulapeter.kubrikoCreator.actors.StoryReading
import com.pandulapeter.kubrikoCreator.commands.CommandTarget
import com.pandulapeter.kubrikoCreator.ui.theme.CreatorMotion
import kotlinx.coroutines.flow.StateFlow
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.action_open_beat
import kubriko.creator.generated.resources.action_open_conversation
import kubriko.creator.generated.resources.ic_conversation
import kubriko.creator.generated.resources.ic_page
import kubriko.creator.generated.resources.story_panel_conversation
import kubriko.creator.generated.resources.story_panel_line
import kubriko.creator.generated.resources.story_panel_not_started
import kubriko.creator.generated.resources.story_panel_over
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * Where the [story] of the game that plays is, [height] tall: the beat each storyline is at with its facts, and what is being
 * said. A game with no story to tell of shows nothing.
 *
 * @param typeNamed A type of the project, or what stands in for its conversations, by its name: where what is clicked is.
 */
@Composable
internal fun StoryPanel(
    story: StateFlow<StoryReading?>,
    typeNamed: (String) -> BlockTypeDefinition?,
    height: Dp,
) {
    val reading by story.collectAsState()
    // What fades out as the game ends is still what it told last.
    val last = remember { mutableStateOf(StoryReading()) }
    val shown = reading?.also { last.value = it } ?: last.value
    AnimatedVisibility(
        visible = reading != null,
        enter = expandHorizontally(CreatorMotion.medium()) + fadeIn(CreatorMotion.medium()),
        exit = shrinkHorizontally(CreatorMotion.medium()) + fadeOut(CreatorMotion.short()),
    ) {
        Row(Modifier.height(height)) {
            VerticalDivider(Modifier.fillMaxHeight())
            Column(
                modifier = Modifier.width(WIDTH).verticalScroll(rememberScrollState()).padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                shown.conversation?.let { ConversationReading(it, typeNamed) }
                shown.storylines.forEach { StorylineReading(it, typeNamed) }
            }
        }
    }
}

@Composable
private fun StorylineReading(storyline: StoryReading.Storyline, typeNamed: (String) -> BlockTypeDefinition?) = Column(
    verticalArrangement = Arrangement.spacedBy(2.dp),
) {
    val beat = storyline.beat
    Text(
        modifier = Modifier.padding(horizontal = 6.dp),
        text = storyline.name,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.labelSmall,
    )
    PlaceRow(
        icon = Res.drawable.ic_page,
        text = beat ?: stringResource(if (storyline.isOver) Res.string.story_panel_over else Res.string.story_panel_not_started),
        openLabel = Res.string.action_open_beat,
        target = typeNamed(storyline.name)?.let { type ->
            type.events.indexOfFirst { beat != null && it.trigger.beat == beat }.takeIf { it >= 0 }?.let { CommandTarget.BlockType(type.name, eventIndex = it) }
        },
    )
    storyline.facts.forEach { fact ->
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                modifier = Modifier.weight(1f),
                text = fact.name,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                modifier = Modifier.weight(1f, fill = false),
                text = fact.value,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun ConversationReading(conversation: StoryReading.Conversation, typeNamed: (String) -> BlockTypeDefinition?) = Column(
    verticalArrangement = Arrangement.spacedBy(2.dp),
) {
    PlaceRow(
        icon = Res.drawable.ic_conversation,
        text = stringResource(Res.string.story_panel_conversation, conversation.name),
        openLabel = Res.string.action_open_conversation,
        target = typeNamed(Conversations.TYPE_NAME)?.let { type ->
            type.events.indexOfFirst { it.name == conversation.name }.takeIf { it >= 0 }?.let { CommandTarget.BlockType(type.name, eventIndex = it) }
        },
    )
    conversation.line?.let { line ->
        Text(
            modifier = Modifier.padding(horizontal = 6.dp),
            text = conversation.speaker?.let { stringResource(Res.string.story_panel_line, it, line) } ?: line,
            style = MaterialTheme.typography.bodySmall,
        )
    }
    conversation.choices.forEach { choice ->
        Text(
            modifier = Modifier.padding(start = 18.dp, end = 6.dp),
            text = choice,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

/**
 * Where the story is, which a click goes to where the project has it ([target]).
 */
@Composable
private fun PlaceRow(
    icon: DrawableResource,
    text: String,
    openLabel: StringResource,
    target: CommandTarget?,
) {
    val opening = LocalPlaceOpening.current
    val clicking = if (target != null && opening.canOpen(target)) Modifier.clickable(onClickLabel = stringResource(openLabel), role = Role.Button) { opening.open(target) } else Modifier
    Row(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(6.dp)).then(clicking).padding(horizontal = 6.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            modifier = Modifier.size(16.dp),
            painter = painterResource(icon),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private val WIDTH = 280.dp
