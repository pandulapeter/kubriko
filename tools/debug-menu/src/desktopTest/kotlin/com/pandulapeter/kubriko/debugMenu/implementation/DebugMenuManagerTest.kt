/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.debugMenu.implementation

import com.pandulapeter.kubriko.testFixtures.awaitCondition
import com.pandulapeter.kubriko.testFixtures.newManualKubriko
import kotlin.test.Test
import kotlin.test.assertNull

class DebugMenuManagerTest {

    @Test
    fun aGameDisposedBeforeTheDebugMenuStartsCanStillBeRead() {
        val game = newManualKubriko().kubriko
        newManualKubriko(DebugMenuManager(game), shouldStart = false).use { debugMenu ->
            game.dispose()

            debugMenu.tickSource.start()
            debugMenu.tick()

            awaitCondition { InternalDebugMenu.metadata.value?.kubrikoInstanceName == game.instanceName }
        }
    }

    @Test
    fun aGameThatIsAlreadyDisposedGetsNoDebugMenu() {
        val game = newManualKubriko().kubriko
        game.dispose()

        InternalDebugMenu.registerGameKubriko(game)
        try {
            assertNull(InternalDebugMenu.debugMenuKubriko.value[game])
        } finally {
            InternalDebugMenu.unregisterGameKubriko(game)
        }
    }
}
