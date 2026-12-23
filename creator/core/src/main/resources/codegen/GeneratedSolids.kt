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
import com.pandulapeter.kubriko.collision.Collidable
import com.pandulapeter.kubriko.collision.extensions.collisionResultWith
import com.pandulapeter.kubriko.collision.mask.CollisionMask
import com.pandulapeter.kubriko.helpers.extensions.get
import com.pandulapeter.kubriko.helpers.extensions.sceneUnit
import com.pandulapeter.kubriko.manager.ActorManager
import com.pandulapeter.kubriko.types.SceneOffset
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * The solid Actors of one Kubriko instance, which never move into each other: each asks for the step it may take, which
 * stops at the others and slides along them. Two that overlap anyway, since they were placed that way, jumped, or grew,
 * are pushed apart over the next frames, only those that can move. Moving allocates nothing.
 */
@OptIn(kotlin.concurrent.atomics.ExperimentalAtomicApi::class)
class GeneratedSolids private constructor(private val kubriko: Kubriko) {
    private val lists = GeneratedActorLists.of(kubriko)

    /**
     * An Actor that may be solid.
     */
    interface Solid :
        Actor,
        com.pandulapeter.kubriko.navigation.NavigationObstacle {
        override val isNavigationObstacle: Boolean get() = _isInTheWay

        /**
         * What it keeps for being solid.
         */
        val _solid: Body

        /**
         * Whether others can't move into it now: it is solid, and wasn't removed.
         */
        val _isInTheWay: Boolean

        /**
         * Whether anything ever moves it, so it can be pushed out of another.
         */
        val _canMove: Boolean get() = false

        /**
         * Runs its collision Events with [other].
         */
        fun _collideWith(other: Collidable) = Unit
    }

    /**
     * What one Actor keeps for being solid.
     */
    class Body {
        private lateinit var solids: GeneratedSolids

        /**
         * The rounds of [grid] it last stepped in, and was in it with the bounds below.
         */
        internal var steppedRound = NEVER
        internal var gridRound = NEVER

        /**
         * The Actors that stopped the last step, or that it was pushed out of, whose collision Events are still to run.
         */
        internal val hits = ArrayList<Solid>(8)

        /**
         * The Actors whose own steps ran the collision Events with this one since its last step, so its next one doesn't
         * run them again on the same frame.
         */
        internal val received = ArrayList<Solid>(8)

        /**
         * The bounds of its collision mask as [grid] has them.
         */
        internal var minX = 0f
        internal var minY = 0f
        internal var maxX = 0f
        internal var maxY = 0f

        /**
         * To be called as its Actor is added to [kubriko].
         */
        fun enter(kubriko: Kubriko) {
            solids = of(kubriko)
            steppedRound = NEVER
            gridRound = NEVER
            hits.clear()
            received.clear()
        }

        /**
         * How far [actor], whose Body this is, moves at [velocity] in [seconds], its collision mask being where the Actor is.
         */
        fun step(actor: Solid, velocity: SceneOffset, seconds: Float): SceneOffset {
            hits.clear()
            val movement = velocity * seconds
            return if (actor._isInTheWay) solids.step(actor, movement, seconds) else movement
        }

        /**
         * Whether [actor], whose Body this is, would be no deeper than [depth] in any other if it were [offset] from where it is.
         */
        fun isFreeAt(actor: Solid, offset: SceneOffset, depth: Float) = solids.isFreeAt(actor, offset, max(depth, TOUCHING_DEPTH))

        /**
         * Runs the collision Events of [actor] and of the [hits] of its last step that it only touches, once its update is over and its
         * collision mask is where it is.
         */
        fun finish(actor: Solid) {
            solids.note(actor)
            for (index in hits.indices) {
                val other = hits[index]
                // The collision plugin runs those of two that still overlap.
                if (received.holds(other) || !onlyTouches(actor, other)) continue
                actor._collideWith(other)
                other._collideWith(actor)
                if (other._canMove && !other._solid.received.holds(actor)) other._solid.received.add(actor)
            }
            hits.clear()
            received.clear()
        }

        /**
         * Whether [actor] and [other] are both solid and no more than touch, so [finish] ran their collision Events if
         * one moved against the other.
         */
        fun onlyTouches(actor: Solid, other: Collidable): Boolean {
            if (other !is Solid || !actor._isInTheWay || !other._isInTheWay) return false
            val contact = solids.contactOf(actor.collisionMask, other.collisionMask)
            return contact == null || contact.penetration.raw <= TOUCHING_DEPTH
        }

