/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands

import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.store.BlockTypeStore
import com.pandulapeter.kubrikoCreator.commands.actorTypes.CreateActorType
import com.pandulapeter.kubrikoCreator.commands.actorTypes.RenameActorType
import com.pandulapeter.kubrikoCreator.commands.actorTypes.SetAppearance
import com.pandulapeter.kubrikoCreator.commands.code.RenameFile
import com.pandulapeter.kubrikoCreator.commands.game.StartGame
import com.pandulapeter.kubrikoCreator.commands.project.Build
import com.pandulapeter.kubrikoCreator.commands.project.Play
import com.pandulapeter.kubrikoCreator.commands.project.SetProjectSettings
import com.pandulapeter.kubrikoCreator.commands.screenplay.CreatePage
import com.pandulapeter.kubrikoCreator.project.GameIdentity
import com.pandulapeter.kubrikoCreator.project.OwnWrites
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assume.assumeFalse
import org.junit.Assume.assumeTrue
import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Creator's own gate before an agent's `start_game` runs code an agent changed, in a project on disk.
 */
class RunApprovalsTest {
    private val root = createTempDirectory().toFile()
    private val runner = FakeProjectRunner()
    private val assistant = AiStepOrigin(conversationId = "conversation")
    private val code get() = File(root, "src/Game.kt")

    @AfterTest
    fun tearDown() {
        root.deleteRecursively()
    }

    private suspend fun TestScope.executor(writeDelayInMilliseconds: Long = 0): CommandExecutor {
        File(root, ".kubriko").mkdirs()
        File(root, ".kubriko/project.json").writeText("""{ "packageName": "io.game" }""")
        code.apply { parentFile.mkdirs() }.writeText("fun main() = Unit\n")
        val ownWrites = OwnWrites()
        val store = BlockTypeStore.open(root, ownWrites)!!
        store.save(ActorTypeDefinition(name = "Ball"), isReplacing = false)
        store.save(ActorTypeDefinition(name = "Paddle"), isReplacing = false)
        val types = blockTypesController(repository = store, writeDelayInMilliseconds = writeDelayInMilliseconds)
        return CommandExecutor(commandContext(blockTypes = types, rootDirectory = root, runner = runner, ownWrites = ownWrites), testScope()).also { it.context.blockTypes!!.awaitWrites() }
    }

    private suspend fun CommandExecutor.startGame(origin: AiStepOrigin? = assistant) = call(StartGame.name, JsonObject(emptyMap()), origin)

    private suspend fun CommandExecutor.setWidth(width: Int, origin: AiStepOrigin) = call(SetAppearance.name, buildJsonObject { put("actorType", "Ball"); put("width", width) }, origin)

    private suspend fun CommandExecutor.turn(changes: suspend () -> Unit) {
        val revision = changeLog.revision
        turns.begin(assistant.conversationId, revision)
        changes()
        turns.end(assistant.conversationId, revision)
    }

    private val ball get() = File(root, ".kubriko/actors/Ball.json")

    private fun editByHand(file: File) {
        file.appendText("\n")
        file.setLastModified(file.lastModified() + 2_000)
    }

    private suspend fun CommandExecutor.assertAsks() = coroutineScope {
        assertTrue(runApprovals.needsApproval.value)
        val startsBefore = starts()
        val started = async(start = CoroutineStart.UNDISPATCHED) { startGame() }
        runApprovals.requests.first { it.isNotEmpty() }
        assertEquals(startsBefore, starts())
        started.cancel()
    }

    private fun starts() = runner.calls.count { it == "start" }

    @Test
    fun nothingIsAskedBeforeAnyTurn() = runTest {
        val executor = executor()
        code.writeText("fun main() = println()\n")
        assertTrue(executor.startGame() is CommandOutcome.Success)
        assertEquals(1, starts())
        assertFalse(executor.runApprovals.needsApproval.value)
    }

    @Test
    fun aRunAfterAnAgentChangedWhatARunConfigurationPassesIsAskedAbout() = runTest {
        val executor = executor()
        executor.turn {
            File(root, ".idea/workspace.xml").apply { parentFile.mkdirs() }
                .writeText("""<project><component name="RunManager"><configuration name="Cheats"><option value="-Pcheats=true" /></configuration></component></project>""")
        }
        executor.assertAsks()
    }

    @Test
    fun aRunAfterAnAgentChangedCodeIsAskedOnce() = runTest {
        val executor = executor()
        executor.turn { code.writeText("fun main() = println()\n") }
        assertTrue(executor.runApprovals.needsApproval.value)
        val started = async { executor.startGame() }
        runCurrent()
        val request = executor.runApprovals.requests.value.single()
        assertEquals(assistant to 1, request.origin to request.changedCount)
        assertEquals(0, starts())
        executor.runApprovals.answer(request.id, isAllowed = true)
        assertTrue(started.await() is CommandOutcome.Success)
        assertTrue(executor.startGame() is CommandOutcome.Success)
        assertEquals(2, starts())
        assertEquals(emptyList(), executor.runApprovals.requests.value)
        assertFalse(executor.runApprovals.needsApproval.value)
    }

    @Test
    fun aFileThatCannotBeReadIsAskedAboutSinceAnAgentMayHaveChangedIt() = runTest {
        val executor = executor()
        try {
            executor.turn {
                code.writeText("fun main() = println()\n")
                code.setReadable(false)
                assumeFalse(code.canRead())
            }
            executor.assertAsks()
        } finally {
            code.setReadable(true)
        }
    }

