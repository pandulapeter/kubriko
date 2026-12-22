/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.manager

import kotlinx.coroutines.flow.MutableStateFlow
import kotlin.test.Test
import kotlin.test.assertNotSame
import kotlin.test.assertSame

class PublishActorsTest {
    private data class Item(val key: Int)

    private val item = Item(1)
    private val published = listOf(item)
    private val flow = MutableStateFlow(published)

    @Test
    fun aListOfTheVerySameActorsIsNotPublishedAgain() {
        flow.publishActors(listOf(item), empty = emptyList())

        assertSame(published, flow.value)
    }

    @Test
    fun aListOfEqualActorsReplacesTheOneBefore() {
        val equal = Item(1)

        flow.publishActors(listOf(equal), empty = emptyList())

        assertNotSame(item, flow.value.single())
        assertSame(equal, flow.value.single())
    }
}
