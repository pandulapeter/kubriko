/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.shaders

import androidx.compose.ui.geometry.Size
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ShaderBoundsTest {

    private val layerSize = Size(100f, 50f)

    private fun boundsOf(left: Float, top: Float, right: Float, bottom: Float) = ShaderBounds().apply { set(left, top, right, bottom) }

    private fun ShaderBounds?.edges() = listOf(leftIn(layerSize), topIn(layerSize), rightIn(layerSize), bottomIn(layerSize))

    @Test
    fun noBoundsFillTheLayer() {
        val bounds: ShaderBounds? = null

        assertFalse(bounds.isEmptyIn(layerSize))
        assertEquals(listOf(0f, 0f, 100f, 50f), bounds.edges())
    }

    @Test
    fun edgesBetweenPixelsAreRoundedOutward() {
        assertEquals(listOf(10f, 20f, 31f, 41f), boundsOf(10.9f, 20.1f, 30.1f, 40.9f).edges())
        assertEquals(listOf(10f, 20f, 30f, 40f), boundsOf(10f, 20f, 30f, 40f).edges())
    }

    @Test
    fun edgesPastTheLayerAreCut() {
        val bounds = boundsOf(-20f, -0.5f, 300f, 50.5f)

        assertFalse(bounds.isEmptyIn(layerSize))
        assertEquals(listOf(0f, 0f, 100f, 50f), bounds.edges())
    }

    @Test
    fun boundsOutsideTheLayerAreEmpty() {
        assertTrue(boundsOf(-20f, 10f, -5f, 20f).isEmptyIn(layerSize))
        assertTrue(boundsOf(100f, 10f, 120f, 20f).isEmptyIn(layerSize))
        assertTrue(boundsOf(10f, -20f, 20f, 0f).isEmptyIn(layerSize))
        assertTrue(boundsOf(10f, 60f, 20f, 70f).isEmptyIn(layerSize))
    }

    @Test
    fun invertedAndZeroSizedBoundsAreEmpty() {
        assertTrue(boundsOf(20.5f, 10f, 20.2f, 30f).isEmptyIn(layerSize))
        assertTrue(boundsOf(20.5f, 10f, 20.5f, 30f).isEmptyIn(layerSize))
        assertTrue(boundsOf(10f, 30f, 20f, 10f).isEmptyIn(layerSize))
        assertTrue(ShaderBounds().isEmptyIn(layerSize))
    }

    @Test
    fun clearedBoundsAreEmpty() {
        val bounds = boundsOf(10f, 20f, 30f, 40f)
        assertFalse(bounds.isEmpty)

        bounds.setEmpty()

        assertTrue(bounds.isEmpty)
    }
}
