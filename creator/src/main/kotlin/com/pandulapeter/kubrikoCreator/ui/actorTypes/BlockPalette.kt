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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockKind
import com.pandulapeter.kubrikoCreator.actors.BlockTypeKind
import com.pandulapeter.kubrikoCreator.actors.CustomBlockResult
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.sentences.SentenceWriter
import com.pandulapeter.kubrikoCreator.myBlocks.MyBlocks
import com.pandulapeter.kubrikoCreator.ui.components.IconActionButton
import com.pandulapeter.kubrikoCreator.ui.components.PanelHeader
import com.pandulapeter.kubrikoCreator.ui.components.RowActionsButton
import com.pandulapeter.kubrikoCreator.ui.components.WithTooltip
import com.pandulapeter.kubrikoCreator.ui.components.accentEdge
import com.pandulapeter.kubrikoCreator.ui.components.flashBackground
import com.pandulapeter.kubrikoCreator.ui.components.hoverReveal
import com.pandulapeter.kubrikoCreator.ui.components.rememberFlashStrength
import com.pandulapeter.kubrikoCreator.ui.components.rememberHoverRevealState
import com.pandulapeter.kubrikoCreator.ui.components.rememberRightClickMenuState
import com.pandulapeter.kubrikoCreator.ui.components.revealedWhen
import com.pandulapeter.kubrikoCreator.ui.components.rightClickMenu
import com.pandulapeter.kubrikoCreator.ui.text
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.block_category_my_blocks
import kubriko.creator.generated.resources.block_palette
import kubriko.creator.generated.resources.block_palette_custom_blocks_none
import kubriko.creator.generated.resources.block_palette_drag_hint
import kubriko.creator.generated.resources.block_palette_elsewhere
import kubriko.creator.generated.resources.block_palette_elsewhere_hint
import kubriko.creator.generated.resources.block_palette_hint
import kubriko.creator.generated.resources.block_palette_search_none
import kubriko.creator.generated.resources.block_palette_works_in_custom_block
import kubriko.creator.generated.resources.block_palette_works_in_event
import kubriko.creator.generated.resources.block_palette_works_in_routine
import kubriko.creator.generated.resources.block_palette_works_with_other
import kubriko.creator.generated.resources.ic_block
import kubriko.creator.generated.resources.ic_my_blocks
import kubriko.creator.generated.resources.kotlin_word_actions
import kubriko.creator.generated.resources.my_block_actions
import kubriko.creator.generated.resources.my_blocks_none_here
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * The Blocks the selected Event of a type of [typeKind] can use (a Result Block only in a custom Block with that
 * [result]); clicking one adds it to the end of the Event. Each of
 * [customBlocks] is offered as a call in its category, and in the Custom Blocks one, which lists them all. The timer
 * Blocks are offered only where Blocks [takesTimers], which the project's own custom Blocks don't, and
 * the Blocks about the other Actor only if a place in the Event [hasOther], and those that take time only where something
 * [canWait] for them. A tab shows one category at a time, the one last chosen in [state], and the search finds Blocks in all
 * of them, and, after those, what the type has only [elsewhere], each saying where it works, which [onElsewhereSelected] adds there.
 * What no title matches is read as a sentence, whose Blocks [sentences] finds, with the values typed.
 * The user's own Blocks have a tab whenever there are any ([hasMyBlocks]), even if none can go into the Event, and
 * [unreadableMyBlocks] are named there, since they aren't offered.
 * How a Block gets into the Event lights up once for each new [hintFlashKey]. Where there is little height, everything but the
 * search scrolls with the Blocks, which would have no room left otherwise; that hint is above them then once it lit up, until another
 * Event is shown ([eventKey]), so that it is seen and nothing moves under the pointer as the first Block is added.
 */
