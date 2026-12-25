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

package com.pandulapeter.kubrikoCreator.commands.project

import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandExecutor
import com.pandulapeter.kubrikoCreator.commands.CommandOutcome
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.LookupProblem
import com.pandulapeter.kubrikoCreator.commands.ProjectBuildFiles
import com.pandulapeter.kubrikoCreator.commands.ProjectConsole
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.assertRoundTrip
import com.pandulapeter.kubrikoCreator.commands.assertWritesAreItsOwn
import com.pandulapeter.kubrikoCreator.commands.commandContext
import com.pandulapeter.kubrikoCreator.commands.testScope
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import com.pandulapeter.kubrikoCreator.project.AspectRatio
import com.pandulapeter.kubrikoCreator.project.GameIdentity
import com.pandulapeter.kubrikoCreator.project.GameSettings
import com.pandulapeter.kubrikoCreator.project.GameSettingsProblem
import com.pandulapeter.kubrikoCreator.project.GameSettingsReading
import com.pandulapeter.kubrikoCreator.project.IdentityProblem
import com.pandulapeter.kubrikoCreator.template.GameTargets
import kotlinx.coroutines.test.runTest
import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertNull

class ProjectSettingsCommandsTest {
    private val root = createTempDirectory().toFile()
    private val properties = File(root, "gradle.properties")
    private val identity = GameIdentity("My Game", "1.0.0", 1, "com.example.mygame", "", "")

    private fun projectReadingItsIdentity() {
        File(root, "build.gradle.kts").writeText("val gameName = providers.gradleProperty(\"game.name\")\n")
        properties.writeText(identity.writtenTo("org.gradle.caching=true\n"))
    }

    private fun projectReadingItsSettings() {
        File(root, "build.gradle.kts").writeText("val gameName = providers.gradleProperty(\"game.name\")\nval gameFirstScene = providers.gradleProperty(\"game.firstScene\")\n")
        properties.writeText(GameSettings().writtenTo(identity.writtenTo("org.gradle.caching=true\n")))
    }

    @AfterTest
    fun tearDown() {
        root.deleteRecursively()
    }

    @Test
    fun theGamesSettingsChangeWithTheIdentityInOneStep() = runTest {
        projectReadingItsSettings()
        val context = commandContext(rootDirectory = root).apply { scenes.write("levels/1-1", "[]") }
        val input = SetProjectSettings.Input(name = "Brick Breaker", firstScene = "levels/1-1", aspectRatio = AspectRatio.FIXED, viewportWidth = 1280f, frameRate = 0)
        val after = context.assertWritesAreItsOwn { context.assertRoundTrip(Invocation(SetProjectSettings, input)) { properties.readText() } }
        assertEquals(identity.copy(name = "Brick Breaker"), GameIdentity.of(after))
        assertEquals(GameSettingsReading(GameSettings("levels/1-1", AspectRatio.FIXED, 1280f, 1080f, GameSettings.EVERY_DISPLAY_FRAME)), GameSettings.of(after))
        assertContains(after, "game.viewportHeight=1080\n")
    }

    @Test
    fun choosingAnAspectRatioWritesTheUnreadableSizeItUses() = runTest {
        projectReadingItsSettings()
        properties.writeText(properties.readText().replace("game.viewportWidth=1920", "game.viewportWidth=wide").replace("game.viewportHeight=1080", "game.viewportHeight=tall"))
        val context = commandContext(rootDirectory = root)
        assertEquals(emptyList(), GameSettings.read(root)?.invalidKeys)
        CommandExecutor(context, testScope()).execute(Invocation(SetProjectSettings, SetProjectSettings.Input(aspectRatio = AspectRatio.FIT_HORIZONTAL)))
        val after = properties.readText()
        assertContains(after, "game.viewportWidth=1920\n")
        assertContains(after, "game.viewportHeight=tall\n")
        assertEquals(emptyList(), GameSettings.read(root)?.invalidKeys)
    }