    @Test
    fun aFileThatCanNeverBeReadIsAskedAboutOnlyOnceItsSizeOrTimeChanges() = runTest {
        val executor = executor()
        val locked = File(root, "src/Locked.kt").apply { writeText("val locked = 1\n") }
        try {
            locked.setReadable(false)
            assumeFalse(locked.canRead())
            executor.turn {}
            assertFalse(executor.runApprovals.needsApproval.value)
            assertTrue(executor.startGame() is CommandOutcome.Success)
            executor.turn {
                // macOS refuses to change the time of a file that can't be read.
                locked.setReadable(true)
                locked.setLastModified(locked.lastModified() + 2_000)
                locked.setReadable(false)
            }
            assertTrue(executor.runApprovals.needsApproval.value)
            val started = async { executor.startGame() }
            val request = executor.runApprovals.requests.first { it.isNotEmpty() }.single()
            assertEquals(0 to listOf("src/Locked.kt"), request.changedCount to request.unread)
            executor.runApprovals.answer(request.id, isAllowed = true)
            assertTrue(started.await() is CommandOutcome.Success)
            assertFalse(executor.runApprovals.needsApproval.value)
        } finally {
            locked.setReadable(true)
        }
    }

    @Test
    fun aFolderThatCanNotBeListedIsNamedOnceForEachRunAndOnceMoreOnlyIfAnAgentEditsSomething() = runTest {
        val executor = executor()
        val locked = File(root, "src/locked").apply { mkdirs() }
        try {
            locked.setReadable(false)
            assumeTrue(locked.listFiles() == null)
            executor.turn {}
            assertTrue(executor.runApprovals.needsApproval.value)
            repeat(2) {
                val started = async { executor.startGame() }
                val request = executor.runApprovals.requests.first { it.isNotEmpty() }.single()
                assertEquals(0 to listOf("src/locked"), request.changedCount to request.unread)
                executor.runApprovals.answer(request.id, isAllowed = true)
                assertTrue(started.await() is CommandOutcome.Success)
                assertEquals(UnapprovedChanges.NONE, executor.runApprovals.unapprovedChanges())
            }
            assertEquals(2, starts())
            executor.turn {
                val allowed = async { executor.startGame() }
                val only = executor.runApprovals.requests.first { it.isNotEmpty() }.single()
                executor.runApprovals.answer(only.id, isAllowed = true)
                assertTrue(allowed.await() is CommandOutcome.Success, "an agent at work alone takes nothing back")
                runner.onAboutToAsk = { executor.noteEdit("src/locked/Game.kt") }
                val started = async { executor.startGame() }
                val first = executor.runApprovals.requests.first { it.isNotEmpty() }.single()
                executor.runApprovals.answer(first.id, isAllowed = true)
                val second = executor.requestAfter(first)
                assertEquals(listOf("src/locked"), second.unread, "it may have changed what is in it during the build")
                executor.runApprovals.answer(second.id, isAllowed = true)
                assertTrue(started.await() is CommandOutcome.Success)
            }
        } finally {
            locked.setReadable(true)
        }
    }

    @Test
    fun allowingWhatCanNotBeToldIsNotInVainWhileAnAgentWorks() = runTest {
        val executor = executor()
        val locked = File(root, "src/locked").apply { mkdirs() }
        try {
            locked.setReadable(false)
            assumeTrue(locked.listFiles() == null)
            executor.turn {
                assertEquals(UnapprovedChanges.UNKNOWN, executor.runApprovals.unapprovedChanges(), "nobody allowed anything yet")
                executor.runApprovals.approveCurrent()
                assertEquals(UnapprovedChanges.NONE, executor.runApprovals.unapprovedChanges())
                executor.noteEdit("src/locked/Game.kt")
                assertEquals(UnapprovedChanges.UNKNOWN, executor.runApprovals.unapprovedChanges())
                executor.runApprovals.approveCurrent()
                assertEquals(UnapprovedChanges.NONE, executor.runApprovals.unapprovedChanges())
                executor.setWidth(30, assistant)
                assertEquals(UnapprovedChanges.FOUND, executor.runApprovals.unapprovedChanges())
            }
        } finally {
            locked.setReadable(true)
        }
    }

    @Test
    fun theUsersOwnChangesAreNeverAskedAbout() = runTest {
        val executor = executor()
        executor.turn {
            executor.execute(Invocation(SetAppearance, SetAppearance.Input("Ball", width = 20f)))
            executor.context.blockTypes!!.awaitWrites()
            executor.call(CreatePage.name, buildJsonObject { put("page", "levels/cave"); put("text", "# Cave\n") }, assistant)
        }
        assertFalse(executor.runApprovals.needsApproval.value)
        assertTrue(executor.startGame() is CommandOutcome.Success)
        assertEquals(1, starts())
    }

    @Test
    fun aFileTheUserWroteAndTheAgentThenEditedIsAskedAbout() = runTest {
        val executor = executor()
        executor.turn {
            executor.execute(Invocation(SetAppearance, SetAppearance.Input("Ball", width = 20f)))
            executor.context.blockTypes!!.awaitWrites()
            val ball = File(root, ".kubriko/actors/Ball.json")
            ball.writeText(ball.readText().replace("20", "30"))
            ball.setLastModified(ball.lastModified() + 2_000)
        }
        assertTrue(executor.runApprovals.needsApproval.value)
        async { executor.startGame() }.also { runCurrent() }.cancel()
    }

    @Test
    fun aFileTheAgentEditedAndTheUserThenChangedIsStillAskedAbout() = runTest {
        val executor = executor()
        executor.turn {
            editByHand(ball)
            executor.execute(Invocation(SetAppearance, SetAppearance.Input("Ball", width = 20f)))
            executor.context.blockTypes!!.awaitWrites()
        }
        executor.assertAsks()
    }

    @Test
    fun aTypeTheUserRenamedOnlyInCapitalsAndChangedSinceIsNotAskedAbout() = runTest {
        val executor = executor()
        executor.turn {
            executor.execute(Invocation(RenameActorType, RenameActorType.Input("Paddle", "PADDLE")))
            executor.context.blockTypes!!.awaitWrites()
            Thread.sleep(10)
            executor.execute(Invocation(SetAppearance, SetAppearance.Input("PADDLE", width = 20f)))
            executor.context.blockTypes!!.awaitWrites()
        }
        assertFalse(executor.runApprovals.needsApproval.value)
    }

    @Test
    fun codeTheUserRenamedOnlyInCapitalsIsNotAskedAbout() = runTest {
        val executor = executor()
        executor.turn { executor.execute(Invocation(RenameFile, RenameFile.Input("src/Game.kt", "src/GAME.kt"))) }
        assertTrue("GAME.kt" in code.parentFile.list().orEmpty())
        assertFalse(executor.runApprovals.needsApproval.value)
    }

