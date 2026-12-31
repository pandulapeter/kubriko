/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.lifecycle

import com.pandulapeter.kubriko.actor.Actor
import com.pandulapeter.kubriko.actor.traits.Group
import com.pandulapeter.kubriko.actor.traits.Unique

/** What a batch is made of. */
internal sealed interface BatchOperation {
    class Add(val actors: List<Actor>) : BatchOperation
    class AddAllowingEquals(val actors: List<Actor>) : BatchOperation
    class Remove(val actors: List<Actor>) : BatchOperation
    data object RemoveAll : BatchOperation
}

/** The rules as the documentation states them, with nothing done to make them fast. */
internal class ActorBatchModel {
    val scene = ArrayList<Actor>()

    fun apply(batch: List<BatchOperation>): List<String> {
        val added = ArrayList<Actor>()
        val removed = ArrayList<Actor>()
        val flattened = batch.map { operation ->
            when (operation) {
                is BatchOperation.Add -> flatten(operation.actors)
                is BatchOperation.AddAllowingEquals -> flatten(operation.actors, isSame = { one, other -> one === other })
                else -> null
            }?.takeUnless(::isNameRefused).orEmpty()
        }
        batch.forEachIndexed { index, operation ->
            when (operation) {
                is BatchOperation.Add -> add(flattened[index], allowsEquals = false, added, removed)
                is BatchOperation.AddAllowingEquals -> add(flattened[index], allowsEquals = true, added, removed)
                is BatchOperation.Remove -> flatten(operation.actors, isSame = ::isSameToLeave).orEmpty().asReversed().forEach { remove(it, removed) }
                BatchOperation.RemoveAll -> scene.toList().forEach { remove(it, removed) }
            }
        }
        return added.map { "added $it" } + removed.flatMap { listOf("disposed $it", "removed $it") }
    }

    private fun isNameRefused(actors: List<Actor>) = actors.filterIsInstance<RefusingActor>().any { it.refusals.removeFirst() }

    /** Null if one of the groups can't be read, which drops the whole operation and nothing else. */
    private fun flatten(actors: List<Actor>, isSame: (Actor, Actor) -> Boolean = { one, other -> one == other }): List<Actor>? {
        val result = ArrayList<Actor>()
        val queue = ArrayList(actors)
        while (queue.isNotEmpty()) {
            val actor = queue.removeAt(0)
            if (result.any { isSame(actor, it) }) continue
            result += actor
            queue += when (actor) {
                is FreshGroup -> actor.reads.removeFirst()
                is FailingGroup -> actor.reads.removeFirst() ?: return null
                is Group -> actor.actors
                else -> emptyList()
            }
        }
        return result
    }

    /** Each of several equal ones that are in the scene can leave it. */
    private fun isSameToLeave(actor: Actor, known: Actor) = if (scene.any { it === actor }) known === actor else known == actor

    private fun add(actors: List<Actor>, allowsEquals: Boolean, added: MutableList<Actor>, removed: MutableList<Actor>) {
        val uniques = actors.filter { it is Unique }
        val latest = uniques.map { it::class }.distinct().map { type -> uniques.last { it::class == type } }
        scene.filter { member -> latest.any { it::class == member::class && it !== member } }.forEach { remove(it, removed) }
        (actors.filter { it !is Unique } + latest).forEach { actor ->
            if (scene.any { it === actor || (!allowsEquals && it == actor) }) return@forEach
            scene += actor
            // One that was only taken out and put back within the batch is told of neither.
            val index = removed.indexOfFirst { it === actor }
            if (index >= 0) removed.removeAt(index) else added += actor
        }
    }

    private fun remove(actor: Actor, removed: MutableList<Actor>) {
        val index = scene.indexOfFirst { it === actor }.takeIf { it >= 0 } ?: scene.indexOf(actor)
        if (index >= 0) removed += scene.removeAt(index)
    }
}
