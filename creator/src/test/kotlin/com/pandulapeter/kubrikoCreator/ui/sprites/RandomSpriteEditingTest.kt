/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.sprites

import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import com.pandulapeter.kubrikoCreator.sprites.pixels.Pixel
import com.pandulapeter.kubrikoCreator.sprites.pixels.PixelImage
import com.pandulapeter.kubrikoCreator.sprites.pixels.SpriteFrames
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Many presses of random tools in a row on random small sprites, down to a single pixel, starting and ending past their
 * edges too, and with pixels left floating from one to the next.
 */
class RandomSpriteEditingTest {
    private val palette = listOf(PixelImage.TRANSPARENT, 0x00FF0000, 0xFF0000FF.toInt(), 0xFF00FF00.toInt(), 0x80FF0000.toInt())

    /**
     * A sprite being edited, with every image it was in turn.
     */
    private class Editing(first: PixelImage) {
        val history = mutableListOf(first)
        val state = SpriteEditorState().apply {
            isShown = true
            showSprite("drawable/hero.png")
            onRead(SpriteFrames.of(first, sheet = null))
        }
        val image get() = state.draft!!.current.frames.single()

        /**
         * The image as the canvas shows it, with what floats over it.
         */
        val shown get() = state.floating?.let { image.with(it.pixelsOn(image)) } ?: image

        fun draw(pixels: List<Pixel>) {
            state.draw(0, pixels)
            if (image != history.last()) history += image
        }

        fun drag(from: IntOffset, to: IntOffset) {
            val gesture = SpriteGesture.start(state, image, from, isSecondary = false, ::draw)
            if (to != from) gesture.moveTo(to)
            gesture.finish(::draw)
        }
    }

    private fun Random.editing(): Editing {
        val width = nextInt(1, 6)
        val height = nextInt(1, 6)
        return Editing(PixelImage(width, height, IntArray(width * height) { palette.random(this) }))
    }

    private fun Random.point(image: PixelImage) = IntOffset(nextInt(-2, image.width + 2), nextInt(-2, image.height + 2))

    @Test
    fun everyPressDoesOnlyWhatItsToolDoesToWhatIsShown() = repeat(300) { seed ->
        val random = Random(seed)
        val editing = random.editing()
        val state = editing.state
        repeat(30) { step ->
            val case = "seed $seed, step $step"
            val before = editing.shown
            val from = random.point(before)
            val to = random.point(before)
            state.tool = SpriteTool.entries.random(random)
            state.primaryColor = palette.random(random)
            state.isShapeFilled = random.nextBoolean()
            state.isFillContiguous = random.nextBoolean()
            val color = state.primaryColor
            when (state.tool) {
                SpriteTool.SELECT -> {
                    val expected = shownAfterMoving(editing, from, to)
                    editing.drag(from, to)
                    assertEquals(expected ?: before, editing.shown, case)
                    if (expected == null) assertEquals(if (from == to) null else selectionOf(from, to, before), state.selection, case)
                }
                SpriteTool.PICKER -> {
                    editing.drag(from, to)
                    val picked = listOf(to, from).firstOrNull { before.contains(it.x, it.y) }?.let { before[it.x, it.y] }
                    assertEquals(picked ?: color, state.primaryColor, case)
                    assertEquals(before, editing.shown, case)
                }
                else -> {
                    editing.drag(from, to)
                    assertNull(state.floating, case)
                    assertEquals(before.with(strokePixels(state.tool, listOf(from, to), before, color, state.isShapeFilled, state.isFillContiguous)), editing.shown, case)
                }
            }
        }
    }

    /**
     * What dragging [from] to [to] with the selection tool shows when that moves pixels, those floating or those selected,
     * or null when it selects instead.
     */
    private fun shownAfterMoving(editing: Editing, from: IntOffset, to: IntOffset): PixelImage? {
        val image = editing.image
        val floating = editing.state.floating
        val area = floating?.bounds ?: editing.state.selection ?: return null
        if (!area.containsPixel(from)) return null
        val pixels = floating?.image ?: image.cropped(area.left, area.top, area.width, area.height)
        val cleared = (if (floating == null) area else floating.liftedFrom)?.let { image.withPasted(PixelImage(it.width, it.height), it.left, it.top) } ?: image
        return cleared.withPasted(pixels, area.left + to.x - from.x, area.top + to.y - from.y)
    }

    @Test
    fun everyStepIsUndoneAndRedoneInTurn() = repeat(100) { seed ->
        val random = Random(seed)
        val editing = random.editing()
        repeat(25) {
            editing.state.tool = SpriteTool.entries.random(random)
            editing.state.primaryColor = palette.random(random)
            editing.drag(random.point(editing.image), random.point(editing.image))
        }
        editing.draw(editing.state.settle(editing.image))
        val history = editing.history.toList()
        history.dropLast(1).asReversed().forEach { expected ->
            assertTrue(editing.state.undo(), "seed $seed")
            assertEquals(expected, editing.image, "seed $seed")
        }
        assertFalse(editing.state.undo(), "seed $seed: nothing is left to undo")
        assertFalse(editing.state.hasChanges, "seed $seed")
        history.drop(1).forEach { expected ->
            assertTrue(editing.state.redo(), "seed $seed")
            assertEquals(expected, editing.image, "seed $seed")
        }
        assertFalse(editing.state.redo(), "seed $seed: nothing is left to redo")
    }

    @Test
    fun theOnlyPixelOfASpriteCanBeSelectedCopiedCutAndPastedBack() {
        val color = palette.last()
        val editing = Editing(PixelImage(1, 1, intArrayOf(color)))
        editing.state.tool = SpriteTool.SELECT
        editing.drag(IntOffset(-1, -1), IntOffset(1, 1))
        assertEquals(IntRect(0, 0, 1, 1), editing.state.selection)
        assertTrue(editing.state.copy(editing.image))
        editing.draw(editing.state.clearedSelection(editing.image))
        assertEquals(PixelImage(1, 1), editing.image)
        assertTrue(editing.state.paste())
        editing.draw(editing.state.putDown(editing.image))
        assertEquals(PixelImage(1, 1, intArrayOf(color)), editing.image)
        assertFalse(editing.state.hasChanges, "as it was saved")
    }
}
