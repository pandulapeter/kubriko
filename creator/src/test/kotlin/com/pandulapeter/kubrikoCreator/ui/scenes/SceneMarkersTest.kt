/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.scenes

import com.pandulapeter.kubrikoCreator.actors.codegen.SceneMarkerCode
import com.pandulapeter.kubrikoCreator.scenes.SceneActorEntry
import kotlin.test.Test
import kotlin.test.assertEquals

class SceneMarkersTest {

    @Test
    fun theMarkersAreTheScenesEntriesOfTheirTypeWithTheirPlacesAndNames() {
        val entries = listOf(
            SceneActorEntry("Ball", """{"actorName":"exit"}""", "b"),
            SceneActorEntry(SceneMarkerCode.NAME, """{"actorName":"exit"}""", "m1"),
            SceneActorEntry(SceneMarkerCode.NAME, "{}", "m2"),
        )
        assertEquals(listOf(SceneMarkerLabel(1, "m1", "exit"), SceneMarkerLabel(2, "m2", null)), markersOf(entries))
    }
}
