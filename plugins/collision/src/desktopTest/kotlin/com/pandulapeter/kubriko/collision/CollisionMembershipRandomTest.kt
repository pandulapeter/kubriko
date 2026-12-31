/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.collision

import com.pandulapeter.kubriko.actor.Actor
import com.pandulapeter.kubriko.actor.body.BoxBody
import com.pandulapeter.kubriko.actor.traits.Group
import com.pandulapeter.kubriko.actor.traits.Unique
import com.pandulapeter.kubriko.collision.extensions.isCollidingWith
import com.pandulapeter.kubriko.collision.mask.BoxCollisionMask
import com.pandulapeter.kubriko.collision.mask.CircleCollisionMask
import com.pandulapeter.kubriko.collision.mask.CollisionMask
import com.pandulapeter.kubriko.collision.mask.EllipseCollisionMask
import com.pandulapeter.kubriko.collision.mask.PolygonCollisionMask
import com.pandulapeter.kubriko.helpers.extensions.rad
import com.pandulapeter.kubriko.helpers.extensions.sceneUnit
import com.pandulapeter.kubriko.testFixtures.ManualKubriko
import com.pandulapeter.kubriko.testFixtures.applyAsOneBatch
import com.pandulapeter.kubriko.testFixtures.awaitProcessed
import com.pandulapeter.kubriko.testFixtures.measureAllocatedBytesPerRun
import com.pandulapeter.kubriko.testFixtures.newManualKubriko
import com.pandulapeter.kubriko.types.SceneOffset
import com.pandulapeter.kubriko.types.SceneSize
import org.junit.Assume
import kotlin.random.Random
import kotlin.reflect.KClass
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.test.fail

/**
 * Adds, removes, replaces, and brings back random actors in two instances that share them, from outside and from the callbacks of the
 * detectors, while their masks change, and expects each detector to hear of exactly what a plain look at every actor of the scene finds.
 * `KUBRIKO_STRESS=1` tries many more seeds; a failure message starts with the one that reproduces it.
 */
class CollisionMembershipRandomTest {

    private open class Thing(val id: String, override var collisionMask: CollisionMask) : Collidable {
        override val body = BoxBody()

        override fun toString() = id
    }

    private class OtherThing(id: String, mask: CollisionMask) : Thing(id, mask)

    private class UniqueThing(id: String, mask: CollisionMask) : Thing(id, mask), Unique

    /** One of several that equal each other, such as the coins of a level that is built again. */
    private class Twin(id: String, private val kind: Int, mask: CollisionMask) : Thing(id, mask) {
        override fun equals(other: Any?) = other is Twin && other.kind == kind

        override fun hashCode() = kind
    }

    private class Detector(id: String, mask: CollisionMask, override val collidableTypes: List<KClass<out Collidable>>) : Thing(id, mask), CollisionDetector {
        val reports = ArrayList<List<Collidable>>()
        var reaction: (List<Collidable>) -> Unit = {}

        override fun onCollisionDetected(collidables: List<Collidable>) {
            reports += collidables.toList()
            reaction(reports.last())
        }
    }

    private class Things(override var actors: List<Actor>) : Group

    private class Instance(val real: ManualKubriko, val collisionManager: CollisionManager) {
        val scene get() = real.actorManager.allActors.value

        /** Builds the scene again with another equal actor in the place of each twin, as a restarted level does. */
        fun replaceTwins(twins: List<Twin>, name: String) {
            awaitLists(name)
            val rebuilt = scene.map { actor -> if (actor is Twin) twins.first { it == actor && it !== actor } else actor }
            real.actorManager.applyAsOneBatch(name) {
                real.actorManager.removeAll()
                real.actorManager.add(rebuilt)
            }
        }

        fun awaitLists(name: String) {
            real.actorManager.awaitProcessed()
            val collidables = scene.filterIsInstance<Collidable>()
            val detectors = scene.filterIsInstance<CollisionDetector>()
            val deadline = System.currentTimeMillis() + LIST_TIMEOUT_IN_MILLISECONDS
            while (!isSame(collidables, collisionManager.collidables.value) || !isSame(detectors, collisionManager.collisionDetectors.value)) {
                if (System.currentTimeMillis() > deadline) {
                    val strangers = collisionManager.collidables.value.filter { known -> collidables.none { it === known } }
                    val missing = collidables.filter { known -> collisionManager.collidables.value.none { it === known } }
                    fail("$name: the manager still has $strangers, which left the scene, and doesn't have $missing, which are in it.")
                }
                Thread.sleep(1)
            }
        }

