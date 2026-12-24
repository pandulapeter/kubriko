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

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.forEventAt
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.ui.LocalDescriptionWriter
import com.pandulapeter.kubrikoCreator.ui.LocalTextClipboard
import com.pandulapeter.kubrikoCreator.ui.components.LocalIsAiEnabled
import com.pandulapeter.kubrikoCreator.ui.text
import kotlinx.coroutines.launch
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.page_write_line
import kubriko.creator.generated.resources.prompt_make_note
import org.jetbrains.compose.resources.stringResource

/**
 * The line being written at [gap] of [paged], in the scope of its [typeScope], and what is made of it.
 *
 * @param onWritten Adds Blocks there, and Events after the others, or returns why they can't be.
 */
@Composable
internal fun PageWritingLine(
    page: TypePageState,
    place: PageWriting.Place,
    paged: PagedEvent,
    gap: Int,
    typeScope: BlockScope,
    onWritten: (List<BlockDefinition>, List<EventDefinition>) -> Rejection?,
) {
    val writing = page.writing
    val clipboard = LocalTextClipboard.current
    val coroutineScope = rememberCoroutineScope()
    val event = paged.event
    val keyName = rememberKeyName()
    val scope = remember(typeScope, event, gap) { typeScope.forEventAt(event, gap) }
    val sentences = remember(scope, keyName) { TypedSentences(scope, keyName, isOtherAssumed = false) }
    val depth = remember(event, gap) { event.blocks.depthAt(gap) }
    val assistant = LocalDescriptionWriter.current?.takeIf { LocalIsAiEnabled.current && !it.isBusy }
    val line = writing.text.text.toString()
    val offers = remember(line, event, sentences, depth, assistant != null) { writtenLineOffers(line, event, scope, sentences, isInSection = depth > 0, isAssistantReady = assistant != null) }
    val prompt = stringResource(Res.string.prompt_make_note, typeScope.typeName, paged.title.text(), line.trim())
    WrittenLine(
        modifier = Modifier.padding(start = pageIndent(depth)),
        writing = writing,
        place = place,
        offers = offers,
        sentences = sentences.writer,
        onChosen = { offer ->
            if (offer is WrittenLineOffer.Sentence && offer.block == BlockDefinition.End && event.blocks.getOrNull(gap) == BlockDefinition.End) {
                page.stepOut(place.eventKey, paged.keys[gap])
            } else {
                val (blocks, events) = when (offer) {
                    is WrittenLineOffer.Sentence -> offer.block.withItsEnd() to emptyList()
                    is WrittenLineOffer.CustomBlock -> listOf(offer.call) to listOf(offer.event)
                    is WrittenLineOffer.Note -> listOf(offer.block) to emptyList()
                }
                writing.problem = onWritten(blocks, events)
                if (writing.problem == null) {
                    writing.goOnAfter(paged.keys, gap)
                    if (offer is WrittenLineOffer.Note && offer.asksAssistant) assistant?.write?.invoke(prompt)
                }
            }
        },
        onPasted = {
            coroutineScope.launch {
                val text = clipboard.read { it } ?: return@launch
                if (text.trim().lineSequence().take(2).count() > 1) page.paste(text, place) else writing.text.edit { replace(selection.min, selection.max, text.trim()) }
            }
        },
        onLeft = {
            writing.close()
            page.list.focus.take()
        },
    )
}

/**
 * Where a click starts a line at the end of an Event.
 */
@Composable
internal fun PageWritingPrompt(onClick: () -> Unit) = Text(
    modifier = Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).clickable(onClick = onClick).padding(horizontal = 8.dp, vertical = 6.dp),
    text = stringResource(Res.string.page_write_line),
    style = MaterialTheme.typography.bodyMedium,
    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
)
