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

import com.pandulapeter.kubrikoCreator.actors.BlockTypeKind
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.TimeBlock
import kotlin.test.Test
import kotlin.test.assertEquals

class PaletteStateTest {
    private fun tabsOf(type: EventType) = PaletteTab.availableIn(type, BlockTypeKind.MANAGER, emptyList())

    private fun PaletteState.shownIn(type: EventType) = shownOf(tabsOf(type), type)

    @Test
    fun theStoryTabComesFirstForConversationsAndBeatsUntilAnotherIsChosen() {
        val state = PaletteState()
        assertEquals(PaletteTab.BuiltIn(BlockCategory.STORY), state.shownIn(EventType.BEAT))
        assertEquals(PaletteTab.BuiltIn(BlockCategory.STORY), state.shownIn(EventType.CONVERSATION))
        assertEquals(tabsOf(EventType.EVERY_FRAME).first(), state.shownIn(EventType.EVERY_FRAME))
        state.requested = PaletteTab.BuiltIn(BlockCategory.FLOW).key
        listOf(EventType.BEAT, EventType.CONVERSATION, EventType.EVERY_FRAME).forEach { type ->
            assertEquals(PaletteTab.BuiltIn(BlockCategory.FLOW), state.shownIn(type), "$type")
        }
    }

    @Test
    fun whatABeatWaitsWithIsOfferedInItsStoryTab() {
        val story = PaletteTab.BuiltIn(BlockCategory.STORY)
        val timers = PaletteTab.BuiltIn(BlockCategory.TIMERS)
        val waits = listOf(TimeBlock.WaitUntil(), TimeBlock.WaitForEvent())
        assertEquals(waits, paletteEntriesOf(story, EventType.BEAT, BlockTypeKind.MANAGER, emptyList()).take(2))
        assertEquals(waits, paletteEntriesOf(timers, EventType.BEAT, BlockTypeKind.MANAGER, emptyList()).filter { it in waits })
        assertEquals(emptyList(), paletteEntriesOf(story, EventType.CONVERSATION, BlockTypeKind.MANAGER, emptyList()).filter { it in waits })
        assertEquals(1, blocksOfEveryTab(tabsOf(EventType.BEAT)) { paletteEntriesOf(it, EventType.BEAT, BlockTypeKind.MANAGER, emptyList()) }.count { it.block == TimeBlock.WaitUntil() })
    }
}