    @Test
    fun aTypeTheAgentWroteAndTheUserRenamedIsStillAskedAbout() = runTest {
        val executor = executor()
        executor.turn {
            File(root, ".kubriko/actors/Enemy.json").writeText(ball.readText().replace("Ball", "Enemy"))
            executor.context.reloadTypes()
            executor.context.blockTypes!!.awaitWrites()
            executor.execute(Invocation(RenameActorType, RenameActorType.Input("Enemy", "Foe")))
            executor.context.blockTypes!!.awaitWrites()
        }
        assertFalse(File(root, ".kubriko/actors/Enemy.json").exists())
        executor.assertAsks()
    }

    @Test
    fun aTypeOfTheAgentsTheUserUndidLeavesNothingToApprove() = runTest {
        val executor = executor()
        executor.turn {
            executor.call(CreateActorType.name, buildJsonObject { put("name", "Enemy") }, assistant)
            executor.context.blockTypes!!.awaitWrites()
            executor.step(isUndo = true)
            executor.context.blockTypes!!.awaitWrites()
        }
        assertFalse(executor.runApprovals.needsApproval.value)
    }

    @Test
    fun theSettingsTheUserChangesAreAskedAboutOnlyOnceAnAgentEditedTheirFile() = runTest {
        File(root, "build.gradle.kts").writeText("val gameName = providers.gradleProperty(\"game.name\")\n")
        val properties = File(root, "gradle.properties").apply { writeText(GameIdentity("Game", "1.0.0", 1, "io.game", "", "").writtenTo("")) }
        val executor = executor()
        suspend fun rename(name: String) = assertIs<CommandOutcome.Success>(executor.execute(Invocation(SetProjectSettings, SetProjectSettings.Input(name = name))))
        executor.turn { rename("Pong") }
        assertFalse(executor.runApprovals.needsApproval.value)
        executor.turn {
            editByHand(properties)
            rename("Breakout")
        }
        executor.assertAsks()
    }

    @Test
    fun whatTheUserChangesInApprovedCodeOfTheAgentsIsNotAskedAbout() = runTest {
        val executor = executor()
        executor.turn { editByHand(ball) }
        executor.runApprovals.approveCurrent()
        executor.turn {
            executor.execute(Invocation(SetAppearance, SetAppearance.Input("Ball", width = 20f)))
            executor.context.blockTypes!!.awaitWrites()
        }
        assertFalse(executor.runApprovals.needsApproval.value)
    }

    @Test
    fun codeRegeneratedForTheUserAndAnAgentTogetherIsBothTheirs() = runTest {
        val executor = executor(writeDelayInMilliseconds = 100)
        val ownWrites = executor.context.scenes.ownWrites
        val generation = ownWrites.generation
        executor.turn {
            executor.execute(Invocation(SetAppearance, SetAppearance.Input("Paddle", width = 20f)))
            executor.setWidth(20, assistant)
            executor.context.blockTypes!!.awaitWrites()
        }
        val writers = ownWrites.writersSince(generation, root).mapKeys { (path, _) -> path.substringAfterLast('/') }
        val both = setOf(OwnWrites.USER, assistant.conversationId)
        assertEquals(
            mapOf("Paddle.json" to setOf(OwnWrites.USER), "Ball.json" to setOf(assistant.conversationId), "Paddle.kt" to both, "Ball.kt" to both),
            writers,
        )
        val started = async { executor.startGame() }
        runCurrent()
        assertEquals(3, executor.runApprovals.requests.value.single().changedCount, "All but the definition only the user changed.")
        started.cancel()
    }

    @Test
    fun anAgentsOwnCommandsAreAskedAbout() = runTest {
        val executor = executor()
        executor.turn { executor.setWidth(20, assistant) }
        assertTrue(executor.runApprovals.needsApproval.value)
        val started = async { executor.startGame() }
        runCurrent()
        assertEquals(1, executor.runApprovals.requests.value.size)
        started.cancel()
    }

    @Test
    fun playingTheGameApprovesWhatChanged() = runTest {
        val executor = executor()
        executor.turn { code.writeText("fun main() = println()\n") }
        executor.runApprovals.approveCurrent()
        assertFalse(executor.runApprovals.needsApproval.value)
        assertTrue(executor.startGame() is CommandOutcome.Success)
        assertEquals(1, starts())
    }

    @Test
    fun whatAnAgentChangesWhileTheUserIsAskedIsAskedAboutToo() = runTest {
        val executor = executor()
        executor.turn { code.writeText("fun main() = println()\n") }
        val started = async { executor.startGame() }
        val first = executor.runApprovals.requests.first { it.isNotEmpty() }.single()
        assertEquals(1 to emptyList(), first.changedCount to first.changedMeanwhile)
        File(root, "src/Later.kt").writeText("val later = 1\n")
        executor.runApprovals.answer(first.id, isAllowed = true)
        val second = executor.runApprovals.requests.first { requests -> requests.any { it.id != first.id } }.single()
        assertEquals(2 to listOf("src/Later.kt"), second.changedCount to second.changedMeanwhile)
        assertEquals(0, starts())
        executor.runApprovals.answer(second.id, isAllowed = true)
        assertTrue(started.await() is CommandOutcome.Success)
        assertEquals(1, starts())
    }

    @Test
    fun whatAnAgentChangesWhileTheGameIsBuiltIsAskedAboutBeforeItStarts() = runTest { assertAsksAgainOnceBuilt(StartGame.name) }

    @Test
    fun whatAnAgentChangesWhileTheGameIsBuiltIsAskedAboutBeforeItPlaysForAWhileToo() = runTest { assertAsksAgainOnceBuilt(Play.name) }

