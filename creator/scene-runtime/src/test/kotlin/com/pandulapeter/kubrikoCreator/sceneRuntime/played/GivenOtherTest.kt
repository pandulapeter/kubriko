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

import com.example.playable.generated.Hammer
import com.example.playable.generated.Mallet
import com.example.playable.generated.Nail
import com.example.playable.generated.Tack
import com.pandulapeter.kubriko.gameTesting.GameTest
import kotlin.reflect.KMutableProperty0
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Plays the custom Blocks that are given another Actor (`GivenOtherTypes`).
 */
class GivenOtherTest {

    @Test
    fun aCustomBlockActsOnTheOtherActorItIsGiven() = playableGameTest {
        val hammer = place(Hammer.metadata)
        val nail = place(Nail.metadata, x = 10f)
        val tack = place(Tack.metadata, x = 200f)
        play(1, hammer::order)
        assertEquals(listOf(2f, 2f), listOf(nail.depth, tack.depth))
        play(4, hammer::order)
        assertEquals(listOf(3f, 2f), listOf(nail.depth, tack.depth), "Only the nearest is struck, by the parameter's starting value.")
        play(3, hammer::order)
        assertEquals(3f, hammer.seen)
        play(2, hammer::order)
        assertEquals(listOf(3f, 0f), listOf(nail.depth, tack.depth), "A Manager type's works on a type inheriting from its own.")
        assertNoFrameAllocates()
        play(1, hammer::order)
        advanceFrames()
        assertEquals(1, actors<Tack>().size)
        assertEquals(0, actors<Nail>().size, "At 5 it is removed.")
    }

    @Test
    fun aChildsTakesItsParentsPlaceAndRunsItForTheSameOtherActor() = playableGameTest {
        val mallet = place(Mallet.metadata)
        val nail = place(Nail.metadata, x = 10f)
        play(1, mallet::order)
        assertEquals(2f to 1f, nail.depth to mallet.blows)
    }

    private fun GameTest.play(number: Int, order: KMutableProperty0<Float>) {
        order.set(number.toFloat())
        advanceFrames()
    }
}
