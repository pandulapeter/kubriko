/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.runConfigurations

import com.pandulapeter.kubrikoCreator.gradle.EntryPoint
import com.pandulapeter.kubrikoCreator.testing.testDirectory
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

class RunConfigurationsTest {
    private val root = testDirectory()
    private val desktop = EntryPoint(EntryPoint.Kind.DESKTOP, ":app:desktop", File(root, "app/desktop"))
    private val editor = EntryPoint(EntryPoint.Kind.DESKTOP, ":editor:model", File(root, "editor/model"), isTool = true)
    private val web = EntryPoint(EntryPoint.Kind.WEB, ":app:web", File(root, "app/web"))
    private val android = EntryPoint(EntryPoint.Kind.ANDROID, ":app:android", File(root, "app/android"))
    private val ios = EntryPoint(EntryPoint.Kind.IOS, ":app:ios", File(root, "app/ios"), variant = "[iOS] Showcase", xcodeProject = File(root, "iosApp/iosApp.xcodeproj"))
    private val all = listOf(desktop, editor, web, android, ios)

    private fun file(path: String, text: String) = File(root, path).apply { parentFile.mkdirs() }.writeText(text)

    private fun shared(configuration: String) = "<component name=\"ProjectRunConfigurationManager\">\n$configuration\n</component>"

    /**
     * A Gradle configuration as IntelliJ writes it.
     */
    private fun gradle(name: String, task: String, folder: String = "\$PROJECT_DIR\$", parameters: String = "", attributes: String = "") = """
        |  <configuration default="false" name="$name" type="GradleRunConfiguration" factoryName="Gradle"$attributes>
        |    <ExternalSystemSettings>
        |      <option name="env">
        |        <map>
        |          <entry key="DEVELOPER_DIR" value="/Applications/Xcode.app/Contents/Developer" />
        |        </map>
        |      </option>
        |      <option name="executionName" />
        |      <option name="externalProjectPath" value="$folder" />
        |      <option name="externalSystemIdString" value="GRADLE" />
        |      <option name="scriptParameters" value="$parameters" />
        |      <option name="taskDescriptions">
        |        <list />
        |      </option>
        |      <option name="taskNames">
        |        <list>
        |          <option value="$task" />
        |        </list>
        |      </option>
        |      <option name="vmOptions" />
        |    </ExternalSystemSettings>
        |    <RunAsTest>false</RunAsTest>
        |    <method v="2" />
        |  </configuration>
    """.trimMargin()

    @Test
    fun entryPointsAreCalledWhatIntelliJCallsThem() {
        file(".run/Desktop.run.xml", shared(gradle("[Desktop] Showcase", "run", folder = "\$PROJECT_DIR\$/app/desktop")))
        file(".run/Model Editor.run.xml", shared(gradle("Model Editor", ":editor:model:run")))
        file(".idea/runConfigurations/Web.xml", shared(gradle("[Web] Showcase", ":app:web:wasmJsBrowserDevelopmentRun")))
        file(
            ".run/iOS.run.xml",
            shared(
                """<configuration default="false" name="[iOS] Showcase (Debug)" type="AppleRunConfiguration" factoryName="Application" PROJECT_NAME="iosApp" TARGET_NAME="iosApp" CONFIG_NAME="Debug" SCHEME_NAME="[iOS] Showcase"><method v="2" /></configuration>""",
            ),
        )
        file(
            ".idea/workspace.xml",
            """
                |<?xml version="1.0" encoding="UTF-8"?>
                |<project version="4">
                |  <component name="ChangeListManager" />
                |  <component name="RunManager" selected="Gradle.[Desktop] Showcase">
                |    <configuration name="[Android] Showcase" type="AndroidRunConfigurationType" factoryName="Android App" activateToolWindowBeforeRun="false">
                |      <module name="My.Showcase.app.android" />
                |      <option name="DEPLOY" value="true" />
                |      <method v="2" />
                |    </configuration>
                |${gradle("Mine", ":app:web:wasmJsBrowserDevelopmentRun")}
                |  </component>
                |</project>
            """.trimMargin(),
        )
        assertEquals(
            mapOf(
                desktop.id to "[Desktop] Showcase",
                editor.id to "Model Editor",
                web.id to "[Web] Showcase",
                android.id to "[Android] Showcase",
                ios.id to "[iOS] Showcase (Debug)",
            ),
            RunConfigurations.read(root, all).names,
        )
    }

