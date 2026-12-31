/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.sceneRuntime.played

import com.example.playable.generated.Fledgling
import com.example.playable.generated.GeneratedScenes
import com.example.playable.generated.Hatchling
import com.example.playable.generated.HatchlingBase
import com.example.playable.generated.Mayfly
import com.example.playable.generated.Registrar
import com.example.playable.generated.Swallow
import com.example.playable.generated.Swift
import com.pandulapeter.kubriko.gameTesting.GameTest
import com.pandulapeter.kubriko.manager.ActorManager
import com.pandulapeter.kubriko.types.SceneOffset
import kotlin.concurrent.thread
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Plays random games of Mayflies (`OrderTypes`), which add, remove, and time each other and themselves over frames of random
 * lengths and Scene changes, against a naive model of what the actors and codegen packages' `CLAUDE.md` say happens when.
 */
class MayflyOrderModelTest {

    @Test
    fun randomGamesGoAsTheModelSays() {
        repeat(SEED_COUNT) { seed ->
            try {
                playableGameTest(frameDurationInMilliseconds = LONGEST_FRAME) { play(Random(seed)) }
            } catch (failure: Throwable) {
                throw AssertionError("Seed $seed: ${failure.message}", failure)
            }
        }
    }

    private fun GameTest.play(random: Random) {
        val model = Model()
        val registrar = manager<Registrar>()
        model.eggs = registrar.eggs.toInt()
        var swallow: Swallow? = null
        repeat(STEP_COUNT) { step ->
            if (random.nextInt(4) == 0) {
                val seconds = SECONDS[random.nextInt(SECONDS.size)]
                val mayfly = Mayfly.metadata.instantiate(SceneOffset.Zero).restore()
                mayfly.seconds = seconds
                mayfly.restless = random.nextInt(2).toFloat()
                add(mayfly)
                model.add(Fly(age = (seconds * 1000).toLong(), isRestless = mayfly.restless > 0f))
            }
            if (random.nextInt(SCENE_CHANGE_ODDS) == 0) {
                changeScene(model, registrar, isAskedTwice = random.nextBoolean())
                swallow = null
            }
            val mayflies = actors<Mayfly>()
            // One that hasn't started would follow its order later.
            val orders = model.flies.map { if (random.nextInt(3) == 0 && !it.isWaiting) 1 + random.nextInt(ORDER_COUNT) else 0 }
            mayflies.forEachIndexed { index, mayfly -> mayfly.order = orders[index].toFloat() }
            val frame = 1 + random.nextInt(LONGEST_FRAME)
            val visitor = when (random.nextInt(8)) {
                0, 1 -> unplaced(Swift.metadata, x = FAR_AWAY)
                2 -> unplaced(Hatchling.metadata)
                3 -> unplaced(Fledgling.metadata)
                4, 5 -> unplaced(Swallow.metadata, x = FAR_AWAY)
                else -> null
            }
            if (visitor != null) add(visitor)
            advanceBy(frame.toLong())
            model.advance(frame, orders)
            if (visitor is Swift) assertContains(manager<ActorManager>().visibleActorsWithinViewport.value, visitor, "Step $step, one that came into the view as it started")
            if (visitor is HatchlingBase) {
                visitor.chirp()
                assertEquals(listOf(1f, 0f, 0f, 1f), with(visitor) { listOf(chirps, presses, frames, starts) }, "Step $step, one with a hand-written parent")
            }
            swallow?.let {
                assertEquals(1f, it.frames, "Step $step, one that sleeps far away, on the frame after it came near as it started")
                remove(it)
            }
            swallow = visitor as? Swallow
            if (visitor != null && swallow == null) remove(visitor)
            assertSame(model, registrar, "Step $step, $frame ms, orders $orders")
        }
    }

    /**
     * Has two more threads add and remove Mayflies, and restart the Scene in every other game, while the frames go on without waiting
     * for either: however they fall together, nothing a Mayfly does as it starts is lost, nor done twice.
     */
    @Test
    fun randomGamesOnSeveralThreadsLoseNothing() {
        repeat(THREADED_SEED_COUNT) { seed ->
            try {
                playableGameTest { playOnSeveralThreads(seed) }
            } catch (failure: Throwable) {
                throw AssertionError("Seed $seed: ${failure.message}", failure)
            }
        }
    }

