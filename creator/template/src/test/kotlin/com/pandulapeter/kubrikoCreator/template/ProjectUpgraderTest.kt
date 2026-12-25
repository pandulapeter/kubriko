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

import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import com.pandulapeter.kubrikoCreator.project.GameSettings
import com.pandulapeter.kubrikoCreator.testing.testConfiguration
import org.junit.Assume.assumeFalse
import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ProjectUpgraderTest {
    private val parentDirectory = createTempDirectory().toFile()
    private val configuration = testConfiguration()
    private val directory = ProjectGenerator(configuration, wrapperInstaller = { _, _, _ -> }, startVersionControl = { _, _ -> })
        .create(NewProjectRequest(name = "My Game", packageName = "com.example.mygame", parentDirectory = parentDirectory))
    private val packageDirectory = File(directory, "src/commonMain/kotlin/com/example/mygame")
    private val settingsFile = File(directory, ".kubriko/project.json")
    private val newGame = File(packageDirectory, "Game.kt").readText()
    private val newEntryPoint = File(packageDirectory, "GameEntryPoint.kt").readText()
    private val mainFile = File(directory, "src/desktopMain/kotlin/com/example/mygame/Main.kt")
    private val newMain = mainFile.readText()
    private val sceneLoaderFile = File(packageDirectory, "SceneLoader.kt")
    private val oldSceneLoader = TemplateRenderer.renderContent(checkNotNull(TemplateFiles.readResource("upgrades/SceneLoader-2.kt.template")), mapOf("PACKAGE" to "com.example.mygame"))

    @AfterTest
    fun tearDown() {
        parentDirectory.deleteRecursively()
    }

    /**
     * The project as the template made it before Manager types: `Game.kt` and `GameEntryPoint.kt` without
     * `KubrikoWiring`, the template's `SceneLoader.kt`, and no template version.
     */
    private fun makeItOld(game: String = OLD_GAME) {
        File(packageDirectory, "Game.kt").writeText(game)
        File(packageDirectory, "GameEntryPoint.kt").writeText(OLD_ENTRY_POINT)
        mainFile.writeText(OLD_MAIN)
        sceneLoaderFile.writeText(oldSceneLoader)
        settingsFile.writeText("""{ "packageName": "com.example.mygame", "sourceDirectory": "src/commonMain/kotlin", "extra": true }""")
    }

    /**
     * The project as version 2 of the template made it: Manager types wired, but Scenes loaded by its own `SceneLoader`.
     */
    private fun makeItVersion2() {
        makeItOld(game = OLD_GAME.replace(SCENE_LOADER_LINE, "            *KubrikoWiring.createManagers().toTypedArray(),\n$SCENE_LOADER_LINE").replace("import com.pandulapeter.kubriko.Kubriko\n", "$WIRING_IMPORT\nimport com.pandulapeter.kubriko.Kubriko\n"))
        File(packageDirectory, "GameEntryPoint.kt").writeText(newEntryPoint)
        settingsFile.writeText("""{ "packageName": "com.example.mygame", "sourceDirectory": "src/commonMain/kotlin", "templateVersion": 2 }""")
    }

    /**
     * Applies what a check finds, as a user confirming it at once does, and returns what is left to do after it.
     */
    private fun upgraded(): TemplateUpgrade {
        val upgrader = ProjectUpgrader(directory)
        assertTrue(upgrader.apply(assertIs<TemplateUpgrade.Needed>(upgrader.check())))
        return upgrader.check()
    }

    @Test
    fun aNewProjectIsUpToDate() {
        assertEquals(TemplateUpgrade.UpToDate, ProjectUpgrader(directory).check())
        assertContains(settingsFile.readText(), "\"templateVersion\": ${ProjectUpgrader.CURRENT_VERSION}")
        assertFalse(sceneLoaderFile.exists())
    }

    @Test
    fun upgradingAVersion8ProjectReadsTheGamesNameAndVersionFromGradleProperties() {
        val build = File(directory, "build.gradle.kts")
        val properties = File(directory, "gradle.properties")
        val page = File(directory, "src/wasmJsMain/resources/index.html")
        val newBuild = build.readText()
        val newProperties = properties.readText()
        val newPage = page.readText()
        build.writeText(newBuild.substringBefore("\nval gameName"))
        properties.writeText(newProperties.lines().filterNot { it.startsWith("game.") }.joinToString("\n"))
        page.writeText(newPage.replace("@GAME_NAME@", "My Game"))
        mainFile.writeText(newMain.replace("GameInfo.NAME", "\"My Game\""))
        settingsFile.writeText("""{ "packageName": "com.example.mygame", "sourceDirectory": "src/commonMain/kotlin", "templateVersion": 8 }""")
        val upgrade = assertIs<TemplateUpgrade.Needed>(ProjectUpgrader(directory).check())
        assertEquals(listOf(MAIN_PATH, "build.gradle.kts", "src/wasmJsMain/resources/index.html", "gradle.properties"), upgrade.changes.map { it.path })
        assertEquals(TemplateUpgrade.UpToDate, upgraded())
        assertEquals(newBuild, build.readText())
        assertEquals(newProperties, properties.readText())
        assertEquals(newPage, page.readText())
        assertEquals(newMain, mainFile.readText())
        assertContains(newProperties, "game.name=My Game\n")
    }

    @Test
    fun upgradingAVersion9ProjectReadsTheFirstSceneAspectRatioAndFrameRateFromGradleProperties() {
        val build = File(directory, "build.gradle.kts")
        val properties = File(directory, "gradle.properties")
        val gameFile = File(packageDirectory, "Game.kt")
        val newBuild = build.readText()
        val newProperties = properties.readText()
        build.writeText(newBuild.substringBefore("\nval gameFirstScene"))
        properties.writeText(newProperties.lines().filterNot { line -> GameSettings.ALL_KEYS.any { line.startsWith("$it=") } }.joinToString("\n"))
        gameFile.writeText(VERSION_9_GAME.replace("\"main\"", "\"levels/1-1\""))
        settingsFile.writeText("""{ "packageName": "com.example.mygame", "sourceDirectory": "src/commonMain/kotlin", "templateVersion": 9 }""")
        val upgrade = assertIs<TemplateUpgrade.Needed>(ProjectUpgrader(directory).check())
        assertEquals(listOf("$PACKAGE_PATH/Game.kt", "build.gradle.kts", "gradle.properties"), upgrade.changes.map { it.path })
        assertEquals(TemplateUpgrade.UpToDate, upgraded())
        assertEquals(newBuild, build.readText())
        assertEquals(newProperties.replace("game.firstScene=main", "game.firstScene=levels/1-1"), properties.readText())
        assertEquals(newGame, gameFile.readText())
    }

    @Test
    fun aGameIsLeftToTheUserWhenTheBuildFileCantMakeItsSettings() {
        val build = File(directory, "build.gradle.kts")
        build.writeText("plugins {\n    kotlin(\"jvm\")\n}\n")
        File(packageDirectory, "Game.kt").writeText(VERSION_9_GAME)
        settingsFile.writeText("""{ "packageName": "com.example.mygame", "sourceDirectory": "src/commonMain/kotlin", "templateVersion": 9 }""")
        val upgrade = assertIs<TemplateUpgrade.Needed>(ProjectUpgrader(directory).check())
        assertEquals(listOf("$PACKAGE_PATH/Game.kt", "build.gradle.kts"), upgrade.byHand)
        assertEquals(emptyList(), upgrade.changes.map { it.path })
    }

    @Test
    fun theGamesNameComesFromTheProjectWhenNoTitleNamesIt() {
        val properties = File(directory, "gradle.properties")
        properties.writeText("")
        File(directory, "src/wasmJsMain/resources/index.html").delete()
        mainFile.writeText(newMain.replace("GameInfo.NAME", "name"))
        settingsFile.writeText("""{ "packageName": "com.example.mygame", "sourceDirectory": "src/commonMain/kotlin", "templateVersion": 8 }""")
        assertEquals(listOf("gradle.properties"), assertIs<TemplateUpgrade.Needed>(ProjectUpgrader(directory).check()).changes.map { it.path })
        upgraded()
        assertContains(properties.readText(), "game.name=my-game\n")
    }

    @Test
    fun aProjectThatHasNotOptedInHasNothingToUpgrade() {
        settingsFile.delete()
        assertEquals(TemplateUpgrade.UpToDate, ProjectUpgrader(directory).check())
    }

    @Test
    fun upgradingAnOldProjectMakesItsFilesWhatTheTemplateMakesNow() {
        makeItOld()
        val upgrade = assertIs<TemplateUpgrade.Needed>(ProjectUpgrader(directory).check())
        assertEquals(listOf("$PACKAGE_PATH/Game.kt", "$PACKAGE_PATH/GameEntryPoint.kt", MAIN_PATH, "$PACKAGE_PATH/SceneLoader.kt"), upgrade.changes.map { it.path })
        assertNull(upgrade.changes.last().after)
        assertEquals(emptyList(), upgrade.byHand)
        assertEquals(TemplateUpgrade.UpToDate, upgraded())
        assertEquals(newGame, File(packageDirectory, "Game.kt").readText())
        assertEquals(newEntryPoint, File(packageDirectory, "GameEntryPoint.kt").readText())
        assertEquals(newMain, mainFile.readText())
        assertFalse(sceneLoaderFile.exists())
        val settings = settingsFile.readText()
        assertContains(settings, "\"templateVersion\": ${ProjectUpgrader.CURRENT_VERSION}")
        assertContains(settings, "\"extra\": true")
    }

    @Test
    fun anOldProjectWithWindowsLineBreaksIsUpgradedKeepingThem() {
        makeItOld()
        val files = listOf(File(packageDirectory, "Game.kt"), File(packageDirectory, "GameEntryPoint.kt"), mainFile, sceneLoaderFile)
        files.forEach { it.writeText(it.readText().replace("\n", "\r\n")) }
        assertEquals(TemplateUpgrade.UpToDate, upgraded())
        assertEquals(newGame.replace("\n", "\r\n"), File(packageDirectory, "Game.kt").readText())
        assertEquals(newEntryPoint.replace("\n", "\r\n"), File(packageDirectory, "GameEntryPoint.kt").readText())
        assertEquals(newMain.replace("\n", "\r\n"), mainFile.readText())
        assertFalse(sceneLoaderFile.exists())
    }

    @Test
    fun upgradingAVersion2ProjectHandsTheFirstSceneToTheGeneratedManagers() {
        makeItVersion2()
        val upgrade = assertIs<TemplateUpgrade.Needed>(ProjectUpgrader(directory).check())
        assertEquals(listOf("$PACKAGE_PATH/Game.kt", MAIN_PATH, "$PACKAGE_PATH/SceneLoader.kt"), upgrade.changes.map { it.path })
        assertEquals(TemplateUpgrade.UpToDate, upgraded())
        assertEquals(newGame, File(packageDirectory, "Game.kt").readText())
        assertFalse(sceneLoaderFile.exists())
        assertContains(settingsFile.readText(), "\"templateVersion\": ${ProjectUpgrader.CURRENT_VERSION}")
    }

    @Test
    fun upgradingAVersion3ProjectLeavesThePluginManagersToTheGeneratedWiring() {
        val version3Game = newGame
            .replace(KUBRIKO_IMPORT_LINE, "$KUBRIKO_IMPORT_LINE\n$COLLISION_IMPORT\n$KUBRIKO_IMPORT")
            .replace(SERIALIZATION_LINE, "$SERIALIZATION_LINE\n            CollisionManager.newInstance(),\n            KeyboardInputManager.newInstance(),")
        File(packageDirectory, "Game.kt").writeText(version3Game)
        mainFile.writeText(OLD_MAIN)
        settingsFile.writeText("""{ "packageName": "com.example.mygame", "sourceDirectory": "src/commonMain/kotlin", "templateVersion": 3 }""")
        val upgrade = assertIs<TemplateUpgrade.Needed>(ProjectUpgrader(directory).check())
        assertEquals(listOf("$PACKAGE_PATH/Game.kt", MAIN_PATH), upgrade.changes.map { it.path })
        assertEquals(TemplateUpgrade.UpToDate, upgraded())
        assertEquals(newGame, File(packageDirectory, "Game.kt").readText())
        assertContains(settingsFile.readText(), "\"templateVersion\": ${ProjectUpgrader.CURRENT_VERSION}")
    }

    @Test
    fun upgradingAVersion4ProjectLetsPlaySessionsTurnTheLogBlocksOn() {
        mainFile.writeText(OLD_MAIN)
        settingsFile.writeText("""{ "packageName": "com.example.mygame", "sourceDirectory": "src/commonMain/kotlin", "templateVersion": 4 }""")
        assertEquals(listOf(MAIN_PATH), assertIs<TemplateUpgrade.Needed>(ProjectUpgrader(directory).check()).changes.map { it.path })
        assertEquals(TemplateUpgrade.UpToDate, upgraded())
        assertEquals(newMain, mainFile.readText())
        assertContains(newMain, "KubrikoWiring.isLoggingEnabled = System.getProperty(\"kubriko.creator.logging\").toBoolean()")
    }

    @Test
    fun upgradingAVersion6ProjectLetsPlaySessionsChooseTheFirstScene() {
        mainFile.writeText(newMain.lines().filterNot { "firstSceneOverride" in it }.joinToString("\n"))
        settingsFile.writeText("""{ "packageName": "com.example.mygame", "sourceDirectory": "src/commonMain/kotlin", "templateVersion": 6 }""")
        assertEquals(listOf(MAIN_PATH), assertIs<TemplateUpgrade.Needed>(ProjectUpgrader(directory).check()).changes.map { it.path })
        assertEquals(TemplateUpgrade.UpToDate, upgraded())
        assertEquals(newMain, mainFile.readText())
        assertContains(newMain, "    KubrikoWiring.firstSceneOverride = System.getProperty(\"kubriko.creator.scene\")\n")
    }

    @Test
    fun upgradingAVersion10ProjectLetsPlaySessionsReachTheWebPage() {
        val webMain = File(directory, "src/wasmJsMain/kotlin/com/example/mygame/Main.kt")
        val newWebMain = webMain.readText()
        val oldWebMain = PlaySwitchesUpgradeTest.OLD_WEB_MAIN.replace("\n", "\r\n")
        webMain.writeText(oldWebMain)
        settingsFile.writeText("""{ "packageName": "com.example.mygame", "sourceDirectory": "src/commonMain/kotlin", "templateVersion": 10 }""")
        val upgrade = assertIs<TemplateUpgrade.Needed>(ProjectUpgrader(directory).check())
        assertEquals(listOf("src/wasmJsMain/kotlin/com/example/mygame/Main.kt"), upgrade.changes.map { it.path })
        assertEquals(TemplateUpgrade.UpToDate, upgraded())
        assertEquals(newWebMain.replace("\n", "\r\n"), webMain.readText())
    }

    @Test
    fun upgradingAVersion11ProjectHandsComposeAValidBrowserLanguage() {
        val webMain = File(directory, "src/wasmJsMain/kotlin/com/example/mygame/Main.kt")
        val newWebMain = webMain.readText()
        webMain.writeText(WebLocaleUpgradeTest.WEB_MAIN_11.replace("\n", "\r\n"))
        settingsFile.writeText("""{ "packageName": "com.example.mygame", "sourceDirectory": "src/commonMain/kotlin", "templateVersion": 11 }""")
        val upgrade = assertIs<TemplateUpgrade.Needed>(ProjectUpgrader(directory).check())
        assertEquals(listOf("src/wasmJsMain/kotlin/com/example/mygame/Main.kt"), upgrade.changes.map { it.path })
        assertEquals(TemplateUpgrade.UpToDate, upgraded())
        assertEquals(newWebMain.replace("\n", "\r\n"), webMain.readText())
    }

    @Test
    fun upgradingAVersion12ProjectLetsAFixedViewportLetterboxOnTheWeb() {
        val webMain = File(directory, "src/wasmJsMain/kotlin/com/example/mygame/Main.kt")
        val newWebMain = webMain.readText()
        webMain.writeText(checkNotNull(WebLocaleUpgrade.web(WebLocaleUpgradeTest.WEB_MAIN_11)))
        settingsFile.writeText("""{ "packageName": "com.example.mygame", "sourceDirectory": "src/commonMain/kotlin", "templateVersion": 12 }""")
        val upgrade = assertIs<TemplateUpgrade.Needed>(ProjectUpgrader(directory).check())
        assertEquals(listOf("src/wasmJsMain/kotlin/com/example/mygame/Main.kt"), upgrade.changes.map { it.path })
        assertEquals(TemplateUpgrade.UpToDate, upgraded())
        assertEquals(newWebMain, webMain.readText())
    }

    @Test
    fun anInstallerNamedAfterTheGameIsUpgradedToItsSafeName() {
        val buildFile = File(directory, "build.gradle.kts")
        val newBuildFile = buildFile.readText()
        assertContains(newBuildFile, InstallerNameUpgrade.SAFE_NAME_LINE + "\n")
        buildFile.writeText(newBuildFile.replace(InstallerNameUpgrade.SAFE_NAME_LINE, "    packageName = gameName.get()").replace("\n", "\r\n"))
        settingsFile.writeText("""{ "packageName": "com.example.mygame", "sourceDirectory": "src/commonMain/kotlin", "templateVersion": 14 }""")
        assertEquals(listOf("build.gradle.kts"), assertIs<TemplateUpgrade.Needed>(ProjectUpgrader(directory).check()).changes.map { it.path })
        assertEquals(TemplateUpgrade.UpToDate, upgraded())
        assertEquals(newBuildFile.replace("\n", "\r\n"), buildFile.readText())
    }

    @Test
    fun aChangedPackageNameLineIsLeftAlone() {
        val context = TemplateContext("com.example.mygame", "src/commonMain/kotlin", { null }) { "my-game" }
        val own = "compose.desktop.application.nativeDistributions {\n    packageName = \"Mine\"\n}\n"
        assertTrue(InstallerNameUpgrade.BuildFileStep.isDone(own, context))
        val twice = "a {\n    packageName = gameName.get()\n}\nb {\n    packageName = gameName.get()\n}\n"
        assertFalse(InstallerNameUpgrade.BuildFileStep.isDone(twice, context))
        assertNull(InstallerNameUpgrade.BuildFileStep.change(twice, context))
    }

    @Test
    fun upgradingAVersion5ProjectTurnsGradlesCachesOn() {
        val properties = File(directory, "gradle.properties")
        val newProperties = properties.readText()
        assertContains(newProperties, "org.gradle.configuration-cache=true\n")
        properties.writeText(newProperties.replace("org.gradle.configuration-cache=true\n", "").replace("org.gradle.caching=true\n", "org.gradle.caching = false\n"))
        settingsFile.writeText("""{ "packageName": "com.example.mygame", "sourceDirectory": "src/commonMain/kotlin", "templateVersion": 5 }""")
        assertEquals(listOf("gradle.properties"), assertIs<TemplateUpgrade.Needed>(ProjectUpgrader(directory).check()).changes.map { it.path })
        assertEquals(TemplateUpgrade.UpToDate, upgraded())
        assertEquals(
            newProperties.replace("org.gradle.caching=true", "org.gradle.caching = false").replace("org.gradle.configuration-cache=true\n", "") + "org.gradle.configuration-cache=true\n",
            properties.readText(),
            "a cache turned off by hand stays off",
        )
    }

    @Test
    fun cachesAreAddedToAnyPropertiesFile() {
        assertEquals("org.gradle.configuration-cache=true\norg.gradle.caching=true\n", ProjectUpgrader.withCaches(""))
        assertEquals("a=1\norg.gradle.configuration-cache:false\norg.gradle.caching=true\n", ProjectUpgrader.withCaches("a=1\norg.gradle.configuration-cache:false\n"))
        assertEquals("org.gradle.cachingX=1\norg.gradle.configuration-cache=true\norg.gradle.caching=true\n", ProjectUpgrader.withCaches("org.gradle.cachingX=1"))
    }

    @Test
    fun aMainThatIsNotTheTemplatesIsLeftToTheUser() {
        assertNull(ProjectUpgrader.withLoggingTurnedOn("fun main() {\n    application { Game() }\n}\n", "import x"))
        assertNull(ProjectUpgrader.withLoggingTurnedOn("fun main() = application {\n    Game()\n}\n\nfun other() = Unit\n", "import x"))
        assertNull(ProjectUpgrader.withLoggingTurnedOn("fun main() = application {\n    Game()\n}\n\nprivate fun other() {\n    println()\n}\n", "import x"))
    }

    @Test
    fun pluginManagersCreatedDifferentlyAreLeftToTheUserAndImportsStillInUseStay() {
        val configured = "package a\n\n$KUBRIKO_IMPORT\n\nval k = Kubriko.newInstance(\n    KeyboardInputManager.newInstance(isEnabled = false),\n)"
        assertNull(ProjectUpgrader.withoutPluginManagers(configured))
        val stillUsed = "package a\n\n$KUBRIKO_IMPORT\n\nval k = Kubriko.newInstance(\n    KeyboardInputManager.newInstance(),\n)\nval m = kubriko.get<KeyboardInputManager>()"
        assertEquals("package a\n\n$KUBRIKO_IMPORT\n\nval k = Kubriko.newInstance(\n)\nval m = kubriko.get<KeyboardInputManager>()", ProjectUpgrader.withoutPluginManagers(stillUsed))
    }

    @Test
    fun aSceneLoaderChangedByHandIsKept() {
        makeItVersion2()
        sceneLoaderFile.writeText(oldSceneLoader + "\n// Mine.\n")
        assertEquals(listOf("$PACKAGE_PATH/Game.kt", MAIN_PATH), assertIs<TemplateUpgrade.Needed>(ProjectUpgrader(directory).check()).changes.map { it.path })
        assertEquals(TemplateUpgrade.UpToDate, upgraded())
        assertContains(sceneLoaderFile.readText(), "// Mine.")
    }

    @Test
    fun filesThatChangedTooMuchAreLeftToTheUser() {
        makeItOld(game = OLD_GAME.replace("$SCENE_LOADER_LINE\n", ""))
        val upgrade = assertIs<TemplateUpgrade.Needed>(upgraded())
        assertEquals(listOf("$PACKAGE_PATH/Game.kt"), upgrade.byHand)
        assertEquals(emptyList(), upgrade.changes, "SceneLoader.kt stays while Game.kt may still use it")
        assertEquals(newEntryPoint, File(packageDirectory, "GameEntryPoint.kt").readText())
        assertFalse("templateVersion" in settingsFile.readText())
    }

    @Test
    fun aSceneLoaderOutsideTheScenesFolderOrOnSeveralLinesIsLeftToTheUser() {
        listOf(
            "    SceneLoader(scenePath = \"files/levels/main.json\"),",
            "    SceneLoader(\n        scenePath = \"files/scenes/main.json\",\n    ),",
            "    SceneLoader(scenePath = path),",
        ).forEach { sceneLoader ->
            assertNull(ProjectUpgrader.withScenesLoadedByWiring("fun x() = Kubriko.newInstance(\n$sceneLoader\n)", "import c"), sceneLoader)
        }
    }

    @Test
    fun aFileChangedAfterTheCheckLeavesEveryFileAsItWas() {
        makeItOld()
        val shown = assertIs<TemplateUpgrade.Needed>(ProjectUpgrader(directory).check())
        mainFile.appendText("\n// Mine.\n")
        val textsBefore = textsOf(shown)
        assertFalse(ProjectUpgrader(directory).apply(shown))
        assertEquals(textsBefore, textsOf(shown))
        assertFalse("templateVersion" in settingsFile.readText())
    }

    @Test
    fun aFailingWritePutsBackTheFilesWrittenBeforeIt() {
        makeItOld()
        File(directory, "gradle.properties").writeText("")
        val shown = assertIs<TemplateUpgrade.Needed>(ProjectUpgrader(directory).check())
        val textsBefore = textsOf(shown)
        val locked = mainFile.parentFile
        assertFalse(shown.changes.first().path == MAIN_PATH, "another file is written before the one that can't be")
        locked.setWritable(false)
        try {
            assumeFalse("the folder still takes new files", runCatching { File(locked, "probe").createNewFile() }.getOrDefault(false))
            assertEquals(MAIN_PATH, assertFailsWith<FileChangeException> { ProjectUpgrader(directory).apply(shown) }.path)
        } finally {
            locked.setWritable(true)
        }
        assertEquals(textsBefore, textsOf(shown))
        assertFalse("templateVersion" in settingsFile.readText())
    }

    @Test
    fun aMissingGradlePropertiesIsCreated() {
        val properties = File(directory, "gradle.properties")
        properties.delete()
        settingsFile.writeText("""{ "packageName": "com.example.mygame", "sourceDirectory": "src/commonMain/kotlin", "templateVersion": 5 }""")
        val change = assertIs<TemplateUpgrade.Needed>(ProjectUpgrader(directory).check()).changes.single { it.path == "gradle.properties" }
        assertTrue(change.isNew)
        assertEquals(TemplateUpgrade.UpToDate, upgraded())
        assertContains(properties.readText(), "org.gradle.caching=true\n")
    }

    private fun textsOf(upgrade: TemplateUpgrade.Needed) = upgrade.changes.associate { change -> change.path to File(directory, change.path).takeIf { it.isFile }?.readText() }

    @Test
    fun aStepTheProjectsKubrikoLacksWaitsUntilItIsRaised() {
        val catalog = File(directory, "gradle/libs.versions.toml")
        val currentCatalog = catalog.readText()
        val versionBefore = ActorDescriptionUpgrade.version - 1
        val entryPoint = File(packageDirectory, "GameEntryPoint.kt")
        catalog.writeText(currentCatalog.replace(Regex("kubriko = \"[^\"]*\""), "kubriko = \"0.10.0\""))
        entryPoint.writeText(
            newEntryPoint.replace("\n\n    override fun describeActor(actor: Actor) = KubrikoWiring.describe(actor)", "").replace("import com.pandulapeter.kubriko.actor.Actor\n", "")
                .replace("\n\n    override fun describeGame(instance: Kubriko) = KubrikoWiring.describeGame(instance)", "").replace("import com.pandulapeter.kubriko.Kubriko\n", ""),
        )
        settingsFile.writeText("""{ "packageName": "com.example.mygame", "templateVersion": ${versionBefore - 1} }""")
        ProjectUpgrader(directory).recordVersionIfUpToDate()
        assertContains(settingsFile.readText(), "\"templateVersion\": $versionBefore")
        assertEquals(TemplateUpgrade.UpToDate, ProjectUpgrader(directory).check())
        catalog.writeText(currentCatalog)
        assertEquals(TemplateUpgrade.UpToDate, upgraded())
        assertEquals(newEntryPoint, entryPoint.readText())
        assertContains(settingsFile.readText(), "\"templateVersion\": ${ProjectUpgrader.CURRENT_VERSION}")
    }

    @Test
    fun filesUpgradedByHandCountAsDone() {
        makeItOld()
        File(packageDirectory, "Game.kt").writeText(newGame)
        File(packageDirectory, "GameEntryPoint.kt").delete()
        assertEquals(listOf("$PACKAGE_PATH/GameEntryPoint.kt"), assertIs<TemplateUpgrade.Needed>(ProjectUpgrader(directory).check()).byHand)
        File(packageDirectory, "GameEntryPoint.kt").writeText(newEntryPoint)
        mainFile.writeText(newMain)
        sceneLoaderFile.delete()
        ProjectUpgrader(directory).recordVersionIfUpToDate()
        assertContains(settingsFile.readText(), "\"templateVersion\": ${ProjectUpgrader.CURRENT_VERSION}")
    }

    @Test
    fun anEntryPointThatAlreadyHasCustomManagersIsLeftToTheUser() {
        assertNull(ProjectUpgrader.withManagersHandedToTheSceneEditor(OLD_ENTRY_POINT.replace("    override fun createSerializationManager()", "    override fun createCustomManagers() = listOf(Mine())\n\n    override fun createSerializationManager()"), "import x"))
    }

    @Test
    fun theImportGoesAfterTheLastOneOrUnderThePackageUnlessItIsThere() {
        val newInstance = "fun x() = Kubriko.newInstance(\n    *KubrikoWiring.createManagers(firstScene = \"level-1\").toTypedArray(),\n)"
        val sceneLoader = "fun x() = Kubriko.newInstance(\n    SceneLoader(scenePath = \"files/scenes/level-1.json\"),\n)"
        assertEquals("package a\n\nimport b\nimport c\n\n$newInstance", ProjectUpgrader.withScenesLoadedByWiring("package a\n\nimport b\n\n$sceneLoader", "import c"))
        assertEquals("package a\n\nimport c\n\n$newInstance", ProjectUpgrader.withScenesLoadedByWiring("package a\n\n$sceneLoader", "import c"))
        assertEquals("package a\n\nimport c\n\n$newInstance", ProjectUpgrader.withScenesLoadedByWiring("package a\n\nimport c\n\n$sceneLoader", "import c"))
    }

    companion object {
        private const val PACKAGE_PATH = "src/commonMain/kotlin/com/example/mygame"
        private const val MAIN_PATH = "src/desktopMain/kotlin/com/example/mygame/Main.kt"
        private const val SCENE_LOADER_LINE = "            SceneLoader(scenePath = \"files/scenes/main.json\"),"
        private const val KUBRIKO_IMPORT = "import com.pandulapeter.kubriko.keyboardInput.KeyboardInputManager"
        private const val WIRING_IMPORT = "import com.example.mygame.generated.KubrikoWiring"
        private const val KUBRIKO_IMPORT_LINE = "import com.pandulapeter.kubriko.KubrikoViewport"
        private const val COLLISION_IMPORT = "import com.pandulapeter.kubriko.collision.CollisionManager"
        private const val SERIALIZATION_LINE = "            GameSerialization.createSerializationManager(),"
        private val OLD_GAME = """
            |package com.example.mygame
            |
            |import androidx.compose.runtime.Composable
            |import androidx.compose.runtime.DisposableEffect
            |import androidx.compose.runtime.remember
            |import androidx.compose.ui.Modifier
            |import com.pandulapeter.kubriko.Kubriko
            |import com.pandulapeter.kubriko.KubrikoViewport
            |import com.pandulapeter.kubriko.collision.CollisionManager
            |import com.pandulapeter.kubriko.keyboardInput.KeyboardInputManager
            |
            |/**
            | * The whole game: a viewport showing the first Scene.
            | */
            |@Composable
            |fun Game(
            |    modifier: Modifier = Modifier,
            |) {
            |    val kubriko = remember {
            |        Kubriko.newInstance(
            |            GameSerialization.createSerializationManager(),
            |            CollisionManager.newInstance(),
            |            KeyboardInputManager.newInstance(),
            |            SceneLoader(scenePath = "files/scenes/main.json"),
            |        )
            |    }
            |    DisposableEffect(kubriko) {
            |        onDispose { kubriko.dispose() }
            |    }
            |    KubrikoViewport(
            |        modifier = modifier,
            |        kubriko = kubriko,
            |    )
            |}
            |
        """.trimMargin()

        /**
         * `Game.kt` as template version 9 made it, starting with a Scene named in the file.
         */
        private val VERSION_9_GAME = """
            |package com.example.mygame
            |
            |import androidx.compose.runtime.Composable
            |import androidx.compose.runtime.DisposableEffect
            |import androidx.compose.runtime.remember
            |import androidx.compose.ui.Modifier
            |import com.example.mygame.generated.KubrikoWiring
            |import com.pandulapeter.kubriko.Kubriko
            |import com.pandulapeter.kubriko.KubrikoViewport
            |
            |/**
            | * The whole game: a viewport showing the first Scene.
            | */
            |@Composable
            |fun Game(
            |    modifier: Modifier = Modifier,
            |) {
            |    val kubriko = remember {
            |        Kubriko.newInstance(
            |            GameSerialization.createSerializationManager(),
            |            *KubrikoWiring.createManagers(firstScene = "main").toTypedArray(),
            |        )
            |    }
            |    DisposableEffect(kubriko) {
            |        KubrikoWiring.runningInstances += kubriko
            |        onDispose {
            |            KubrikoWiring.runningInstances -= kubriko
            |            kubriko.dispose()
            |        }
            |    }
            |    KubrikoViewport(
            |        modifier = modifier,
            |        kubriko = kubriko,
            |    )
            |}
            |
        """.trimMargin()

        private val OLD_ENTRY_POINT = """
            |package com.example.mygame
            |
            |import com.pandulapeter.kubriko.creator.CreatorEntryPoint
            |
            |/**
            | * Tells Kubriko Creator which Actor types the Scene editor can place. Registered as a service in
            | * src/desktopMain/resources/META-INF/services.
            | */
            |class GameEntryPoint : CreatorEntryPoint {
            |
            |    override fun createSerializationManager() = GameSerialization.createSerializationManager()
            |}
            |
        """.trimMargin()

        private val OLD_MAIN = """
            |package com.example.mygame
            |
            |import androidx.compose.ui.window.Window
            |import androidx.compose.ui.window.application
            |
            |fun main() = application {
            |    Window(
            |        title = "My Game",
            |        onCloseRequest = ::exitApplication,
            |    ) {
            |        Game()
            |    }
            |}
            |
        """.trimMargin()
    }
}
