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

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.ListedRule
import com.pandulapeter.kubrikoCreator.actors.RuleGroup
import com.pandulapeter.kubrikoCreator.ui.components.Accent
import com.pandulapeter.kubrikoCreator.ui.components.ContextAction
import com.pandulapeter.kubrikoCreator.ui.components.DragPreviewChip
import com.pandulapeter.kubrikoCreator.ui.components.ListItemKeys
import com.pandulapeter.kubrikoCreator.ui.components.PanelHeader
import com.pandulapeter.kubrikoCreator.ui.components.RowActionsButton
import com.pandulapeter.kubrikoCreator.ui.components.WithTooltip
import com.pandulapeter.kubrikoCreator.ui.components.fullBleed
import com.pandulapeter.kubrikoCreator.ui.components.hoverReveal
import com.pandulapeter.kubrikoCreator.ui.components.rememberHoverRevealState
import com.pandulapeter.kubrikoCreator.ui.components.rememberRightClickMenuState
import com.pandulapeter.kubrikoCreator.ui.components.revealedWhen
import com.pandulapeter.kubrikoCreator.ui.components.rightClickMenu
import com.pandulapeter.kubrikoCreator.ui.rememberLast
import com.pandulapeter.kubrikoCreator.ui.theme.CreatorMotion
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.action_more_options
import kubriko.creator.generated.resources.action_move_down
import kubriko.creator.generated.resources.action_move_up
import kubriko.creator.generated.resources.ic_list
import kubriko.creator.generated.resources.ic_move_down
import kubriko.creator.generated.resources.ic_move_up
import kubriko.creator.generated.resources.rules
import kubriko.creator.generated.resources.rules_empty
import kubriko.creator.generated.resources.rules_group
import kubriko.creator.generated.resources.rules_group_empty
import kubriko.creator.generated.resources.rules_group_none
import kubriko.creator.generated.resources.rules_of_parent
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * The rules of [definition] in the order its Actors read them, by group ([RuleList][com.pandulapeter.kubrikoCreator.actors.RuleList]),
 * each as what it switches to and when, opening its Event when clicked and moving by a drag or its menu.
 *
 * @param parent The parent whose rules a Run the parent's Event Block, or a group without rules of its own, stands for.
 * @param scrollState The lazy list the section is an item of, which scrolls while a rule is held near its edges.
 * @param scope What says how the custom Blocks the rules check read.
 * @param onMoved Moves a rule where [RuleDrops] said it can go.
 */
@Composable
internal fun RulesSection(
    groups: List<RuleGroup>,
    definition: ActorTypeDefinition,
    parent: String?,
    selectedEventIndex: Int?,
    onRuleSelected: (eventIndex: Int) -> Unit,
    onMoved: (ListedRule, RuleDrop) -> Unit,
    scrollState: LazyListState,
    scope: BlockScope = BlockScope(definition.name),
) = Column {
    val sentences = rememberSentenceWriter(scope)
    PanelHeader(icon = Res.drawable.ic_list, accent = Accent.EVENT, title = stringResource(Res.string.rules))
    val rules = remember(groups) { groups.flatMap(RuleGroup::rules) }
    val drops = remember(rules, definition) { RuleDrops(rules, definition) }
    val currentRules by rememberUpdatedState(rules)
    val currentDrops by rememberUpdatedState(drops)
    val currentOnMoved by rememberUpdatedState(onMoved)
    val itemKeys = remember { ListItemKeys<WrittenRule>() }
    val keys = remember(itemKeys, rules, definition) { itemKeys.update(rules.map { WrittenRule.of(it, definition) }) }
    val currentKeys by rememberUpdatedState(keys)
    val dragState = remember {
        ListDragState<Long>(
            onDrop = { key, gap ->
                val index = currentKeys.indexOf(key)
                if (index >= 0) currentDrops.of(index, gap)?.let { currentOnMoved(currentRules[index], it) }
            },
        )
    }
    val spans = remember { HashMap<Int, ClosedFloatingPointRange<Float>>() }
    dragState.laidOutRows = { LaidOutRows(0, currentRules.indices.mapNotNull(spans::get)) }
    val draggedIndex = dragState.dragged?.let(keys::indexOf)?.takeIf { it >= 0 }
    val dropGap = draggedIndex?.let { dragged -> dragState.gap?.takeIf { drops.of(dragged, it) != null } }
    Box(
        modifier = Modifier.scrolledListDropTarget(dragState, scrollState),
    ) {
        // Animating the size clips to it, so the padding is inside for the rows to reach the pane's edges.
        Column(modifier = Modifier.animateContentSize(CreatorMotion.medium()).padding(horizontal = 12.dp, vertical = 4.dp)) {
            val arrivals = rememberArrivals()
            val hasNone = groups.none { it.rules.isNotEmpty() || it.inheritedFrom != null }
            if (hasNone) RulesHint(Res.string.rules_empty)
            val showsGroups = groups.size > 1 || groups.any { it.group != null }
            groups.forEach { group ->
                if (showsGroups) RuleGroupHeading(group.group)
                group.inheritedFrom?.let { parent -> InheritedRulesRow(parent) }
                if (showsGroups && !hasNone && group.rules.isEmpty() && group.inheritedFrom == null) RulesHint(Res.string.rules_group_empty)
                group.rules.forEach { rule ->
                    val index = rules.indexOf(rule)
                    val blocks = definition.events[rule.eventIndex].blocks
                    key(keys[index]) {
                        RuleRow(
                            modifier = Modifier.fadesInOnArrival(arrivals).onGloballyPositioned { spans[index] = it.boundsInRoot().let { bounds -> bounds.top..bounds.bottom } },
                            title = rule.titleIn(blocks, parent, sentences),
                            conditions = rule.conditionsIn(blocks, sentences),
                            key = keys[index],
                            isSelected = rule.eventIndex == selectedEventIndex,
                            dragState = dragState,
                            isDropAbove = dropGap == index,
                            isDropBelow = dropGap == rules.size && index == rules.lastIndex,
                            onClick = { onRuleSelected(rule.eventIndex) },
                            nearestDrops = if (rules.size > 1) ({ drops.nearestOf(index) }) else null,
                            onMoved = { drop -> onMoved(rule, drop) },
                        )
                    }
                }
            }
        }
        draggedIndex?.let(rules::getOrNull)?.let { dragged ->
            DragPreviewChip(
                modifier = Modifier.matchParentSize(),
                pointer = { dragState.pointer },
                icon = Res.drawable.ic_list,
                tint = Accent.EVENT.color,
                text = dragged.titleIn(definition.events[dragged.eventIndex].blocks, parent, sentences),
            )
        }
    }
}

