/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.template

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class FirstBeatOverrideUpgradeTest {

    @Test
    fun theBeatIsReadAsTheSceneIs() {
        listOf("System.getProperty(\"%s\")", "creatorParameter(\"%s\")", "intent.getStringExtra(\"%s\")", "launchArguments.stringForKey(\"%s\")").forEach { reading ->
            val scene = "    KubrikoWiring.firstSceneOverride = ${reading.format("kubriko.creator.scene")}"
            val text = "fun main() {\n$scene\n    run()\n}\n"
            assertFalse(FirstBeatOverrideUpgrade.isDone(text))
            val changed = FirstBeatOverrideUpgrade.change(text)
            assertEquals("fun main() {\n$scene\n    KubrikoWiring.firstBeatOverride = ${reading.format("kubriko.creator.beat")}\n    run()\n}\n", changed)
            assertTrue(FirstBeatOverrideUpgrade.isDone(changed))
            assertEquals(changed, FirstBeatOverrideUpgrade.change(changed))
        }
    }

    @Test
    fun aFileThatReadsNoSceneOrReadsItItsOwnWayIsLeft() {
        listOf(
            "fun main() = run()\n",
            "fun main() {\n    KubrikoWiring.firstSceneOverride = scene\n}\n",
            "KubrikoWiring.firstSceneOverride = read(\"kubriko.creator.scene\")\n".repeat(2),
            "fun main() {\n    KubrikoWiring.firstSceneOverride = System.getProperty(\"kubriko.creator.scene\") ?: \"arena\"\n}\n",
            "fun main() {\n    KubrikoWiring.firstSceneOverride = System.getProperty(\"kubriko.creator.scene\")\n        ?: \"arena\"\n}\n",
        ).forEach { text ->
            assertTrue(FirstBeatOverrideUpgrade.isDone(text), text)
            assertEquals(text, FirstBeatOverrideUpgrade.change(text))
        }
    }

    @Test
    fun aWiringChangedByHandHasToHaveTheBeat() {
        fun contextWith(wiring: String?) = TemplateContext(
            packageName = "com.example.mygame",
            sourceDirectory = "src/commonMain/kotlin",
            reader = { path -> wiring.takeIf { path == "src/commonMain/kotlin/com/example/mygame/generated/KubrikoWiring.kt" } },
            projectName = { "my-game" },
        )
        assertFalse(FirstBeatOverrideUpgrade.isPossible(contextWith("object KubrikoWiring {\n    var firstSceneOverride: String? = null\n}\n")))
        assertTrue(FirstBeatOverrideUpgrade.isPossible(contextWith("object KubrikoWiring {\n    var firstBeatOverride: String? = null\n}\n")))
        assertTrue(FirstBeatOverrideUpgrade.isPossible(contextWith(null)), "It is about to be generated.")
    }
}