    private fun GameTest.playOnSeveralThreads(seed: Int) {
        val registrar = manager<Registrar>()
        val scenes = manager<GeneratedScenes>()
        val actorManager = manager<ActorManager>()
        val changesScenes = seed % 2 == 1
        if (changesScenes) goToScene("Pond")
        val eggsLaidByFrames = registrar.eggs - registrar.hatched
        var frames = 0
        val lists = List(2) { mutableListOf<Mayfly>() }
        val threads = lists.mapIndexed { index, added ->
            thread {
                val random = Random(seed * 2 + index)
                repeat(THREADED_STEP_COUNT) {
                    if (random.nextInt(3) == 0 && added.isNotEmpty()) {
                        actorManager.remove(added.removeAt(random.nextInt(added.size)))
                    } else {
                        actorManager.add(List(1 + random.nextInt(3)) { Mayfly.metadata.instantiate(SceneOffset.Zero).restore() }.also(added::addAll))
                    }
                    if (changesScenes && random.nextInt(THREADED_STEP_COUNT / 4) == 0) scenes.restart()
                    if (random.nextInt(8) == 0) Thread.sleep(1)
                }
            }
        }
        while (threads.any { it.isAlive }) {
            measureAllocatedBytesPerFrame(warmUpFrames = 0, measuredFrames = FREE_FRAMES)
            frames += FREE_FRAMES
        }
        threads.forEach { it.join() }
        do {
            advanceFrames()
            frames++
        } while (!scenes.isSceneSettled)
        advanceFrames(2)
        frames += 2
        val started = registrar.eggs - eggsLaidByFrames - frames
        assertEquals(started, registrar.births, "Those that started, and the Manager type heard of.")
        if (changesScenes) {
            // What one of the last Scene sends once the next was asked for is dropped.
            assertContains(0f..started, registrar.hatched, "Those that started, and may have sent so.")
        } else {
            assertEquals(started, registrar.hatched, "Those that started, and sent so.")
        }
        // A Scene still being read may take the place of this one any time.
        if (changesScenes) return
        assertTrue(actors<Mayfly>().all { it.hatches == 1f }, "Every one here started once.")
        assertEquals(lists.flatten().toSet(), actors<Mayfly>().toSet())
    }

    private fun GameTest.assertSame(model: Model, registrar: Registrar, message: String) {
        assertEquals(model.flies.map { it.toString() }, actors<Mayfly>().map { it.describe() }, message)
        assertEquals(model.farewells, registrar.farewells.toInt(), "$message: farewells")
        assertEquals(model.emptyFrames, registrar.emptyFrames.toInt(), "$message: empty frames")
        assertEquals(model.eggs, registrar.eggs.toInt(), "$message: eggs")
        assertEquals(model.hatched, registrar.hatched.toInt(), "$message: hatched")
        assertEquals(model.births, registrar.births.toInt(), "$message: births")
        // Kubriko removes on its own thread, so a Manager type may hear of it on that very frame or on the next.
        assertContains(model.deaths..model.deaths + model.newlyDead, registrar.deaths.toInt(), "$message: deaths")
    }

    /**
     * Goes to the Pond, or restarts it. How many frames that takes differs from run to run, so the frames the new Mayflies had by
     * the end are read from them, and what every frame of the change counts isn't judged. One of the last Scene that waited to start
     * may leave before.
     */
    private fun GameTest.changeScene(model: Model, registrar: Registrar, isAskedTwice: Boolean) {
        val scenes = manager<GeneratedScenes>()
        val sceneChanges = scenes.sceneChanges
        if (scenes.shownScene == "Pond") scenes.restart() else scenes.goTo("Pond")
        if (isAskedTwice) scenes.goTo("Pond")
        advanceUntil(timeoutInMilliseconds = Long.MAX_VALUE) { scenes.sceneChanges != sceneChanges && scenes.isSceneSettled && scenes.shownScene == "Pond" }
        advanceFrames()
        assertEquals(sceneChanges + 1, scenes.sceneChanges, "One change, however often it was asked for.")
        val frames = actors<Mayfly>().map { it.frames.toInt() }
        assertEquals(2, frames.size, "The Pond's own Mayflies.")
        val waiting = model.flies.count { it.isWaiting }
        model.startScene(frames.first(), LONGEST_FRAME)
        model.emptyFrames = registrar.emptyFrames.toInt()
        model.eggs = registrar.eggs.toInt()
        assertContains(model.hatched - waiting..model.hatched, registrar.hatched.toInt(), "Scene change: hatched")
        assertContains(model.births - waiting..model.births, registrar.births.toInt(), "Scene change: births")
        model.hatched = registrar.hatched.toInt()
        model.births = registrar.births.toInt()
        assertSame(model, registrar, "Scene change")
    }

    private fun Mayfly.describe() = "$currentState, $frames frames, $rings rings, $pulses pulses, $starts starts, $ends ends, $olds olds, $hatches hatches"

