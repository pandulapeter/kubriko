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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockKind
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.CastMemberDefinition
import com.pandulapeter.kubrikoCreator.actors.ConversationBlock
import com.pandulapeter.kubrikoCreator.actors.Speaker
import com.pandulapeter.kubrikoCreator.actors.sentences.SpeakerNames
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.actorTypes.WrittenPage
import com.pandulapeter.kubrikoCreator.commands.actorTypes.WrittenPageReader
import com.pandulapeter.kubrikoCreator.ui.cast.typesOfCast
import com.pandulapeter.kubrikoCreator.ui.components.Accent
import com.pandulapeter.kubrikoCreator.ui.components.CreatorDialog
import com.pandulapeter.kubrikoCreator.ui.components.FieldErrorText
import com.pandulapeter.kubrikoCreator.ui.components.SearchableChoiceButton
import com.pandulapeter.kubrikoCreator.ui.toFieldError
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.action_cancel
import kubriko.creator.generated.resources.ic_page
import kubriko.creator.generated.resources.paste_page_add
import kubriko.creator.generated.resources.paste_page_ambiguous
import kubriko.creator.generated.resources.paste_page_cut
import kubriko.creator.generated.resources.paste_page_new_conversation
import kubriko.creator.generated.resources.paste_page_no_event
import kubriko.creator.generated.resources.paste_page_note
import kubriko.creator.generated.resources.paste_page_notes
import kubriko.creator.generated.resources.paste_page_read
import kubriko.creator.generated.resources.paste_page_title
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/**
 * What the lines of a [pasted] text are read as in the type [definition], before any of it is added: which are Blocks, which
 * become notes, and which may be one of several Blocks, one of which is chosen here.
 *
 * @param place The index of the Event the lines before the first heading go into, and the gap among its Blocks, or null without one.
 * @param onAdded Adds what was read, or returns why it can't be.
 * @param readingDispatcher Where the text is read, which may take a while for a long one.
 */
@Composable
internal fun PastedPageDialog(
    pasted: PastedPage,
    definition: BlockTypeDefinition,
    scope: BlockScope,
    place: Pair<Int, Int>?,
    onAdded: (WrittenPage) -> Rejection?,
    onDismiss: () -> Unit,
    readingDispatcher: CoroutineDispatcher = Dispatchers.Default,
) {
    val keyName = rememberKeyName()
    var choices by remember(pasted) { mutableStateOf(emptyMap<Int, Int>()) }
    var rejection by remember(pasted) { mutableStateOf<Rejection?>(null) }
    var typesOfSpeakers by remember(pasted) { mutableStateOf(emptyMap<String, String>()) }
    val actorTypes = remember(scope) { typesOfCast(scope.actorTypeNames.mapNotNull { scope.family?.definitionOf(it) }) }
    val asked = AskedPage(pasted, definition, scope, place, choices, typesOfSpeakers)
    val read by produceState<Pair<AskedPage, WrittenPage>?>(null, asked) {
        value = asked to withContext(readingDispatcher) {
            WrittenPageReader(definition, scope, keyName, newCastOf(typesOfSpeakers, scope)).read(pasted.text, place?.let { definition.events.getOrNull(it.first) }, place?.second ?: 0, choices)
        }
    }
    val shown = read?.second
    CreatorDialog(
        title = stringResource(Res.string.paste_page_title),
        maxWidth = 640.dp,
        onDismiss = onDismiss,
        isTextScrolled = false,
        confirmButton = {
            TextButton(
                enabled = shown != null && read?.first == asked && (shown.events.isNotEmpty() || (place != null && shown.blocks.isNotEmpty())),
                onClick = { if (shown != null) rejection = onAdded(shown).also { if (it == null) onDismiss() } },
            ) { Text(stringResource(Res.string.paste_page_add)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(Res.string.action_cancel)) } },
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (shown != null) {
                Text(text = summaryOf(shown), style = MaterialTheme.typography.bodyMedium)
                ReadLines(
                    page = shown,
                    hasPlace = place != null,
                    scope = scope,
                    speakerRow = { speaker ->
                        PastedSpeakerRow(speaker, typesOfSpeakers[speaker], actorTypes) { actorType ->
                            typesOfSpeakers = if (actorType == null) typesOfSpeakers - speaker else typesOfSpeakers + (speaker to actorType)
                            rejection = null
                        }
                    },
                    onChosen = { line, choice ->
                        choices = choices + (line.number to choice)
                        rejection = null
                    },
                )
            }
            rejection?.let { FieldErrorText(it.toFieldError()) }
        }
    }
}

/**
 * What a page is read from: one read from anything else is still shown until it is read again, but not added.
 */
private data class AskedPage(
    val pasted: PastedPage,
    val definition: BlockTypeDefinition,
    val scope: BlockScope,
    val place: Pair<Int, Int>?,
    val choices: Map<Int, Int>,
    val typesOfSpeakers: Map<String, String>,
)

/**
 * The members of the cast the speakers of [typesOfSpeakers] become, each of the Actor type chosen for them, called as nothing [scope]
 * tells of is.
 */
