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

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.KeyChoice
import com.pandulapeter.kubrikoCreator.actors.KotlinWord
import com.pandulapeter.kubrikoCreator.actors.TimerNaming
import com.pandulapeter.kubrikoCreator.ui.LocalKotlinWordHistory
import com.pandulapeter.kubrikoCreator.ui.components.Accent
import com.pandulapeter.kubrikoCreator.ui.components.SearchableChoiceButton
import com.pandulapeter.kubrikoCreator.ui.theme.CreatorMotion
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.custom_event_choose
import kubriko.creator.generated.resources.event_none_selected
import kubriko.creator.generated.resources.event_while
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * The Blocks of the selected Event, in the order they run, under a header that also chooses the Event's key, other
 * Actor type, Timer, state, or the custom Event it receives, or renames its routine.
 *
 * @param rangeActions What the keys and menus do to the Blocks selected.
 * @param listIdentity What the Blocks belong to (the type and the Event), so that a change of it starts over instead of
 *   animating from the Blocks shown before, and leaves behind a name being typed in the header or the section above.
 * @param addedBlock The last Block added from the palette, which the list scrolls to so that it is seen.
 * @param notes What came of what was asked for here before, above the Blocks, or above what stands in for them.
 * @param eventSection The Event's own fields, which scroll away with the Blocks, however many there are.
 */
@Composable
internal fun EventBlocks(
    event: EventDefinition?,
    scope: BlockScope,
    onKeyChange: (KeyChoice) -> Unit,
    onTimerChange: (String) -> Unit,
    onTimerRename: (oldName: String, newName: String) -> Unit,
    onTimerDelete: (String) -> Unit,
    onRoutineRename: (oldName: String, newName: String) -> Unit,
    onStateChange: (String?) -> Unit,
    onOtherActorTypeChange: (String) -> Unit,
    onCustomEventChange: (String) -> Unit,
    dragState: BlockDragState,
    onBlockChange: (blockIndex: Int, BlockDefinition) -> Unit,
    rangeActions: BlockRangeActions,
    modifier: Modifier = Modifier,
    highlight: ActorTypeHighlight? = null,
    listIdentity: Any? = null,
    addedBlock: AddedBlock? = null,
    lists: EditorLists = rememberEditorLists(),
    notes: @Composable () -> Unit = {},
    eventSection: @Composable (EventDefinition) -> Unit = {},
) = Column(
    modifier = modifier,
) {
    if (event == null) {
        EditorNotes(notes = notes)
        Text(
            modifier = Modifier.padding(16.dp),
            text = stringResource(Res.string.event_none_selected),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        return@Column
    }
    key(listIdentity) {
        val listState = rememberLazyListState()
        val list = rememberBlockListState(listState, lists)
        lists.Blocks(list.focus)
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = 36.dp).padding(start = 12.dp, end = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                modifier = Modifier.size(16.dp),
                painter = painterResource(event.type.icon),
                contentDescription = null,
                tint = Accent.EVENT.color,
            )
            Text(
                text = stringResource(event.type.title),
                style = MaterialTheme.typography.titleSmall,
            )
            when (event.type) {
                EventType.KEY_PRESSED, EventType.KEY_RELEASED, EventType.KEY_HELD -> KeyChoiceButton(
                    key = event.key ?: KeyChoice.SPACE,
                    onSelected = onKeyChange,
                )
                EventType.TIMER_FINISHED -> (event.timer ?: TimerNaming.DEFAULT_NAME).let { timer ->
                    TimerChoice(
                        timer = timer,
                        timerNames = scope.timerNames,
                        onSelected = onTimerChange,
                        onRename = { onTimerRename(timer, it) },
                        onDelete = { onTimerDelete(timer) },
                    )
                }
                EventType.COLLISION, EventType.ACTOR_ADDED, EventType.ACTOR_REMOVED -> ActorTypeChoice(
                    actorType = event.otherActorType.orEmpty(),
                    actorTypeNames = scope.actorTypeNames,
                    onSelected = onOtherActorTypeChange,
                )
                EventType.CUSTOM_EVENT -> CustomEventChoice(event.customEvent.orEmpty(), scope.customEvents.keys.sorted(), scope.kotlinEvents, onCustomEventChange)
                EventType.STATE_STARTED, EventType.STATE_ENDED, EventType.STATE_ROUTINE -> StateChoice(event.state.orEmpty(), scope.stateNames, onStateChange)
                EventType.ROUTINE -> event.routine.orEmpty().let { routine -> RoutineName(routine, scope.routineNames, scope.typeName, onRename = { onRoutineRename(routine, it) }) }
                else -> Unit
            }
            if (event.type.canBeLimitedToState && (scope.stateNames.isNotEmpty() || event.state != null)) {
                Text(
                    text = stringResource(Res.string.event_while),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                StateChoice(event.state.orEmpty(), scope.stateNames, { onStateChange(it.ifEmpty { null }) }, isEveryStateOffered = true)
            }
        }
        val dividerColor by animateColorAsState(
            targetValue = if (listState.canScrollBackward) MaterialTheme.colorScheme.outlineVariant else Color.Transparent,
            animationSpec = CreatorMotion.short(),
        )
        HorizontalDivider(color = dividerColor)
        EditorNotes {
            ListNote(list.note, onDone = list::dismissNote)
            notes()
        }
        BlockList(
            blocks = event.blocks,
            listState = listState,
            list = list,
            scope = remember(scope, event) { scope.forEvent(event) },
            dragState = dragState,
            onBlockChange = onBlockChange,
            rangeActions = rangeActions,
            highlight = highlight,
            addedBlock = addedBlock,
            section = { eventSection(event) },
        )
    }
}

/**
 * A Block just added at [index] of the Event of [eventKey]; a class rather than a data class, so another one added at the same
 * place is another one.
 */
internal class AddedBlock(val eventKey: Long, val index: Int) {
    /**
     * Whether the list has scrolled to it, which it does once, not each time its Event is shown again.
     */
    var isShown = false
}

/**
 * Which of the project's custom Events [customEvents], or of the hand-written parent's [kotlinEvents], an Event receives.
 */
@Composable
private fun CustomEventChoice(
    customEvent: String,
    customEvents: List<String>,
    kotlinEvents: List<KotlinWord>,
    onSelected: (String) -> Unit,
) {
    val titles = customEvents.associateWith { it } + kotlinEvents.associate { it.qualifiedName to it.title }
    SearchableChoiceButton(
        label = when {
            isMissingChoice(customEvent, titles.keys.toList()) -> missingChoiceLabel(LocalKotlinWordHistory.current.sentenceOf(customEvent) ?: customEvent)
            else -> titles[customEvent] ?: stringResource(Res.string.custom_event_choose)
        },
        options = titles.keys.toList(),
        optionText = { titles.getValue(it) },
        onSelected = onSelected,
        isMissing = isMissingChoice(customEvent, titles.keys.toList()),
    )
}
