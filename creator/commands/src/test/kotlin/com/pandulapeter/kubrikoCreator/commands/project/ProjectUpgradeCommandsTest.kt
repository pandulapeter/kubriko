/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands.project

import com.pandulapeter.kubrikoCreator.commands.Applied
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.NoInput
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.assertWritesAreItsOwn
import com.pandulapeter.kubrikoCreator.commands.commandContext
import com.pandulapeter.kubrikoCreator.template.ProjectUpgrader
import com.pandulapeter.kubrikoCreator.template.ProposedFileChange
import com.pandulapeter.kubrikoCreator.template.TemplateUpgrade
import com.pandulapeter.kubrikoCreator.testing.testDirectory
import kotlinx.coroutines.test.runTest
import org.junit.Assume.assumeFalse
import java.io.File
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ProjectUpgradeCommandsTest {
    private val root = testDirectory()
    private val game = File(root, "src/commonMain/kotlin/com/example/game/Game.kt")
    private val entryPoint = File(root, "src/commonMain/kotlin/com/example/game/GameEntryPoint.kt")

    private fun oldProject() {
        File(root, ".kubriko").mkdirs()
        File(root, ".kubriko/project.json").writeText("""{ "packageName": "com.example.game" }""")
        File(root, "gradle.properties").writeText(
            "org.gradle.caching=true\norg.gradle.configuration-cache=true\n" +
                "game.name=Game\ngame.versionName=1.0.0\ngame.versionNumber=1\ngame.applicationId=com.example.game\ngame.vendor=\ngame.description=\n" +
                "game.firstScene=main\ngame.aspectRatio=dynamic\ngame.viewportWidth=1920\ngame.viewportHeight=1080\ngame.frameRate=60\n",
        )
        File(root, "gradle").mkdirs()
        File(root, "gradle/libs.versions.toml").writeText("[versions]\nkubriko = \"0.10.1\"\n")
        File(root, "build.gradle.kts").writeText("val keys = listOf(\"game.name\", \"game.firstScene\") // For commonMain.\n")
        game.parentFile.mkdirs()
        game.writeText("package com.example.game\n\nimport a.B\n\nval kubriko = Kubriko.newInstance(\n    SceneLoader(scenePath = \"files/scenes/main.json\"),\n)\n")
        File(root, "src/desktopMain/kotlin/com/example/game/Main.kt").apply { parentFile.mkdirs() }.writeText("// Sets KubrikoWiring.isLoggingEnabled and KubrikoWiring.firstSceneOverride.\n")
        entryPoint.writeText("package com.example.game\n\nclass GameEntryPoint : CreatorEntryPoint {\n\n    override fun createSerializationManager() = GameSerialization.createSerializationManager()\n}\n")
    }

    @Test
    fun upgradingChangesTheFilesAndRecordsTheVersion() = runTest {
        oldProject()
        var upgradedCount = 0
        val context = commandContext(rootDirectory = root, onProjectUpgraded = { upgradedCount++ }, projectUpgrade = { ProjectUpgrader(root).check() })
        assertNull(Invocation(UpgradeProject, NoInput).validate(context))
        assertTrue(context.assertWritesAreItsOwn { Invocation(UpgradeProject, NoInput).apply(context) }.let { it.inverse == null && it.isRewritingFiles })
        assertContains(game.readText(), "import com.example.game.generated.KubrikoWiring\n")
        assertContains(entryPoint.readText(), "    override fun createCustomManagers() = KubrikoWiring.createManagers(isInSceneEditor = true)\n")
        assertContains(File(root, ".kubriko/project.json").readText(), "\"templateVersion\": ${ProjectUpgrader.CURRENT_VERSION}")
        assertEquals(1, upgradedCount)
        assertEquals(Rejection(CommandProblem.UPGRADE_NOT_NEEDED), Invocation(UpgradeProject, NoInput).validate(context))
    }

    @Test
    fun filesChangedTooMuchCannotBeUpgraded() = runTest {
        oldProject()
        game.writeText("package com.example.game\n")
        entryPoint.delete()
        assertEquals(
            Rejection(CommandProblem.UPGRADE_BY_HAND, "src/commonMain/kotlin/com/example/game/Game.kt, src/commonMain/kotlin/com/example/game/GameEntryPoint.kt"),
            Invocation(UpgradeProject, NoInput).validate(commandContext(rootDirectory = root, projectUpgrade = { ProjectUpgrader(root).check() })),
        )
    }

    @Test
    fun validatingTrustsTheLastCheckInsteadOfReadingTheFiles() = runTest {
        oldProject()
        val context = commandContext(rootDirectory = root, projectUpgrade = { TemplateUpgrade.UpToDate })
        assertEquals(Rejection(CommandProblem.UPGRADE_NOT_NEEDED), Invocation(UpgradeProject, NoInput).validate(context))
    }

    @Test
    fun anUpgradeWhoseFilesChangedSinceItWasShownIsRefusedAndCheckedAgain() = runTest {
        val stale = TemplateUpgrade.Needed(changes = listOf(ProposedFileChange("Game.kt", before = "", after = "")), byHand = emptyList())
        var checkCount = 0
        val context = commandContext(rootDirectory = root, onProjectUpgraded = { checkCount++ }, projectUpgrade = { stale })
        assertNull(Invocation(UpgradeProject, NoInput).validate(context))
        assertEquals(Applied.failed(CommandProblem.UPGRADE_CHANGED_SINCE_SHOWN), Invocation(UpgradeProject, NoInput).apply(context))
        assertEquals(emptyList(), root.listFiles().orEmpty().toList())
        assertEquals(1, checkCount)
    }

    @Test
    fun theUpgradeShownIsTheOneApplied() = runTest {
        oldProject()
        val shown = ProjectUpgrader(root).check()
        val context = commandContext(rootDirectory = root, projectUpgrade = { shown })
        val changedGame = game.readText().replace("main.json", "level-1.json")
        game.writeText(changedGame)
        val entryPointBefore = entryPoint.readText()
        assertEquals(Applied.failed(CommandProblem.UPGRADE_CHANGED_SINCE_SHOWN), Invocation(UpgradeProject, NoInput).apply(context))
        assertEquals(changedGame, game.readText())
        assertEquals(entryPointBefore, entryPoint.readText())
    }

    @Test
    fun aFileThatCantBeWrittenIsNamedAndNothingIsUpgraded() = runTest {
        oldProject()
        val context = commandContext(rootDirectory = root, projectUpgrade = { ProjectUpgrader(root).check() })
        val gameBefore = game.readText()
        game.parentFile.setWritable(false)
        try {
            assumeFalse("the folder still takes new files", runCatching { File(game.parentFile, "probe").createNewFile() }.getOrDefault(false))
            val failure = assertNotNull(Invocation(UpgradeProject, NoInput).apply(context).failure)
            assertEquals(CommandProblem.UPGRADE_NOT_WRITTEN, failure.reason)
            assertEquals("src/commonMain/kotlin/com/example/game/Game.kt", failure.arguments.first())
        } finally {
            game.parentFile.setWritable(true)
        }
        assertEquals(gameBefore, game.readText())
    }
}
