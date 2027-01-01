/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.gameBlockysJourney.implementation.managers

import kubriko.examples.game_blockys_journey.generated.resources.Res
import kubriko.examples.game_blockys_journey.generated.resources.allDrawableResources
import org.jetbrains.compose.resources.ExperimentalResourceApi
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalResourceApi::class)
class LoadingManagerTest {

    /** The Actors draw nothing until their sprite is there, so one that isn't waited for is missing from the first frames. */
    @Test
    fun theLoadingScreenWaitsForEverySpriteOfTheGame() {
        val sprites = Res.allDrawableResources.filterKeys { it.startsWith("sprite_") }.values

        assertEquals(sprites.toSet(), LoadingManager.spriteResources.toSet())
    }
}