/**
 * A rule by what it says rather than by where it is, which changes for every rule after one added or removed.
 */
private data class WrittenRule(
    val group: String?,
    val block: BlockDefinition,
    val sections: List<Pair<BlockDefinition, Boolean>>,
) {
    companion object {
        fun of(rule: ListedRule, definition: ActorTypeDefinition): WrittenRule {
            val event = definition.events[rule.eventIndex]
            return WrittenRule(event.group, event.blocks[rule.blockIndex], rule.sections.map { event.blocks[it.index] to it.isOtherwise })
        }
    }
}

@Composable
private fun RulesHint(text: StringResource) = Text(
    text = stringResource(text),
    style = MaterialTheme.typography.bodySmall,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
)

@Composable
private fun RuleGroupHeading(group: String?) = Text(
    modifier = Modifier.padding(top = 8.dp, bottom = 2.dp),
    text = group?.let { stringResource(Res.string.rules_group, it) } ?: stringResource(Res.string.rules_group_none),
    style = MaterialTheme.typography.labelSmall,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
)

@Composable
private fun InheritedRulesRow(parent: String) = Text(
    modifier = Modifier.heightIn(min = 32.dp).padding(vertical = 6.dp),
    text = stringResource(Res.string.rules_of_parent, parent),
    style = MaterialTheme.typography.bodyMedium,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
)

/**
 * One rule.
 *
 * @param nearestDrops Where the rule can be moved up and down to, asked only while its menu is open, or null when it is the
 *   only one.
 */
@Composable
private fun RuleRow(
    title: String,
    conditions: String,
    key: Long,
    isSelected: Boolean,
    dragState: ListDragState<Long>,
    isDropAbove: Boolean,
    isDropBelow: Boolean,
    onClick: () -> Unit,
    nearestDrops: (() -> NearestRuleDrops)?,
    onMoved: (RuleDrop) -> Unit,
    modifier: Modifier = Modifier,
) {
    val hover = rememberHoverRevealState()
    val menu = rememberRightClickMenuState()
    val nearest = rememberLast(if (menu.isOpen) nearestDrops?.invoke() else null)
    val actions = if (nearestDrops == null) {
        emptyList()
    } else {
        listOf(
            ContextAction(stringResource(Res.string.action_move_up), Res.drawable.ic_move_up, isEnabled = nearest?.up != null) { nearest?.up?.let(onMoved) },
            ContextAction(stringResource(Res.string.action_move_down), Res.drawable.ic_move_down, isEnabled = nearest?.down != null) { nearest?.down?.let(onMoved) },
        )
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 36.dp)
            .alpha(if (dragState.dragged == key) 0.4f else 1f)
            .fullBleed(12.dp)
            .then(if (isSelected) Modifier.background(Accent.EVENT.container) else Modifier)
            .dropLines(isDropAbove, isDropBelow)
            .listDragSource(dragState) { key }
            .clickable { if (!dragState.isClickAfterDrag) onClick() }
            .hoverReveal(hover)
            .rightClickMenu(menu)
            .padding(start = 12.dp, end = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f).padding(vertical = 4.dp)) {
            Text(text = title, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            var isCut by remember { mutableStateOf(false) }
            val text = @Composable {
                Text(
                    text = conditions,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    onTextLayout = { isCut = it.hasVisualOverflow },
                )
            }
            if (isCut) WithTooltip(label = conditions, content = text) else text()
        }
        if (actions.isNotEmpty()) {
            RowActionsButton(
                modifier = Modifier.revealedWhen(hover.isActive || menu.isOpen),
                menu = menu,
                actions = actions,
                label = Res.string.action_more_options,
            )
        }
    }
}
