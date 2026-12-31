/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.sceneRuntime.generated

import com.pandulapeter.kubriko.Kubriko
import com.pandulapeter.kubriko.actor.Actor
import com.pandulapeter.kubriko.helpers.extensions.get
import com.pandulapeter.kubriko.logger.Logger
import com.pandulapeter.kubriko.manager.ActorManager
import com.pandulapeter.kubriko.manager.Manager
import com.pandulapeter.kubriko.manager.actorsOfType
import kotlinx.coroutines.flow.StateFlow

/**
 * An Actor that may be one of the cast.
 */
interface GeneratedCastMember : Actor {

    /**
     * The name of the member of the cast the Actor is, or empty if it is none.
     */
    val castMember: String

    /**
     * Gives the Actor, just read from a Scene, the values the member it is has of its own, whatever the Scene says. An Actor the
     * game restores itself, from a save for example, keeps those it was saved with.
     */
    fun startAsCastMember() = Unit
}

/**
 * Who of the cast is in the game, by the members' names, and who is gone for good. A member is one Actor at a time: another
 * one added while it is here isn't the member. It leaves with its Scene, or when the game's own code removes its Actor, without
 * being gone: only a Block removing it does that, or [setGone], and no Scene has one that is gone. Each Kubriko instance has its own.
 */
@OptIn(kotlin.concurrent.atomics.ExperimentalAtomicApi::class)
class GeneratedCast : Manager() {
    private lateinit var actors: StateFlow<List<GeneratedCastMember>>
    private var roles = emptyArray<Role>()

    /**
     * The instance this one stands in for, which has none of its own, or null for one a game registers.
     */
    private var owner: Kubriko? = null

    /**
     * The Actors [roles] were last given to, and those a Scene change is about to remove.
     */
    private var source: List<GeneratedCastMember> = emptyList()
    private var leaving: List<GeneratedCastMember> = emptyList()

    /**
     * How many Scene changes there were, and whether one started whose Scene's Actors aren't known yet.
     */
    private var scene = 0
    private var isSceneComing = false

    /**
     * The Actors a Scene change takes to the next Scene, which Kubriko may remove and add again.
     */
    private var staying: List<Actor> = emptyList()

    /**
     * A Scene is started on another thread than the one the game ticks on, and so are Actors in a game wired by hand. Held only for as long as
     * looking through the cast in the game takes, which is as few Actors as there are members.
     */
    private val lock = kotlin.concurrent.atomics.AtomicInt(0)

    override fun onInitialize(kubriko: Kubriko) {
        actors = kubriko.get<ActorManager>().actorsOfType<GeneratedCastMember>()
    }

    /**
     * The Actor that is [member] as a list of one, or an empty one while it isn't here, or isn't a [T].
     */
    @Suppress("UNCHECKED_CAST")
    inline fun <reified T : Actor> of(member: String): List<T> = actorsOf(member).let { if (it.isEmpty() || it[0] is T) it as List<T> else emptyList() }

    /**
     * The Actor that is [member] as a list of one, or an empty one while it isn't here. The list stays the same as long as the
     * Actor does.
     */
    fun actorsOf(member: String): List<Actor> = withRoles { roleOf(member).actors }

    /**
     * Whether [member] is in the game right now.
     */
    fun isHere(member: String): Boolean = withRoles { roleOf(member).actor != null }

    /**
     * Whether [member] is neither in the game nor on its way there, as one a Block just added is, or one the Scene being started
     * has. In the middle of a Scene change it is false until it is known whom the next Scene has.
     */
    fun isAway(member: String): Boolean = withRoles { !isSceneComing && roleOf(member).let { it.actor == null && !it.isExpected } }

    /**
     * Whether [member] is gone for good.
     */
    fun isGone(member: String): Boolean = withRoles { roleOf(member).isGone }

    /**
     * Whether [actor] is [member], rather than another Actor added while the member was here.
     */
    fun isMember(actor: Any?, member: String): Boolean = actor is GeneratedCastMember && actor.castMember == member && withRoles {
        val role = roleOf(member)
        if (role.isGone) role.removed === actor else role.actor == null || role.actor === actor
    }

