/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.sprites.implementation

import com.pandulapeter.kubriko.sprites.FakeImageBitmap
import com.pandulapeter.kubriko.sprites.SpriteResource
import com.pandulapeter.kubriko.sprites.TextureMipChain
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.InternalResourceApi
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

class SpriteStatesTest {

    @OptIn(InternalResourceApi::class)
    private val resource = SpriteResource(DrawableResource("sprite", emptySet()))
    private val states = SpriteStates()

    @Test
    fun onlyTheFirstRequestOfASpriteHasToLoadIt() {
        val loading = assertNotNull(states.startLoading(resource))

        assertNull(states.startLoading(resource))
        assertSame(loading, states[resource])
    }

    @Test
    fun aSpriteMovesOnToBeingReady() {
        val loading = assertNotNull(states.startLoading(resource))
        val warmingUp = warmingUp()
        val ready = ready()

        assertTrue(states.replace(resource, loading, warmingUp))
        assertTrue(states.replace(resource, warmingUp, ready))

        assertSame(ready, states[resource])
    }

    @Test
    fun anUnloadedSpriteDoesNotComeBackWhenItsWarmUpEnds() {
        val loading = assertNotNull(states.startLoading(resource))
        val warmingUp = warmingUp()
        states.replace(resource, loading, warmingUp)

        states.remove(resource)

        assertFalse(states.replace(resource, warmingUp, ready()))
        assertNull(states[resource])
    }

    @Test
    fun aLoadFromBeforeAnUnloadLeavesTheNextOneAlone() {
        val firstLoading = assertNotNull(states.startLoading(resource))
        states.remove(resource)
        val secondLoading = assertNotNull(states.startLoading(resource))

        assertFalse(states.replace(resource, firstLoading, warmingUp()))

        assertSame(secondLoading, states[resource])
    }

    private fun warmingUp() = SpriteState.WarmingUp(resource, FakeImageBitmap())

    private fun ready() = SpriteState.Ready(FakeImageBitmap()) { base ->
        TextureMipChain(base, TextureMipChain.DEFAULT_LEVEL_COUNT, downscale = { _, width, height -> FakeImageBitmap(width, height) }, finish = { it })
    }
}