    private suspend fun TestScope.assertAsksAgainOnceBuilt(command: String) {
        val executor = executor()
        runner.onAboutToAsk = { File(root, "src/Later.kt").writeText("val later = 1\n") }
        executor.turn {
            editByHand(code)
            val started = async { executor.call(command, JsonObject(emptyMap()), assistant) }
            val first = executor.runApprovals.requests.first { it.isNotEmpty() }.single()
            executor.runApprovals.answer(first.id, isAllowed = true)
            val second = executor.runApprovals.requests.first { requests -> requests.any { it.id != first.id } }.single()
            assertEquals(1 to listOf("src/Later.kt"), second.changedCount to second.changedMeanwhile)
            executor.runApprovals.answer(second.id, isAllowed = false)
            assertEquals(CommandOutcome.Rejected(Rejection(CommandProblem.RUN_DECLINED)), started.await())
        }
        assertEquals(emptyList(), runner.calls)
    }

    @Test
    fun aBuildIsAskedAboutOnlyWhenAnAgentChangedABuildFile() = runTest {
        val plugin = File(root, "build-logic/src/main/kotlin/Convention.kt").apply { parentFile.mkdirs() }.apply { writeText("class Convention\n") }
        File(root, "settings.gradle.kts").writeText("pluginManagement { includeBuild(\"build-logic\") }\n")
        val executor = executor()
        suspend fun build() = executor.call(Build.name, JsonObject(emptyMap()), assistant)
        executor.turn { code.writeText("fun main() = println()\n") }
        assertTrue(build() is CommandOutcome.Success)
        executor.turn { editByHand(plugin) }
        val declined = async { build() }
        val request = executor.runApprovals.requests.first { it.isNotEmpty() }.single()
        assertEquals(1 to true, request.changedCount to request.isBuildOnly)
        executor.runApprovals.answer(request.id, isAllowed = false)
        assertEquals(CommandOutcome.Rejected(Rejection(CommandProblem.RUN_DECLINED)), declined.await())
        val allowed = async { build() }
        executor.runApprovals.answer(executor.runApprovals.requests.first { it.isNotEmpty() }.single().id, isAllowed = true)
        assertTrue(allowed.await() is CommandOutcome.Success)
        assertTrue(build() is CommandOutcome.Success)
        assertEquals(3, runner.calls.count { it == "build" })
        val started = async { executor.startGame() }
        assertEquals(1, executor.runApprovals.requests.first { it.isNotEmpty() }.single().changedCount, "Allowing a build leaves the game's own code to approve.")
        started.cancel()
    }

    @Test
    fun aBuildFileAnAgentChangesWhileABuildWaitsForAnotherIsAskedAboutBeforeItIsBuilt() = runTest {
        val script = File(root, "build.gradle.kts").apply { writeText("plugins { }\n") }
        val executor = executor()
        runner.onAboutToAsk = { script.writeText("plugins { id(\"later\") }\n") }
        executor.turn {
            val built = async { executor.call(Build.name, JsonObject(emptyMap()), assistant) }
            val request = executor.runApprovals.requests.first { it.isNotEmpty() }.single()
            assertEquals(true to listOf("build.gradle.kts"), request.isBuildOnly to request.changedMeanwhile)
            executor.runApprovals.answer(request.id, isAllowed = false)
            assertEquals(CommandOutcome.Rejected(Rejection(CommandProblem.RUN_DECLINED)), built.await())
        }
        assertEquals(emptyList(), runner.calls)
    }

    @Test
    fun aBuildThatRunsModulesOfTheProjectAsksAboutItsCodeToo() = runTest {
        File(root, "build.gradle.kts").writeText("dependencies { ksp(project(\":processor\")) }\n")
        val executor = executor()
        suspend fun build() = executor.call(Build.name, JsonObject(emptyMap()), assistant)
        executor.turn { editByHand(code) }
        val built = async { build() }
        val request = executor.runApprovals.requests.first { it.isNotEmpty() }.single()
        assertEquals(1 to true, request.changedCount to request.isBuildOnly)
        executor.runApprovals.answer(request.id, isAllowed = true)
        assertTrue(built.await() is CommandOutcome.Success)
        assertTrue(build() is CommandOutcome.Success)
        executor.assertAsks()
    }

    @Test
    fun codeChangedBeforeABuildRunsItIsStillAskedAboutThen() = runTest {
        val script = File(root, "build.gradle.kts").apply { writeText("plugins { }\n") }
        val executor = executor()
        suspend fun build() = executor.call(Build.name, JsonObject(emptyMap()), assistant)
        executor.turn { editByHand(code) }
        assertTrue(build() is CommandOutcome.Success)
        executor.turn { script.writeText("dependencies { ksp(project(\":processor\")) }\n") }
        val built = async { build() }
        assertEquals(2, executor.runApprovals.requests.first { it.isNotEmpty() }.single().changedCount)
        built.cancel()
    }

    @Test
    fun aBuildAllowedWhenNothingElseChangedLeavesNothingToApprove() = runTest {
        val script = File(root, "build.gradle.kts").apply { writeText("plugins { }\n") }
        val executor = executor()
        executor.turn { editByHand(script) }
        val built = async { executor.call(Build.name, JsonObject(emptyMap()), assistant) }
        executor.runApprovals.answer(executor.runApprovals.requests.first { it.isNotEmpty() }.single().id, isAllowed = true)
        built.await()
        assertFalse(executor.runApprovals.needsApproval.value)
    }

    private fun CommandExecutor.noteEdit(path: String) = turns.noteEdits(assistant.conversationId, changeLog.revision, listOf(path))

    @Test
    fun anEditNoCheckpointCoversIsAskedAboutUntilItIsAllowed() = runTest {
        val executor = executor()
        val library = File(root, "node_modules/skiko/skiko.js").path
        executor.turn {
            executor.noteEdit(code.path)
            executor.noteEdit(library)
            executor.noteEdit("/home/agent/plans/plan.md")
        }
        assertTrue(executor.runApprovals.needsApproval.value)
        val started = async { executor.startGame() }
        val request = executor.runApprovals.requests.first { it.isNotEmpty() }.single()
        assertEquals(1 to listOf("node_modules/skiko/skiko.js"), request.changedCount to request.uncovered)
        executor.runApprovals.answer(request.id, isAllowed = true)
        assertTrue(started.await() is CommandOutcome.Success)
        assertFalse(executor.runApprovals.needsApproval.value)
        assertTrue(executor.startGame() is CommandOutcome.Success)
        executor.turn { executor.noteEdit(library) }
        executor.assertAsks()
    }

