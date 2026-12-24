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

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.actors.BlockKind
import com.pandulapeter.kubrikoCreator.actors.sentences.SentenceWriter
import com.pandulapeter.kubrikoCreator.ui.ListShortcut
import com.pandulapeter.kubrikoCreator.ui.components.CompactTextField
import com.pandulapeter.kubrikoCreator.ui.components.FieldErrorText
import com.pandulapeter.kubrikoCreator.ui.text
import com.pandulapeter.kubrikoCreator.ui.toFieldError
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.ic_ai
import kubriko.creator.generated.resources.ic_block
import kubriko.creator.generated.resources.ic_page
import kubriko.creator.generated.resources.page_write_as_custom_block
import kubriko.creator.generated.resources.page_write_as_note
import kubriko.creator.generated.resources.page_write_hint
import kubriko.creator.generated.resources.page_write_with_assistant
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * The line being written on a type's page, and under it what it can become ([offers]), the first of which Enter takes unless
 * the arrows reached another.
 *
 * @param place Where it is, for telling it from the one it goes on as.
 * @param onLeft Called as Escape closes it.
 * @param onPasted Called to paste into it, since a text of several lines goes elsewhere.
 */
@Composable
internal fun WrittenLine(
    writing: PageWriting,
    place: PageWriting.Place,
    offers: List<WrittenLineOffer>,
    sentences: SentenceWriter,
    onChosen: (WrittenLineOffer) -> Unit,
    onLeft: () -> Unit,
    onPasted: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var reached by remember(offers) { mutableStateOf(0) }
    val focusRequester = remember { FocusRequester() }
    val bringIntoView = remember { BringIntoViewRequester() }
    // The row the line was in stays composed while it fades out, and may not take the focus of the one it goes on in.
    val isTakingFocus = writing.isTakingFocus && writing.place == place
    LaunchedEffect(isTakingFocus) {
        if (isTakingFocus) {
            focusRequester.requestFocus()
            writing.onFocused()
        }
    }
    LaunchedEffect(offers) { if (offers.isNotEmpty()) bringIntoView.bringIntoView() }
    Column(
        modifier = modifier.fillMaxWidth().bringIntoViewRequester(bringIntoView).padding(vertical = 2.dp),
    ) {
        CompactTextField(
            modifier = Modifier
                .fillMaxWidth()
                .focusRequester(focusRequester)
                .focusLeaving { writing.onFocusLost(place) }
                .onPreviewKeyEvent { event ->
                    if (ListShortcut.of(event) == ListShortcut.PASTE) return@onPreviewKeyEvent true.also { onPasted() }
                    if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    when (event.key) {
                        Key.DirectionDown -> offers.isNotEmpty().also { if (it) reached = (reached + 1).coerceAtMost(offers.lastIndex) }
                        Key.DirectionUp -> offers.isNotEmpty().also { if (it) reached = (reached - 1).coerceAtLeast(0) }
                        Key.Enter, Key.NumPadEnter -> true.also { offers.getOrNull(reached)?.let(onChosen) }
                        Key.Escape -> true.also { onLeft() }
                        else -> false
                    }
                },
            state = writing.text,
            placeholder = stringResource(Res.string.page_write_hint),
            isError = writing.problem != null,
        )
        writing.problem?.let { FieldErrorText(it.toFieldError()) }
        if (offers.isNotEmpty()) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp).clip(MaterialTheme.shapes.small).background(MaterialTheme.colorScheme.surfaceContainer).padding(vertical = 4.dp),
            ) {
                offers.forEachIndexed { index, offer ->
                    OfferRow(offer, sentences, isReached = index == reached, onClick = { onChosen(offer) })
                }
            }
        }
    }
}

/**
 * Calls [onLeft] each time the focus goes from what this modifies.
 */
@Composable
private fun Modifier.focusLeaving(onLeft: () -> Unit): Modifier {
    var hadFocus by remember { mutableStateOf(false) }
    return onFocusChanged {
        if (hadFocus && !it.hasFocus) onLeft()
        hadFocus = it.hasFocus
    }
}

/**
 * One [offer], which never takes the focus, so that the line keeps it.
 */
@Composable
private fun OfferRow(
    offer: WrittenLineOffer,
    sentences: SentenceWriter,
    isReached: Boolean,
    onClick: () -> Unit,
) = Row(
    modifier = Modifier
        .fillMaxWidth()
        .then(if (isReached) Modifier.background(MaterialTheme.colorScheme.secondaryContainer) else Modifier)
        .focusProperties { canFocus = false }
        .clickable(onClick = onClick)
        .semantics { selected = isReached }
        .padding(horizontal = 12.dp, vertical = 6.dp),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    val isSentence = offer is WrittenLineOffer.Sentence
    Icon(
        modifier = Modifier.size(14.dp),
        painter = painterResource(
            when (offer) {
                is WrittenLineOffer.Sentence -> BlockKind.of(offer.block).icon
                is WrittenLineOffer.CustomBlock -> Res.drawable.ic_block
                is WrittenLineOffer.Note -> if (offer.asksAssistant) Res.drawable.ic_ai else Res.drawable.ic_page
            },
        ),
        contentDescription = null,
        tint = if (offer is WrittenLineOffer.Sentence) blockAccent(offer.block, emptyList()).color else MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Text(
        text = when (offer) {
            is WrittenLineOffer.Sentence -> sentences.sentenceOf(offer.block).text()
            is WrittenLineOffer.CustomBlock -> stringResource(Res.string.page_write_as_custom_block, offer.sentence)
            is WrittenLineOffer.Note -> stringResource(if (offer.asksAssistant) Res.string.page_write_with_assistant else Res.string.page_write_as_note)
        },
        style = MaterialTheme.typography.bodyMedium,
        color = if (isSentence) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
    )
}
