/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.screenplay

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.screenplay.PageChunks
import com.pandulapeter.kubrikoCreator.screenplay.PageText
import com.pandulapeter.kubrikoCreator.screenplay.ScreenplayStyle
import com.pandulapeter.kubrikoCreator.ui.HealthFindingPlace
import com.pandulapeter.kubrikoCreator.ui.HealthHintsList
import com.pandulapeter.kubrikoCreator.ui.assistant.LocalWritersRoom
import com.pandulapeter.kubrikoCreator.ui.components.Accent
import com.pandulapeter.kubrikoCreator.ui.components.ContextAction
import com.pandulapeter.kubrikoCreator.ui.components.LocalIsAiEnabled
import com.pandulapeter.kubrikoCreator.ui.components.LocalSystemOpening
import com.pandulapeter.kubrikoCreator.ui.components.MarkdownText
import com.pandulapeter.kubrikoCreator.ui.components.RightClickMenu
import com.pandulapeter.kubrikoCreator.ui.components.rememberRightClickMenuState
import com.pandulapeter.kubrikoCreator.ui.components.rightClickMenu
import com.pandulapeter.kubrikoCreator.ui.fileDropTarget
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.action_build_with_assistant
import kubriko.creator.generated.resources.assistant_prompt_build_planned_item
import kubriko.creator.generated.resources.assistant_prompt_make_story
import kubriko.creator.generated.resources.ic_page
import kubriko.creator.generated.resources.page_add_paragraph
import kubriko.creator.generated.resources.page_empty
import kubriko.creator.generated.resources.page_make_story
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * The page [name] of the screenplay, shown rendered: clicking a chunk of it edits that chunk's Markdown in place
 * ([PageChunkField]), saved through [onSave] a moment after typing pauses, every few seconds while it goes on, and
 * when the chunk is left. What couldn't be saved stays on the page, which says so ([PageUnsavedNotice]). A change made
 * elsewhere meanwhile appears around it, and one to the chunk itself is the user's to settle ([PageConflictNotice]).
 *
 * @param text The page as it is on disk.
 * @param isGone Whether the page's file is gone, and [text] is what it held last.
 * @param onPutBack Creates the page again with the text given.
 * @param onClose Shows something else, once the user gave up a page that is gone.
 * @param links What its links point at, drawing its mentions as chips.
 * @param sprites The sprites the page can show, by their paths from `composeResources`.
 * @param onAddImage Puts an image on the page, at the end of the section given (or of the page), or null if this page can't
 *   take images. Images dropped onto it, pasted, or chosen in the toolbar go at the end of the section of the chunk being
 *   typed into, which is saved first.
 * @param isPage Whether it is a page of the screenplay, which a story can be made of, rather than another document.
 * @param showsWritingHints Whether it is a page of the screenplay, whose health findings and writing rules are hinted at
 *   under it.
 * @param identity What tells the page apart from the one shown before ([MarkdownIdentity]), so that a page moved meanwhile
 *   keeps what is being typed.
 * @param review What the assistant changed on the page in a turn offered for review, shown as a diff instead of the page
 *   until it is kept or undone.
 */