    @Test
    fun onlyABuildFileAnAgentChangedCountsAsOne() = runTest {
        val executor = executor()
        assertFalse(executor.runApprovals.areBuildFilesChanged(), "no agent worked yet")
        executor.turn {
            code.writeText("fun main() = println()\n")
            executor.noteEdit(File(root, "node_modules/skiko/skiko.js").path)
            assertFalse(executor.runApprovals.areBuildFilesChanged())
            executor.noteEdit("/home/agent/.gradle/init.gradle")
            assertTrue(executor.runApprovals.areBuildFilesChanged(), "no checkpoint holds it, but every build runs it")
            executor.runApprovals.approveCurrent()
            assertFalse(executor.runApprovals.areBuildFilesChanged())
            File(root, "build.gradle.kts").writeText("plugins { }\n")
            assertTrue(executor.runApprovals.areBuildFilesChanged())
        }
    }

    @Test
    fun aBuildAsksAboutAnEditNoCheckpointCoversToo() = runTest {
        val executor = executor()
        executor.turn { executor.noteEdit("/home/agent/.gradle/init.gradle") }
        val built = async { executor.call(Build.name, JsonObject(emptyMap()), assistant) }
        val request = executor.runApprovals.requests.first { it.isNotEmpty() }.single()
        assertEquals(1, request.uncovered.size)
        executor.runApprovals.answer(request.id, isAllowed = true)
        assertTrue(built.await() is CommandOutcome.Success)
        executor.assertAsks()
    }

    @Test
    fun undoingATurnLeavesWhatItEditedWhereNoCheckpointSeesToApprove() = runTest {
        val executor = executor()
        val turn = executor.turnToUndo {
            editByHand(code)
            executor.noteEdit(".gradle/tool.jar")
        }
        executor.turns.undo(assistant.conversationId, turn)
        executor.assertAsks()
    }

    @Test
    fun aDeclinedRunIsRejected() = runTest {
        val executor = executor()
        executor.turn { code.writeText("fun main() = println()\n") }
        val started = async { executor.startGame() }
        runCurrent()
        executor.runApprovals.answer(executor.runApprovals.requests.value.single().id, isAllowed = false)
        assertEquals(CommandOutcome.Rejected(Rejection(CommandProblem.RUN_DECLINED)), started.await())
        assertEquals(0, starts())
        assertTrue(executor.runApprovals.needsApproval.value)
        val again = async { executor.startGame() }
        runCurrent()
        assertEquals(1, executor.runApprovals.requests.value.size)
        again.cancel()
    }

    @Test
    fun aCancelledRunTakesItsRequestAway() = runTest {
        val executor = executor()
        executor.turn { code.writeText("fun main() = println()\n") }
        val started = async { executor.startGame() }
        runCurrent()
        val request = executor.runApprovals.requests.value.single()
        started.cancel()
        runCurrent()
        assertEquals(emptyList(), executor.runApprovals.requests.value)
        executor.runApprovals.answer(request.id, isAllowed = true)
        assertEquals(0, starts())
    }

    @Test
    fun outsideClientsRunWhatTheyChangedThemselves() = runTest {
        val executor = executor()
        code.writeText("fun main() = println()\n")
        assertIs<CommandOutcome.Success>(executor.startGame(origin = null))
        executor.turn {}
        code.writeText("fun main() = println(1)\n")
        assertIs<CommandOutcome.Success>(executor.startGame(origin = null))
        assertEquals(2, starts())
        assertEquals(emptyList(), executor.runApprovals.requests.value)
    }

    @Test
    fun outsideClientsCantRunWhatWaitsForTheUser() = runTest {
        val executor = executor()
        val waits = CommandOutcome.Rejected(Rejection(CommandProblem.RUN_WAITS_FOR_USER))
        executor.turn {
            code.writeText("fun main() = println()\n")
            assertEquals(waits, executor.startGame(origin = null))
        }
        assertEquals(waits, executor.startGame(origin = null))
        assertEquals(waits, executor.call(Play.name, JsonObject(emptyMap()), origin = null))
        assertEquals(emptyList(), executor.runApprovals.requests.value)
        assertEquals(0, starts())
        assertTrue(executor.runApprovals.needsApproval.value)
        executor.runApprovals.approveCurrent()
        assertIs<CommandOutcome.Success>(executor.startGame(origin = null))
        assertEquals(1, starts())
    }

    @Test
    fun aTurnThatChangedNothingNeedsNoApproval() = runTest {
        val executor = executor()
        val revision = executor.changeLog.revision
        executor.turns.begin(assistant.conversationId, revision)
        assertTrue(executor.runApprovals.needsApproval.value)
        executor.turns.end(assistant.conversationId, revision)
        assertFalse(executor.runApprovals.needsApproval.value)
    }

    @Test
    fun aTurnWhoseEndIsCancelledLeavesWhatItMayHaveChangedToApprove() = runTest {
        val executor = executor()
        val revision = executor.changeLog.revision
        executor.turns.begin(assistant.conversationId, revision)
        code.writeText("fun main() = println()\n")
        launch(Job().apply { cancel() }, start = CoroutineStart.UNDISPATCHED) { executor.turns.end(assistant.conversationId, revision) }.join()
        assertTrue(executor.runApprovals.needsApproval.value)
        executor.runApprovals.approveCurrent()
        assertFalse(executor.runApprovals.needsApproval.value)
    }

    @Test
    fun whatAnAgentChangesAfterTheUserAllowedItIsToldApartWhileItsTurnStillRuns() = runTest {
        val executor = executor()
        assertEquals(UnapprovedChanges.NONE, executor.runApprovals.unapprovedChanges(), "no agent worked yet")
        executor.turn {
            code.writeText("fun main() = println()\n")
            assertEquals(UnapprovedChanges.FOUND, executor.runApprovals.unapprovedChanges())
            executor.runApprovals.approveCurrent()
            assertTrue(executor.runApprovals.needsApproval.value)
            assertEquals(UnapprovedChanges.NONE, executor.runApprovals.unapprovedChanges())
            code.writeText("fun main() = println(1)\n")
            assertEquals(UnapprovedChanges.FOUND, executor.runApprovals.unapprovedChanges())
        }
    }