        private fun isSame(expected: List<Any>, actual: List<Any>) = expected.size == actual.size && expected.indices.all { expected[it] === actual[it] }
    }

    private fun check(seed: Int, hasTwins: Boolean = false, areMasksReplaced: Boolean = false) {
        val random = Random(seed)
        val instances = List(2) { CollisionManager.newInstance().let { Instance(newManualKubriko(it), it) } }
        try {
            fun newMask() = random.newMask()
            val detectors = List(8) { index ->
                val types = listOf(Thing::class, OtherThing::class, UniqueThing::class, Detector::class, Twin::class).shuffled(random).take(1 + random.nextInt(3))
                Detector("detector$index", newMask(), types)
            }
            val things = List(35) { Thing("thing$it", newMask()) } + List(35) { OtherThing("other$it", newMask()) } + List(3) { UniqueThing("unique$it", newMask()) }
            val twins = if (hasTwins) List(12) { Twin("twin$it", it / 3, newMask()) } else emptyList()
            // Two that hold one and the same mask.
            things[1].collisionMask = things[0].collisionMask
            val masked = detectors + things + twins
            val groups = List(4) { Things(List(1 + random.nextInt(12)) { masked.random(random) }) }
            val everyone: List<Actor> = masked + groups

            fun ManualKubriko.change() {
                val actors = List(1 + random.nextInt(12)) { everyone.random(random) }
                when (random.nextInt(12)) {
                    0 -> actorManager.removeAll()
                    in 1..6 -> actorManager.add(actors)
                    7 -> {
                        actorManager.remove(actors)
                        actorManager.add(actors)
                    }
                    8 -> {
                        actorManager.add(actors)
                        actorManager.remove(actors)
                    }
                    else -> actorManager.remove(actors)
                }
            }
            repeat(ROUND_COUNT) { round ->
                val name = "Seed $seed, round $round"
                groups.random(random).actors = List(random.nextInt(12)) { masked.random(random) }
                instances.forEach { instance -> instance.real.actorManager.applyAsOneBatch(name) { repeat(1 + random.nextInt(4)) { instance.real.change() } } }
                if (hasTwins) instances.forEach { it.replaceTwins(twins, name) }
                instances.forEach { it.awaitLists(name) }
                masked.forEach { if (random.nextInt(5) == 0) random.change(it.collisionMask) }
                if (areMasksReplaced) masked.random(random).let { it.collisionMask = newMask() }
                instances.shuffled(random).forEach { instance ->
                    val scene = instance.scene
                    // Those that got another mask during the tick, which the detectors told later may or may not go by already.
                    val changed = mutableListOf<Collidable>()
                    detectors.forEach { detector ->
                        detector.reports.clear()
                        detector.reaction = { reported ->
                            if (areMasksReplaced && random.nextInt(4) == 0) {
                                masked.random(random).let {
                                    it.collisionMask = newMask()
                                    changed += it
                                }
                            }
                            if (random.nextInt(4) == 0) {
                                when (random.nextInt(4)) {
                                    0 -> instance.real.actorManager.remove(detector)
                                    1 -> instance.real.actorManager.remove(reported)
                                    2 -> {
                                        instance.real.actorManager.remove(reported)
                                        instance.real.actorManager.add(reported)
                                    }
                                    else -> instance.real.change()
                                }
                            }
                        }
                    }
                    instance.real.tick()
                    fun List<List<Collidable>>.withoutChanged() = map { reported -> reported.filter { actor -> changed.none { it === actor } } }.filter { it.isNotEmpty() }
                    detectors.filter { detector -> changed.none { it === detector } }.forEach { detector ->
                        val expected = if (scene.none { it === detector }) emptyList() else detector.collidableTypes.map { type ->
                            scene.filterIsInstance<Collidable>().filter { it !== detector && type.isInstance(it) && detector.isCollidingWith(it) }
                        }
                        assertEquals(expected.withoutChanged().names(), detector.reports.withoutChanged().names(), "$name: what $detector heard of")
                    }
                    instance.awaitLists("$name, after the callbacks")
                }
            }
        } finally {
            instances.forEach { it.real.dispose() }
        }
    }