    @Test
    fun invalidGameSettingsAreRejected() = runTest {
        projectReadingItsSettings()
        val context = commandContext(rootDirectory = root)
        val before = properties.readText()
        assertEquals(Rejection(LookupProblem.SCENE_MISSING, "ghost"), Invocation(SetProjectSettings, SetProjectSettings.Input(firstScene = "ghost")).validate(context))
        val executor = CommandExecutor(context, testScope())
        assertEquals(
            CommandOutcome.Rejected(Rejection(GameSettingsProblem.FRAME_RATE_INVALID, "1000")),
            executor.execute(Invocation(SetProjectSettings, SetProjectSettings.Input(name = "Kept out", frameRate = -1))),
        )
        assertEquals(
            CommandOutcome.Rejected(Rejection(GameSettingsProblem.VIEWPORT_SIZE_INVALID, "100000")),
            executor.execute(Invocation(SetProjectSettings, SetProjectSettings.Input(viewportHeight = 0f))),
        )
        assertEquals(before, properties.readText())
    }

    @Test
    fun aProjectWhoseBuildReadsOnlyItsIdentitySaysToUpgradeForTheGamesSettings() = runTest {
        projectReadingItsIdentity()
        val context = commandContext(rootDirectory = root)
        val outcome = CommandExecutor(context, testScope()).execute(Invocation(SetProjectSettings, SetProjectSettings.Input(name = "Game", frameRate = 30)))
        assertEquals(CommandOutcome.Rejected(Rejection(CommandProblem.GAME_SETTINGS_UNAVAILABLE)), outcome)
        assertEquals(identity.writtenTo("org.gradle.caching=true\n"), properties.readText())
    }

    @Test
    fun changingSettingsWritesOnlyThoseAndIsUndone() = runTest {
        projectReadingItsIdentity()
        val context = commandContext(rootDirectory = root)
        val input = SetProjectSettings.Input(name = "Brick Breaker", versionNumber = 2)
        val after = context.assertRoundTrip(Invocation(SetProjectSettings, input)) { properties.readText() }
        assertEquals(identity.copy(name = "Brick Breaker", versionNumber = 2), GameIdentity.of(after))
        assertEquals("org.gradle.caching=true\n", after.lines().first() + "\n")
    }

    @Test
    fun invalidOrEmptyChangesAreRejected() = runTest {
        projectReadingItsIdentity()
        val context = commandContext(rootDirectory = root)
        assertEquals(Rejection(CommandProblem.PROJECT_SETTINGS_EMPTY), Invocation(SetProjectSettings, SetProjectSettings.Input()).validate(context))
        val invalid = Invocation(SetProjectSettings, SetProjectSettings.Input(versionName = "1.0.0.0"))
        assertNull(invalid.validate(context))
        assertEquals(CommandOutcome.Rejected(Rejection(IdentityProblem.VERSION_NAME_INVALID, "1.0.0.0")), CommandExecutor(context, testScope()).execute(invalid))
        assertEquals(identity.writtenTo("org.gradle.caching=true\n"), properties.readText())
    }

    @Test
    fun aProjectWhoseBuildDoesNotReadSettingsSaysToUpgrade() = runTest {
        val context = commandContext(rootDirectory = root)
        val rejection = Rejection(CommandProblem.PROJECT_SETTINGS_UNAVAILABLE)
        val invocation = Invocation(SetProjectSettings, SetProjectSettings.Input(name = "Game"))
        assertNull(invocation.validate(context), "validating reads no files")
        assertEquals(CommandOutcome.Rejected(rejection), CommandExecutor(context, testScope()).execute(invocation))
    }