    @Test
    fun whatAnAgentChangesOnceItsTurnIsOverIsAskedAboutToo() = runTest {
        val executor = executor()
        executor.turn {}
        executor.noteLateWork("call", listOf("src/Game.kt"), isOver = false)
        assertTrue(executor.runApprovals.needsApproval.value)
        code.writeText("fun main() = println()\n")
        executor.noteLateWork("call", listOf("src/Game.kt"), isOver = true)
        executor.assertAsks()
    }

    private fun CommandExecutor.noteLateWork(callId: String, paths: List<String> = emptyList(), isOver: Boolean) =
        turns.noteLateWork(assistant.conversationId, callId, paths, isOver)

    @Test
    fun oneOfTwoTasksInTheBackgroundEndingLeavesTheOthersChangesToWaitFor() = runTest {
        val executor = executor()
        executor.turn {}
        executor.noteLateWork("first", isOver = false)
        executor.noteLateWork("second", isOver = false)
        executor.noteLateWork("second", isOver = true)
        assertTrue(executor.runApprovals.needsApproval.value)
        executor.runApprovals.approveCurrent()
        assertTrue(executor.runApprovals.needsApproval.value, "what the user allowed isn't what it still changes")
        executor.noteLateWork("first", isOver = true)
        executor.runApprovals.needsApproval.first { !it }
    }

    @Test
    fun theFilesAreComparedOnceForAllTheTasksInTheBackgroundThatEnded() = runTest {
        val executor = executor()
        executor.turn {}
        val calls = List(5) { "call-$it" }
        calls.forEach { executor.noteLateWork(it, isOver = false) }
        val checkpoints = executor.context.checkpoints
        val before = checkpoints.takeForComparing().order
        calls.forEach { executor.noteLateWork(it, isOver = true) }
        executor.runApprovals.needsApproval.first { !it }
        assertEquals(before + 2, checkpoints.takeForComparing().order, "one comparison, and this one")
    }

    @Test
    fun aTaskInTheBackgroundThatNeverSaysItEndedStopsWaitingAfterATurnWithoutAWordOfIt() = runTest {
        val executor = executor()
        executor.turn {}
        executor.noteLateWork("call", isOver = false)
        executor.turn { executor.noteLateWork("call", isOver = false) }
        assertTrue(executor.runApprovals.needsApproval.value, "it was heard of during the turn")
        executor.turn {}
        assertFalse(executor.runApprovals.needsApproval.value)
        executor.noteLateWork("call", isOver = false)
        assertTrue(executor.runApprovals.needsApproval.value, "it runs after all")
        executor.turn { code.writeText("fun main() = println()\n") }
        executor.assertAsks()
    }

    @Test
    fun aTaskInTheBackgroundIsForgottenWithItsConversationThoughNotWhatItMayHaveChanged() = runTest {
        val executor = executor()
        executor.turn {}
        executor.noteLateWork("call", isOver = false)
        code.writeText("fun main() = println()\n")
        executor.turns.forget(assistant.conversationId)
        assertEquals(UnapprovedChanges.FOUND, executor.runApprovals.unapprovedChanges())
        assertTrue(executor.runApprovals.needsApproval.value)
        executor.runApprovals.approveCurrent()
        assertFalse(executor.runApprovals.needsApproval.value)
    }

    @Test
    fun whatATaskInTheBackgroundChangedWaitsUntilItIsCompared() = runTest {
        val executor = executor()
        executor.turn {}
        executor.noteLateWork("call", isOver = false)
        val gate = CompletableDeferred<Unit>()
        executor.dispatch(gatedChange(gate))
        executor.noteLateWork("call", isOver = true)
        assertTrue(executor.runApprovals.needsApproval.value)
        gate.complete(Unit)
        executor.runApprovals.needsApproval.first { !it }
    }

    @Test
    fun aTaskInTheBackgroundWhoseChangesCouldNotBeComparedLeavesThemToApprove() = runTest {
        val executor = executor()
        executor.turn {}
        try {
            root.setReadable(false)
            assumeTrue(root.listFiles() == null)
            executor.noteLateWork("call", isOver = true)
            runCurrent()
        } finally {
            root.setReadable(true)
        }
        assertTrue(executor.runApprovals.needsApproval.value)
        executor.runApprovals.approveCurrent()
        assertFalse(executor.runApprovals.needsApproval.value)
    }

    @Test
    fun filesKeptBeforeWorkNobodyComparedDoNotHideWhatItChanged() = runTest {
        val executor = executor()
        executor.turn {}
        val earlier = executor.context.checkpoints.take()
        code.writeText("fun main() = println()\n")
        executor.noteLateWork("call", isOver = false)
        executor.turns.forget(assistant.conversationId)
        executor.runApprovals.recheck(earlier)
        assertTrue(executor.runApprovals.needsApproval.value)
    }

    @Test
    fun filesComparedAgainAsTheyWereEarlierHideNoLaterChange() = runTest {
        val executor = executor()
        executor.turn {}
        val earlier = executor.context.checkpoints.take()
        code.writeText("fun main() = println()\n")
        executor.runApprovals.recheck()
        executor.runApprovals.recheck(earlier)
        assertTrue(executor.runApprovals.needsApproval.value)
    }

    @Test
    fun workAfterATurnThatChangesNothingLeavesNothingToApprove() = runTest {
        val executor = executor()
        executor.turn {}
        executor.noteLateWork("call", isOver = false)
        assertTrue(executor.runApprovals.needsApproval.value)
        executor.noteLateWork("call", isOver = true)
        executor.runApprovals.needsApproval.first { !it }
    }