    /**
     * Makes [member] gone for good, or brings it back, for a game that keeps its Actors itself: it says what became of the
     * members it removed, and restores this from its saves. One brought back is here once its Actor is added.
     */
    fun setGone(member: String, isGone: Boolean) = withRoles {
        val role = roleOf(member)
        if (isGone) role.go(role.actor) else role.isGone = false
        role.wasGone = isGone
    }

    /**
     * [actor] to add to the game, back if it is a member that was gone, or null for a member that is here already or on its way,
     * and while the last Scene's Actors are being removed, which [actor] would be too.
     */
    fun <T : Actor> bring(actor: T): T? {
        val member = (actor as? GeneratedCastMember)?.castMember.orEmpty()
        if (member.isEmpty()) return actor
        return withRoles {
            val role = roleOf(member)
            if (isSceneComing || role.actor != null || role.isExpected) {
                null
            } else {
                role.isComing = true
                role.isGone = false
                actor
            }
        }
    }

    /**
     * Makes the member [actor] is gone for good, for the Blocks that remove it.
     */
    fun onRemovedByBlock(actor: Actor) {
        val member = (actor as? GeneratedCastMember)?.castMember.orEmpty()
        if (member.isEmpty()) return
        withRoles {
            val role = roleOf(member)
            if (!leaving.holds(actor) && (role.actor === actor || (role.actor == null && !role.isGone))) role.go(actor)
        }
    }

    /**
     * Called right before the Scene change numbered [scene] removes every Actor but the [staying] ones, which go on to its Scene: one that
     * [isRestarted] has those it had when it started.
     */
    fun onSceneChange(scene: Int, isRestarted: Boolean, staying: List<Actor> = emptyList()) = withRoles {
        this.scene = scene
        isSceneComing = true
        this.staying = staying
        leaving = source.filterNot { staying.holds(it) }
        for (index in roles.indices) {
            val role = roles[index]
            if (!staying.holds(role.actor)) role.leave()
            // One that stays is here, whatever it was when the Scene started.
            if (isRestarted && role.actor == null) role.isGone = role.wasGone else role.wasGone = role.isGone
            role.isComing = false
            role.isArriving = false
        }
    }

    /**
     * Called once the Actors in the game are those of the Scene the change numbered [scene] started (0 for the first one), one that
     * Kotlin kept from the last Scene included.
     */
    fun onSceneSettled(scene: Int) = withRoles {
        if (this.scene == scene) {
            isSceneComing = false
            for (index in roles.indices) roles[index].isArriving = false
            if (leaving.isNotEmpty() || staying.isNotEmpty()) {
                leaving = emptyList()
                staying = emptyList()
                source = emptyList()
            }
        }
    }

    /**
     * Those of [actors], just read from a Scene, that aren't members gone for good, each member with the values it has of its own.
     * The first Scene, which removes no one, leaves out the members that were added before it.
     */
    fun arrivingWithScene(actors: List<Actor>): List<Actor> = withRoles {
        val isFirstScene = !isSceneComing
        isSceneComing = false
        for (index in actors.indices) (actors[index] as? GeneratedCastMember)?.startAsCastMember()
        actors.filter { actor ->
            val member = (actor as? GeneratedCastMember)?.castMember.orEmpty()
            if (member.isEmpty()) return@filter true
            val role = roleOf(member)
            val isArriving = !role.isGone && !(isFirstScene && (role.actor != null || role.isComing))
            if (isArriving) role.isArriving = true
            isArriving
        }
    }

    /**
     * Runs [action], which has to return the usual way, once [roles] are given to the Actors in the game now.
     */
    private inline fun <T> withRoles(action: () -> T): T {
        while (!lock.compareAndSet(0, 1)) Unit
        var doubled: Role? = null
        val result = try {
            doubled = update()
            action()
        } finally {
            lock.store(0)
        }
        if (doubled != null) {
            val message = "Another Actor is ${doubled.member} while the first one is in the game, so it isn't the member of the cast."
            Logger.log(message = message, source = "GeneratedCast")
            println("[GeneratedCast] $message")
        }
        return result
    }

