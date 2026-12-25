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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.actors.CustomBlockCategories
import com.pandulapeter.kubrikoCreator.actors.CustomBlockIcon
import com.pandulapeter.kubrikoCreator.actors.CustomBlockResult
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.PaletteCategory
import com.pandulapeter.kubrikoCreator.actors.ProjectCustomBlocks
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.ui.components.BufferedTextField
import com.pandulapeter.kubrikoCreator.ui.components.FieldErrorText
import com.pandulapeter.kubrikoCreator.ui.components.MenuButton
import com.pandulapeter.kubrikoCreator.ui.components.MenuIconButton
import com.pandulapeter.kubrikoCreator.ui.toFieldError
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.custom_block_category
import kubriko.creator.generated.resources.custom_block_category_name
import kubriko.creator.generated.resources.custom_block_category_new
import kubriko.creator.generated.resources.custom_block_icon
import kubriko.creator.generated.resources.custom_block_other_actor
import kubriko.creator.generated.resources.custom_block_other_actor_given
import kubriko.creator.generated.resources.custom_block_other_actor_none
import kubriko.creator.generated.resources.custom_block_result
import kubriko.creator.generated.resources.custom_block_result_none
import kubriko.creator.generated.resources.custom_block_result_number
import kubriko.creator.generated.resources.custom_block_result_text
import kubriko.creator.generated.resources.custom_block_result_toggle
import kubriko.creator.generated.resources.custom_block_sentence
import kubriko.creator.generated.resources.custom_block_sentence_hint
import org.jetbrains.compose.resources.stringResource

/**
 * How a custom Block reads on its calls and in the palette (its sentence, its category, and its icon), and what it works
 * out for them.
 *
 * @param actorTypeNames The project's Actor types, one of which its calls may have to give it an Actor of.
 * @param ownCategories The categories of the project's own the custom Blocks it can see are in, offered beside the palette's.
 */
@Composable
internal fun CustomBlockReading(
    event: EventDefinition,
    ownCategories: List<String>,
    typeName: String,
    actorTypeNames: List<String>,
    actions: BlockTypeEditorActions,
) = Column(
    verticalArrangement = Arrangement.spacedBy(6.dp),
) {
    val name = event.name ?: return@Column
    var sentenceRejection by remember(name) { mutableStateOf<Rejection?>(null) }
    BufferedTextField(
        modifier = Modifier.fillMaxWidth(),
        value = event.sentence.orEmpty(),
        onValueChange = { sentenceRejection = actions.setCustomBlockSentence(name, it) },
        label = stringResource(Res.string.custom_block_sentence),
        placeholder = stringResource(Res.string.custom_block_sentence_hint),
        isError = sentenceRejection != null,
    )
    sentenceRejection?.let { FieldErrorText(it.toFieldError()) }
    CategoryAndIcon(event, name, ownCategories, actions)
    ResultChoice(event, name, actions)
    OtherActorChoice(event, name, actorTypeNames, actions)
    // The project's own can't be written in Kotlin yet, since no one type's file would hold it.
    if (typeName != ProjectCustomBlocks.TYPE_NAME) KotlinBodyChoice(event, typeName, actions)
}

/**
 * What the custom Block gives back to its callers, if anything, refused while what it would leave behind still needs it.
 */
@Composable
private fun ResultChoice(
    event: EventDefinition,
    name: String,
    actions: BlockTypeEditorActions,
) {
    var rejection by remember(name, event.result) { mutableStateOf<Rejection?>(null) }
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(Res.string.custom_block_result),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        MenuButton(
            label = stringResource(resultTitle(event.result)),
            options = listOf(null) + CustomBlockResult.entries,
            optionText = { stringResource(resultTitle(it)) },
            onSelected = { if (it != event.result) rejection = actions.setCustomBlockResult(name, it) },
        )
    }
    rejection?.let { FieldErrorText(it.toFieldError()) }
}

/**
 * The Actor type of the other Actor the custom Block needs where it is called, if any, refused where it couldn't be given one.
 */
@Composable
private fun OtherActorChoice(
    event: EventDefinition,
    name: String,
    actorTypeNames: List<String>,
    actions: BlockTypeEditorActions,
) {
    var rejection by remember(name, event.otherActorType) { mutableStateOf<Rejection?>(null) }
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(Res.string.custom_block_other_actor),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        ActorTypeChoice(event.otherActorType.orEmpty(), actorTypeNames, isNoneOffered = true) { chosen ->
            if (chosen != event.otherActorType.orEmpty()) rejection = actions.setCustomBlockOtherActor(name, chosen)
        }
    }
    Text(
        text = event.otherActorType?.let { stringResource(Res.string.custom_block_other_actor_given, it) } ?: stringResource(Res.string.custom_block_other_actor_none),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    rejection?.let { FieldErrorText(it.toFieldError()) }
}

private fun resultTitle(result: CustomBlockResult?) = when (result) {
    null -> Res.string.custom_block_result_none
    CustomBlockResult.NUMBER -> Res.string.custom_block_result_number
    CustomBlockResult.TEXT -> Res.string.custom_block_result_text
    CustomBlockResult.TOGGLE -> Res.string.custom_block_result_toggle
}

@Composable
private fun CategoryAndIcon(
    event: EventDefinition,
    name: String,
    ownCategories: List<String>,
    actions: BlockTypeEditorActions,
) {
    var isNamingCategory by remember(name) { mutableStateOf(false) }
    var categoryRejection by remember(name) { mutableStateOf<Rejection?>(null) }
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(Res.string.custom_block_category),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        MenuButton(
            label = categoryTitle(event.category),
            options = categoryChoicesOf(ownCategories),
            optionText = { choice -> choice?.let { categoryTitle(it) } ?: stringResource(Res.string.custom_block_category_new) },
            onSelected = { choice ->
                if (choice == null) {
                    isNamingCategory = true
                } else {
                    isNamingCategory = false
                    actions.setCustomBlockCategory(name, choice)
                }
            },
        )
        Text(
            text = stringResource(Res.string.custom_block_icon),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        MenuIconButton(
            icon = (event.icon ?: CustomBlockIcon.BLOCK).drawable,
            label = Res.string.custom_block_icon,
            options = CustomBlockIcon.entries,
            optionText = { stringResource(it.title) },
            optionIcon = { it.drawable },
            onSelected = { actions.setCustomBlockIcon(name, it) },
        )
    }
    if (isNamingCategory) {
        CommittedNameField(
            modifier = Modifier.fillMaxWidth(),
            name = "",
            label = Res.string.custom_block_category_name,
            isValid = { it.isNotBlank() && it.length <= CustomBlockCategories.MAXIMUM_LENGTH },
            onRename = { typed -> actions.setCustomBlockCategory(name, typed).also { if (it == null) isNamingCategory = false } },
            rejection = categoryRejection,
            onRejectionChange = { categoryRejection = it },
        )
        categoryRejection?.let { FieldErrorText(it.toFieldError()) }
    }
}

/**
 * The categories a custom Block can be put in: the palette's, by ID, then [ownCategories], then null for a new one.
 */
internal fun categoryChoicesOf(ownCategories: List<String>): List<String?> = PaletteCategory.entries.map { it.id } + ownCategories + null

/**
 * What [category] (an ID of the palette's own, a name of the project's own, or null for Custom Blocks) is called.
 */
@Composable
private fun categoryTitle(category: String?): String {
    val builtIn = if (category == null) PaletteCategory.CUSTOM else PaletteCategory.of(category)
    return builtIn?.let { stringResource(BlockCategory.of(it).title) } ?: category.orEmpty()
}
