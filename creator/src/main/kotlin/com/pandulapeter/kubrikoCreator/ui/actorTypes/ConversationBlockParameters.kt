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
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.BlockTypeKind
import com.pandulapeter.kubrikoCreator.actors.ConversationBlock
import com.pandulapeter.kubrikoCreator.actors.ConversationPartner
import com.pandulapeter.kubrikoCreator.actors.NumberRole
import com.pandulapeter.kubrikoCreator.actors.NumberValue
import com.pandulapeter.kubrikoCreator.actors.Speaker
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.ui.LocalPlaceOpening
import com.pandulapeter.kubrikoCreator.ui.components.FieldErrorText
import com.pandulapeter.kubrikoCreator.ui.components.LabeledSwitch
import com.pandulapeter.kubrikoCreator.ui.components.MenuButton
import com.pandulapeter.kubrikoCreator.ui.components.SearchableChoiceButton
import com.pandulapeter.kubrikoCreator.ui.toFieldError
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.block_parameter_by
import kubriko.creator.generated.resources.block_parameter_choice
import kubriko.creator.generated.resources.block_parameter_line
import kubriko.creator.generated.resources.block_parameter_seconds
import kubriko.creator.generated.resources.block_parameter_section
import kubriko.creator.generated.resources.conversation_choose
import kubriko.creator.generated.resources.conversation_line_goes_on
import kubriko.creator.generated.resources.conversation_with_none
import kubriko.creator.generated.resources.conversation_with_other
import kubriko.creator.generated.resources.conversation_with_this
import kubriko.creator.generated.resources.section_choose
import kubriko.creator.generated.resources.section_none
import kubriko.creator.generated.resources.speaker_add_to_cast
import kubriko.creator.generated.resources.speaker_choose
import kubriko.creator.generated.resources.speaker_narrator
import kubriko.creator.generated.resources.speaker_open_cast
import kubriko.creator.generated.resources.speaker_other
import kubriko.creator.generated.resources.speaker_player
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * The parts of a Block of a conversation, or about playing one.
 */
@Composable
internal fun ConversationBlockParameters(
    block: ConversationBlock,
    scope: BlockScope,
    onBlockChange: (BlockDefinition) -> Unit,
) = when (block) {
    is ConversationBlock.Say -> SayParameters(block, scope, onBlockChange)
    is ConversationBlock.Choice -> WordsField(block.text, Res.string.block_parameter_choice, isSingleLine = true) { onBlockChange(block.copy(text = it)) }
    is ConversationBlock.Section -> SectionName(block.name, scope.sections) { onBlockChange(block.copy(name = it)) }
    is ConversationBlock.GoToSection -> NameChoice(
        name = block.name,
        names = scope.sections.distinct(),
        chooseLabel = stringResource(Res.string.section_choose),
        hint = if (scope.sections.isEmpty()) stringResource(Res.string.section_none) else null,
        onSelected = { onBlockChange(block.copy(name = it)) },
    )
    is ConversationBlock.StartConversation -> StartConversationParameters(block, scope, onBlockChange)
    is ConversationBlock.SayAloud -> SayAloudParameters(block, scope, onBlockChange)
    is ConversationBlock.HighlightChoice -> NumberValueField(
        label = Res.string.block_parameter_by,
        value = block.by,
        scope = scope,
        role = NumberRole.CHANGE,
        onValueChange = { onBlockChange(block.copy(by = it)) },
    )
    ConversationBlock.EndConversation, ConversationBlock.AdvanceConversation -> Unit
}

/**
 * Who says the line, what they say, and how long it stays if it goes on by itself.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SayParameters(
    block: ConversationBlock.Say,
    scope: BlockScope,
    onBlockChange: (BlockDefinition) -> Unit,
) = Column(
    verticalArrangement = Arrangement.spacedBy(4.dp),
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        SpeakerChoice(block.speaker, scope) { onBlockChange(block.copy(speaker = it)) }
        LabeledSwitch(
            label = stringResource(Res.string.conversation_line_goes_on),
            checked = block.seconds != null,
            onCheckedChange = { onBlockChange(block.copy(seconds = if (it) NumberValue.Fixed(DEFAULT_SECONDS) else null)) },
        )
        block.seconds?.let { seconds ->
            NumberValueField(
                label = Res.string.block_parameter_seconds,
                value = seconds,
                scope = scope,
                role = NumberRole.TIME,
                onValueChange = { onBlockChange(block.copy(seconds = it)) },
            )
        }
    }
    WordsField(block.text, Res.string.block_parameter_line, isSingleLine = false) { onBlockChange(block.copy(text = it)) }
}

@Composable
private fun SayAloudParameters(
    block: ConversationBlock.SayAloud,
    scope: BlockScope,
    onBlockChange: (BlockDefinition) -> Unit,
) = Column(
    verticalArrangement = Arrangement.spacedBy(4.dp),
) {
    WordsField(block.text, Res.string.block_parameter_line, isSingleLine = false) { onBlockChange(block.copy(text = it)) }
    NumberValueField(
        label = Res.string.block_parameter_seconds,
        value = block.seconds,
        scope = scope,
        role = NumberRole.TIME,
        onValueChange = { onBlockChange(block.copy(seconds = it)) },
    )
}

/**
 * The name of a section, given once it is typed, since the Blocks going to the section take it along. One of the conversation's other
 * [sections] can't have the same.
 */
