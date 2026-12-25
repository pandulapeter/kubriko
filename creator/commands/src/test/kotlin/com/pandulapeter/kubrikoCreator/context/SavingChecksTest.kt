/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.context

import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.SavingBlock
import kotlin.test.Test
import kotlin.test.assertEquals

class SavingChecksTest {
    private fun found(vararg blocks: BlockDefinition, kotlin: List<String> = emptyList()) = SavingChecks.of(listOf(ManagerTypeDefinition("Menu", events = listOf(EventDefinition(EventType.GAME_STARTED, blocks = blocks.toList())))), kotlin).map { it.place }

    @Test
    fun aSavedGameNothingLoadsIsReportedOnce() {
        assertEquals(listOf<RelationPlace?>(RelationPlace.Type("Menu", 0, blockIndex = 1)), found(BlockDefinition.RestartScene, SavingBlock.SaveGame, SavingBlock.SaveGame))
        assertEquals(emptyList(), found(SavingBlock.SaveGame, SavingBlock.LoadGame))
        assertEquals(emptyList(), found(SavingBlock.SaveGame, kotlin = listOf("GeneratedProgress.of(kubriko).load()")))
        assertEquals(emptyList(), found(SavingBlock.LoadGame, SavingBlock.StartNewGame()))
    }
}