    @Test
    fun typingIntoOneFieldIsOneStep() {
        assertEquals(SetProjectSettings.mergeKey(SetProjectSettings.Input(name = "A")), SetProjectSettings.mergeKey(SetProjectSettings.Input(name = "AB")))
        assertNotEquals(SetProjectSettings.mergeKey(SetProjectSettings.Input(name = "A")), SetProjectSettings.mergeKey(SetProjectSettings.Input(vendor = "A")))
        assertEquals(SetProjectSettings.mergeKey(SetProjectSettings.Input(viewportWidth = 1f)), SetProjectSettings.mergeKey(SetProjectSettings.Input(viewportWidth = 12f)))
        assertNotEquals(SetProjectSettings.mergeKey(SetProjectSettings.Input(viewportWidth = 1f)), SetProjectSettings.mergeKey(SetProjectSettings.Input(viewportHeight = 1f)))
    }

    @Test
    fun aValueBrokenByHandKeepsNoOtherFromChangingAndComesBackWhenItsFixIsUndone() = runTest {
        projectReadingItsIdentity()
        properties.writeText(identity.copy(name = "", versionName = "1.0.0.0").writtenTo("org.gradle.caching=true\n"))
        val broken = properties.readText()
        val executor = CommandExecutor(commandContext(rootDirectory = root), testScope())
        listOf(SetProjectSettings.Input(versionName = "1.1.0"), SetProjectSettings.Input(name = "Breakout"))
            .forEach { assertIs<CommandOutcome.Success>(executor.execute(Invocation(SetProjectSettings, it))) }
        val fixed = properties.readText()
        assertEquals(identity.copy(name = "Breakout", versionName = "1.1.0"), GameIdentity.of(fixed))
        repeat(2) { assertIs<CommandOutcome.Success>(executor.step(isUndo = true)) }
        assertEquals(broken, properties.readText())
        repeat(2) { assertIs<CommandOutcome.Success>(executor.step(isUndo = false)) }
        assertEquals(fixed, properties.readText())
    }

    @Test
    fun aChangeWritesNoLineForWhatItDoesntChange() = runTest {
        projectReadingItsIdentity()
        val rest = "game.versionName=1.0.0\ngame.versionNumber=1\ngame.applicationId=com.example.mygame\n"
        properties.writeText("game.name=Game\n$rest")
        val context = commandContext(rootDirectory = root)
        val after = context.assertRoundTrip(Invocation(SetProjectSettings, SetProjectSettings.Input(name = "Breakout"))) { properties.readText() }
        assertEquals("game.name=Breakout\n$rest", after)
    }

    /**
     * The file is the user's own: a value may be written in a way Kubriko Creator wouldn't, be one it can't read, or not be
     * there at all.
     */
    @Test
    fun whateverTheFileHeldComesBackByteForByte() = runTest {
        projectReadingItsSettings()
        val written = """
            # The game.
            game.name : My \
                Game
            game.versionName=1.0.0.0
            game.versionNumber = 1
            game.applicationId=game
            game.vendor=
            game.frameRate = fast
            game.viewportWidth=wide
        """.trimIndent()
        val inputs = listOf(
            SetProjectSettings.Input(name = "Breakout"),
            SetProjectSettings.Input(versionName = "1.1.0", versionNumber = 2),
            SetProjectSettings.Input(applicationId = "com.example.other"),
            SetProjectSettings.Input(vendor = "Studio"),
            SetProjectSettings.Input(description = "Bricks."),
            SetProjectSettings.Input(frameRate = 30),
            SetProjectSettings.Input(aspectRatio = AspectRatio.FIT_HORIZONTAL),
            SetProjectSettings.Input(firstScene = "cave", viewportHeight = 720f),
            SetProjectSettings.Input(name = "Breakout", description = "Bricks.", firstScene = "cave", aspectRatio = AspectRatio.FIXED, viewportWidth = 1280f, frameRate = 0),
        )
        val context = commandContext(rootDirectory = root).apply { scenes.write("cave", "[]") }
        listOf(written, "$written\n", "$written\n\n\n", "$written\n".replace("\n", "\r\n")).forEach { text ->
            inputs.forEach { input ->
                properties.writeText(text)
                context.assertRoundTrip<Any?>(Invocation(SetProjectSettings, input)) { properties.readText() }
            }
        }
    }