@Composable
internal fun BlockPalette(
    eventType: EventType?,
    result: CustomBlockResult?,
    typeKind: BlockTypeKind,
    customBlocks: List<CallableCustomBlock>,
    dragState: BlockDragState,
    onBlockSelected: (BlockDefinition) -> Unit,
    modifier: Modifier = Modifier,
    takesTimers: Boolean = true,
    hasOther: Boolean = false,
    canWait: Boolean = true,
    state: PaletteState = remember { PaletteState() },
    elsewhere: @Composable () -> BlocksElsewhere = { BlocksElsewhere() },
    onElsewhereSelected: (BlockElsewhere) -> Unit = {},
    hintFlashKey: Any? = null,
    eventKey: Any? = null,
    sentences: TypedSentences? = null,
    hasMyBlocks: Boolean = false,
    unreadableMyBlocks: List<MyBlocks.Unreadable> = emptyList(),
) = BoxWithConstraints(
    modifier = modifier,
    propagateMinConstraints = true,
) {
    val isShort = maxHeight < SHORT_HEIGHT
    Column {
        PanelHeader(
            icon = Res.drawable.ic_block,
            title = stringResource(Res.string.block_palette),
        )
        if (eventType == null) {
            Text(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                text = stringResource(Res.string.block_palette_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            return@Column
        }
        val isMyBlocksShown = hasMyBlocks || unreadableMyBlocks.isNotEmpty()
        val tabs = remember(eventType, typeKind, customBlocks, takesTimers, hasOther, isMyBlocksShown) { PaletteTab.availableIn(eventType, typeKind, customBlocks, takesTimers, hasOther, isMyBlocksShown) }
        val entriesOf = { tab: PaletteTab -> paletteEntriesOf(tab, eventType, typeKind, customBlocks, result, hasOther, canWait) }
        val hintFlash = rememberFlashStrength(hintFlashKey)
        val hint = @Composable {
            Text(
                modifier = Modifier.fillMaxWidth().flashBackground(hintFlash).padding(12.dp),
                text = stringResource(Res.string.block_palette_drag_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        val listed = ListedHint(hint, flashKey = hintFlashKey, isFirst = rememberIsHintFirst(eventKey, hintFlashKey)).takeIf { isShort }
        PaletteSearchField(state.query, onQueryChange = { state.query = it })
        if (state.query.isBlank()) {
            val tab = state.shownOf(tabs, eventType)
            val category = @Composable {
                CategoryTabs(
                    tabs = tabs,
                    selected = tab,
                    onSelected = { state.requested = it.key },
                )
                Text(
                    modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 6.dp, bottom = 2.dp),
                    text = tab.title(),
                    style = MaterialTheme.typography.labelLarge,
                    color = tab.accent.color,
                )
                if (tab == PaletteTab.MyBlocks) MyBlocksUnreadable(unreadableMyBlocks)
            }
            if (!isShort) category()
            PaletteEntries(
                blocks = remember(tab, eventType, result, typeKind, customBlocks, hasOther, canWait) { entriesOf(tab).map { PaletteBlock(it, tab) } },
                shownKey = tab,
                isCategoryShown = false,
                category = category.takeIf { isShort },
                noneText = if (tab == PaletteTab.MyBlocks) Res.string.my_blocks_none_here else Res.string.block_palette_custom_blocks_none,
                customBlocks = customBlocks,
                dragState = dragState,
                onBlockSelected = onBlockSelected,
                hint = listed,
            )
        } else {
            val blocksElsewhere = elsewhere()
            val offered = remember(tabs, eventType, result, typeKind, customBlocks, hasOther, canWait) { blocksOfEveryTab(tabs, entriesOf) }
            val offeredElsewhere = blocksElsewhere.blocks.map { it.found }
            val titled = matchingBlocks(state.query, offered, customBlocks)
            val titledElsewhere = matchingBlocks(state.query, offeredElsewhere, blocksElsewhere.customBlocks)
            val typed = remember(state.query, sentences, titled.isEmpty() && titledElsewhere.isEmpty()) { if (titled.isEmpty() && titledElsewhere.isEmpty()) sentences?.matching(state.query).orEmpty() else emptyList() }
            PaletteEntries(
                blocks = titled.ifEmpty { typedAmong(typed, offered) },
                shownKey = state.query,
                isCategoryShown = true,
                noneText = Res.string.block_palette_search_none,
                customBlocks = customBlocks,
                dragState = dragState,
                onBlockSelected = onBlockSelected,
                hint = listed,
                elsewhere = BlocksElsewhere(
                    blocks = titledElsewhere.ifEmpty { typedAmong(typed, offeredElsewhere) }
                        .map { match -> blocksElsewhere.blocks.first { it.found.isLike(match.block) }.copy(found = match) },
                    customBlocks = blocksElsewhere.customBlocks,
                ),
                writer = sentences?.writer,
                onElsewhereSelected = onElsewhereSelected,
            )
        }
        if (!isShort) hint()
    }
}

/**
 * Whether the hint lit up since the Event of [eventKey] is shown.
 */
@Composable
private fun rememberIsHintFirst(eventKey: Any?, hintFlashKey: Any?): Boolean {
    var isFirst by remember(eventKey) { mutableStateOf(false) }
    if (hintFlashKey != null) isFirst = true
    return isFirst
}

/**
 * How a Block gets into the Event ([content]) among the Blocks, above them if it [isFirst], where each new [flashKey] scrolls to it.
 */
private class ListedHint(val content: @Composable () -> Unit, val flashKey: Any?, val isFirst: Boolean)

/**
 * The [blocks] under each other, each named by its category when [isCategoryShown], and under them the ones that work only
 * [elsewhere], or [noneText] without any of either; another [shownKey] starts again from the first. The [category] shown and
 * the [hint] scroll with them when they are given.
 */
@Composable
private fun ColumnScope.PaletteEntries(
    blocks: List<PaletteBlock>,
    shownKey: Any,
    isCategoryShown: Boolean,
    noneText: StringResource,
    customBlocks: List<CallableCustomBlock>,
    dragState: BlockDragState,
    onBlockSelected: (BlockDefinition) -> Unit,
    elsewhere: BlocksElsewhere = BlocksElsewhere(),
    onElsewhereSelected: (BlockElsewhere) -> Unit = {},
    writer: SentenceWriter? = null,
    category: (@Composable () -> Unit)? = null,
    hint: ListedHint? = null,
) {
    @Composable
    fun titleOf(found: PaletteBlock, callable: List<CallableCustomBlock>) =
        if (found.isTyped && writer != null) AnnotatedString(writer.sentenceOf(found.block).text()) else paletteTitleOf(found.block, callable)

    val listState = rememberLazyListState()
    // Not a list of its own for each, which would take the keyboard's focus from the category just chosen.
    var listedKey by remember { mutableStateOf(shownKey) }
    if (listedKey != shownKey) {
        listedKey = shownKey
        listState.requestScrollToItem(0)
    }
    LaunchedEffect(hint?.flashKey) { if (hint?.flashKey != null) listState.requestScrollToItem(0) }
    LazyColumn(
        modifier = Modifier.weight(1f, fill = false),
        state = listState,
    ) {
        hint?.takeIf { it.isFirst }?.let { item(key = FIRST_HINT_KEY) { it.content() } }
        category?.let { item(key = CATEGORY_KEY) { Column { it() } } }
        if (blocks.isEmpty() && elsewhere.blocks.isEmpty()) {
            item {
                Text(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                    text = stringResource(noneText),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        items(blocks) { found ->
            val block = found.block
            key(shownKey) {
                PaletteEntry(
                    block = block,
                    title = titleOf(found, customBlocks),
                    note = if (isCategoryShown) found.tab.title() else null,
                    customBlocks = customBlocks,
                    dragState = dragState,
                    onClick = { if (!dragState.isClickAfterDrag) onBlockSelected(block) },
                )
            }
        }
        if (elsewhere.blocks.isNotEmpty()) {
            item {
                ElsewhereHeader()
            }
        }
        items(elsewhere.blocks) { match ->
            key(shownKey) {
                PaletteEntry(
                    block = match.found.block,
                    title = titleOf(match.found, elsewhere.customBlocks),
                    note = match.place.text(),
                    customBlocks = elsewhere.customBlocks,
                    dragState = null,
                    onClick = { onElsewhereSelected(match) },
                )
            }
        }
        hint?.takeUnless { it.isFirst }?.let { item(key = LAST_HINT_KEY) { it.content() } }
    }
}

/**
 * What sets the Blocks other Events take apart from the ones the Event shown does.
 */
@Composable
private fun ElsewhereHeader() = Column(
    modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 4.dp),
) {
    Text(
        text = stringResource(Res.string.block_palette_elsewhere),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Text(
        text = stringResource(Res.string.block_palette_elsewhere_hint),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun BlockPlace.text() = when (this) {
    BlockPlace.AmongActors -> stringResource(Res.string.block_palette_works_with_other)
    is BlockPlace.Event -> when {
        result != null -> stringResource(Res.string.block_palette_works_in_custom_block)
        type.isRoutine -> stringResource(Res.string.block_palette_works_in_routine)
        type == EventType.COLLISION -> stringResource(Res.string.block_palette_works_with_other)
        else -> stringResource(Res.string.block_palette_works_in_event, stringResource(type.title))
    }
}

@Composable
private fun CategoryTabs(
    tabs: List<PaletteTab>,
    selected: PaletteTab,
    onSelected: (PaletteTab) -> Unit,
) = FlowRow(
    modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp),
    horizontalArrangement = Arrangement.Start,
) {
    val faces = remember(tabs) { ownTabFaces(tabs.filterIsInstance<PaletteTab.Own>()) }
    tabs.forEach { tab ->
        val isSelected = tab == selected
        val tabModifier = Modifier
            .clip(MaterialTheme.shapes.small)
            .background(if (isSelected) tab.accent.container else Color.Transparent)
            .semantics { this.selected = isSelected }
        val tint = if (isSelected) tab.accent.color else tab.accent.color.copy(alpha = 0.85f)
        when (tab) {
            is PaletteTab.BuiltIn -> IconActionButton(modifier = tabModifier, icon = tab.category.icon, label = tab.title(), onClick = { onSelected(tab) }, tint = tint)
            PaletteTab.MyBlocks -> IconActionButton(modifier = tabModifier, icon = Res.drawable.ic_my_blocks, label = tab.title(), onClick = { onSelected(tab) }, tint = tint)
            is PaletteTab.Own -> OwnCategoryTab(modifier = tabModifier, name = tab.name, face = faces.getValue(tab), tint = tint, onClick = { onSelected(tab) })
        }
    }
}

/**
 * The tab of a category of the project's own, which has no icon, so it is known by the first letters of its [name].
 */
@Composable
private fun OwnCategoryTab(
    name: String,
    face: String,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) = WithTooltip(
    label = name,
    modifier = modifier,
) {
    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(MaterialTheme.shapes.small)
            .clickable(role = Role.Button, onClick = onClick)
            .clearAndSetSemantics { contentDescription = name },
        contentAlignment = Alignment.Center,
    ) {
        Text(text = face, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = tint, maxLines = 1)
    }
}

private val PaletteTab.accent
    get() = when (this) {
        is PaletteTab.BuiltIn -> category.accent
        is PaletteTab.Own, PaletteTab.MyBlocks -> BlockCategory.CUSTOM.accent
    }

@Composable
private fun PaletteTab.title() = when (this) {
    is PaletteTab.BuiltIn -> stringResource(category.title)
    is PaletteTab.Own -> name
    PaletteTab.MyBlocks -> stringResource(Res.string.block_category_my_blocks)
}

/**
 * A Block of the palette, a chip in its category's color like the card it becomes: a click adds it at the end of the
 * selected Event, a drag puts it where it is dropped. It reads as its [title]; one found by a
 * search says in a [note] which category it is in, or where it works, faded and without a [dragState], if the Event can't have it.
 */
@Composable
private fun PaletteEntry(
    block: BlockDefinition,
    title: AnnotatedString,
    note: String?,
    customBlocks: List<CallableCustomBlock>,
    dragState: BlockDragState?,
    onClick: () -> Unit,
) {
    val callable = (block as? BlockDefinition.CallBlock)?.let { call -> customBlocks.firstOrNull { it.isCalledBy(call) } }
    val actions = if (callable?.isMyBlock == true) myBlockActions(callable.signature.name) else callable?.signature?.word?.let { kotlinWordActions(it) }.orEmpty()
    val accentAlpha = if (dragState == null) ELSEWHERE_ALPHA else 1f
    val hover = rememberHoverRevealState()
    val menu = rememberRightClickMenuState()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 2.dp)
            .clip(MaterialTheme.shapes.small)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .accentEdge(blockAccent(block, customBlocks).color.copy(alpha = accentAlpha))
            .heightIn(min = 32.dp)
            .hoverReveal(hover)
            .then(if (actions.isEmpty()) Modifier else Modifier.rightClickMenu(menu))
            .then(if (dragState == null) Modifier else Modifier.listDragSource(dragState) { DraggedBlock.New(block) })
            .clickable(onClick = onClick)
            .padding(start = 12.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            modifier = Modifier.size(16.dp),
            painter = painterResource(blockIcon(block, customBlocks)),
            contentDescription = null,
            tint = blockAccent(block, customBlocks).color.copy(alpha = accentAlpha),
        )
        Column(
            modifier = Modifier.weight(1f),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                color = if (dragState == null) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
            )
            if (note != null) {
                Text(
                    text = note,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (actions.isNotEmpty()) RowActionsButton(menu, actions, if (callable?.isMyBlock == true) Res.string.my_block_actions else Res.string.kotlin_word_actions, Modifier.revealedWhen(hover.isActive))
    }
}

private const val ELSEWHERE_ALPHA = 0.85f
private const val FIRST_HINT_KEY = "first hint"
private const val CATEGORY_KEY = "category"
private const val LAST_HINT_KEY = "last hint"

/**
 * How low the palette is when what is around its Blocks would leave them no more than a few rows.
 */
private val SHORT_HEIGHT = 400.dp

/**
 * What [block] is called in the palette: its kind, or for a call, the custom Block it calls as it reads.
 */
@Composable
internal fun paletteTitleOf(block: BlockDefinition, customBlocks: List<CallableCustomBlock>): AnnotatedString =
    (block as? BlockDefinition.CallBlock)?.let { call -> customBlocks.firstOrNull { it.isCalledBy(call) } }?.let { readingOf(it) }
        ?: AnnotatedString(stringResource(BlockKind.of(block).title))
