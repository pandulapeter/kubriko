/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands

import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.FollowedType
import com.pandulapeter.kubrikoCreator.actors.ProjectCustomBlocks

/**
 * The edits the user asked for in the types' editors and that were made, for the next one asked for before they showed: it is
 * about what is shown with those edits on it ([rebased]), so that only what someone else changed meanwhile is a change it didn't
 * know of.
 */
internal class UserEdits {
    private val shown = ArrayDeque<Shown>()
    private val made = ArrayDeque<Made>()
    private var count = 0

    /**
     * Notes that something is asked for while [type] is shown, which has the edits made until the first time that happens on it.
     */
    @Synchronized
    fun noteShown(type: BlockTypeDefinition) {
        if (shown.any { it.state === type.state }) return
        shown += Shown(type.state, madeBefore = count)
        if (shown.size > MAXIMUM_COUNT) shown.removeFirst()
    }

    /**
     * [edit], which was [asked] for, as one of what was shown with the user's own edits made since on it. One that changes nothing
     * of what was shown takes back what was typed into its field before it. A choice that changes nothing takes nothing back, as
     * what was chosen before it may have been another setting.
     */
    @Synchronized
    fun <I, T : Any> rebased(edit: FollowedEdit<I, T>, asked: Asked): FollowedEdit<I, T> {
        val since = shown.firstOrNull { it.state === asked.shown.state }?.madeBefore ?: return edit
        val ahead = made.filter { it.number >= since && it.key == edit.key && FollowedType.isSame(it.shown, asked.shown) }
        if (ahead.isEmpty()) return edit

        @Suppress("UNCHECKED_CAST")
        fun T.with(change: Made) = withChangesOf(edit.serializer, change.from as T, change.to as T, now = this).value
        val base = ahead.fold(edit.shown) { value, change -> value.with(change) }
        val last = asked.field?.let { field -> ahead.lastOrNull { it.field === field } }
        val changedFrom = if (edit.changed == edit.shown && last != null) edit.shown.with(last) else edit.shown
        return edit.of(shown = base, changed = withChangesOf(edit.serializer, changedFrom, edit.changed, now = base).value)
    }

    /**
     * Notes that [edit], as it was [rebased], was made.
     */
    @Synchronized
    fun add(edit: FollowedEdit<*, *>, asked: Asked) {
        val key = edit.key ?: return
        made += Made(count++, asked.shown, asked.field, key, edit.shown, edit.changed)
        if (made.size > MAXIMUM_COUNT) made.removeFirst()
    }

    /**
     * What is the same instance for as long as nothing changes it: the project's own custom Blocks get a new stand-in each time.
     */
    private val BlockTypeDefinition.state: Any get() = if (name == ProjectCustomBlocks.TYPE_NAME) events else this

    private class Shown(val state: Any, val madeBefore: Int)

    private class Made(val number: Int, val shown: BlockTypeDefinition, val field: Any?, val key: Any, val from: Any, val to: Any)

    private companion object {
        const val MAXIMUM_COUNT = 50
    }
}
