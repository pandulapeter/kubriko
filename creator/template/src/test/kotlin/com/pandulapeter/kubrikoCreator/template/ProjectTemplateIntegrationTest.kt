/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
@file:OptIn(EditorMutation::class)

package com.pandulapeter.kubrikoCreator.template

import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockKind
import com.pandulapeter.kubrikoCreator.actors.ConditionKind
import com.pandulapeter.kubrikoCreator.actors.EveryBlockTypes
import com.pandulapeter.kubrikoCreator.actors.EveryKotlinWord
import com.pandulapeter.kubrikoCreator.actors.PauseAction
import com.pandulapeter.kubrikoCreator.actors.TimeBlock
import com.pandulapeter.kubrikoCreator.actors.codegen.KotlinBodies
import com.pandulapeter.kubrikoCreator.actors.codegen.ManagerComposables
import com.pandulapeter.kubrikoCreator.actors.store.BlockTypeStore
import com.pandulapeter.kubrikoCreator.foundation.CreatorConfiguration
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import com.pandulapeter.kubrikoCreator.gradle.CompilationMode
import com.pandulapeter.kubrikoCreator.gradle.DesktopModules
import com.pandulapeter.kubrikoCreator.gradle.GradleProjectConnection
import com.pandulapeter.kubrikoCreator.project.AspectRatio
import com.pandulapeter.kubrikoCreator.project.GameSettings
import com.pandulapeter.kubrikoCreator.project.KubrikoBuildFiles
import com.pandulapeter.kubrikoCreator.project.OwnWrites
import com.pandulapeter.kubrikoCreator.session.ProjectClasspath
import com.pandulapeter.kubrikoCreator.session.SessionInitScript
import com.pandulapeter.kubrikoCreator.sprites.SpriteFolderStore
import kotlinx.coroutines.runBlocking
import org.junit.Assume.assumeTrue
import java.awt.image.BufferedImage
import java.io.File
import java.util.zip.ZipFile
import javax.imageio.ImageIO
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * Generates every template for real, adds an Actor type and two Manager types that use every Event and every Block
 * (and each other's Properties), and compiles it all for every target. It downloads Gradle and every dependency, so it
 * only runs when the `KUBRIKO_CREATOR_INTEGRATION` environment variable is `true`. Against unreleased modules, also set
 * `KUBRIKO_CREATOR_VERSION` to the version published to Maven Local (see the `CLAUDE.md` beside this file).
 */
class ProjectTemplateIntegrationTest {

    @Test
    fun everyTemplateGeneratesAProjectThatCompilesForEveryTarget() {
        assumeTrue(System.getenv("KUBRIKO_CREATOR_INTEGRATION") == "true")
        val configuration = configuration()
        ProjectTemplate.entries.forEach { template ->
            val parentDirectory = createTempDirectory().toFile()
            try {
                val directory = ProjectGenerator(configuration).create(
                    NewProjectRequest(name = "Integration Játék", packageName = "com.example.integration", parentDirectory = parentDirectory, template = template),
                )
                assertTrue(directory.resolve("gradlew").canExecute(), "${template.id}: gradlew")
                val buildFile = directory.resolve(KubrikoBuildFiles.BUILD_FILE)
                // The Paddle game's Ball collides and plays sounds; the others use neither plugin, so neither is a dependency.
                val pluginsUsed = template == ProjectTemplate.PADDLE
                listOf("collision", "audioPlayback").forEach { plugin ->
                    assertEquals(pluginsUsed, "libs.kubriko.$plugin" in buildFile.readText(), "${template.id}: the $plugin plugin")
                }
                GradleProjectConnection(directory).use { connection ->
                    assertEquals(listOf(":"), runBlocking { DesktopModules.pathsOf(connection) }, template.id)
                    assertCompiles(connection, directory, "${template.id} as created")
                    BlockTypeStore.open(directory)?.let { store ->
                        directory.resolve("src/commonMain/composeResources/drawable/every-block.png").apply { parentFile.mkdirs() }.let { image ->
                            ImageIO.write(BufferedImage(32, 16, BufferedImage.TYPE_INT_ARGB), "png", image)
                        }
                        // Only built, never drawn, so the font file needs only to be one by its name and signature.
                        directory.resolve("src/commonMain/composeResources/${EveryBlockTypes.FONT_FILE}").apply { parentFile.mkdirs() }.writeBytes(byteArrayOf(0, 1, 0, 0))
                        val code = checkNotNull(store.codeLocation)
                        val composable = EveryBlockTypes.COMPOSABLE.substringAfterLast('.')
                        directory.resolve(ManagerComposables.pathOf(code, composable)).apply { parentFile.mkdirs() }.writeText(ManagerComposables.textOf(code, "Hud", composable))
                        val shout = EveryBlockTypes.kotlinBodyEvents.first()
                        directory.resolve(KotlinBodies.pathOf(code, "Hud", checkNotNull(shout.name))).apply { parentFile.mkdirs() }
                            .writeText(KotlinBodies.textOf(code, "Hud", checkNotNull(shout.name), shout.parameters, shout.result, shout.description))
                        directory.resolve(EveryKotlinWord.PATH).apply { parentFile.mkdirs() }.writeText(EveryKotlinWord.text)
                        val sprites = SpriteFolderStore(directory, OwnWrites())
                        EveryBlockTypes.spriteSheets.forEach { (name, sheet) -> sprites.setSheet(name, sheet) }
                        EveryBlockTypes.all.forEach(store::save)
                        EveryBlockTypes.projectBlocks.forEach(store::saveProjectBlock)
                        EveryBlockTypes.customEvents.forEach(store::saveCustomEvent)
                        // A type converted to code is built too, its class now the user's, leaning on the generated code.
                        val converted = EveryBlockTypes.everyBlockInEveryEvent.copy(name = CONVERTED_TYPE)
                        store.save(converted)
                        store.regenerateAll()
                        store.convertToCode(converted)
                        directory.resolve("${code.packageDirectory}/${GameSerializationFile.NAME}").let { file ->
                            file.writeText(checkNotNull(GameSerializationFile.withMetadataOf(file.readText(), CONVERTED_TYPE)))
                        }
                        store.regenerateAll()
                        assertTrue(directory.resolve("${code.packageDirectory}/$CONVERTED_TYPE.kt").isFile, "${template.id}: the converted class")
                        KubrikoBuildFiles(directory, configuration.kubrikoVersion, configuration.useMavenLocal).sync()
                        GameSettings.write(directory, GameSettings(aspectRatio = AspectRatio.FIXED, viewportWidth = 1280f, viewportHeight = 720.5f, frameRate = GameSettings.EVERY_DISPLAY_FRAME))
                        listOf("audioPlayback", "collision", "keyboardInput", "sprites").forEach { assertContains(buildFile.readText(), "implementation(libs.kubriko.$it)") }
                        assertCompiles(connection, directory, "${template.id} with every Block")
                        directory.resolve("build/generated/gameSettings/GameSettings.kt").readText().let { gameSettings ->
                            assertContains(gameSettings, "AspectRatioMode.Fixed(ratio = ${1280f / 720.5f}f, width = 1280.0f.sceneUnit)")
                            assertContains(gameSettings, "TargetFrameRate.DisplayDefault")
                        }
                        assertRuntimeClasspathResolves(connection, "${template.id} with every Block")
                        assertCompilerWarmsUp(connection, directory, "${template.id} with every Block")
                    }
                }
            } finally {
                parentDirectory.deleteRecursively()
            }
        }
    }

    /**
     * Turns every target on in the starter template and builds each, the Android app and the iOS app through Xcode, for the
     * simulator, included; then turns the web off and plays as before. Needs the Android SDK and a Mac with Xcode.
     */
    @Test
    fun everyTargetBuilds() {
        assumeTrue(System.getenv("KUBRIKO_CREATOR_INTEGRATION") == "true")
        val parentDirectory = createTempDirectory().toFile()
        try {
            assumeTrue("Building for Android needs the Android SDK", TargetHost.System.androidSdk(parentDirectory) != null)
            assumeTrue("Building for iOS needs a Mac with Xcode", TargetHost.System.canBuildIos)
            val directory = ProjectGenerator(configuration()).create(
                NewProjectRequest(name = "Every Target", packageName = "com.example.targets", parentDirectory = parentDirectory),
            )
            val targets = GameTargets(directory, configuration().android)
            listOf(GameTarget.ANDROID, GameTarget.IOS).forEach { target ->
                assertTrue(targets.apply(assertIs<TargetChange.Proposed>(targets.change(target, isOn = true))), target.key)
            }
            GradleProjectConnection(directory).use { connection ->
                assertEquals(listOf(":"), runBlocking { DesktopModules.pathsOf(connection) })
                assertCompiles(connection, directory, "every target")
                assertTaskRuns(connection, ":androidApp:assembleDebug", "every target")
                val apk = directory.resolve("androidApp/build/outputs/apk/debug/androidApp-debug.apk")
                assertTrue(ZipFile(apk).use { zip -> zip.entries().asSequence().any { it.name.endsWith("files/scenes/main.json") } }, "The APK has no Scenes")
                assertXcodeBuilds(directory)
                assertTrue(targets.apply(assertIs<TargetChange.Proposed>(targets.change(GameTarget.WEB, isOn = false))), "web")
                assertTaskRuns(connection, "compileKotlinDesktop", "every target but the web")
                assertRuntimeClasspathResolves(connection, "every target but the web")
            }
        } finally {
            parentDirectory.deleteRecursively()
        }
    }

    @Test
    fun theIntegrationProjectUsesEveryBlockAndCondition() {
        val blocks = EveryBlockTypes.all.flatMap { it.events }.flatMap { it.blocks }
        assertEquals(BlockKind.entries.toSet(), blocks.mapTo(HashSet(), BlockKind::of))
        val conditions = blocks.filterIsInstance<BlockDefinition.If>().map { it.condition } + blocks.filterIsInstance<TimeBlock.WaitUntil>().map { it.condition }
        assertEquals(ConditionKind.entries.toSet(), conditions.mapTo(HashSet(), ConditionKind::of))
        assertEquals(PauseAction.entries.toSet(), blocks.filterIsInstance<BlockDefinition.PauseGame>().mapTo(HashSet()) { it.action })
    }

    private fun configuration(): CreatorConfiguration {
        val bundled = CreatorConfiguration.load()
        return System.getenv("KUBRIKO_CREATOR_VERSION")?.let { bundled.copy(kubrikoVersion = it, useMavenLocal = true) } ?: bundled
    }

    private fun assertTaskRuns(connection: GradleProjectConnection, task: String, description: String) {
        val output = StringBuilder()
        val isSuccessful = runBlocking { connection.run(taskPath = task, arguments = emptyList(), onEvent = { output.appendLine(it.toString()) }) }
        assertTrue(isSuccessful, "$description: $task fails:\n$output")
    }

    /**
     * Builds the iOS app for the simulator with Xcode, which builds the game's framework through Gradle, and checks that the
     * game's identity reached the app.
     */
    private fun assertXcodeBuilds(directory: File) {
        val derivedData = directory.resolve("build/xcode-derived-data")
        val process = ProcessBuilder(
            "xcodebuild", "-project", "iosApp/iosApp.xcodeproj", "-scheme", "iosApp", "-configuration", "Debug", "-sdk", "iphonesimulator",
            "-destination", "generic/platform=iOS Simulator", "-derivedDataPath", derivedData.path, "ARCHS=arm64", "CODE_SIGNING_ALLOWED=NO", "build",
        ).directory(directory).redirectErrorStream(true).start()
        val output = process.inputStream.bufferedReader().readText()
        assertEquals(0, process.waitFor(), "Xcode can't build the iOS app:\n${output.takeLast(20_000)}")
        val app = derivedData.resolve("Build/Products/Debug-iphonesimulator/Game.app")
        val displayName = ProcessBuilder("/usr/bin/plutil", "-extract", "CFBundleDisplayName", "raw", "-o", "-", app.resolve("Info.plist").path).start()
            .inputStream.bufferedReader().readText().trim()
        assertEquals("Every Target", displayName, "The app's name")
        assertTrue(app.walkTopDown().any { it.path.endsWith("files/scenes/main.json") }, "The app has no Scenes")
    }

    private fun assertCompiles(connection: GradleProjectConnection, directory: File, description: String) {
        listOf("desktop" to "compileKotlinDesktop", "wasmJs" to "compileKotlinWasmJs").forEach { (target, task) ->
            val output = StringBuilder()
            val isSuccessful = runBlocking {
                connection.run(taskPath = task, arguments = emptyList(), onEvent = { output.appendLine(it.toString()) })
            }
            assertTrue(isSuccessful, "$description doesn't compile for $target:\n$output")
            val classes = directory.resolve("build/classes/kotlin/$target/main")
            assertTrue(classes.walkTopDown().any { it.isFile }, "$description: nothing was compiled for $target")
        }
    }

    /**
     * Resolves the desktop runtime classpath the way Kubriko Creator does before playing, which compiling alone doesn't:
     * a library missing from the project's repositories only shows up here.
     */
    private fun assertRuntimeClasspathResolves(connection: GradleProjectConnection, description: String) {
        val classpathFile = File.createTempFile("kubriko-creator-classpath", ".txt")
        try {
            val output = StringBuilder()
            val isSuccessful = runBlocking {
                connection.run(
                    taskPath = ":${SessionInitScript.CLASSPATH_TASK_NAME}",
                    arguments = SessionInitScript.gradleArguments(
                        mapOf("kubrikoCreatorMode" to "classpath", "kubrikoCreatorClasspathFile" to classpathFile.absolutePath),
                        CompilationMode(isCommonCodeIncremental = true, isClean = false),
                    ),
                    onEvent = { output.appendLine(it.toString()) },
                )
            }
            assertTrue(isSuccessful, "$description: the desktop runtime classpath doesn't resolve:\n$output")
            val classpath = assertNotNull(ProjectClasspath.parse(classpathFile.readText()), "$description: the classpath can't be read")
            val launch = assertNotNull(classpath.launch, "$description: the classpath says nothing about launching the game")
            assertTrue(launch.classpath.any { "creator-session" in it.name }, "$description: the game would be launched without the session library")
            assertTrue("org.jetbrains.kotlin:kotlin-stdlib" in classpath.libraries, "$description: the classpath doesn't say which Kotlin it resolved")
            assertTrue(classpath.libraries.keys.any { it.startsWith("org.jetbrains.compose.") }, "$description: the classpath doesn't say which Compose it resolved")
        } finally {
            classpathFile.delete()
        }
    }

    /**
     * Runs the init script's warm-up as Kubriko Creator does after opening a project, which has to compile its file
     * next to the project's code.
     */
    private fun assertCompilerWarmsUp(connection: GradleProjectConnection, directory: File, description: String) {
        val output = StringBuilder()
        val isSuccessful = runBlocking {
            connection.run(
                taskPath = ":${SessionInitScript.WARM_UP_TASK_NAME}",
                arguments = SessionInitScript.gradleArguments(
                    mapOf("kubrikoCreatorMode" to "warmUp"),
                    CompilationMode(isCommonCodeIncremental = true, isClean = false),
                ),
                onEvent = { output.appendLine(it.toString()) },
            )
        }
        assertTrue(isSuccessful, "$description: the compiler doesn't warm up:\n$output")
        val classes = directory.resolve("build/classes/kotlin/desktop/kubrikoCreatorWarmUp")
        assertTrue(classes.walkTopDown().any { it.name == "KubrikoCreatorWarmUp.class" }, "$description: the warm-up compiled nothing")
    }

    private companion object {
        const val CONVERTED_TYPE = "EveryBlockConverted"
    }
}