    @Test
    fun aConfigurationStartingSomethingElseNamesNothing() {
        file(".run/1.xml", shared(gradle("Tested first", ":app:desktop:run", parameters = "check -Pcheats=true")))
        file(".run/2.xml", shared(gradle("Release", ":app:desktop:runReleaseDistributable")))
        file(".run/3.xml", shared(gradle("Main.kt", ":app:desktop:run", attributes = " temporary=\"true\"")))
        file(".run/4.xml", shared(gradle("Elsewhere", "run", folder = "/elsewhere/app/desktop")))
        file(".run/5.xml", shared(gradle("Default", ":app:desktop:run").replace("default=\"false\"", "default=\"true\"")))
        file(".run/6.xml", shared("""<configuration default="false" name="Everything" type="CompoundRunConfigurationType"><toRun name="Tested first" type="GradleRunConfiguration" /></configuration>"""))
        file(".run/7.xml", shared("""<configuration default="false" name="Android" type="AndroidRunConfigurationType"><module name="Game.wearapp.android" /></configuration>"""))
        file(".run/8.txt", shared(gradle("Text", ":app:desktop:run")))
        assertEquals(emptyMap(), RunConfigurations.read(root, all).names)
    }

    @Test
    fun oneWithPropertiesOfItsOwnIsAnotherWayToStartTheSame() {
        file(".run/Game.xml", shared(gradle("Game", ":app:desktop:run", parameters = "--stacktrace")))
        file(".run/Cheats.xml", shared(gradle("With cheats", ":app:desktop:run", parameters = "-Pcheats=true &quot;-Ptitle=Two words&quot;")))
        file(".run/Web.xml", shared(gradle("Web, German", ":app:web:wasmJsBrowserDevelopmentRun", parameters = "-Dlanguage=de")))
        file(".idea/runConfigurations/Cheats.xml", shared(gradle("With cheats", ":app:desktop:run", parameters = "-Pcheats=other")))
        val found = RunConfigurations.read(root, all)
        assertEquals(mapOf(desktop.id to "Game"), found.names)
        assertEquals(
            listOf(
                desktop.copy(name = "With cheats", setup = EntryPoint.Setup("With cheats", listOf("-Pcheats=true", "-Ptitle=Two words"))),
                web.copy(name = "Web, German", setup = EntryPoint.Setup("Web, German", listOf("-Dlanguage=de"))),
            ),
            found.setups,
        )
        assertEquals(listOf("desktop:app:desktop@With cheats", "web:app:web@Web, German"), found.setups.map { it.id })
        assertEquals(listOf(desktop.id, web.id), found.setups.map { it.plainId })
    }

    @Test
    fun theFirstNameStaysAndNoneIsGivenTwice() {
        file(".run/A.xml", shared(gradle("Game", ":app:desktop:run")))
        file(".run/B.xml", shared(gradle("Also the game", ":app:desktop:run")))
        file(".run/C.xml", shared(gradle("Game", ":app:web:wasmJsBrowserDevelopmentRun")))
        assertEquals(mapOf(desktop.id to "Game"), RunConfigurations.read(root, all).names)
    }

    @Test
    fun anAppWithFlavorsIsNamedByAGradleTaskOnly() {
        val demo = android.copy(variant = "demo")
        val full = android.copy(variant = "full")
        file(".run/A.xml", shared("""<configuration default="false" name="App" type="AndroidRunConfigurationType"><module name="Game.app.android" /></configuration>"""))
        file(".run/B.xml", shared(gradle("The demo", ":app:android:installDemoDebug")))
        assertEquals(mapOf(demo.id to "The demo"), RunConfigurations.read(root, listOf(demo, full)).names)
    }

    @Test
    fun whatIsntIntelliJsHasNoneAndLoadsNothing() {
        val secret = File(root, "secret.txt").apply { writeText("secret") }
        file(".run/A.xml", "<component name=\"Project")
        file(".run/B.xml", "")
        file(".run/C.xml", "<!DOCTYPE component [<!ENTITY secret SYSTEM \"${secret.toURI()}\">]>\n" + shared(gradle("&secret;", ":app:desktop:run")))
        assertEquals(emptyMap(), RunConfigurations.read(root, all).names)
        assertEquals(emptyMap(), RunConfigurations.read(File(root, "missing"), all).names)
    }

    @Test
    fun theRootModulesTasksAreItsOwn() {
        val game = EntryPoint(EntryPoint.Kind.DESKTOP, ":", root)
        file(".run/A.xml", shared(gradle("Game", "run")))
        assertEquals(mapOf(game.id to "Game"), RunConfigurations.read(root, listOf(game, desktop)).names)
    }
}
