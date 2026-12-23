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
import com.pandulapeter.kubrikoCreator.testing.testDirectory
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class FirstBuildsTest {
    private val root = testDirectory()
    private val gameModule = CompletableDeferred(":app:desktop")
    private val firstBuilds = FirstBuilds(root, { gameModule.await() }, Dispatchers.IO)

    private fun isFirstFor(target: PlayTarget) = runBlocking { firstBuilds.isFirstFor(target) }

    @Test
    fun aPlatformsFirstBuildIsToldByWhatItsBuildsLeave() {
        val android = PlayTarget(id = "android:R58M12345", kind = PlayTarget.Kind.ANDROID, name = "Pixel 7")
        val ios = PlayTarget(id = "ios-simulator:U1", kind = PlayTarget.Kind.IOS, name = "iPhone 16 (iOS 18.2)")
        val targets = listOf(PlayTarget.DESKTOP, PlayTarget.WEB, android, ios)
        assertTrue(targets.all(::isFirstFor))
        File(root, "app/desktop/build/dist/wasmJs/developmentExecutable").mkdirs()
        assertFalse(isFirstFor(PlayTarget.WEB))
        assertTrue((targets - PlayTarget.WEB).all(::isFirstFor), "each platform has its own")
        File(root, "androidApp/build/outputs/apk/debug").mkdirs()
        assertFalse(isFirstFor(android))
        File(root, "build/kubriko-creator/ios-simulator/Build/Products/Debug-iphonesimulator").mkdirs()
        assertFalse(isFirstFor(ios))
        File(root, "app/desktop/build/classes/kotlin/main").mkdirs()
        assertFalse(isFirstFor(PlayTarget.DESKTOP))
    }

    @Test
    fun aModuleCompiledOnlyForOtherPlatformsIsStillBuiltForTheDesktopForTheFirstTime() {
        val classes = File(root, "app/desktop/build/classes/kotlin")
        listOf("android", "iosArm64", "iosSimulatorArm64", "js", "metadata", "wasmJs").forEach { File(classes, it).mkdirs() }
        assertTrue(isFirstFor(PlayTarget.DESKTOP))
        File(classes, "desktop").mkdirs()
        assertFalse(isFirstFor(PlayTarget.DESKTOP))
    }

    @Test
    fun aGameWhoseModuleIsNotKnownYetIsToldOnceItIs() = runBlocking {
        val module = CompletableDeferred<String>()
        val firstBuilds = FirstBuilds(root, { module.await() }, Dispatchers.IO)
        assertTrue(firstBuilds.isFirstFor(PlayTarget(id = "android:R58M12345", kind = PlayTarget.Kind.ANDROID, name = "Pixel 7")), "Android's app is always in the same place")
        val answers = listOf(PlayTarget.DESKTOP, PlayTarget.WEB).map { target -> async(start = CoroutineStart.UNDISPATCHED) { firstBuilds.isFirstFor(target) } }
        assertTrue(answers.none { it.isCompleted })
        File(root, "app/desktop/build/classes/kotlin/main").mkdirs()
        module.complete(":app:desktop")
        assertEquals(listOf(false, true), answers.awaitAll())
    }
}