        private fun ArrayList<Solid>.holds(actor: Solid): Boolean {
            for (index in indices) {
                if (this[index] === actor) return true
            }
            return false
        }
    }

    private val grid = com.pandulapeter.kubriko.collision.SpatialHashGrid()
    private var solids: List<Solid> = emptyList()

    /**
     * Counts how many times [grid] was brought up to date: when an Actor steps for the second time since the last time,
     * which is once a frame.
     */
    private var round = 0

    /**
     * How far the bounds of any collision mask moved at most since [grid] was brought up to date, which searching it makes
     * up for.
     */
    private var drift = 0f

    /**
     * Those near the Actor stepping now that it can't move into.
     */
    private val obstacles = ArrayList<Solid>()
    private var reusableContact: com.pandulapeter.kubriko.collision.CollisionResult? = null

    private fun step(actor: Solid, movement: SceneOffset, seconds: Float): SceneOffset {
        val x = movement.x.raw
        val y = movement.y.raw
        val isMoving = x != 0f || y != 0f
        if (!isMoving && !actor._canMove) return movement
        val mask = actor.collisionMask
        val bounds = mask.axisAlignedBoundingBox
        if (!(x + y + bounds.min.x.raw + bounds.min.y.raw + bounds.max.x.raw + bounds.max.y.raw).isFinite()) return movement
        refresh(actor._solid)
        val side = smallestSideOf(mask)
        findObstacles(actor, reach = sqrt(x * x + y * y) + 2 * separationSpeed(side) * seconds + drift + TOUCHING_DEPTH)
        if (obstacles.isEmpty()) return movement
        val start = mask.position
        val step = stepAmongObstacles(actor, mask, movement, side, seconds)
        mask.position = start
        obstacles.clear()
        return step
    }

    private fun isFreeAt(actor: Solid, offset: SceneOffset, depth: Float): Boolean {
        val mask = actor.collisionMask
        val start = mask.position
        mask.position = start + offset
        findObstacles(actor, reach = drift)
        val isFree = !isInObstacle(mask, depth)
        mask.position = start
        obstacles.clear()
        return isFree
    }

    private fun refresh(body: Body) {
        val current = lists.of<Solid>("GeneratedSolids.Solid")
        if (current !== solids) {
            solids = current
            grid.clear()
            for (index in current.indices) grid.add(current[index].collisionMask)
        } else if (body.steppedRound != round) {
            body.steppedRound = round
            return
        }
        grid.rebuild()
        round++
        for (index in current.indices) {
            val inGrid = current[index]._solid
            val bounds = current[index].collisionMask.axisAlignedBoundingBox
            inGrid.gridRound = round
            inGrid.minX = bounds.min.x.raw
            inGrid.minY = bounds.min.y.raw
            inGrid.maxX = bounds.max.x.raw
            inGrid.maxY = bounds.max.y.raw
        }
        drift = 0f
        body.steppedRound = round
    }

    /**
     * Notes how far the collision mask of [actor] is from where [grid] has it.
     */
    private fun note(actor: Solid) {
        val body = actor._solid
        if (body.gridRound != round) return
        val bounds = actor.collisionMask.axisAlignedBoundingBox
        val farthest = max(
            max(abs(bounds.min.x.raw - body.minX), abs(bounds.min.y.raw - body.minY)),
            max(abs(bounds.max.x.raw - body.maxX), abs(bounds.max.y.raw - body.maxY)),
        )
        // Not so for one that is nowhere, which nothing meets.
        if (farthest > drift && farthest.isFinite()) drift = farthest
    }

    private fun findObstacles(actor: Solid, reach: Float) {
        val bounds = actor.collisionMask.axisAlignedBoundingBox
        val count = grid.findCandidates(
            minX = limited(bounds.min.x.raw - reach),
            minY = limited(bounds.min.y.raw - reach),
            maxX = limited(bounds.max.x.raw + reach),
            maxY = limited(bounds.max.y.raw + reach),
        )
        val candidates = grid.candidateIndices
        for (index in 0 until count) {
            val solid = solids[candidates[index]]
            if (solid !== actor && solid._isInTheWay) obstacles.add(solid)
        }
    }

    private fun limited(place: Float) = place.coerceIn(-FARTHEST_PLACE, FARTHEST_PLACE).sceneUnit

