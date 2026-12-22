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

import com.pandulapeter.kubrikoCreator.foundation.CreatorConfiguration
import com.pandulapeter.kubrikoCreator.gradle.GradleProjectConnection
import com.pandulapeter.kubrikoCreator.testing.testDirectory
import kotlinx.coroutines.runBlocking
import org.junit.Assume.assumeTrue
import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * Builds the Village as the real project it is, for the desktop and the web, with the switch and the version of
 * `ProjectTemplateIntegrationTest`, whose module can't reach the commands that make it.
 */
class VillageBuildIntegrationTest {

    @Test
    fun theVillageCompilesForTheDesktopAndTheWeb() {
        assumeTrue(System.getenv("KUBRIKO_CREATOR_INTEGRATION") == "true")
        val bundled = CreatorConfiguration.load()
        val configuration = System.getenv("KUBRIKO_CREATOR_VERSION")?.let { bundled.copy(kubrikoVersion = it, useMavenLocal = true) } ?: bundled
        val directory = VillageProject.create(testDirectory(), configuration)
        GradleProjectConnection(directory).use { connection ->
            listOf("desktop" to "compileKotlinDesktop", "wasmJs" to "compileKotlinWasmJs").forEach { (target, task) ->
                val output = StringBuilder()
                val isSuccessful = runBlocking { connection.run(taskPath = task, arguments = emptyList(), onEvent = { output.appendLine(it.toString()) }) }
                assertTrue(isSuccessful, "The Village doesn't compile for $target:\n$output")
                assertTrue(File(directory, "build/classes/kotlin/$target/main").walkTopDown().any { it.isFile }, "Nothing was compiled for $target.")
            }
        }
    }
}