    /**
     * Gives [roles] to the Actors in the game now if they changed, returning one that two Actors want for the first time.
     */
    private fun update(): Role? {
        // A Manager of the game's own, initialized before this one, may say who is gone already.
        if (!::actors.isInitialized) return null
        val current = actors.value
        if (current === source) return null
        val previous = source
        source = current
        if (leaving.isNotEmpty() && leaving.none { current.holds(it) }) leaving = emptyList()
        for (index in roles.indices) {
            val role = roles[index]
            if (role.actor != null && !current.holds(role.actor) && !staying.holds(role.actor)) role.leave()
        }
        var doubled: Role? = null
        for (index in current.indices) {
            val actor = current[index]
            if (actor.castMember.isEmpty() || leaving.holds(actor)) continue
            val role = roleOf(actor.castMember)
            if (role.actor === actor || role.removed === actor) continue
            if (role.actor == null) {
                // Another Actor that was there beside a member doesn't take its place once that is gone for good.
                if (!role.isGone || !previous.holds(actor)) role.enter(actor)
            } else if (!role.isDoubled) {
                role.isDoubled = true
                doubled = role
            }
        }
        return doubled
    }

    private fun List<Actor>.holds(actor: Actor?): Boolean {
        for (index in indices) if (this[index] === actor) return true
        return false
    }

    /**
     * The role of [member], added the first time it is asked for. Called only under [lock].
     */
    private fun roleOf(member: String): Role {
        val current = roles
        for (index in current.indices) {
            if (current[index].member == member) return current[index]
        }
        return Role(member).also { roles = current + it }
    }

    override fun onDispose() = forget()

    private fun forget() {
        while (!lock.compareAndSet(0, 1)) Unit
        roles = emptyArray()
        source = emptyList()
        leaving = emptyList()
        staying = emptyList()
        lock.store(0)
    }

    private class Role(val member: String) {
        var actor: Actor? = null
            private set
        var actors: List<Actor> = emptyList()
            private set

        /**
         * The Actor a Block removed, which Kubriko only removes after the frame.
         */
        var removed: Actor? = null
            private set
        var isGone = false
        var wasGone = false

        /**
         * Whether a Block's Actor of it is about to be added.
         */
        var isComing = false

        /**
         * Whether the Scene being started has an Actor of it, until all of its Actors are in the game.
         */
        var isArriving = false
        val isExpected get() = isComing || isArriving
        var isDoubled = false

        fun enter(actor: Actor) {
            this.actor = actor
            actors = listOf(actor)
            isGone = false
            isComing = false
        }

        fun leave() {
            actor = null
            actors = emptyList()
        }

        fun go(actor: Actor?) {
            if (actor != null) removed = actor
            leave()
            isGone = true
            isComing = false
            isArriving = false
        }
    }

    companion object {
        private val standIns = kotlin.concurrent.atomics.AtomicReference(emptyArray<GeneratedCast>())

        /**
         * The instance [kubriko] has, or for a game whose Managers were wired by hand without it, one standing in for it,
         * which everything looking it up shares. A stand-in is let go at the first lookup after its instance was disposed,
         * since a Kubriko instance tells no one.
         */
        fun of(kubriko: Kubriko): GeneratedCast {
            // Asked first, so a disposed instance says so rather than seeming to lack the cast.
            val actorManager = kubriko.get<ActorManager>()
            return try {
                kubriko.get()
            } catch (_: IllegalStateException) {
                standInFor(kubriko, actorManager)
            }
        }

        private fun standInFor(kubriko: Kubriko, actorManager: ActorManager): GeneratedCast {
            while (true) {
                val current = standIns.load()
                val live = current.filterNot(::isDisposed)
                val found = live.firstOrNull { it.owner === kubriko }
                if (found != null && live.size == current.size) return found
                val next = if (found != null) live else live + newStandIn(kubriko, actorManager)
                if (standIns.compareAndSet(current, next.toTypedArray())) return found ?: next.last()
            }
        }

        private fun newStandIn(kubriko: Kubriko, actorManager: ActorManager) = GeneratedCast().also {
            it.actors = actorManager.actorsOfType<GeneratedCastMember>()
            it.owner = kubriko
        }

        private fun isDisposed(standIn: GeneratedCast) = try {
            standIn.owner?.get<ActorManager>()
            false
        } catch (_: IllegalStateException) {
            standIn.forget()
            true
        }
    }
}
