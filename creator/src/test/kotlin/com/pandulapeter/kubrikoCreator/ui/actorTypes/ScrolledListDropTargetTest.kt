/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.actorTypes

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.RuleList
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class ScrolledListDropTargetTest {
    private val states = (1..20).map { "state$it" }
    private val dog = ActorTypeDefinition(
        name = "Dog",
        states = states,
        events = listOf(EventDefinition(EventType.DECIDE_STATE, blocks = states.map { BlockDefinition.SwitchState(it) })),
    )

    @Test
    fun itScrollsOnlyTowardsRowsItsViewHides() {
        val whole = Rect(0f, -100f, 200f, 500f)
        val visible = Rect(0f, 0f, 200f, 300f)
        assertEquals(-5f, towardsHiddenRows(-5f, visible, whole))
        assertEquals(5f, towardsHiddenRows(5f, visible, whole))
        assertEquals(0f, towardsHiddenRows(-5f, visible, visible), "nothing hidden above")
        assertEquals(0f, towardsHiddenRows(5f, visible, visible), "nothing hidden below")
        assertEquals(0f, towardsHiddenRows(0f, visible, whole))
    }

    @Test
    fun aRuleHeldNearTheBottomScrollsTheDetailsToTheRulesBelow() = uiTest(width = 420, height = 300) {
        val moves = mutableListOf<RuleDrop>()
        lateinit var listState: LazyListState
        showing {
            listState = rememberLazyListState()
            LazyColumn(state = listState) {
                item { Spacer(Modifier.height(40.dp)) }
                item {
                    RulesSection(
                        groups = RuleList.of(dog, null),
                        definition = dog,
                        parent = null,
                        selectedEventIndex = null,
                        onRuleSelected = {},
                        onMoved = { _, drop -> moves += drop },
                        scrollState = listState,
                    )
                }
            }
        }
        val rootHeight = onRoot().getBoundsInRoot().bottom.value
        val first = onNodeWithText("Switch to state1").getBoundsInRoot()
        val start = Offset(first.left.value + 40f, (first.top.value + first.bottom.value) / 2)
        mainClock.autoAdvance = false
        onRoot().performMouseInput {
            moveTo(start)
            press()
            moveTo(start + Offset(0f, 30f))
            moveTo(Offset(start.x, rootHeight - 4f))
        }
        repeat(240) { mainClock.advanceTimeByFrame() }
        onRoot().performMouseInput { release() }
        mainClock.autoAdvance = true
        waitForIdle()
        assertTrue(listState.firstVisibleItemIndex == 1 && listState.firstVisibleItemScrollOffset > 0, "the details scrolled down to the last rules")
        assertEquals(listOf(RuleDrop(0, states.lastIndex, isAfter = true)), moves, "dropped after the last rule, which only scrolling shows")
    }
}
