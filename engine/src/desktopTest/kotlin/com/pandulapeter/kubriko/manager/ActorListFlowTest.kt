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

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onSubscription
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame
import kotlin.test.assertTrue

class ActorListFlowTest {
    private data class Item(val key: Int)

    private val item = Item(1)
    private val initial = listOf(item)
    private val flow = ActorListFlow(initial)

    @Test
    fun aListOfTheVerySameActorsIsNotPublishedAgain() {
        flow.publish(listOf(item))

        assertSame(initial, flow.value)
    }

    @Test
    fun aListOfEqualActorsReplacesTheOneBefore() {
        val equal = Item(1)

        flow.publish(listOf(equal))

        assertSame(equal, flow.value.single())
        assertSame(equal, flow.replayCache.single().single())
    }

    @Test
    fun aCollectorIsToldOfEachListOnceAndOfNoOther() = runBlocking {
        val equal = Item(1)
        val emissions = ArrayList<List<Item>>()
        val collecting = launch(Dispatchers.Unconfined) { flow.collect { emissions += it } }

        flow.publish(listOf(item))
        flow.publish(listOf(equal))

        collecting.cancel()
        assertEquals(2, emissions.size)
        assertSame(item, emissions[0].single())
        assertSame(equal, emissions[1].single())
    }

    @Test
    fun aSlowCollectorIsOnlyToldOfTheLatestList() = runBlocking {
        val latest = listOf(Item(3))
        flow.first()
        flow.publish(listOf(Item(2)))
        flow.publish(latest)

        assertSame(latest, flow.first())
    }

    @Test
    fun aSubscriptionIsNoticed() = runBlocking {
        var isSubscribed = false

        assertSame(initial, flow.onSubscription { isSubscribed = true }.first())

        assertTrue(isSubscribed)
    }
}