    @Test
    fun anUndoneTurnLeavesNothingToApprove() = runTest {
        val executor = executor()
        val revision = executor.changeLog.revision
        executor.turn { code.writeText("fun main() = println()\n") }
        executor.turns.undo(assistant.conversationId, revision)
        assertFalse(executor.runApprovals.needsApproval.value)
    }

    private suspend fun CommandExecutor.turnToUndo(changes: suspend () -> Unit): Int = changeLog.revision.also { turn(changes) }

    @Test
    fun onceATurnIsUndoneTheUsersEarlierChangesAreNotAskedAbout() = runTest {
        val executor = executor()
        executor.turn { }
        executor.execute(Invocation(SetAppearance, SetAppearance.Input("Ball", width = 20f)))
        val byHand = executor.turnToUndo { editByHand(ball) }
        executor.turns.undo(assistant.conversationId, byHand)
        assertFalse(executor.runApprovals.needsApproval.value)
        val byCommand = executor.turnToUndo { executor.setWidth(30, assistant) }
        assertTrue(executor.runApprovals.needsApproval.value)
        executor.turns.undo(assistant.conversationId, byCommand)
        assertFalse(executor.runApprovals.needsApproval.value)
        assertTrue(executor.startGame() is CommandOutcome.Success)
    }

    @Test
    fun undoingATurnStillAsksAboutWhatAnEarlierOneChanged() = runTest {
        val executor = executor()
        executor.turn { editByHand(code) }
        val second = executor.turnToUndo {
            editByHand(code)
            editByHand(ball)
        }
        executor.turns.undo(assistant.conversationId, second)
        val started = async { executor.startGame() }
        runCurrent()
        assertEquals(1, executor.runApprovals.requests.value.single().changedCount)
        started.cancel()
    }

    @Test
    fun aRunNobodyAnsweredEndsWithItsTurnOrConversation() = runTest {
        val executor = executor()
        executor.turn { code.writeText("fun main() = println()\n") }
        val byTurn = async { executor.startGame() }
        executor.runApprovals.requests.first { it.isNotEmpty() }
        executor.turn { }
        assertEquals(emptyList(), executor.runApprovals.requests.value)
        assertEquals(CommandOutcome.Rejected(Rejection(CommandProblem.RUN_DECLINED)), byTurn.await())
        val byConversation = async { executor.startGame() }
        executor.runApprovals.requests.first { it.isNotEmpty() }
        executor.turns.forget(assistant.conversationId)
        assertEquals(emptyList(), executor.runApprovals.requests.value)
        assertEquals(CommandOutcome.Rejected(Rejection(CommandProblem.RUN_DECLINED)), byConversation.await())
        assertEquals(0, starts())
    }

    @Test
    fun aRunWhoseTurnWasStoppedWhileTheGameWasBuiltIsDeclinedWithoutAsking() = runTest {
        val executor = executor()
        val revision = executor.changeLog.revision
        runner.onAboutToAsk = {
            File(root, "src/Later.kt").writeText("val later = 1\n")
            executor.turns.end(assistant.conversationId, revision)
        }
        backgroundScope.launch { executor.runApprovals.answer(executor.runApprovals.requests.first { it.isNotEmpty() }.single().id, isAllowed = true) }
        executor.turns.begin(assistant.conversationId, revision)
        assertEquals(CommandOutcome.Rejected(Rejection(CommandProblem.RUN_DECLINED)), executor.startGame())
        assertEquals(0, starts())
    }

    @Test
    fun aConversationThatEndsMidTurnStopsWaiting() = runTest {
        val executor = executor()
        executor.turns.begin(assistant.conversationId, executor.changeLog.revision)
        executor.turns.forget(assistant.conversationId)
        assertFalse(executor.runApprovals.needsApproval.value)
    }

    @Test
    fun withoutRoomForACheckpointTheFilesAreComparedAllTheSame() = runTest {
        val executor = executor()
        breakCheckpoints()
        executor.turn { code.writeText("fun main() = println()\n") }
        assertTrue(executor.runApprovals.needsApproval.value)
        val started = async { executor.startGame() }
        runCurrent()
        val request = executor.runApprovals.requests.value.single()
        assertEquals(1, request.changedCount)
        executor.runApprovals.answer(request.id, isAllowed = true)
        assertTrue(started.await() is CommandOutcome.Success)
    }

    /**
     * Leaves no room for what the files hold.
     */
    private fun breakCheckpoints() = File(root, ".kubriko/local").apply { deleteRecursively() }.writeText("")

    private suspend fun CommandExecutor.requestAfter(earlier: RunApprovals.RunRequest) = runApprovals.requests.first { requests -> requests.any { it.id != earlier.id } }.single()

    @Test
    fun codeChangedDuringTheBuildOfARunIsAskedAboutWithoutRoomForACheckpointToo() = runTest {
        val executor = executor()
        breakCheckpoints()
        executor.turn {}
        runner.onAboutToAsk = { File(root, "src/Later.kt").writeText("val later = 1\n") }
        executor.turn {
            code.writeText("fun main() = println()\n")
            val started = async { executor.startGame() }
            val first = executor.runApprovals.requests.first { it.isNotEmpty() }.single()
            assertEquals(1, first.changedCount)
            executor.runApprovals.answer(first.id, isAllowed = true)
            val second = executor.requestAfter(first)
            assertEquals(1 to listOf("src/Later.kt"), second.changedCount to second.changedMeanwhile)
            executor.runApprovals.answer(second.id, isAllowed = false)
            assertEquals(CommandOutcome.Rejected(Rejection(CommandProblem.RUN_DECLINED)), started.await())
        }
        assertEquals(0, starts())
    }

    @Test
    fun aRunAllowedWithoutRoomForACheckpointIsAskedAboutOnceWhileNothingChanges() = runTest {
        val executor = executor()
        executor.turn {}
        breakCheckpoints()
        executor.turn {
            code.writeText("fun main() = println()\n")
            val started = async { executor.startGame() }
            executor.runApprovals.answer(executor.runApprovals.requests.first { it.isNotEmpty() }.single().id, isAllowed = true)
            assertTrue(started.await() is CommandOutcome.Success)
            assertEquals(UnapprovedChanges.NONE, executor.runApprovals.unapprovedChanges())
            code.writeText("fun main() = println(1)\n")
            assertEquals(UnapprovedChanges.FOUND, executor.runApprovals.unapprovedChanges())
        }
        assertEquals(1, starts())
    }

