/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.code

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.KotlinWord
import com.pandulapeter.kubrikoCreator.code.CodeChange
import com.pandulapeter.kubrikoCreator.code.WordMaking
import com.pandulapeter.kubrikoCreator.commands.actorTypes.validateCustomBlockDetails
import com.pandulapeter.kubrikoCreator.ui.actorTypes.CallableCustomBlock
import com.pandulapeter.kubrikoCreator.ui.actorTypes.rememberSentenceWriter
import com.pandulapeter.kubrikoCreator.ui.components.CompactTextField
import com.pandulapeter.kubrikoCreator.ui.components.CreatorDialog
import com.pandulapeter.kubrikoCreator.ui.components.FieldError
import com.pandulapeter.kubrikoCreator.ui.components.FieldErrorText
import com.pandulapeter.kubrikoCreator.ui.components.confirmingOnEnter
import com.pandulapeter.kubrikoCreator.ui.text
import com.pandulapeter.kubrikoCreator.ui.toFieldError
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.action_cancel
import kubriko.creator.generated.resources.custom_block_description
import kubriko.creator.generated.resources.custom_block_sentence
import kubriko.creator.generated.resources.make_word_confirm
import kubriko.creator.generated.resources.make_word_message
import kubriko.creator.generated.resources.make_word_parameters
import kubriko.creator.generated.resources.make_word_preview
import kubriko.creator.generated.resources.make_word_title
import kubriko.creator.generated.resources.make_word_unknown
import kubriko.creator.generated.resources.make_word_unusable
import org.jetbrains.compose.resources.stringResource

/**
 * Asks how what [declaration] declares in the file at [path], holding [text], reads in Blocks, showing the Block it makes.
 *
 * @param wordsWith The functions Blocks could use if the file held what it is given, or null if that can't be told.
 * @param onMake Makes the change to the file.
 */
@Composable
internal fun MakeWordDialog(
    path: String,
    text: String,
    declaration: WordMaking.Declaration,
    wordsWith: suspend (text: String) -> List<KotlinWord>?,
    onMake: (CodeChange) -> Unit,
    onDismiss: () -> Unit,
) {
    val sentence = remember { TextFieldState(declaration.suggestedSentence, initialSelection = TextRange(0, declaration.suggestedSentence.length)) }
    val description = remember { TextFieldState() }
    val currentWordsWith by rememberUpdatedState(wordsWith)
    var found by remember { mutableStateOf<FoundWord?>(null) }
    LaunchedEffect(text, declaration) {
        // What the function takes and gives back doesn't depend on its sentence, so it is looked for once.
        val change = WordMaking.giveSentence(text, declaration, declaration.name, description = "")
        val changed = change.applyTo(text)
        val before = currentWordsWith(text)
        val after = currentWordsWith(changed)
        // One of two functions of a name takes the other's place, with the Blocks that call it.
        val made = after?.let { WordMaking.wordAt(path, changed, change.selectionStart, it) }?.takeIf { word -> before?.none { it.qualifiedName == word.qualifiedName } == true }
        found = FoundWord(made, isKnown = before != null && after != null)
    }
    val word = found?.word
    val asked = sentence.text.toString().trim()
    val rejection = word?.let { validateCustomBlockDetails(description.text.toString().trim().ifEmpty { null }, asked.ifEmpty { null }, category = null, it.parameterNames) }
    val isPossible = word != null && asked.isNotEmpty() && rejection == null
    fun make() {
        if (!isPossible) return
        onMake(WordMaking.giveSentence(text, declaration, asked, description.text.toString()))
        onDismiss()
    }
    CreatorDialog(
        title = stringResource(Res.string.make_word_title, declaration.name),
        maxWidth = 560.dp,
        onDismiss = onDismiss,
        confirmButton = {
            TextButton(
                enabled = isPossible,
                onClick = ::make,
            ) { Text(stringResource(Res.string.make_word_confirm)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(Res.string.action_cancel)) } },
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(text = stringResource(Res.string.make_word_message), style = MaterialTheme.typography.bodyMedium)
            val focusRequester = remember { FocusRequester() }
            LaunchedEffect(Unit) { focusRequester.requestFocus() }
            CompactTextField(
                modifier = Modifier.fillMaxWidth().focusRequester(focusRequester).confirmingOnEnter(onConfirm = ::make, onCancel = onDismiss),
                state = sentence,
                label = stringResource(Res.string.custom_block_sentence),
            )
            if (word != null && word.parameterNames.isNotEmpty()) {
                Text(
                    text = stringResource(Res.string.make_word_parameters, word.parameterNames.joinToString { "{$it}" }),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            CompactTextField(
                modifier = Modifier.fillMaxWidth().confirmingOnEnter(onConfirm = ::make, onCancel = onDismiss),
                state = description,
                label = stringResource(Res.string.custom_block_description),
            )
            if (word != null) WordPreview(word.copy(sentence = asked.ifEmpty { word.functionName }))
            rejection?.let { FieldErrorText(it.toFieldError()) }
            if (found?.word == null && found != null) FieldErrorText(FieldError(if (found?.isKnown == true) Res.string.make_word_unusable else Res.string.make_word_unknown, listOf(declaration.name)))
        }
    }
}

/**
 * How [word] will read in Blocks.
 */
@Composable
private fun WordPreview(word: KotlinWord) = Column(
    verticalArrangement = Arrangement.spacedBy(2.dp),
) {
    val writer = rememberSentenceWriter(remember(word) { BlockScope(typeName = "", customBlocks = listOf(word.signature)) })
    Text(text = stringResource(Res.string.make_word_preview), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Text(
        text = if (word.isProperty) word.title else writer.sentenceOf(CallableCustomBlock(word.signature, manager = null).toCall()).text(),
        style = MaterialTheme.typography.bodyMedium,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
    )
}

private val KotlinWord.parameterNames get() = parameters.map { it.definition.name }

/**
 * The [word] the function would be, or null if Blocks can't use it.
 *
 * @param isKnown Whether that could be told.
 */
private class FoundWord(val word: KotlinWord?, val isKnown: Boolean)
