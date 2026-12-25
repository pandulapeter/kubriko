/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.workspace

import com.pandulapeter.kubrikoCreator.commands.PlayTarget
import com.pandulapeter.kubrikoCreator.gradle.EntryPoint
import com.pandulapeter.kubrikoCreator.testing.testDirectory
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

class PlaySwitchesTest {
    private val root = testDirectory()
    private var entryPoints: EntryPoints? = null
    private val switches = PlaySwitches(root) { entryPoints }

    private fun file(path: String, text: String) = File(root, path).apply { parentFile.mkdirs() }.writeText(text)

    private fun unsetOn(kind: PlayTarget.Kind = PlayTarget.Kind.DESKTOP) = switches.unsetOn(kind, setOf("firstSceneOverride", "isLoggingEnabled"))

    private fun start(kind: EntryPoint.Kind, modulePath: String) {
        val entryPoint = EntryPoint(kind, modulePath, root)
        entryPoints = EntryPoints(available = listOf(entryPoint), chosen = mapOf(kind to entryPoint))
    }

    @Test
    fun anyCodeOfAProjectLaidOutByHandMaySetThem() {
        assertEquals(PlaySwitches.Unset(setOf("firstSceneOverride", "isLoggingEnabled"), root.name), unsetOn())
        start(EntryPoint.Kind.DESKTOP, ":app:desktop")
        file("app/shared/src/commonMain/kotlin/Game.kt", "fun start(scene: String?) {\n    KubrikoWiring.firstSceneOverride = scene\n    check(KubrikoWiring.isLoggingEnabled == true)\n}\n")
        assertEquals(PlaySwitches.Unset(setOf("isLoggingEnabled"), "app:desktop"), unsetOn())
        file("app/desktop/src/main/kotlin/Main.kt", "fun main() = with(KubrikoWiring) { isLoggingEnabled = true }\n")
        assertEquals(PlaySwitches.Unset(emptySet(), "app:desktop"), unsetOn())
    }

    @Test
    fun theInstancesOwnParameterIsNotTheWiringsSwitch() {
        file("Game.kt", "val kubriko = Kubriko.newInstance(\n    *KubrikoWiring.createManagers(),\n    isLoggingEnabled = true,\n)\n")
        assertEquals(setOf("firstSceneOverride", "isLoggingEnabled"), unsetOn().switches)
        file("Main.kt", "import com.example.KubrikoWiring.isLoggingEnabled\n\nfun main() {\n    isLoggingEnabled = true\n}\n")
        assertEquals(setOf("firstSceneOverride"), unsetOn().switches)
    }

    @Test
    fun theGeneratedCodeSetsNothing() {
        file("src/commonMain/kotlin/generated/KubrikoWiring.kt", "var firstSceneOverride = null\nvar isLoggingEnabled = false\n")
        assertEquals(setOf("firstSceneOverride", "isLoggingEnabled"), unsetOn().switches)
    }

    @Test
    fun theTemplatesOwnFileIsLookedAtForItsOwnModuleOnly() {
        file(".kubriko/project.json", """{ "packageName": "com.example.game" }""")
        val main = "src/desktopMain/kotlin/com/example/game/Main.kt"
        file(main, "fun main() {\n    KubrikoWiring.firstSceneOverride = scene\n    KubrikoWiring.isLoggingEnabled = true\n}\n")
        assertEquals(PlaySwitches.Unset(emptySet(), main), unsetOn())
        start(EntryPoint.Kind.DESKTOP, ":demo")
        assertEquals(PlaySwitches.Unset(setOf("firstSceneOverride", "isLoggingEnabled"), "demo"), unsetOn(), "What the template's own main sets isn't set for the demo.")
        val template = EntryPoint(EntryPoint.Kind.DESKTOP, ":", root)
        assertEquals(PlaySwitches.Unset(emptySet(), main), switches.unsetOn(PlayTarget.Kind.DESKTOP, setOf("firstSceneOverride"), started = template), "the demo is chosen, but not started")
        start(EntryPoint.Kind.DESKTOP, ":")
        file(main, "fun main() = Game()\n")
        assertEquals(PlaySwitches.Unset(setOf("firstSceneOverride", "isLoggingEnabled"), main), unsetOn())
        assertEquals(PlaySwitches.Unset(setOf("firstSceneOverride", "isLoggingEnabled"), root.name), unsetOn(PlayTarget.Kind.WEB))
    }
}
