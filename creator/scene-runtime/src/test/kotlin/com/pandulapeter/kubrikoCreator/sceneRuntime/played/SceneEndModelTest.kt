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

import androidx.compose.ui.input.key.Key
import com.example.playable.generated.Acrobat
import com.example.playable.generated.Circus
import com.example.playable.generated.GeneratedScenes
import com.example.playable.generated.Lemming
import com.pandulapeter.kubriko.gameTesting.GameTest
import com.pandulapeter.kubriko.manager.StateManager
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Plays random games of Lemmings (`SceneEndTypes`), some of whom go to a Scene on one frame, each in any way, which then takes any time to
 * be read, and may break off, against a naive model of what the codegen package's `CLAUDE.md` says of a Scene that ends: each who asks
 * costs one life, and nobody does anything more until the Scenes are there or all go on together.
 */
class SceneEndModelTest {

    @Test
    fun randomGamesGoAsTheModelSays() {
        repeat(SEED_COUNT) { seed ->
            val reading = WallReading()
            try {
                playableGameTest(metadata = reading.metadata) { Play(this, reading, Random(seed)).run { repeat(STEP_COUNT) { step() } } }
            } catch (failure: Throwable) {
                throw AssertionError("Seed $seed: ${failure.message}", failure)
            } finally {
                reading.isWaiting = false
            }
        }
    }

    private class Play(private val game: GameTest, private val reading: WallReading, private val random: Random) {
        private val circus = game.manager<Circus>()
        private val scenes = game.manager<GeneratedScenes>()
        private val acrobat: Acrobat
        private val missing = mutableSetOf<String>()
        private var lives = 0f

        init {
            game.goToScene(SCENES.first())
            game.press(Key.Spacebar)
            acrobat = game.place(Acrobat.metadata)
        }

        fun step() {
            game.awaitCollisions()
            val shown = scenes.shownScene!!
            val target = SCENES[random.nextInt(SCENES.size)]
            val lemmings = game.actors<Lemming>()
            val isKnownToBeMissing = target in missing
            val asking = lemmings.filter { random.nextInt(3) > 0 }
            val framesBefore = lemmings.map { it.frames }
            asking.forEach {
                it.goal = if (target == shown) 0f else SCENES.indexOf(target) + 1f
                it.way = ways(it).random(random).toFloat()
            }
            reading.isBroken = isKnownToBeMissing || random.nextBoolean()
            reading.isWaiting = true
            advance()
            lives -= asking.size
            check("as it was asked for")
            assertEquals(framesBefore.map { it + 1f }, lemmings.map { it.frames })
            val isHeld = asking.isNotEmpty() && !isKnownToBeMissing
            // One that is looked for again beside the game would be so on each frame.
            if (!isHeld) lemmings.forEach { it.way = 0f }
            val waiting = random.nextInt(MOST_FRAMES_HELD)
            repeat(waiting) { advance() }
            check("while the next Scene was read")
            assertEquals(framesBefore.map { it + 1f + if (isHeld) 0 else waiting }, lemmings.map { it.frames })
            lemmings.forEach { it.way = 0f }
            if (random.nextInt(4) == 0) pause()
            reading.isWaiting = false
            if (reading.isBroken || asking.isEmpty()) {
                if (asking.isNotEmpty()) missing += target
                goOnTogether(lemmings)
                assertEquals(shown, scenes.shownScene)
                assertEquals(lemmings, game.actors<Lemming>())
            } else {
                missing.clear()
                val frames = lemmings.map { it.frames }
                game.advanceUntil(timeoutInMilliseconds = Long.MAX_VALUE) { game.actors<Lemming>().none { it in lemmings } && scenes.isSceneSettled }
                assertEquals(target, scenes.shownScene)
                assertEquals(frames, lemmings.map { it.frames }, "Those who left did nothing more.")
                goOnTogether(game.actors<Lemming>())
            }
            check("after it")
        }

        /**
         * The ways this Lemming can go in on the next frame: those of a state it isn't in are gone, as is one it is in already.
         */
        private fun ways(lemming: Lemming) = if (lemming.starts > 0f && lemming !in leftWalking) (1..8).toList() else listOf(1, 2, 3, 4, 8)

        private val leftWalking = mutableSetOf<Lemming>()

        /**
         * Plays a frame, on which the Manager type and the Actor that stays do as on any other.
         */
        private fun advance() {
            game.actors<Lemming>().forEach { if (it.way == 6f || it.way == 7f) leftWalking += it }
            val (circusFrames, acrobatFrames) = circus.frames to acrobat.frames
            game.advanceFrames()
            assertEquals(listOf(circusFrames + 1f, acrobatFrames + 1f), listOf(circus.frames, acrobat.frames))
        }

        private fun pause() {
            val state = game.manager<StateManager>()
            state.updateIsRunning(false)
            val frames = game.actors<Lemming>().map { it.frames }
            game.advanceFrames(random.nextInt(5))
            assertEquals(frames, game.actors<Lemming>().map { it.frames })
            state.updateIsRunning(true)
        }

        /**
         * Plays until [lemmings] are updated, all from the same frame on, and never miss one again.
         */
        private fun goOnTogether(lemmings: List<Lemming>) {
            val before = lemmings.map { it.frames }
            game.advanceUntil(timeoutInMilliseconds = Long.MAX_VALUE) {
                val passed = lemmings.mapIndexed { index, lemming -> lemming.frames - before[index] }.toSet()
                assertEquals(1, passed.size, "They go on together.")
                passed.single() > 0f && scenes.currentScene == scenes.shownScene
            }
            val now = lemmings.map { it.frames }
            advance()
            advance()
            assertEquals(now.map { it + 2f }, lemmings.map { it.frames })
        }

        private fun check(moment: String) = assertEquals(lives, circus.lives, "The lives $moment.")
    }

    private companion object {
        const val SEED_COUNT = 60
        const val STEP_COUNT = 25
        const val MOST_FRAMES_HELD = 12
        val SCENES = listOf("Cliff", "Valley")
    }
}