    @Test
    fun aProjectThatCanNotBeListedIsAskedAboutAgainOnceItCan() = runTest {
        val executor = executor()
        executor.turn {
            try {
                root.setReadable(false)
                assumeTrue(root.listFiles() == null)
                val started = async { executor.startGame() }
                val first = executor.runApprovals.requests.first { it.isNotEmpty() }.single()
                assertNull(first.changedCount)
                executor.runApprovals.answer(first.id, isAllowed = true)
                assertTrue(started.await() is CommandOutcome.Success)
                assertEquals(UnapprovedChanges.NONE, executor.runApprovals.unapprovedChanges())
            } finally {
                root.setReadable(true)
            }
        }
        assertEquals(UnapprovedChanges.UNKNOWN, executor.runApprovals.unapprovedChanges(), "nobody saw the files the user allowed")
        assertTrue(executor.runApprovals.needsApproval.value)
        try {
            root.setReadable(false)
            executor.runApprovals.approveCurrent()
        } finally {
            root.setReadable(true)
        }
        assertTrue(executor.runApprovals.needsApproval.value, "nor those of the user's own run")
        executor.runApprovals.approveCurrent()
        assertEquals(UnapprovedChanges.NONE, executor.runApprovals.unapprovedChanges())
        assertFalse(executor.runApprovals.needsApproval.value)
    }

    @Test
    fun aTurnThatChangesNothingLeavesAFolderThatCanNotBeListedAllowed() = runTest {
        val executor = executor()
        val locked = File(root, "src/locked").apply { mkdirs() }
        try {
            locked.setReadable(false)
            assumeTrue(locked.listFiles() == null)
            executor.turn {}
            assertTrue(executor.runApprovals.needsApproval.value)
            executor.runApprovals.approveCurrent()
            executor.turn { assertTrue(executor.startGame(origin = null) is CommandOutcome.Success, "an outside client runs what the user allowed") }
            assertFalse(executor.runApprovals.needsApproval.value)
            executor.turn { executor.noteEdit("src/locked/Game.kt") }
            assertTrue(executor.runApprovals.needsApproval.value)
        } finally {
            locked.setReadable(true)
        }
    }

    @Test
    fun whatAnUndoneTurnMayHaveLeftInAFolderThatCanNotBeListedIsAskedAbout() = runTest {
        val executor = executor()
        val locked = File(root, "src/locked").apply { mkdirs() }
        try {
            locked.setReadable(false)
            assumeTrue(locked.listFiles() == null)
            executor.turn {}
            executor.runApprovals.approveCurrent()
            val revision = executor.turnToUndo { executor.setWidth(30, assistant) }
            executor.turns.undo(assistant.conversationId, revision)
            assertEquals(UnapprovedChanges.UNKNOWN, executor.runApprovals.unapprovedChanges())
        } finally {
            locked.setReadable(true)
        }
    }

    @Test
    fun whatATaskThatWentSilentChangesIsFoundByTheNextRun() = runTest {
        val executor = executor()
        executor.turn {}
        assertFalse(executor.runApprovals.mustCompare)
        executor.noteLateWork("call", isOver = false)
        executor.turn {}
        assertFalse(executor.runApprovals.needsApproval.value)
        assertEquals(UnapprovedChanges.NONE, executor.runApprovals.unapprovedChanges())
        assertTrue(executor.runApprovals.mustCompare, "it may still run")
        code.writeText("fun main() = println()\n")
        assertEquals(CommandOutcome.Rejected(Rejection(CommandProblem.RUN_WAITS_FOR_USER)), executor.startGame(origin = null))
        val started = async { executor.startGame() }
        assertTrue(executor.runApprovals.requests.first { it.isNotEmpty() }.single().isAnyTaskSilent, "the question says why the user's own changes count")
        started.cancelAndJoin()
        assertEquals(UnapprovedChanges.FOUND, executor.runApprovals.unapprovedChanges())
        assertTrue(executor.runApprovals.needsApproval.value, "what was found waits for the user")
        executor.runApprovals.approveCurrent()
        assertFalse(executor.runApprovals.needsApproval.value)
        code.writeText("fun main() = print(1)\n")
        assertTrue(executor.runApprovals.mustCompare, "it may go on writing, however often it was allowed")
        assertEquals(UnapprovedChanges.FOUND, executor.runApprovals.unapprovedChanges())
        executor.runApprovals.approveCurrent()
        executor.noteLateWork("call", isOver = true)
        executor.runApprovals.needsApproval.first { !it }
        assertFalse(executor.runApprovals.mustCompare, "it ended")
    }

    @Test
    fun aTaskThatWentSilentLeavesNothingToApproveWithItsConversationUnlessItChangedAnything() = runTest {
        val executor = executor()
        executor.turn {}
        executor.noteLateWork("call", isOver = false)
        executor.turn {}
        executor.turns.forget(assistant.conversationId)
        assertFalse(executor.runApprovals.mustCompare && !executor.runApprovals.needsApproval.value, "it is compared, or waits for the user until it is")
        executor.runApprovals.needsApproval.first { !it }
        assertFalse(executor.runApprovals.mustCompare)
    }

    @Test
    fun aProjectBuiltAgainAfterTheAnswerIsComparedAgain() = runTest {
        val executor = executor()
        executor.turn {
            val permission = executor.runApprovals.permissionOf(StartGame, assistant)
            assertTrue(permission.isGiven())
            code.writeText("fun main() = println()\n")
            assertFalse(permission.isGiven())
            val asked = async { permission.ask() }
            executor.runApprovals.answer(executor.runApprovals.requests.first { it.isNotEmpty() }.single().id, isAllowed = true)
            assertTrue(asked.await())
            assertTrue(permission.isGiven())
            editByHand(code)
            assertFalse(permission.isGiven(), "it changed while it was built once more")
        }
    }
}
