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

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.ConditionDefinition
import com.pandulapeter.kubrikoCreator.actors.ConversationCheck
import com.pandulapeter.kubrikoCreator.ui.components.MenuButton
import com.pandulapeter.kubrikoCreator.ui.components.SearchableChoiceButton
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.conversation_any
import kubriko.creator.generated.resources.conversation_check_held
import kubriko.creator.generated.resources.conversation_check_interrupted
import kubriko.creator.generated.resources.conversation_check_not_held
import kubriko.creator.generated.resources.conversation_check_not_interrupted
import kubriko.creator.generated.resources.conversation_last
import org.jetbrains.compose.resources.stringResource

/**
 * The parts of a condition about the conversations: which one, any of them while none is chosen, and what is checked of it.
 */
@Composable
internal fun ConversationConditionParameters(
    condition: ConditionDefinition.Conversation,
    scope: BlockScope,
    onConditionChange: (ConditionDefinition) -> Unit,
) {
    when (condition.check) {
        ConversationCheck.HELD -> {
            val conversations = scope.conversations.keys.sorted()
            val chosen = condition.conversation.orEmpty()
            SearchableChoiceButton(
                label = if (isMissingChoice(chosen, conversations)) missingChoiceLabel(chosen) else chosen.ifEmpty { stringResource(Res.string.conversation_any) },
                options = listOf("") + conversations,
                optionText = { it.ifEmpty { stringResource(Res.string.conversation_any) } },
                onSelected = { onConditionChange(condition.copy(conversation = it.ifEmpty { null })) },
                isMissing = isMissingChoice(chosen, conversations),
            )
        }
        ConversationCheck.INTERRUPTED -> Text(
            text = stringResource(Res.string.conversation_last),
            style = MaterialTheme.typography.bodyMedium,
        )
    }
    MenuButton(
        label = stringResource(condition.check.title(condition.isSo)),
        options = ConversationCheck.entries.flatMap { listOf(it to true, it to false) },
        optionText = { (check, isSo) -> stringResource(check.title(isSo)) },
        onSelected = { (check, isSo) ->
            onConditionChange(condition.copy(check = check, isSo = isSo, conversation = condition.conversation.takeIf { check == ConversationCheck.HELD }))
        },
    )
}

private fun ConversationCheck.title(isSo: Boolean) = when (this) {
    ConversationCheck.HELD -> if (isSo) Res.string.conversation_check_held else Res.string.conversation_check_not_held
    ConversationCheck.INTERRUPTED -> if (isSo) Res.string.conversation_check_interrupted else Res.string.conversation_check_not_interrupted
}