    /**
     * Takes the step in parts short enough that the Actor, or anything as thick, can't be passed over, being pushed out of
     * what each part reaches into, which slides it along that.
     */
    private fun stepAmongObstacles(actor: Solid, mask: CollisionMask, movement: SceneOffset, side: Float, seconds: Float): SceneOffset {
        val wanted = withSeparation(actor, mask, movement, side, seconds)
        val length = lengthOf(wanted)
        if (length == 0f || obstacles.isEmpty()) return wanted
        val start = mask.position
        val partCount = ceil(length / max(side / 2, SHORTEST_PART)).coerceIn(1f, MAXIMUM_PART_COUNT)
        val part = wanted / partCount
        var isStopped = false
        for (index in 0 until partCount.toInt()) {
            val before = mask.position
            if (!slide(actor, mask, part)) continue
            isStopped = true
            if (isInObstacle(mask, TOUCHING_DEPTH)) mask.position = before
            if (lengthOf(mask.position - before) < length / partCount * STUCK_SHARE) break
        }
        return if (isStopped) mask.position - start else wanted
    }

    /**
     * Moves [mask] by [part], along the obstacles from where it first meets each, and returns whether it met any.
     */
    private fun slide(actor: Solid, mask: CollisionMask, part: SceneOffset): Boolean {
        var left = part
        for (count in 0 until MAXIMUM_SLIDE_COUNT) {
            val start = mask.position
            mask.position = start + left
            if (!isInObstacle(mask, SETTLED_DEPTH)) return count > 0
            val share = returnToFirstContact(mask, start, left)
            left = settle(actor, mask, left) * (1f - share)
            if (lengthOf(left) <= SETTLED_DEPTH) break
        }
        return true
    }

    /**
     * Puts [mask], which reaches into an obstacle at the end of [movement] from [start], where it only just does, so that it is
     * pushed out the way it came rather than out of the side it is nearest to, and returns the share of [movement] that is.
     */
    private fun returnToFirstContact(mask: CollisionMask, start: SceneOffset, movement: SceneOffset): Float {
        var free = 0f
        var reached = 1f
        for (count in 0 until MAXIMUM_HALVING_COUNT) {
            if (!isInObstacle(mask, FIRST_CONTACT_DEPTH)) break
            val middle = (free + reached) / 2
            mask.position = start + movement * middle
            if (!isInObstacle(mask, SETTLED_DEPTH)) {
                free = middle
                mask.position = start + movement * reached
            } else {
                reached = middle
            }
        }
        return reached
    }

    /**
     * Pushes [mask] out of the obstacles, the one it is deepest in first, noting those that [movement] took it against, and
     * returns what of [movement] doesn't go into any of them.
     */
    private fun settle(actor: Solid, mask: CollisionMask, movement: SceneOffset): SceneOffset {
        var left = movement
        for (count in 0 until MAXIMUM_PUSH_COUNT) {
            val contact = deepestAmongObstacles(mask, SETTLED_DEPTH) ?: break
            val normal = contact.contactNormal
            if (along(movement, normal) > lengthOf(movement) * GRAZING_SHARE) noteHit(actor, deepestObstacle)
            mask.position -= normal * contact.penetration
            left -= normal * max(0f, along(left, normal))
        }
        return left
    }

    private fun noteHit(actor: Solid, index: Int) {
        val other = obstacles[index]
        val hits = actor._solid.hits
        for (hit in hits.indices) {
            if (hits[hit] === other) return
        }
        hits.add(other)
    }

    /**
     * [movement] without what of it goes deeper into those [mask] overlaps already, and with a push out of them, which
     * then don't stop it, but are hits, for when it leaves the two only touching.
     */
    private fun withSeparation(actor: Solid, mask: CollisionMask, movement: SceneOffset, side: Float, seconds: Float): SceneOffset {
        var kept = movement
        var push = SceneOffset.Zero
        for (index in obstacles.size - 1 downTo 0) {
            val contact = contactOf(mask, obstacles[index].collisionMask) ?: continue
            val depth = contact.penetration.raw
            if (depth <= TOUCHING_DEPTH) continue
            noteHit(actor, index)
            obstacles.removeAt(index)
            val normal = contact.contactNormal
            kept -= normal * max(0f, along(kept, normal))
            val wantedPush = min(depth, separationSpeed(min(depth, side)) * seconds)
            push -= normal * max(0f, wantedPush + along(push, normal))
        }
        return kept + push
    }

    /**
     * How fast two Actors [depth] deep in each other are pushed apart, in scene units per second.
     */
    private fun separationSpeed(depth: Float) = depth * SEPARATIONS_PER_SECOND + SLOWEST_SEPARATION