@Composable
internal fun PageEditor(
    name: String,
    text: String,
    onSave: PageSaving,
    modifier: Modifier = Modifier,
    isGone: Boolean = false,
    onPutBack: PageSaving = { _, onResult -> onResult(false) },
    onClose: () -> Unit = {},
    links: PageLinksState? = null,
    identity: Any = name,
    sprites: List<String> = emptyList(),
    onAddImage: ((PageImageSource, section: String?) -> Unit)? = null,
    isPage: Boolean = true,
    showsWritingHints: Boolean = false,
    review: PageReview? = null,
) {
    val state = remember(identity) { PageEditorState(text, onSave) }
    val currentOnAddImage by rememberUpdatedState(onAddImage)
    // While the assistant's changes are reviewed, the page shows as a diff that nothing is added to.
    val isReviewed = state.session == null && review != null && review.before != text
    val images = rememberPageImageChoices(state, sprites, isShown = onAddImage != null && !isReviewed) { source, section -> currentOnAddImage?.invoke(source, section) }
    state.onSave = onSave
    state.isGone = isGone
    FollowingThePage(state, name, text, isGone)
    SavingWhileTyping(state)
    PageLeaving(state, name, isGone, onPutBack)
    val session = state.session
    Box(
        modifier = modifier
            .fillMaxSize()
            .then(if (images == null) Modifier else Modifier.fileDropTarget(::imageFilesAmong) { files -> images.onStart(); files.forEach { images.onChoose(PageImageSource.ImageFile(it)) } })
            .verticalScroll(rememberScrollState()),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier.widthIn(max = PAGE_WIDTH).fillMaxWidth().padding(horizontal = 24.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            PageTitle(name)
            PageBeatsRow(name, Modifier.padding(horizontal = 8.dp))
            if (isGone || state.isSaveFailed) {
                PageUnsavedNotice(
                    isGone = isGone,
                    onTryAgain = state::tryAgain,
                    onPutBack = { state.putBack(onPutBack) },
                    onDiscard = {
                        state.discard()
                        onClose()
                    },
                )
            }
            if (isReviewed && review != null) {
                PageChangeReview(before = review.before, after = text, onKeep = review.onKeep, onUndo = review.onUndo)
            } else {
                if (session == null) {
                    val chunks = remember(state.text) { PageChunks.of(state.text) }
                    if (chunks.isEmpty()) {
                        Text(stringResource(Res.string.page_empty), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    val buildActions = rememberBuildActions(name, state.text, chunks)
                    chunks.forEachIndexed { index, chunk -> RenderedChunk(chunk.text, links, buildActions[index].orEmpty()) { state.edit(index) } }
                } else {
                    remember(session.frame) { PageChunks.of(session.frame.before) }.forEachIndexed { index, chunk -> RenderedChunk(chunk.text, links) { state.edit(state.indexOf(index, isAfter = false)) } }
                    if (session.isConflicting) PageConflictNotice(session.saved, links, onKeepMine = state::keepMine, onLoadTheirs = state::loadTheirs)
                    PageChunkField(
                        state = session.draft,
                        onDone = state::finish,
                        links = links,
                        images = images,
                    )
                    remember(session.frame) { PageChunks.of(session.frame.after) }.forEachIndexed { index, chunk -> RenderedChunk(chunk.text, links) { state.edit(state.indexOf(index, isAfter = true)) } }
                }
                FlowRow {
                    TextButton(onClick = state::append) { Text(stringResource(Res.string.page_add_paragraph)) }
                    if (isPage && !isGone && state.text.isNotBlank()) MakeStoryButton(name, onStart = state::save)
                }
            }
            if (showsWritingHints) {
                HealthHintsList(modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp), place = HealthFindingPlace.Page(name))
                WritingHints(remember(state.text) { ScreenplayStyle.problemsOf(state.text) })
            }
        }
    }
    val systemOpening = LocalSystemOpening.current
    links?.pendingAddress?.let { address ->
        AddressConfirmation(
            address = address,
            onOpen = {
                links.pendingAddress = null
                systemOpening.openAddress(address)
            },
            onDismiss = { links.pendingAddress = null },
        )
    }
}

/**
 * Hands the [state] the page's [text] as it changes, and tries again to save what couldn't be, since that may work now that
 * the page is under another [name], is back, or changed.
 */
@Composable
private fun FollowingThePage(state: PageEditorState, name: String, text: String, isGone: Boolean) {
    // Not keyed on the name: the text shown may still be from before the last save, which must not come back as a change.
    LaunchedEffect(state, text, isGone) { if (!isGone) state.onPageChanged(text) }
    LaunchedEffect(state, name, text, isGone) { if (!isGone) state.tryAgain() }
}

/**
 * Saves what is typed once typing pauses, and every few seconds while it doesn't. A save that failed waits for the next
 * change rather than failing again and again.
 */
@Composable
private fun SavingWhileTyping(state: PageEditorState) {
    val session = state.session
    LaunchedEffect(session?.draft?.text?.toString()) {
        if (session != null) {
            delay(SAVE_DELAY_IN_MILLISECONDS)
            state.save()
        }
    }
    val isTyping = session != null
    LaunchedEffect(isTyping) {
        while (isTyping) {
            delay(LONGEST_UNSAVED_IN_MILLISECONDS)
            if (!state.isSaveFailed) state.save()
        }
    }
}

@Composable
private fun PageTitle(name: String) = Row(
    modifier = Modifier.padding(bottom = 8.dp),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    Icon(
        modifier = Modifier.size(18.dp),
        painter = painterResource(Res.drawable.ic_page),
        contentDescription = null,
        tint = Accent.SCREENPLAY.color,
    )
    Text(text = name, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun RenderedChunk(
    text: String,
    links: PageLinksState?,
    actions: List<ContextAction> = emptyList(),
    onClick: () -> Unit,
) = Box {
    val menu = rememberRightClickMenuState()
    MarkdownText(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
            .then(if (actions.isEmpty()) Modifier else Modifier.rightClickMenu(menu))
            .padding(horizontal = 8.dp, vertical = 6.dp),
        text = text,
        links = links,
    )
    if (actions.isNotEmpty()) RightClickMenu(state = menu, actions = actions)
}

/**
 * "Build this with the assistant" for each chunk of the page [name] holding Planned items, by the chunk's index: it starts
 * the writers' room on the item chosen. None while AI features are off, or outside a workspace.
 */
@Composable
private fun rememberBuildActions(name: String, text: String, chunks: List<PageChunks.Chunk>): Map<Int, List<ContextAction>> {
    val writersRoom = LocalWritersRoom.current?.takeIf { LocalIsAiEnabled.current } ?: return emptyMap()
    val label = stringResource(Res.string.action_build_with_assistant)
    val scope = rememberCoroutineScope()
    val items = remember(text) { PageText.plannedItemsOf(text) }
    return remember(items, chunks, writersRoom, label, name) {
        chunks.withIndex().associate { (index, chunk) ->
            val chunkItems = items.filter { it.line in chunk.lines }
            val start = { item: PageText.PlannedItem ->
                scope.launch { writersRoom(getString(Res.string.assistant_prompt_build_planned_item, name, item.text)) }
                Unit
            }
            index to when (chunkItems.size) {
                0 -> emptyList()
                1 -> listOf(ContextAction(label) { start(chunkItems.single()) })
                else -> listOf(ContextAction(label = label, children = chunkItems.map { item -> ContextAction(item.text) { start(item) } }))
            }
        }
    }
}

/**
 * Has the assistant make the game's story of the page [name], in the writers' room, once what is typed is saved ([onStart]). None
 * while AI features are off, or outside a workspace.
 */
@Composable
private fun MakeStoryButton(name: String, onStart: () -> Unit) {
    val writersRoom = LocalWritersRoom.current?.takeIf { LocalIsAiEnabled.current } ?: return
    val prompt = stringResource(Res.string.assistant_prompt_make_story, name)
    TextButton(
        onClick = {
            onStart()
            writersRoom(prompt)
        },
    ) {
        Text(stringResource(Res.string.page_make_story))
    }
}

/**
 * What the toolbar's Image menu and pasting offer for the page [state] edits, or null when the page can't take images
 * ([isShown]); an image goes at the end of the section being typed into as it is chosen, after what was typed is saved.
 */
@Composable
private fun rememberPageImageChoices(
    state: PageEditorState,
    sprites: List<String>,
    isShown: Boolean,
    onAddImage: (PageImageSource, section: String?) -> Unit,
): PageImageChoices? {
    val section = remember(state) { arrayOfNulls<String>(1) }
    return if (!isShown) {
        null
    } else {
        remember(state, sprites) {
            PageImageChoices(
                sprites = sprites,
                onStart = {
                    section[0] = state.currentSection()
                    // Saved first, so that the image is added to the page as typed, rather than ending the typing unsaved.
                    state.save()
                },
                onChoose = { source -> onAddImage(source, section[0]) },
            )
        }
    }
}

private const val SAVE_DELAY_IN_MILLISECONDS = 600L

/**
 * How long typing without a pause goes on before it is saved anyway.
 */
private const val LONGEST_UNSAVED_IN_MILLISECONDS = 5_000L
private val PAGE_WIDTH = 760.dp