    private fun List<List<Collidable>>.names() = map { reported -> reported.map { it.toString() } }

    private fun Random.place() = SceneOffset((nextFloat() * AREA).sceneUnit, (nextFloat() * AREA).sceneUnit)

    private fun Random.size() = SceneSize((1 + nextFloat() * 80).sceneUnit, (1 + nextFloat() * 80).sceneUnit)

    private fun Random.newMask(): CollisionMask = when (nextInt(3)) {
        0 -> CircleCollisionMask(initialPosition = place(), initialRadius = (1 + nextFloat() * 40).sceneUnit)
        1 -> EllipseCollisionMask(initialPosition = place(), initialSize = size())
        else -> BoxCollisionMask(initialPosition = place(), initialSize = size())
    }

    private fun Random.change(mask: CollisionMask) {
        if (nextBoolean()) {
            mask.position = place()
        } else {
            when (mask) {
                is CircleCollisionMask -> mask.radius = (1 + nextFloat() * 40).sceneUnit
                is BoxCollisionMask -> mask.size = size()
                is PolygonCollisionMask -> mask.rotation = (nextFloat() * 6).rad
                else -> Unit
            }
        }
    }

    @Test
    fun detectorsHearOfExactlyWhatIsInTheirScene() = (0 until 15).forEach { check(it) }

    @Test
    fun detectorsHearOfTheActorThatReplacedAnEqualOne() = (0 until 15).forEach { check(it, hasTwins = true) }

    @Test
    fun detectorsHearOfActorsThatGotAnotherMask() = (0 until 15).forEach { check(it, areMasksReplaced = true) }

    @Test
    fun detectorsHearOfExactlyWhatIsInTheirSceneForManySeeds() = checkManySeeds { check(it) }

    @Test
    fun detectorsHearOfTheActorThatReplacedAnEqualOneForManySeeds() = checkManySeeds { check(it, hasTwins = true) }

    @Test
    fun detectorsHearOfActorsThatGotAnotherMaskForManySeeds() = checkManySeeds { check(it, areMasksReplaced = true) }

    private fun checkManySeeds(check: (Int) -> Unit) {
        Assume.assumeTrue(System.getenv("KUBRIKO_STRESS") == "1")
        val firstSeed = Random.nextInt(1_000_000)
        println("Actors come and go with the seeds from $firstSeed")
        repeat(300) { check(firstSeed + it) }
    }

    /** What a game does to start a level again: a data class coin per place, taken out and put back in one go. */
    private data class Coin(val column: Int) : Collidable {
        override val body = BoxBody()
        override val collisionMask = CircleCollisionMask(initialPosition = SceneOffset((column * 100f).sceneUnit, 0f.sceneUnit), initialRadius = 10f.sceneUnit)
        var isCollected = false
    }

    @Test
    fun aCoinOfARestartedLevelCanBeCollectedAgain() {
        val collisionManager = CollisionManager.newInstance()
        newManualKubriko(collisionManager).use { kubriko ->
            val player = Detector("player", CircleCollisionMask(initialPosition = SceneOffset.Zero, initialRadius = 10f.sceneUnit), listOf(Coin::class))
            player.reaction = { reported -> reported.forEach { (it as Coin).isCollected = true } }
            kubriko.actorManager.add(player, Coin(0), Coin(1))
            kubriko.tickUntil { player.reports.isNotEmpty() }

            val coins = listOf(Coin(0), Coin(1))
            kubriko.actorManager.applyAsOneBatch {
                kubriko.actorManager.remove(kubriko.actorManager.allActors.value.filterIsInstance<Coin>())
                kubriko.actorManager.add(coins)
            }
            assertTrue(kubriko.actorManager.allActors.value.any { it === coins[0] }, "The new coin isn't in the scene.")

            Instance(kubriko, collisionManager).awaitLists("The restarted level")
            kubriko.tick()

            assertTrue(coins[0].isCollected, "The new coin wasn't reported.")
        }
    }

    private class Shifter(private val standing: CollisionMask, private val crouching: CollisionMask) : Collidable {
        override val body = BoxBody()
        var isCrouching = false
        override val collisionMask get() = if (isCrouching) crouching else standing
    }

