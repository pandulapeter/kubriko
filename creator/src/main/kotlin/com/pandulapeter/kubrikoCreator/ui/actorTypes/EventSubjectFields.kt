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

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.KeyChoice
import com.pandulapeter.kubrikoCreator.actors.KotlinWord
import com.pandulapeter.kubrikoCreator.actors.TimerNaming
import com.pandulapeter.kubrikoCreator.ui.LocalKotlinWordHistory
import com.pandulapeter.kubrikoCreator.ui.components.SearchableChoiceButton
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.custom_event_choose
import kubriko.creator.generated.resources.event_while
import org.jetbrains.compose.resources.stringResource

/**
 * What changes when an Event happens.
 */
internal class EventSubjectChanges(
    val onKeyChange: (KeyChoice) -> Unit = {},
    val onTimerChange: (String) -> Unit = {},
    val onTimerRename: (oldName: String, newName: String) -> Unit = { _, _ -> },
    val onTimerDelete: (String) -> Unit = {},
    val onRoutineRename: (oldName: String, newName: String) -> Unit = { _, _ -> },
    val onStateChange: (String?) -> Unit = {},
    val onOtherActorTypeChange: (String) -> Unit = {},
    val onCustomEventChange: (String) -> Unit = {},
)

/**
 * What makes the Event at [eventIndex] happen, changed through [this].
 */
internal fun BlockTypeEditorActions.subjectChangesOf(eventIndex: Int) = EventSubjectChanges(
    onKeyChange = { setEventKey(eventIndex, it) },
    onTimerChange = { setEventTimer(eventIndex, it) },
    onTimerRename = ::renameTimer,
    onTimerDelete = ::deleteTimer,
    onRoutineRename = ::renameRoutine,
    onStateChange = { setEventState(eventIndex, it) },
    onOtherActorTypeChange = { setEventOtherActorType(eventIndex, it) },
    onCustomEventChange = { setEventCustomEvent(eventIndex, it) },
)

/**
 * The fields saying when [event] happens, one after the other in the caller's row: its key, other Actor type, Timer, state, or
 * the custom Event it receives, or its routine's name, and the state it is limited to.
 */
@Composable
internal fun EventSubjectFields(event: EventDefinition, scope: BlockScope, changes: EventSubjectChanges) {
    when (event.type) {
        EventType.KEY_PRESSED, EventType.KEY_RELEASED, EventType.KEY_HELD -> KeyChoiceButton(
            key = event.key ?: KeyChoice.SPACE,
            onSelected = changes.onKeyChange,
        )
        EventType.TIMER_FINISHED -> (event.timer ?: TimerNaming.DEFAULT_NAME).let { timer ->
            TimerChoice(
                timer = timer,
                timerNames = scope.timerNames,
                onSelected = changes.onTimerChange,
                onRename = { changes.onTimerRename(timer, it) },
                onDelete = { changes.onTimerDelete(timer) },
            )
        }
        EventType.COLLISION, EventType.ACTOR_ADDED, EventType.ACTOR_REMOVED -> ActorTypeChoice(
            actorType = event.otherActorType.orEmpty(),
            actorTypeNames = scope.actorTypeNames,
            onSelected = changes.onOtherActorTypeChange,
        )
        EventType.CUSTOM_EVENT -> CustomEventChoice(event.customEvent.orEmpty(), scope.customEvents.keys.sorted(), scope.kotlinEvents, changes.onCustomEventChange)
        EventType.STATE_STARTED, EventType.STATE_ENDED, EventType.STATE_ROUTINE -> StateChoice(event.state.orEmpty(), scope.stateNames, changes.onStateChange)
        EventType.ROUTINE -> event.routine.orEmpty().let { routine -> RoutineName(routine, scope.routineNames, scope.typeName, onRename = { changes.onRoutineRename(routine, it) }) }
        else -> Unit
    }
    if (event.type.canBeLimitedToState && (scope.stateNames.isNotEmpty() || event.state != null)) {
        Text(
            text = stringResource(Res.string.event_while),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        StateChoice(event.state.orEmpty(), scope.stateNames, { changes.onStateChange(it.ifEmpty { null }) }, isEveryStateOffered = true)
    }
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