    @Test
    fun undoingASettingLeavesWhatElseChangedInTheFileSince() = runTest {
        projectReadingItsIdentity()
        properties.writeText("org.gradle.caching=true\ngame.name=Game\ngame.versionName=1.0.0\ngame.versionNumber=1\ngame.applicationId=com.example.game\n")
        val before = properties.readText()
        val executor = CommandExecutor(commandContext(rootDirectory = root), testScope())
        assertIs<CommandOutcome.Success>(executor.execute(Invocation(SetProjectSettings, SetProjectSettings.Input(name = "Breakout", vendor = "Studio"))))
        properties.writeText(properties.readText().replace("caching=true", "caching=false") + "org.gradle.parallel=true\n")
        assertIs<CommandOutcome.Success>(executor.step(isUndo = true))
        assertEquals(before.replace("caching=true", "caching=false") + "org.gradle.parallel=true\n", properties.readText())
    }

    @Test
    fun undoingAnAddedSettingKeepsTheEndTheUserGaveTheFileSince() = runTest {
        projectReadingItsIdentity()
        val written = "game.name=Game\ngame.versionName=1.0.0\ngame.versionNumber=1\ngame.applicationId=com.example.game"
        listOf("org.gradle.parallel=true\n", "\n\n").forEach { added ->
            properties.writeText(written)
            val executor = CommandExecutor(commandContext(rootDirectory = root), testScope())
            assertIs<CommandOutcome.Success>(executor.execute(Invocation(SetProjectSettings, SetProjectSettings.Input(vendor = "Studio"))))
            properties.appendText(added)
            assertIs<CommandOutcome.Success>(executor.step(isUndo = true))
            assertEquals("$written\n$added", properties.readText())
        }
    }

    @Test
    fun undoingASettingTypedInSeveralStepsLeavesTheFileEndingAsItDid() = runTest {
        projectReadingItsIdentity()
        val written = "game.name=Game\ngame.versionName=1.0.0\ngame.versionNumber=1\ngame.applicationId=com.example.game"
        properties.writeText(written)
        val executor = CommandExecutor(commandContext(rootDirectory = root), testScope())
        listOf("S", "St", "Studio").forEach { assertIs<CommandOutcome.Success>(executor.execute(Invocation(SetProjectSettings, SetProjectSettings.Input(vendor = it)))) }
        assertIs<CommandOutcome.Success>(executor.step(isUndo = true))
        assertEquals(written, properties.readText())
        assertEquals(emptyList(), executor.history.value.undoable)
    }

    /**
     * An agent may write the file while a step is being made: what it wrote last before the step's own write is what
     * reverting the step brings back.
     */
    @Test
    fun whatIsWrittenRightBeforeAStepComesBackWhenItIsReverted() = runTest {
        projectReadingItsIdentity()
        var applicationIdWritten: String? = null
        val buildFiles = object : ProjectBuildFiles by ProjectBuildFiles.UpToDate {
            override val targets: GameTargets?
                get() {
                    applicationIdWritten?.let { properties.writeText(properties.readText().replace(Regex("game.applicationId=.*"), "game.applicationId=$it")) }
                    return null
                }
        }
        val context = commandContext(rootDirectory = root).run { CommandContext(project, ProjectConsole(console), blockTypes, git, scenes, runner, ioDispatcher, buildFiles = buildFiles) }
        val executor = CommandExecutor(context, testScope())
        assertIs<CommandOutcome.Success>(executor.execute(Invocation(SetProjectSettings, SetProjectSettings.Input(applicationId = "com.example.other"))))
        applicationIdWritten = "com.example.byhand"
        assertIs<CommandOutcome.Success>(executor.step(isUndo = true))
        assertContains(properties.readText(), "game.applicationId=com.example.mygame\n")
        applicationIdWritten = null
        assertIs<CommandOutcome.Success>(executor.step(isUndo = false))
        assertContains(properties.readText(), "game.applicationId=com.example.byhand\n")
    }
}