    private class Fly(val age: Long = 250, val isRestless: Boolean = false) {
        var state = YOUNG
        var frames = 0
        var rings = 0
        var pulses = 0
        var starts = 0
        var ends = 0
        var olds = 0
        var isRemoved = false

        /**
         * Until the frame after it was added, which is also when its Timer starts.
         */
        var isWaiting = true
            private set

        /**
         * The milliseconds left of its two Timers, or null while they don't run.
         */
        var ageLeft: Long? = null
        var pulseLeft: Long? = null

        fun start() {
            isWaiting = false
            ageLeft = age
        }

        fun switchTo(next: Int) {
            if (state == next) return
            if (state == GROWN) {
                ends++
                ageLeft = null
            }
            state = next
            if (next == OLD) olds++
            if (next == GROWN) {
                starts++
                ageLeft = age
                if (isRestless) switchTo(OLD)
            }
        }

        fun runTimers(milliseconds: Int) {
            ageLeft = ageLeft?.minus(milliseconds)
            pulseLeft = pulseLeft?.minus(milliseconds)
            ageLeft?.let {
                if (it <= 0) {
                    ageLeft = null
                    rings++
                }
            }
            pulseLeft?.let {
                if (it <= 0) {
                    pulseLeft = (it + PULSE).coerceAtLeast(1)
                    pulses++
                }
            }
        }

        override fun toString() = "$state, ${frames.toFloat()} frames, ${rings.toFloat()} rings, ${pulses.toFloat()} pulses, ${starts.toFloat()} starts, ${ends.toFloat()} ends, ${olds.toFloat()} olds, ${if (isWaiting) 0f else 1f} hatches"
    }

    private class Model {
        var flies = listOf<Fly>()
            private set
        var births = 0
        var deaths = 0
            private set
        var farewells = 0
            private set
        var emptyFrames = 0
        var eggs = 0
        var hatched = 0
        var newlyDead = 0
            private set

        fun add(fly: Fly) {
            flies += fly
        }

        fun startScene(frames: Int, milliseconds: Int) {
            val starting = flies.count { it.isWaiting } + 2
            births += starting
            hatched += starting
            deaths += newlyDead
            newlyDead = 0
            flies = List(2) { Fly().apply { start() } }
            repeat(frames) {
                flies.forEach { fly ->
                    fly.runTimers(milliseconds)
                    fly.frames++
                }
            }
        }

        fun advance(milliseconds: Int, orders: List<Int>) {
            val added = mutableListOf<Fly>()
            flies.forEachIndexed { index, fly ->
                if (fly.isRemoved || fly.isWaiting) return@forEachIndexed
                fly.runTimers(milliseconds)
                fly.frames++
                when (orders[index]) {
                    1 -> fly.switchTo(GROWN)
                    2 -> fly.switchTo(OLD)
                    3 -> fly.ageLeft = fly.age
                    4 -> fly.ageLeft = null
                    5 -> remove(fly)
                    REMOVE_OTHERS -> flies.forEach { if (it !== fly && !it.isWaiting) remove(it) }
                    7 -> listOf(GROWN, OLD, GROWN).forEach(fly::switchTo)
                    8 -> {
                        fly.ageLeft = null
                        fly.pulseLeft = PULSE
                    }
                    ADD -> added += Fly(fly.age)
                    10 -> fly.pulseLeft = null
                }
            }
            val starting = flies.filter { it.isWaiting }
            starting.forEach(Fly::start)
            births += starting.size
            hatched += starting.size
            eggs += 1 + starting.size
            deaths += newlyDead
            newlyDead = flies.count { it.isRemoved }
            flies = flies.filterNot { it.isRemoved }
            if (flies.isEmpty()) emptyFrames++
            flies += added
        }

        private fun remove(fly: Fly) {
            if (!fly.isRemoved) farewells++
            fly.isRemoved = true
        }
    }

    private companion object {
        const val FAR_AWAY = 50_000f
        const val SEED_COUNT = 60
        const val STEP_COUNT = 120
        const val THREADED_SEED_COUNT = 10
        const val THREADED_STEP_COUNT = 400
        const val FREE_FRAMES = 50
        const val SCENE_CHANGE_ODDS = 30
        const val LONGEST_FRAME = 200
        const val ORDER_COUNT = 10
        const val REMOVE_OTHERS = 6
        const val ADD = 9
        const val PULSE = 125L
        const val YOUNG = 0
        const val GROWN = 1
        const val OLD = 2
        val SECONDS = floatArrayOf(0.125f, 0.25f, 0.5f)
    }
}
