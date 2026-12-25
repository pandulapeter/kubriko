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

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.ui.HealthFindingPlace
import com.pandulapeter.kubrikoCreator.ui.HealthHintsList
import com.pandulapeter.kubrikoCreator.ui.components.BufferedTextField
import com.pandulapeter.kubrikoCreator.ui.toFieldError
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.command_rename_conversation
import kubriko.creator.generated.resources.conversation_description
import kubriko.creator.generated.resources.conversation_held_with
import kubriko.creator.generated.resources.conversation_held_with_note
import kubriko.creator.generated.resources.conversation_name_placeholder
import org.jetbrains.compose.resources.stringResource

/**
 * What a conversation is, above its lines: its name (renamed in place, with every Block starting it), what the health checks say of
 * it, what it is about, and the Actor type of whom it is held with, if of anyone in particular.
 */
@Composable
internal fun ConversationSection(
    event: EventDefinition,
    scope: BlockScope,
    actions: BlockTypeEditorActions,
    modifier: Modifier = Modifier,
    nameState: RenamableNameState = rememberRenamableNameState(event.name.orEmpty()),
    onPartnerSelected: (String?) -> Unit,
) = Column(
    modifier = modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, bottom = 8.dp),
    verticalArrangement = Arrangement.spacedBy(6.dp),
) {
    val name = event.name ?: return@Column
    RenamableName(
        state = nameState,
        name = name,
        placeholder = Res.string.conversation_name_placeholder,
        renameLabel = Res.string.command_rename_conversation,
        onRename = { actions.renameConversation(name, it)?.toFieldError() },
        style = MaterialTheme.typography.titleMedium,
    )
    HealthHintsList(HealthFindingPlace.Conversation(name))
    BufferedTextField(
        modifier = Modifier.fillMaxWidth(),
        value = event.description.orEmpty(),
        onValueChange = { actions.setConversationDescription(name, it) },
        label = stringResource(Res.string.conversation_description),
    )
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(Res.string.conversation_held_with),
            style = MaterialTheme.typography.bodyMedium,
        )
        ActorTypeChoice(event.otherActorType.orEmpty(), scope.actorTypeNames, isNoneOffered = true) { onPartnerSelected(it.ifEmpty { null }) }
    }
    QuietNote(Res.string.conversation_held_with_note)
}