@Composable
private fun SectionName(name: String, sections: List<String>, onNameChange: (String) -> Unit) = Column(
    verticalArrangement = Arrangement.spacedBy(2.dp),
) {
    var rejection by remember(name) { mutableStateOf<Rejection?>(null) }
    CommittedNameField(
        modifier = Modifier.fillMaxWidth(),
        name = name,
        label = Res.string.block_parameter_section,
        isValid = { it.isNotEmpty() || name.isEmpty() },
        onRename = { newName ->
            if (newName in sections) {
                Rejection(CommandProblem.SECTION_NAME_TAKEN, newName)
            } else {
                onNameChange(newName)
                null
            }
        },
        rejection = rejection,
        onRejectionChange = { rejection = it },
    )
    rejection?.let { FieldErrorText(it.toFieldError()) }
}

/**
 * Who says a line, with a way to the cast at its end, where those who can are added.
 */
@Composable
private fun SpeakerChoice(speaker: Speaker, scope: BlockScope, onSelected: (Speaker) -> Unit) {
    val opening = LocalPlaceOpening.current
    val offered = listOf(Speaker.Narrator, Speaker.Player) + listOfNotNull(Speaker.Other.takeIf { scope.otherActor != null || speaker == Speaker.Other }) + scope.cast.keys.sorted().map(Speaker::Member)
    val castLabel = stringResource(if (scope.cast.isEmpty()) Res.string.speaker_add_to_cast else Res.string.speaker_open_cast)
    val isMissing = speaker is Speaker.Member && isMissingChoice(speaker.name, scope.cast.keys.toList())
    SearchableChoiceButton<Speaker?>(
        label = if (isMissing) missingChoiceLabel((speaker as Speaker.Member).name) else speaker.title(),
        options = if (opening.canOpenCast) offered + null else offered,
        optionText = { it?.title() ?: castLabel },
        onSelected = { if (it == null) opening.openCast() else onSelected(it) },
        isMissing = isMissing,
    )
}

@Composable
private fun Speaker.title(): String = when (this) {
    Speaker.Narrator -> stringResource(Res.string.speaker_narrator)
    Speaker.Player -> stringResource(Res.string.speaker_player)
    Speaker.Other -> stringResource(Res.string.speaker_other)
    is Speaker.Member -> name.ifEmpty { stringResource(Res.string.speaker_choose) }
}

/**
 * Which conversation to start, and who it is held with where it is held with someone. Choosing one that is suggests who fits.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StartConversationParameters(
    block: ConversationBlock.StartConversation,
    scope: BlockScope,
    onBlockChange: (BlockDefinition) -> Unit,
) = FlowRow(
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalArrangement = Arrangement.spacedBy(4.dp),
    itemVerticalAlignment = Alignment.CenterVertically,
) {
    ConversationChoice(block.conversation, scope) { onBlockChange(block.copy(conversation = it, with = scope.partnerFor(it, block.with))) }
    val partners = ConversationPartner.entries.filter { it == block.with || it.isIn(scope) }
    if (partners.size > 1) {
        MenuButton(
            label = stringResource(block.with.title),
            options = partners,
            optionText = { stringResource(it.title) },
            onSelected = { onBlockChange(block.copy(with = it)) },
        )
    }
}

/**
 * Which of the project's conversations is meant.
 */
@Composable
internal fun ConversationChoice(conversation: String, scope: BlockScope, onSelected: (String) -> Unit) {
    val conversations = scope.conversations.keys.sorted()
    SearchableChoiceButton(
        label = if (isMissingChoice(conversation, conversations)) missingChoiceLabel(conversation) else conversation.ifEmpty { stringResource(Res.string.conversation_choose) },
        options = conversations,
        optionText = { it },
        onSelected = onSelected,
        isMissing = isMissingChoice(conversation, conversations),
    )
}

/**
 * Who [conversation] is to be held with when it is chosen while [current] is: the one that fits the type it is held with,
 * and nobody where it is held with nobody in particular.
 */
internal fun BlockScope.partnerFor(conversation: String, current: ConversationPartner): ConversationPartner {
    val partnerType = conversations[conversation] ?: return ConversationPartner.NONE
    return when {
        kind == BlockTypeKind.ACTOR && isOfType(partnerType) && (current != ConversationPartner.OTHER || !canOtherBe(partnerType)) -> ConversationPartner.THIS
        canOtherBe(partnerType) -> ConversationPartner.OTHER
        else -> current
    }
}

private fun BlockScope.isOfType(actorType: String) = typeName == actorType || family?.ancestorsOf(typeName)?.contains(actorType) == true

private fun ConversationPartner.isIn(scope: BlockScope) = when (this) {
    ConversationPartner.NONE -> true
    ConversationPartner.THIS -> scope.kind == BlockTypeKind.ACTOR
    ConversationPartner.OTHER -> scope.otherActor != null
}

private val ConversationPartner.title: StringResource
    get() = when (this) {
        ConversationPartner.NONE -> Res.string.conversation_with_none
        ConversationPartner.THIS -> Res.string.conversation_with_this
        ConversationPartner.OTHER -> Res.string.conversation_with_other
    }

/**
 * How long a line stays that is only now told to go on by itself.
 */
private const val DEFAULT_SECONDS = 3f