    @Test
    fun anActorThatSwitchesItsMaskIsFoundAmongFew() = checkSwitchedMask(otherCount = 10)

    @Test
    fun anActorThatSwitchesItsMaskIsFoundAmongMany() = checkSwitchedMask(otherCount = 40)

    private fun checkSwitchedMask(otherCount: Int) {
        val collisionManager = CollisionManager.newInstance()
        newManualKubriko(collisionManager).use { kubriko ->
            fun circle(x: Float) = CircleCollisionMask(initialPosition = SceneOffset(x.sceneUnit, 0f.sceneUnit), initialRadius = 10f.sceneUnit)
            val shifter = Shifter(standing = circle(-500f), crouching = circle(0f))
            val sensor = Detector("sensor", circle(5f), listOf(Collidable::class))
            kubriko.actorManager.add(listOf(shifter, sensor) + List(otherCount) { Thing("far$it", circle(1_000f + it * 100f)) })
            Instance(kubriko, collisionManager).awaitLists("Start")
            kubriko.tick()

            shifter.isCrouching = true
            kubriko.tick(count = 10)

            assertEquals(10, sensor.reports.size, "Reports in 10 ticks, with $otherCount others in the scene")
        }
    }

    /** One that makes a new mask each time it is asked for it. */
    private class Renewer(private val x: Float) : Collidable {
        override val body = BoxBody()
        var maskCount = 0
        override val collisionMask: CollisionMask
            get() {
                maskCount++
                return CircleCollisionMask(initialPosition = SceneOffset(x.sceneUnit, 0f.sceneUnit), initialRadius = 10f.sceneUnit)
            }
    }

    @Test
    fun anActorWithANewMaskOnEveryReadIsFoundAndAskedForItOncePerTick() {
        val collisionManager = CollisionManager.newInstance()
        newManualKubriko(collisionManager).use { kubriko ->
            val near = Renewer(0f)
            val renewers = List(40) { Renewer(1_000f + it * 100f) }
            val sensor = Detector("sensor", CircleCollisionMask(initialPosition = SceneOffset.Zero, initialRadius = 10f.sceneUnit), listOf(Collidable::class))
            kubriko.actorManager.add(renewers + near + sensor)
            Instance(kubriko, collisionManager).awaitLists("Start")
            kubriko.tick()
            sensor.reports.clear()
            renewers.forEach { it.maskCount = 0 }

            kubriko.tick(count = 10)

            assertEquals(List(10) { listOf<Collidable>(near) }, sensor.reports)
            assertEquals(List(40) { 10 }, renewers.map { it.maskCount }, "Masks asked for in 10 ticks")
        }
    }

    @Test
    fun actorsThatSwitchTheirMasksOnEveryTickCostNoAllocation() {
        val collisionManager = CollisionManager.newInstance()
        newManualKubriko(collisionManager).use { kubriko ->
            fun circle(x: Float) = CircleCollisionMask(initialPosition = SceneOffset(x.sceneUnit, 0f.sceneUnit), initialRadius = 10f.sceneUnit)
            val shifters = List(100) { Shifter(standing = circle(it * 100f + 1_000f), crouching = circle(it * -100f - 1_000f)) }
            kubriko.actorManager.add(shifters + Detector("sensor", circle(0f), listOf(Collidable::class)))
            Instance(kubriko, collisionManager).awaitLists("Start")
            kubriko.tick()

            val allocatedWhileStanding = measureAllocatedBytesPerRun { kubriko.tick() }
            val allocatedWhileSwitching = measureAllocatedBytesPerRun {
                for (index in shifters.indices) shifters[index].isCrouching = !shifters[index].isCrouching
                kubriko.tick()
            }

            assertTrue(allocatedWhileSwitching <= ALLOCATION_BUDGET_IN_BYTES, "Measured $allocatedWhileSwitching B/tick.")
            assertTrue(allocatedWhileSwitching - allocatedWhileStanding < 32, "Measured $allocatedWhileSwitching B/tick, and $allocatedWhileStanding B/tick without switching.")
        }
    }

    private companion object {
        const val AREA = 500f
        const val ROUND_COUNT = 40
        const val ALLOCATION_BUDGET_IN_BYTES = 1_024.0
        const val LIST_TIMEOUT_IN_MILLISECONDS = 5_000
    }
}
