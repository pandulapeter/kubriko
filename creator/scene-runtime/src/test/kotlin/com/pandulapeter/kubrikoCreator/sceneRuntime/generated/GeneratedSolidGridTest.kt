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
import com.pandulapeter.kubriko.actor.body.BoxBody
import com.pandulapeter.kubriko.collision.mask.BoxCollisionMask
import com.pandulapeter.kubriko.collision.mask.CollisionMask
import com.pandulapeter.kubriko.gameTesting.GameTest
import com.pandulapeter.kubriko.gameTesting.gameTest
import com.pandulapeter.kubriko.helpers.extensions.sceneUnit
import com.pandulapeter.kubriko.types.SceneOffset
import com.pandulapeter.kubriko.types.SceneSize
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class GeneratedSolidGridTest {

    /**
     * Counts how often its mask is asked for, which is how often anything looks at it.
     */
    private class Block(x: Float, y: Float, override val _isInTheWay: Boolean = true) : GeneratedSolids.Solid {
        override val _solid = GeneratedSolids.Body()
        override val _canMove = true
        override val body = BoxBody(initialPosition = at(x, y), initialSize = SIZE)
        var looks = 0
            private set
        private val mask = BoxCollisionMask(initialPosition = body.position, initialSize = SIZE)
        override val collisionMask: CollisionMask
            get() {
                looks++
                return mask
            }

        override fun onAdded(kubriko: Kubriko) = _solid.enter(kubriko)

        /**
         * Goes to [x] and [y] without a step, as a Jump to Block takes an Actor in its update, which then steps by [movement].
         */
        fun update(x: Float = body.position.x.raw, y: Float = body.position.y.raw, movement: Float = 0f): Float {
            body.position = at(x, y)
            mask.position = body.position
            body.position += _solid.step(this, at(movement * 100, 0f), seconds = 0.01f)
            mask.position = body.position
            _solid.finish(this)
            return body.position.x.raw
        }
    }

    @Test
    fun oneThatJumpedIsInTheWayWhereItIsNowAndNoLongerWhereItWas() = gameTest {
        val leader = Block(0f, 1_000f)
        val jumper = Block(0f, 0f)
        val atItsOldPlace = Block(-100f, 0f)
        val atItsNewPlace = Block(9_900f, 0f)
        val blocks = listOf(leader, jumper, atItsOldPlace, atItsNewPlace)
        add(*blocks.toTypedArray())
        blocks.forEach { it.update() }
        leader.update()
        jumper.update(x = 10_000f)
        assertEquals(0f, atItsOldPlace.update(movement = 100f))
        assertEquals(10_000f - WIDTH, atItsNewPlace.update(movement = 100f), 0.1f)
    }

    @Test
    fun oneThatJumpedMakesNoOneElseLookFarther() = gameTest {
        val blocks = List(COLUMNS * COLUMNS) { Block((it % COLUMNS) * SPACING, (it / COLUMNS) * SPACING) }
        val leader = Block(0f, -1_000f)
        add(leader, *blocks.toTypedArray())

        // The first to step brings the grid up to date, before the jump.
        fun looksOfAFrame(jumpsTo: Float): Int {
            leader.update()
            blocks.first().update(x = jumpsTo)
            val looksBefore = blocks.sumOf { it.looks }
            blocks.drop(1).forEach { it.update(movement = 1f) }
            return blocks.sumOf { it.looks } - looksBefore
        }
        repeat(3) { looksOfAFrame(jumpsTo = 0f) }
        val usual = looksOfAFrame(jumpsTo = 0f)
        listOf(-10_000f, 0f, 2 * COLUMNS * SPACING).forEach { place ->
            val looks = looksOfAFrame(jumpsTo = place)
            assertTrue(looks < usual * 1.5f, "They look at others $looks times rather than $usual.")
        }
    }

    @Test
    fun howeverManyJumpEachFindsExactlyThoseNearIt() = gameTest {
        val random = Random(1)
        val blocks = List(400) { Block(random.nextFloat() * AREA, random.nextFloat() * AREA, _isInTheWay = it % 10 != 0) }
        val grid = GeneratedSolidGrid(GeneratedActorLists.of(kubriko))
        add(*blocks.toTypedArray())
        repeat(5) {
            blocks.forEachIndexed { index, block ->
                grid.refresh(block._solid)
                val distance = if (index % 3 == 0) AREA else 5f
                repeat(1 + index % 2) {
                    block.body.position += at(random.nextFloat() * distance, random.nextFloat() * distance)
                    block.collisionMask.position = block.body.position
                    grid.note(block)
                }
                assertFinds(grid, block, blocks)
            }
        }
    }

    private fun assertFinds(grid: GeneratedSolidGrid, block: Block, blocks: List<Block>) {
        val found = ArrayList<GeneratedSolids.Solid>().also { grid.find(block, reach = 10f, it) }
        val near = blocks.filter { it !== block && it._isInTheWay && gapOf(it, block) < 10f }
        assertEquals(emptyList(), near - found.toSet())
        assertEquals(found.size, found.toSet().size, "None is found twice.")
        assertTrue(found.all { it._isInTheWay && it !== block })
        // How far the others moved at most, but for those that jumped, is all that is looked in besides.
        assertTrue(found.all { gapOf(it as Block, block) < 10f + 4 * WIDTH })
    }

    private fun gapOf(one: Block, other: Block): Float {
        val offset = one.body.position - other.body.position
        return maxOf(kotlin.math.abs(offset.x.raw), kotlin.math.abs(offset.y.raw)) - WIDTH
    }

    @Test
    fun jumpingAllocatesNothing() = gameTest {
        val blocks = List(200) { Block(it * SPACING, 0f) }
        add(*blocks.toTypedArray())
        add(object : com.pandulapeter.kubriko.actor.traits.Dynamic {
            private var frame = 0

            override fun update(deltaTimeInMilliseconds: Int) {
                frame++
                for (index in blocks.indices) blocks[index].update(x = index * SPACING, y = if (index % 2 == 0) (frame % 2) * 5_000f else 0f, movement = 1f)
            }
        })
        advanceFrames(10)
        val allocatedBytes = measureAllocatedBytesPerFrame()
        assertTrue(allocatedBytes < 1.0, "A frame allocates $allocatedBytes bytes.")
    }

    private companion object {
        const val WIDTH = 32f
        const val SPACING = 80f
        const val COLUMNS = 20
        const val AREA = 2_000f
        val SIZE = SceneSize(WIDTH.sceneUnit, WIDTH.sceneUnit)

        fun at(x: Float, y: Float) = SceneOffset(x.sceneUnit, y.sceneUnit)
    }
}
