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

import com.pandulapeter.kubriko.Kubriko
import com.pandulapeter.kubriko.actor.Actor
import com.pandulapeter.kubriko.actor.traits.Disposable
import com.pandulapeter.kubriko.actor.traits.Dynamic
import com.pandulapeter.kubriko.actor.traits.Group
import com.pandulapeter.kubriko.actor.traits.Identifiable
import com.pandulapeter.kubriko.actor.traits.Unique

/** What the model has a list of the scene tracked for. */
internal interface Marked

/** Everything that happened to the actors, in order, written on the processor's thread. */
internal class Journal {
    val events = ArrayList<String>()
    var scene: () -> List<Actor> = { emptyList() }
    var hasFailure = false

    fun note(event: String, actor: TestActor) {
        events += "$event ${actor.id}"
        if (scene().any { it === actor }) events += "${actor.id} is in the scene during $event"
    }
}

internal open class TestActor(val id: String, val journal: Journal, private val throwsIn: String? = null) : Actor, Disposable {
    override fun onAdded(kubriko: Kubriko) = note("added")

    override fun dispose() = note("disposed")

    override fun onRemoved() = note("removed")

    private fun note(event: String) {
        journal.note(event, this)
        if (throwsIn == event) {
            journal.hasFailure = true
            throw IllegalStateException("$id was $event")
        }
    }

    override fun toString() = id
}

internal class DynamicActor(id: String, journal: Journal) : TestActor(id, journal), Dynamic, Marked {
    override fun update(deltaTimeInMilliseconds: Int) = Unit
}

/** Equal to whichever has the same [key], which changes while it is in the scene as a data class's hash code does. */
internal class KeyedActor(id: String, journal: Journal, var key: Int) : TestActor(id, journal), Marked {
    override fun equals(other: Any?) = other is KeyedActor && other.key == key

    override fun hashCode() = key
}

/** Changes what it equals without its hash code telling. */
internal class CollidingActor(id: String, journal: Journal, var key: Int) : TestActor(id, journal), Marked {
    override fun equals(other: Any?) = other is CollidingActor && other.key == key

    override fun hashCode() = 1
}

/** Has another hash code whenever it is asked, as if another thread changed it between any two looks. */
internal class RestlessActor(id: String, journal: Journal) : TestActor(id, journal), Marked {
    private var hash = 0

    override fun equals(other: Any?) = other === this

    override fun hashCode() = hash++
}

/** Has another hash code whenever a [RehashingGroup] it is in is read, also in the middle of a batch. */
internal class RehashedActor(id: String, journal: Journal) : TestActor(id, journal), Marked {
    var hash = 0

    override fun equals(other: Any?) = other === this

    override fun hashCode() = hash
}

internal class RehashingGroup(id: String, journal: Journal, private val children: List<RehashedActor>) : TestActor(id, journal), Group {
    override val actors: List<Actor> get() = children.onEach { it.hash++ }
}

internal open class FirstUnique(id: String, journal: Journal) : TestActor(id, journal), Unique

internal class DerivedUnique(id: String, journal: Journal) : FirstUnique(id, journal), Marked

internal class SecondUnique(id: String, journal: Journal) : TestActor(id, journal), Unique

/** Equal to every other one, yet each replaces the one before it. */
internal class EqualUnique(id: String, journal: Journal) : TestActor(id, journal), Unique, Marked {
    override fun equals(other: Any?) = other is EqualUnique

    override fun hashCode() = 1
}

internal class GroupActor(id: String, journal: Journal, children: List<Actor>) : TestActor(id, journal), Group {
    override val actors = children + this
}

/** Builds its children anew whenever they are read, and keeps them for the model to read the same ones. */
internal class FreshGroup(id: String, journal: Journal) : TestActor(id, journal), Group {
    val reads = ArrayDeque<List<Actor>>()
    private var childCount = 0
    override val actors: List<Actor> get() = List(2) { DynamicActor("$id.${childCount++}", journal) }.also(reads::addLast)
}

internal class NamedActor(id: String, journal: Journal) : TestActor(id, journal), Identifiable {
    override var name: String? = null
}

/** Never keeps its name, so it is given one on every addition, and refuses it now and then. Keeps which it did for the model. */
internal class RefusingActor(id: String, journal: Journal) : TestActor(id, journal), Identifiable {
    val refusals = ArrayDeque<Boolean>()
    private var namingCount = 0
    override var name: String?
        get() = null
        set(_) {
            val isRefused = namingCount++ % 3 == 2
            refusals.addLast(isRefused)
            if (isRefused) throw IllegalStateException("$id refused its name")
        }
}

/** Can't be read every now and then, or only halfway. Keeps what each read gave, null for a failed one, for the model. */
internal class FailingGroup(id: String, journal: Journal, private val children: List<Actor>) : TestActor(id, journal), Group {
    val reads = ArrayDeque<List<Actor>?>()
    private var readCount = 0
    override val actors: List<Actor>
        get() {
            val outcome = readCount++ % 4
            reads.addLast(children.takeIf { outcome < 2 })
            return when (outcome) {
                0, 1 -> children
                2 -> throw IllegalStateException("$id has no children right now")
                else -> object : AbstractList<Actor>() {
                    override val size = children.size

                    override fun get(index: Int) = if (index == 0) children[0] else throw ConcurrentModificationException()
                }
            }
        }
}
