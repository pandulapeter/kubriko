/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.project

import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class BuildFilesTest {
    private val root = createTempDirectory().toFile()

    @AfterTest
    fun tearDown() {
        root.deleteRecursively()
    }

    private fun write(path: String, text: String = "") = File(root, path).apply { parentFile.mkdirs() }.writeText(text)

    private fun assertHolds(vararg paths: String) = BuildFiles(root).let { files -> paths.forEach { assertTrue(it in files, it) } }

    private fun assertLeavesOut(vararg paths: String) = BuildFiles(root).let { files -> paths.forEach { assertFalse(it in files, it) } }

    @Test
    fun scriptsPropertiesAndGradlesOwnFoldersAre() {
        assertHolds("build.gradle.kts", "app/build.gradle", "settings.gradle.kts", "gradle/libs.versions.toml", "app/tools.versions.toml", "buildSrc/src/main/kotlin/Plugin.kt", "gradlew.bat", "app/gradle.properties", "local.properties")
        assertHolds(".run/Game.run.xml", ".idea/runConfigurations/Game.xml", ".idea/workspace.xml")
        assertLeavesOut("src/Game.kt", "app/src/gradle/Game.kt", "screenplay/README.md")
    }

    private fun runsModules(path: String, text: String): Boolean {
        write(path, text)
        return BuildFiles(root).runModules(listOf(path)).also { File(root, path).delete() }
    }

    @Test
    fun aModuleABuildScriptHandsToAProcessorRunsInABuild() {
        listOf(
            "ksp(project(\":processor\"))",
            "\"kspDesktop\"(projects.processor)",
            "add(\"kspCommonMainMetadata\", project(\":processor\"))",
            "kaptTest(rootProject.project(\":processor\"))",
            "annotationProcessor project(':processor')",
            "testAnnotationProcessor(project(path = \":processor\"))",
            "kotlinCompilerPluginClasspath(\n    projects.plugin,\n)",
        ).forEach { assertTrue(runsModules("app/build.gradle.kts", "dependencies {\n    $it\n}\n"), it) }
        listOf(
            "implementation(project(\":processor\"))",
            "ksp(libs.room.compiler)\n    implementation(projects.game)",
            "ksp { arg(\"room\", \"x\") }",
            "ksp(\"com.example:processor:1.0\")",
        ).forEach { assertFalse(runsModules("app/build.gradle.kts", "dependencies {\n    $it\n}\n"), it) }
    }

    @Test
    fun aModuleThePluginsOfTheProjectHandToAProcessorRunsInABuildToo() {
        write("settings.gradle.kts", "includeBuild(\"build-logic\")\n")
        val text = "dependencies.add(\"ksp\", project(\":processor\"))"
        assertTrue(runsModules("build-logic/src/main/kotlin/Convention.kt", text))
        assertTrue(runsModules("buildSrc/src/main/kotlin/Convention.kt", text))
        assertFalse(runsModules("src/Notes.kt", text))
    }

    @Test
    fun everyFileOfABuildWithItsOwnSettingsIs() {
        write("tools/plugins/settings.gradle")
        assertHolds("tools/plugins/src/main/kotlin/Convention.kt")
        assertLeavesOut("tools/Notes.kt")
    }

    @Test
    fun everyFileOfAnIncludedBuildIsHoweverItIsNamed() {
        write(
            "settings.gradle.kts",
            "pluginManagement {\r\n    includeBuild(\"build-logic\")\r\n}\r\nincludeBuild(file(\"./conventions\"))\r\nincludeBuild(\"\$rootDir/rules\") { name = \"r\" }\r\n",
        )
        write("conventions/settings.gradle", "includeBuild '../shared'\n")
        assertHolds("build-logic/src/main/kotlin/X.kt", "Build-Logic/src/Y.kt", "conventions/src/X.kt", "rules/X.kt", "shared/X.kt")
        assertLeavesOut("build-logic-notes/X.kt", "src/build-logic/X.kt")
    }

    @Test
    fun aBuildIncludingTheProjectItselfOrOneOutsideMakesNothingElseABuildFile() {
        write("settings.gradle.kts", "includeBuild(\".\")\nincludeBuild(\"..\")\nincludeBuild(\"../other\")\n")
        assertLeavesOut("src/Game.kt")
    }
}
