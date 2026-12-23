/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.actors.store

import com.pandulapeter.kubrikoCreator.actors.DefinitionKind
import com.pandulapeter.kubrikoCreator.actors.DefinitionSets
import com.pandulapeter.kubrikoCreator.actors.NameTransform
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * The project-wide definitions of [kind], changed in memory at once and handed to [queue] to be written.
 */
internal class DefinitionCollection<T : Any>(
    private val kind: DefinitionKind<T>,
    private val queue: (PendingWrite) -> Unit,
) {
    private val _all = MutableStateFlow(emptyList<T>())
    val all: StateFlow<List<T>> = _all.asStateFlow()
    val names: List<String> get() = _all.value.map(::nameOf)

    /**
     * [sets] with these as those of the kind.
     */
    fun addedTo(sets: DefinitionSets) = sets.with(kind, _all.value)

    /**
     * Takes what [loaded] holds of the kind as it is, for the first load.
     */
    fun setLoaded(loaded: DefinitionSets) {
        show(loaded[kind])
    }

    /**
     * Takes what [loaded] holds of the kind after a change outside Kubriko Creator.
     */
    fun reload(loaded: DefinitionSets) {
        show(inOrderOfThoseShown(loaded[kind]))
    }

    /**
     * Whether [loaded] holds other definitions of the kind than these, as [reload] would take them.
     */
    fun differsFrom(loaded: DefinitionSets) = inOrderOfThoseShown(loaded[kind]) != _all.value

    /**
     * [loaded], in the order of the definitions shown now when the kind keeps it, those new to it after them, as loaded.
     */
    private fun inOrderOfThoseShown(loaded: List<T>): List<T> {
        if (!kind.keepsShownOrder) return loaded
        val byName = loaded.associateBy(::nameOf)
        val shown = _all.value.mapNotNull { byName[nameOf(it)] }
        val shownNames = shown.mapTo(HashSet(), ::nameOf)
        return shown + loaded.filter { nameOf(it) !in shownNames }
    }

    /**
     * Deletes the definitions named in [delete], and adds [put], each replacing the one of its name, saving those that changed.
     * New ones take the places of the deleted ones first, since a renamed definition is one of each.
     */
    fun replace(put: List<T>, delete: List<String>) {
        val given = put.associateBy(::nameOf)
        val deleted = delete.filter { it !in given }
        val before = _all.value
        val added = (given - before.map(::nameOf).toSet()).values.iterator()
        val replaced = before.mapNotNull { definition ->
            val name = nameOf(definition)
            given[name] ?: if (name !in deleted) definition else if (added.hasNext()) added.next() else null
        } + added.asSequence()
        show(if (kind.keepsShownOrder) replaced else replaced.sortedBy(::nameOf))
        queueReplacing(deleted, given.filterValues { it !in before })
    }

    /**
     * Makes [definitions] all there are, in their order, leaving out those that aren't of the kind.
     */
    fun setAll(definitions: List<T>) {
        val kept = definitions.filter { kind.nameOf(it) != null }
        val before = _all.value
        show(kept)
        val keptNames = kept.mapTo(HashSet(), ::nameOf)
        queueReplacing(
            deleted = before.map(::nameOf).filter { it !in keptNames },
            saved = kept.filter { it !in before }.associateBy(::nameOf),
        )
    }

    /**
     * Replaces the names the definitions use with what [transform] makes of them, saving those it changes.
     */
    fun mapNames(transform: NameTransform) {
        val changed = _all.value.mapNotNull { definition -> kind.withNames(definition, transform).takeIf { it != definition } }
        if (changed.isNotEmpty()) replace(put = changed, delete = emptyList())
    }

    /**
     * Queues the saves of [saved], by name, and then a delete of each of the [deleted] names, so that a renamed definition's
     * old file goes only once the new ones are written, whichever of them it became. One whose name changed only in capital
     * letters has its file moved first instead, since a disk ignoring them would delete what the save wrote.
     */
    private fun queueReplacing(deleted: List<String>, saved: Map<String, T>) {
        val newCases = deleted.associateWith { name -> saved.keys.firstOrNull { it.equals(name, ignoreCase = true) } }
        newCases.forEach { (name, newCase) -> if (newCase != null) queue(PendingWrite.RenameDefinitionCase(kind, name, newCase)) }
        saved.values.forEach { queue(PendingWrite.SaveDefinition(kind, it)) }
        newCases.forEach { (name, newCase) -> if (newCase == null) queue(PendingWrite.DeleteDefinition(kind, name, newNames = saved.keys)) }
    }

    private fun show(definitions: List<T>) {
        _all.value = kind.followed?.invoke(definitions, _all.value) ?: definitions
    }

    private fun nameOf(definition: T) = checkNotNull(kind.nameOf(definition))
}