internal fun newCastOf(typesOfSpeakers: Map<String, String>, scope: BlockScope): List<CastMemberDefinition> {
    val takenNames = (scope.actorTypeNames + scope.managerTypes.map { it.name } + scope.cast.keys + scope.customEvents.keys).toMutableList()
    return typesOfSpeakers.map { (speaker, actorType) -> SpeakerNames.memberCalled(speaker, actorType, takenNames).also { takenNames += it.name } }
}

@Composable
private fun summaryOf(page: WrittenPage): String {
    val lines = page.parts.flatMap { it.lines }
    val notes = lines.count { it.isNote }
    val lineCount = lines.size + page.parts.count { it.heading != null }
    return listOfNotNull(
        pluralStringResource(Res.plurals.paste_page_read, lineCount, lineCount),
        if (notes > 0) pluralStringResource(Res.plurals.paste_page_notes, notes, notes) else null,
        if (page.isCut) stringResource(Res.string.paste_page_cut, WrittenPageReader.MAXIMUM_LINES) else null,
    ).joinToString(" ")
}

/**
 * The lines of [page] as they will be on the type's own, each saying what isn't plain about it, under those who speak in them without
 * being in the cast.
 *
 * @param hasPlace Whether the lines before the first heading have an Event to go into.
 */
@Composable
private fun ReadLines(
    page: WrittenPage,
    hasPlace: Boolean,
    scope: BlockScope,
    speakerRow: @Composable (speaker: String) -> Unit,
    onChosen: (WrittenPage.Line, choice: Int) -> Unit,
) {
    val rows = remember(page) { page.parts.flatMap { part -> listOfNotNull(if (part.heading == null && part.event == null) null else part to null) + part.lines.map { part to it } } }
    LazyColumn(
        modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp),
    ) {
        items(page.speakers) { speakerRow(it) }
        if (!hasPlace && page.blocks.isNotEmpty()) item { FieldErrorNote(stringResource(Res.string.paste_page_no_event)) }
        items(rows) { (part, line) ->
            val isLeftOut = part.problem != null || (part.event == null && !hasPlace)
            if (line == null) {
                ReadHeading(part, isLeftOut)
            } else {
                ReadLine(line, scope, isLeftOut, onChosen = { onChosen(line, it) })
            }
        }
    }
}

@Composable
private fun ReadHeading(part: WrittenPage.Part, isLeftOut: Boolean) = Column(
    modifier = Modifier.padding(top = 10.dp, bottom = 2.dp),
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        part.event?.let { Icon(modifier = Modifier.size(14.dp), painter = painterResource(it.type.icon), contentDescription = null, tint = Accent.EVENT.color) }
        Text(text = part.heading ?: stringResource(Res.string.paste_page_new_conversation, part.event?.name.orEmpty()), style = MaterialTheme.typography.titleSmall, color = colorOf(isLeftOut))
    }
    part.problem?.let { Box(Modifier.padding(start = 22.dp)) { FieldErrorText(it.toFieldError()) } }
}

@Composable
private fun ReadLine(line: WrittenPage.Line, scope: BlockScope, isLeftOut: Boolean, onChosen: (Int) -> Unit) = Row(
    modifier = Modifier.fillMaxWidth().padding(start = 22.dp + pageIndent(line.depth)).heightIn(min = 26.dp),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    if (line.isNote) Icon(modifier = Modifier.size(14.dp), painter = painterResource(Res.drawable.ic_page), contentDescription = null, tint = MaterialTheme.colorScheme.tertiary)
    Text(
        modifier = Modifier.weight(1f, fill = false),
        text = line.text,
        style = MaterialTheme.typography.bodyMedium,
        color = colorOf(isLeftOut),
        maxLines = 3,
        overflow = TextOverflow.Ellipsis,
    )
    if (line.isNote) Text(text = stringResource(Res.string.paste_page_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    if (line.choices.isNotEmpty()) {
        Text(text = stringResource(Res.string.paste_page_ambiguous), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        val names = line.choices.map { choiceNameOf(it, scope) }
        SearchableChoiceButton(
            label = names[line.choices.indexOf(line.block).coerceAtLeast(0)],
            options = names.indices.toList(),
            optionText = { names[it] },
            onSelected = onChosen,
        )
    }
}

/**
 * What tells [block] from the others reading as the same sentence: the custom Block it calls, the member of the cast who speaks, who may be
 * called as another one is, with the Actor type they are of, or its title.
 */
@Composable
private fun choiceNameOf(block: BlockDefinition, scope: BlockScope): String {
    val speaker = ((block as? ConversationBlock.Say)?.speaker as? Speaker.Member)?.name
    return when {
        block is BlockDefinition.CallBlock -> listOfNotNull(block.manager, block.block).joinToString(".")
        speaker != null -> scope.cast[speaker]?.actorType?.ifEmpty { null }?.let { "$speaker ($it)" } ?: speaker
        else -> stringResource(BlockKind.of(block).title)
    }
}

@Composable
private fun FieldErrorNote(text: String) = Text(text = text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)

@Composable
private fun colorOf(isLeftOut: Boolean): Color = if (isLeftOut) MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f) else MaterialTheme.colorScheme.onSurface
