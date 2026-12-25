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

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.ui.components.ListItemKeys

/**
 * Which Event the type editor shows, kept as the Event's [ListItemKeys] key rather than its index, so it stays on the same
 * Event when Events are added, moved, or removed before it (by undo, redo, or the AI too), and moves nowhere when a command
 * is rejected.
 */
@Stable
internal class EventSelectionState {
    private val itemKeys = ListItemKeys<EventDefinition>()
    private var selectedKey by mutableStateOf<Long?>(null)
    private var pendingKey by mutableStateOf<Long?>(null)
    private var awaitedCopy by mutableStateOf<AwaitedCopy?>(null)
    private var lastShownIndex: Int? = null

    /**
     * The key of the Event whose name is to be opened for typing once it is shown ([rememberNameState]): one just added that is
     * known by its name, or one whose row was asked to rename it.
     */
    var keyToName by mutableStateOf<Long?>(null)
        private set

    /**
     * The keys of [events], index by index, following them from the previous version.
     */
    fun keysOf(events: List<EventDefinition>) = itemKeys.update(events)

    /**
     * Whether the Event of [key] was just added, so it is pointed out.
     */
    fun isRecentlyAdded(key: Long) = itemKeys.isRecentlyAdded(key)

    /**
     * Shows the Event of [key], whatever else was to be shown once it is there.
     */
    fun select(key: Long) {
        selectedKey = key
        awaitedCopy = null
        keyToName = null
    }

    /**
     * Shows the Event of [key] with its name opened for typing.
     */
    fun rename(key: Long) {
        select(key)
        keyToName = key
    }

    /**
     * The state of the [name] of the Event of [key] while it is shown, opened once if it is the one to be named.
     */
    @Composable
    fun rememberNameState(key: Long, name: String): RenamableNameState {
        val state = rememberRenamableNameState(name)
        val isToBeNamed = key == keyToName
        LaunchedEffect(state, isToBeNamed) {
            if (isToBeNamed) {
                state.isRenaming = true
                keyToName = null
            }
        }
        return state
    }

    /**
     * Shows the last of [events], the type's Events right after an add that appended one succeeded, once the Events shown
     * hold it: they may show it before the add's success arrives, or only after it, with other changes made since. One the
     * rest of the project knows by its name is to be named then ([keyToName]). Returns its key.
     */
    fun selectAdded(events: List<EventDefinition>): Long? = itemKeys.update(events).lastOrNull().also {
        pendingKey = it
        keyToName = it.takeIf { events.lastOrNull()?.storySubject != null }
    }

    /**
     * Shows the copy of [event] being added to the Events shown now, which have [keys], once they hold it. Another Event
     * added meanwhile isn't it, nor is one added later if the copy is refused after all ([forgetCopy]).
     */
    fun selectCopy(event: EventDefinition, keys: List<Long>) {
        awaitedCopy = AwaitedCopy(event, keys)
    }

    /**
     * Waits no longer for the copy of [event], which was refused.
     */
    fun forgetCopy(event: EventDefinition) {
        if (awaitedCopy?.event === event) awaitedCopy = null
    }

    /**
     * The index of the Event shown of [events], which have [keys], selecting the one [highlight] points at when it changes.
     */
    @Composable
    fun shownIndex(events: List<EventDefinition>, keys: List<Long>, highlight: ActorTypeHighlight?): Int? {
        val currentKeys by rememberUpdatedState(keys)
        LaunchedEffect(highlight?.key) {
            highlight?.eventIndex?.let(currentKeys::getOrNull)?.let(::select)
        }
        LaunchedEffect(keys, pendingKey) {
            pendingKey?.takeIf { it in keys }?.let {
                selectedKey = it
                pendingKey = null
            }
        }
        LaunchedEffect(keys, awaitedCopy) {
            awaitedCopy?.let { copy -> keys.indices.firstOrNull { keys[it] !in copy.keysBefore && copy.matches(events[it]) } }?.let { select(keys[it]) }
        }
        val index = selectedEventIndex(keys, selectedKey, lastShownIndex)
        SideEffect {
            lastShownIndex = index
            // Only when the selected Event is gone: an effect of this same composition may already have selected another.
            if (selectedKey !in keys) {
                selectedKey = index?.let(keys::get)
            }
        }
        return index
    }

    /**
     * A copy of [event] added to the Events with [keysBefore].
     */
    private class AwaitedCopy(val event: EventDefinition, val keysBefore: List<Long>) {
        /**
         * Whether [added] is the copy, which gets a name or a state of its own where those of [event] are taken.
         */
        fun matches(added: EventDefinition) = added.copy(name = event.name, routine = event.routine, state = event.state) == event
    }
}
