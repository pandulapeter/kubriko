/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.implementation

import androidx.compose.ui.geometry.Size
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AttachedViewportsTest {
    private val focusReports = mutableListOf<Boolean>()
    private var size = Size.Zero
    private val attachedViewports = AttachedViewports(ViewportFocus(focusReports::add), updateSize = { width, height -> size = Size(width, height) })

    private fun attach() = AttachedViewports.Viewport().also(attachedViewports::attach)

    @Test
    fun aViewportLeavingBeforeAnotherReportedItsFocusChangesNothingYet() {
        val (first, second) = List(2) { attach() }
        attachedViewports.onFocusChanged(first, true)
        attachedViewports.detach(first)
        assertEquals(listOf(true), focusReports)

        attachedViewports.onFocusChanged(second, true)
        attachedViewports.detach(second)
        assertEquals(listOf(true, true, false), focusReports)
    }

    @Test
    fun theSizeOfALeavingViewportIsReplacedByTheMostRecentNonEmptyOne() {
        val (first, second, collapsed, last) = List(4) { attach() }
        attachedViewports.onSizeChanged(second, 200f, 200f)
        attachedViewports.onSizeChanged(first, 100f, 100f)
        attachedViewports.onSizeChanged(collapsed, 0f, 0f)
        assertEquals(Size(100f, 100f), size)
        attachedViewports.onSizeChanged(last, 400f, 400f)

        attachedViewports.detach(last)
        assertEquals(Size(100f, 100f), size)
        attachedViewports.detach(second)
        assertEquals(Size(100f, 100f), size)
        attachedViewports.detach(first)
        assertEquals(Size.Zero, size)
    }

    @Test
    fun aViewportThatHasLeftNoLongerGivesTheSize() {
        val (first, second) = List(2) { attach() }
        attachedViewports.onSizeChanged(second, 200f, 200f)
        attachedViewports.onSizeChanged(first, 100f, 100f)

        attachedViewports.detach(second)
        attachedViewports.onSizeChanged(second, 300f, 300f)
        assertEquals(Size(100f, 100f), size)
    }

    @Test
    fun aViewportThatCollapsesLeavesTheSizeToAnother() {
        val (first, second) = List(2) { attach() }
        attachedViewports.onSizeChanged(first, 100f, 100f)
        attachedViewports.onSizeChanged(second, 200f, 200f)

        attachedViewports.onSizeChanged(second, 200f, 0f)
        assertEquals(Size(100f, 100f), size)
        attachedViewports.onSizeChanged(second, 300f, 300f)
        assertEquals(Size(300f, 300f), size)
        attachedViewports.onSizeChanged(first, 0f, 0f)
        assertEquals(Size(300f, 300f), size)
        attachedViewports.onSizeChanged(second, 0f, 0f)
        assertEquals(Size.Zero, size)
    }

    @Test
    fun theLastViewportOfAnInstanceLeavingKeepsTheFocusSharedWithAnother() {
        val focus = ViewportFocus(focusReports::add)
        val (background, game) = List(2) { AttachedViewports(focus, updateSize = { _, _ -> }) }
        val (backgroundViewport, gameViewport) = listOf(background, game).map { instance ->
            AttachedViewports.Viewport().also {
                instance.attach(it)
                instance.onFocusChanged(it, true)
            }
        }

        background.detach(backgroundViewport)
        assertTrue(focusReports.last())

        game.detach(gameViewport)
        assertFalse(focusReports.last())
    }

    @Test
    fun viewportsComingAndGoingInAnyOrderFollowTheRules() = repeat(500) { seed -> checkRandomly(seed) }

    private class ViewportModel(val instance: InstanceModel) {
        val viewport = AttachedViewports.Viewport().also(instance.subject::attach)
        var isFocused: Boolean? = null
        var size: Size? = null
        var sizeChangedAtStep = -1
    }

    private class InstanceModel(focus: ViewportFocus) {
        var actualSize = Size.Zero
        val subject = AttachedViewports(focus, updateSize = { width, height -> actualSize = Size(width, height) })
        var expectedSize = Size.Zero
        var sizeGiver: ViewportModel? = null

        fun chooseSizeGiver(models: List<ViewportModel>) {
            val sized = models.filter { it.instance === this && it.size != null }
            sizeGiver = sized.filter { it.size!!.width > 0f && it.size!!.height > 0f }.ifEmpty { sized }.maxByOrNull { it.sizeChangedAtStep }
            sizeGiver?.let { expectedSize = it.size!! }
        }
    }

    /** Two instances sharing one focus, as they do when they share a StateManager. */
    private fun checkRandomly(seed: Int) {
        val random = Random(seed)
        var isFocused = true
        var expectedFocus = true
        val focus = ViewportFocus { isFocused = it }
        val instances = List(2) { InstanceModel(focus) }
        val models = mutableListOf<ViewportModel>()
        repeat(200) { step ->
            val name = "Seed $seed, step $step"
            val model = models.randomOrNull(random)
            val action = random.nextInt(4)
            if (action == 0 && models.size < 5) {
                models.add(ViewportModel(instances.random(random)))
            } else if (model != null) {
                val instance = model.instance
                val subject = instance.subject
                when (action) {
                    0, 1 -> {
                        subject.detach(model.viewport)
                        models.remove(model)
                        if (models.all { it.isFocused != null }) {
                            expectedFocus = models.any { it.isFocused == true }
                        }
                        if (instance.sizeGiver === model) instance.chooseSizeGiver(models)
                    }

                    2 -> {
                        model.isFocused = random.nextBoolean().also { subject.onFocusChanged(model.viewport, it) }
                        expectedFocus = models.any { it.isFocused == true }
                    }

                    else -> {
                        // Collapsed in one direction or in both now and then.
                        val width = if (random.nextInt(4) == 0) 0f else 1f + random.nextInt(500)
                        val height = if (random.nextInt(4) == 0) 0f else 1f + random.nextInt(500)
                        val size = Size(width, height)
                        subject.onSizeChanged(model.viewport, size.width, size.height)
                        model.size = size
                        model.sizeChangedAtStep = step
                        instance.chooseSizeGiver(models)
                    }
                }
            }
            assertEquals(expectedFocus, isFocused, "$name: focus")
            instances.forEach { assertEquals(it.expectedSize, it.actualSize, "$name: size") }
        }
    }
}