    /**
     * Whether [mask] is deeper than [depth] in any obstacle.
     */
    private fun isInObstacle(mask: CollisionMask, depth: Float): Boolean {
        for (index in obstacles.indices) {
            val contact = contactOf(mask, obstacles[index].collisionMask) ?: continue
            if (contact.penetration.raw > depth) return true
        }
        return false
    }

    private var deepestObstacle = 0

    /**
     * The contact with the obstacle [mask] is deepest in, [deepestObstacle], or null if it isn't deeper than [depth] in any.
     * Of those as deep, it is the one it faces most, so moving along a row of Actors doesn't stop at the edge of the next.
     */
    private fun deepestAmongObstacles(mask: CollisionMask, depth: Float): com.pandulapeter.kubriko.collision.CollisionResult? {
        var deepest = -1
        var greatestDepth = depth
        var greatestFacing = 0f
        for (index in obstacles.indices) {
            val contact = contactOf(mask, obstacles[index].collisionMask) ?: continue
            val contactDepth = contact.penetration.raw
            if (contactDepth <= depth || contactDepth < greatestDepth - SETTLED_DEPTH) continue
            val offset = obstacles[index].collisionMask.position - mask.position
            val facing = along(offset, contact.contactNormal) / max(lengthOf(offset), SETTLED_DEPTH)
            if (deepest < 0 || contactDepth > greatestDepth + SETTLED_DEPTH || facing > greatestFacing) {
                greatestDepth = contactDepth
                greatestFacing = facing
                deepest = index
            }
        }
        if (deepest < 0) return null
        deepestObstacle = deepest
        return contactOf(mask, obstacles[deepest].collisionMask)
    }

    /**
     * How [mask] and [other] overlap, or null if they don't, which the next call overwrites.
     */
    private fun contactOf(mask: CollisionMask, other: CollisionMask): com.pandulapeter.kubriko.collision.CollisionResult? =
        mask.collisionResultWith(other, shouldSkipAxisAlignedBoundingBoxCheck = false, reusableResult = reusableContact)?.also { reusableContact = it }

    private companion object {
        private val instances = kotlin.concurrent.atomics.AtomicReference(emptyArray<GeneratedSolids>())

        /**
         * The instance of [kubriko], made by its first solid Actor and let go at the first lookup after it was disposed,
         * since a Kubriko instance tells no one.
         */
        fun of(kubriko: Kubriko): GeneratedSolids {
            while (true) {
                val current = instances.load()
                val live = current.filterNot(::isDisposed)
                val found = live.firstOrNull { it.kubriko === kubriko }
                if (found != null && live.size == current.size) return found
                val next = if (found != null) live else live + GeneratedSolids(kubriko)
                if (instances.compareAndSet(current, next.toTypedArray())) return found ?: next.last()
            }
        }

        private fun isDisposed(solids: GeneratedSolids) = try {
            solids.kubriko.get<ActorManager>()
            false
        } catch (_: IllegalStateException) {
            true
        }

        const val NEVER = -1

        /**
         * How deep two Actors are in each other at most to count as only touching, and how deep one may be left in another
         * by its own step, in scene units.
         */
        const val TOUCHING_DEPTH = 0.05f
        const val SETTLED_DEPTH = 0.01f

        const val SHORTEST_PART = 0.5f
        const val MAXIMUM_PART_COUNT = 1_000f

        const val MAXIMUM_SLIDE_COUNT = 4
        const val MAXIMUM_PUSH_COUNT = 4

        /**
         * How deep an Actor may be in another where it is taken to first meet it.
         */
        const val FIRST_CONTACT_DEPTH = 0.5f
        const val MAXIMUM_HALVING_COUNT = 16

        /**
         * The share of a part's length that has to be left of it for the parts after it to be worth taking.
         */
        const val STUCK_SHARE = 0.001f

        /**
         * The share of a movement that has to go into another Actor for it to be against that rather than along it.
         */
        const val GRAZING_SHARE = 0.001f

        const val SEPARATIONS_PER_SECOND = 10f
        const val SLOWEST_SEPARATION = 100f

        /**
         * Beyond what any Scene has, and near enough for the grid to count its cells up to.
         */
        const val FARTHEST_PLACE = 100_000_000f

        fun smallestSideOf(mask: CollisionMask) = if (mask is com.pandulapeter.kubriko.collision.mask.ComplexCollisionMask) {
            min(mask.size.width.raw, mask.size.height.raw)
        } else {
            0f
        }

        fun along(movement: SceneOffset, direction: SceneOffset) = movement.x.raw * direction.x.raw + movement.y.raw * direction.y.raw

        fun lengthOf(movement: SceneOffset) = sqrt(along(movement, movement))
    }
}
