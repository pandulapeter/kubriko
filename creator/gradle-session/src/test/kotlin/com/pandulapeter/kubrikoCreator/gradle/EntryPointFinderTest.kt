/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.gradle

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

class EntryPointFinderTest {
    private val web = EntryPointFinder.WEB_TASK_NAME

    private fun module(path: String, vararg tasks: String, children: List<ModuleNode> = emptyList()) =
        ModuleNode(path, File("/game", path.removePrefix(":").replace(':', '/')), setOf("build") + tasks, children)

    private fun idsIn(root: ModuleNode) = EntryPointFinder.entryPointsIn(root).map { it.id }

    private fun toolsIn(root: ModuleNode) = EntryPointFinder.entryPointsIn(root).filter { it.isTool }.map { it.modulePath }

    @Test
    fun aGameOfOneModuleStartsFromTheRootWithItsAndroidAppBesideIt() {
        val root = module(":", "run", web, children = listOf(module(":androidApp", "installDebug", "installRelease", "installDebugAndroidTest")))
        assertEquals(listOf("desktop:", "web:", "android:androidApp"), idsIn(root))
        assertEquals(emptyList(), toolsIn(root))
        assertEquals(":run", EntryPointFinder.entryPointsIn(root).first().taskPathOf("run"))
    }

    @Test
    fun aGameWithAModulePerPlatformIsToldFromTheToolsBesideIt() {
        val root = module(
            ":",
            children = listOf(
                module(":app", children = listOf(module(":app:android", "installDebug"), module(":app:desktop", "run"), module(":app:web", web))),
                module(":editor", children = listOf(module(":editor:model", "run"), module(":editor:region", "run"))),
                module(":gameplay"),
            ),
        )
        assertEquals(listOf("android:app:android", "desktop:app:desktop", "web:app:web", "desktop:editor:model", "desktop:editor:region"), idsIn(root))
        assertEquals(listOf(":editor:model", ":editor:region"), toolsIn(root))
        val desktop = EntryPointFinder.entryPointsIn(root)[1]
        assertEquals(File("/game/app/desktop"), desktop.directory)
        assertEquals(":app:desktop:run", desktop.taskPathOf("run"))
    }

    @Test
    fun aToolBesideTheAndroidAppOfAGameInTheRootIsStillATool() {
        val root = module(":", "run", children = listOf(module(":androidApp", "installDebug"), module(":levels", "run")))
        assertEquals(listOf(":levels"), toolsIn(root))
    }

    @Test
    fun anAndroidAppBesideAGameAlreadyFoundOnTheWebDoesntMakeItsNeighborsGames() {
        val root = module(":", children = listOf(module(":androidApp", "installDebug"), module(":assetEditor", "run"), module(":composeApp", "run", "wasmJsBrowserDevelopmentExecutableDistribution")))
        assertEquals(listOf(":assetEditor"), toolsIn(root))
    }

    @Test
    fun theFirstOfSeveralDesktopOnlyModulesIsTheGame() {
        assertEquals(listOf(":tools"), toolsIn(module(":", children = listOf(module(":game", "run"), module(":tools", "run")))))
        assertEquals(emptyList(), toolsIn(module(":", children = listOf(module(":game", "run")))))
    }

    @Test
    fun everyFlavorOfAnAndroidAppIsAnEntryPointOfItsOwn() {
        val root = module(":", children = listOf(module(":android", "installFullDebug", "installDemoFreeDebug", "installDemoFreeRelease")))
        assertEquals(listOf("android:android:demoFree", "android:android:full"), idsIn(root))
    }

    @Test
    fun aLibraryStartsNothing() {
        assertEquals(emptyList(), idsIn(module(":", children = listOf(module(":library", "assemble")))))
    }
}
