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

import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.store.BlockTypeStore
import com.pandulapeter.kubrikoCreator.foundation.CreatorConfiguration
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import com.pandulapeter.kubrikoCreator.gradle.GradleProjectConnection
import com.pandulapeter.kubrikoCreator.project.KubrikoBuildFiles
import com.pandulapeter.kubrikoCreator.testing.HandMadeProject
import kotlinx.coroutines.runBlocking
import org.junit.Assume.assumeTrue
import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

/**
 * Opts a project made without Kubriko Creator in and builds it for real, as the project's own Gradle does: with no type yet, and
 * with one. It only runs when the `KUBRIKO_CREATOR_INTEGRATION` environment variable is `true` ([ProjectTemplateIntegrationTest]).
 */
@OptIn(EditorMutation::class)
class OptInIntegrationTest {

    @Test
    fun aGameMadeElsewhereBuildsOnceItsTypesJoinIt() {
        assumeTrue(System.getenv("KUBRIKO_CREATOR_INTEGRATION") == "true")
        val version = System.getenv("KUBRIKO_CREATOR_VERSION")
        val configuration = CreatorConfiguration.load().let { if (version == null) it else it.copy(kubrikoVersion = version, useMavenLocal = true) }
        val root = createTempDirectory().toFile()
        try {
            HandMadeProject.writeTo(root, configuration.kubrikoVersion, configuration.kotlinVersion, configuration.composeVersion)
            GradleWrapperInstaller.install(root, configuration.gradleVersion) {}
            val optIn = ProjectOptIn(root, configuration.kubrikoVersion)
            val change = assertIs<OptInChange.Proposed>(optIn.changeFor(optIn.findInstances().single()))
            assertEquals(emptyList(), change.byHand)
            assertTrue(optIn.apply(change))
            val store = checkNotNull(BlockTypeStore.open(root))
            val buildFiles = KubrikoBuildFiles(root, configuration.kubrikoVersion, configuration.useMavenLocal, checkNotNull(store.codeLocation).sourceDirectory)
            GradleProjectConnection(root).use { connection ->
                store.regenerateAll()
                buildFiles.sync()
                connection.assertCompiles("with no type")
                store.save(ActorTypeDefinition(name = "Bat", events = listOf(EventDefinition(EventType.COLLISION, blocks = listOf(BlockDefinition.RemoveSelf), otherActorType = "Bat"))))
                store.regenerateAll()
                buildFiles.sync()
                connection.assertCompiles("with a type")
            }
            assertTrue(File(root, "game/build/classes/kotlin/jvm/main/com/example/caves/generated/Bat.class").isFile)
        } finally {
            root.deleteRecursively()
        }
    }

    private fun GradleProjectConnection.assertCompiles(description: String) {
        val output = StringBuilder()
        assertTrue(runBlocking { run(taskPath = ":app:compileKotlinJvm", arguments = emptyList(), onEvent = { output.appendLine(it.toString()) }) }, "The game doesn't compile $description:\n$output")
    }
}
