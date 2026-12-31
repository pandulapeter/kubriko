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

import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.store.BlockTypeStore
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.actorTypes.CreateActorType
import com.pandulapeter.kubrikoCreator.commands.actorTypes.DeleteActorType
import com.pandulapeter.kubrikoCreator.commands.folders.CreateFolder
import com.pandulapeter.kubrikoCreator.commands.folders.FolderGroup
import com.pandulapeter.kubrikoCreator.commands.folders.MoveToFolder
import com.pandulapeter.kubrikoCreator.commands.git.Commit
import com.pandulapeter.kubrikoCreator.commands.git.DiscardChanges
import com.pandulapeter.kubrikoCreator.commands.project.SetDescription
import com.pandulapeter.kubrikoCreator.commands.scenes.CreateScene
import com.pandulapeter.kubrikoCreator.commands.scenes.DeleteScene
import com.pandulapeter.kubrikoCreator.commands.screenplay.CreateDocument
import com.pandulapeter.kubrikoCreator.commands.screenplay.CreatePage
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import com.pandulapeter.kubrikoCreator.gradle.GradleBuildEvent
import com.pandulapeter.kubrikoCreator.gradle.ProjectBuild
import com.pandulapeter.kubrikoCreator.project.CreatorProject
import com.pandulapeter.kubrikoCreator.project.OwnWrites
import com.pandulapeter.kubrikoCreator.project.ProjectWatcher
import com.pandulapeter.kubrikoCreator.project.ResourceGroup
import com.pandulapeter.kubrikoCreator.testing.testDirectory
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assume.assumeTrue
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class, EditorMutation::class)
class ProjectOrderTest {
    private val root = testDirectory()
    private lateinit var store: BlockTypeStore

    private fun write(path: String, text: String) = File(root, path).apply { parentFile.mkdirs() }.writeText(text)

    private fun git(vararg arguments: String) = ProjectOrderRandomTest.gitIn(root, *arguments)

    private fun TestScope.advance(milliseconds: Long) {
        advanceTimeBy(milliseconds)
        runCurrent()
    }

    private fun prepare() {
        ProjectOrderRandomTest.assumeGitIsInstalled()
        write(BlockTypeStore.SETTINGS_FILE, """{"packageName":"com.example.game","sourceDirectory":"src/commonMain/kotlin","templateVersion":0,"formatVersion":1}""")
        write("build.gradle.kts", "")
        write(".kubriko/actors/Coin.json", """{"name":"Coin"}""")
        write(".kubriko/actors/Wall.json", """{"name":"Wall"}""")
        write(SCENE, "[]")
        checkNotNull(BlockTypeStore.open(root)).regenerateAll()
        git("init", "--quiet", "--initial-branch=main")
        listOf("user.name" to "Test", "user.email" to "test@example.com", "commit.gpgsign" to "false", "core.hooksPath" to "/dev/null").forEach { (key, value) -> git("config", key, value) }
        git("add", "-A")
        git("commit", "--quiet", "-m", "Start.")
        git("branch", "feature")
    }

    private fun TestScope.open(
        watcherDispatcher: CoroutineDispatcher = UnconfinedTestDispatcher(testScheduler),
        onBuild: () -> Unit = {},
    ): WorkspaceController {
        val ownWrites = OwnWrites()
        store = checkNotNull(BlockTypeStore.open(root, ownWrites))
        val before = ProjectWatcher.snapshot(root, store.generatedPath, ownWrites.generation)
        val scope = CoroutineScope(backgroundScope.coroutineContext + UnconfinedTestDispatcher(testScheduler))
        return workspaceController(
            project = CreatorProject(rootDirectory = root, name = "game"),
            parentScope = scope,
            ioDispatcher = UnconfinedTestDispatcher(testScheduler),
            build = object : ProjectBuild {
                override suspend fun run(taskPath: String, arguments: List<String>, onEvent: (GradleBuildEvent) -> Unit): Boolean {
                    onBuild()
                    return false
                }

                override fun close() = Unit
            },
            findEntryPoints = { desktopEntryPoints(":", root = root) },
            ownWrites = ownWrites,
            startWatching = { onChange, onRootPresence -> ProjectWatcher(root, store.generatedPath, scope, watcherDispatcher, ownWrites = ownWrites, since = before).start(onRootPresence, onChange) },
            blockTypeRepository = store,
            generatedPath = store.generatedPath,
            writeDelayInMilliseconds = 100,
        )
    }

    private val WorkspaceController.typeNames get() = blockTypes!!.types.value.map { it.name }

    @Test
    fun aTypeDeletedOnABranchStaysDeletedAfterLookingAtAnotherBranch() = runTest {
        prepare()
        val controller = open()
        advance(2_000)
        controller.commands.dispatch(Invocation(DeleteActorType, DeleteActorType.Input("Coin")))
        advance(500)
        controller.commands.dispatch(Invocation(Commit, Commit.Input("No coins.")))
        advance(2_000)
        assertEquals("", git("status", "--porcelain"))
        git("checkout", "--quiet", "feature")
        advance(3_000)
        assertEquals(listOf("Coin", "Wall"), controller.typeNames)
        git("checkout", "--quiet", "main")
        advance(10_000)
        controller.commands.dispatch(Invocation(SetDescription, SetDescription.Input(type = "Wall", description = "Stops the player.")))
        advance(3_000)
        val changes = git("status", "--porcelain")
        assertFalse(File(root, "$GENERATED/Coin.kt").exists(), "The code of a type that is deleted came back. Shown: ${controller.typeNames}, git status:\n$changes")
        assertEquals(listOf("Wall"), controller.typeNames)
        assertTrue(store.isGeneratedCodeAsLeft(), "Every build would generate the code again.")
    }

    /**
     * The build starts from what was shown when it was asked for, and nothing asked for since is lost, even if git puts the files
     * back before it is written.
     */
    @Test
    fun whatIsChangedWhileABuildWaitsForTheWritesIsMadeOnceItStarts() = runTest {
        prepare()
        var builtFrom = emptySet<String>()
        val controller = open(onBuild = { builtFrom = File(root, ".kubriko/actors").walk().filter { it.isFile }.map { it.name }.toSet() })
        advance(3_000)
        controller.commands.dispatch(Invocation(CreateActorType, ActorTypeDefinition(name = "Ghost")))
        controller.playing.play()
        controller.commands.dispatch(Invocation(DeleteActorType, DeleteActorType.Input("Ghost")))
        controller.commands.dispatch(Invocation(CreateFolder, CreateFolder.Input(FolderGroup.ACTOR_TYPES, "foes")))
        controller.commands.dispatch(Invocation(MoveToFolder, MoveToFolder.Input("Coin", "foes")))
        while (builtFrom.isEmpty()) advance(10)
        assertEquals(setOf("Coin.json", "Ghost.json", "Wall.json"), builtFrom)
        git("reset", "--quiet", "--hard")
        advance(10_000)
        assertEquals(listOf("Coin", "Wall"), controller.typeNames)
        assertEquals(setOf("foes/Coin.json", "Wall.json"), File(root, ".kubriko/actors").walk().filter { it.isFile }.map { it.relativeTo(File(root, ".kubriko/actors")).invariantSeparatorsPath }.toSet())
    }

    @Test
    fun aSceneDeletedInCreatorThatComesBackOutsideAndIsDeletedThereIsGone() = runTest {
        prepare()
        val controller = open()
        advance(2_000)
        controller.commands.dispatch(Invocation(DeleteScene, DeleteScene.Input("a")))
        advance(2_000)
        write(SCENE, "[]")
        advance(2_000)
        assertEquals(listOf("a"), controller.scenes.names())
        File(root, SCENE).delete()
        advance(10_000)
        assertEquals(emptyList(), controller.scenes.names())
    }

    /**
     * As `git clean` or `git stash -u` in a terminal does right after.
     */
    @Test
    fun whatIsCreatedAndRemovedOutsideBeforeTheWatcherLooksIsGone() = runTest {
        prepare()
        val controller = open()
        advance(2_500)
        controller.commands.dispatch(Invocation(CreateActorType, ActorTypeDefinition("Ghost")))
        controller.commands.dispatch(Invocation(CreateScene, CreateScene.Input("b")))
        controller.commands.dispatch(Invocation(CreatePage, CreatePage.Input("hero", "# The hero\n")))
        controller.commands.dispatch(Invocation(CreateDocument, CreateDocument.Input("docs/guide.md", "# The guide\n")))
        advance(150)
        assertEquals(listOf("Coin", "Ghost", "Wall"), controller.typeNames)
        assertEquals(listOf("a", "b"), controller.scenes.names())
        assertEquals(listOf("hero"), controller.commands.context.screenplay.names())
        assertEquals(listOf("docs/guide.md"), controller.commands.context.documents.paths())
        git("clean", "--quiet", "-fd")
        advance(10_000)
        assertEquals(listOf("Coin", "Wall"), controller.typeNames)
        assertEquals(listOf("a"), controller.scenes.names())
        assertEquals(emptyList(), controller.commands.context.screenplay.names())
        assertEquals(emptyList(), controller.commands.context.documents.paths())
        assertEquals("", git("status", "--porcelain", "--", ".kubriko/actors", "src"))
    }

    @Test
    fun aSceneCreatedAndDiscardedBeforeTheWatcherLooksIsGone() = runTest {
        prepare()
        val controller = open()
        advance(2_500)
        controller.commands.dispatch(Invocation(CreateScene, CreateScene.Input("b")))
        advance(100)
        controller.commands.dispatch(Invocation(DiscardChanges, DiscardChanges.Input(listOf(SCENE.replace("a.json", "b.json")))))
        assertFalse(File(root, SCENE.replace("a.json", "b.json")).exists())
        advance(10_000)
        assertEquals(listOf("a"), controller.scenes.names())
        assertEquals(listOf("a.json"), controller.resources.value[ResourceGroup.SCENES].orEmpty().map { it.file.name })
    }

    /**
     * While both are there, neither is shown, since a Mac and Windows have one file for the two names.
     */
    @Test
    fun aTypeDiscardedBesideOneOfItsNameInOtherCapitalsAndDeletedOutsideBeforeTheWatcherLooksHidesNothing() = runTest {
        prepare()
        assumeTrue("The disk ignores case.", !File(root, ".kubriko/actors/COIN.json").exists())
        val controller = open()
        advance(2_500)
        File(root, ".kubriko/actors/Coin.json").delete()
        write(".kubriko/actors/COIN.json", """{"name":"COIN"}""")
        advance(3_000)
        assertEquals(listOf("COIN", "Wall"), controller.typeNames)
        controller.commands.dispatch(Invocation(DiscardChanges, DiscardChanges.Input(listOf(".kubriko/actors/Coin.json"))))
        assertEquals(listOf("Wall"), controller.typeNames)
        assertTrue(File(root, ".kubriko/actors/Coin.json").delete())
        advance(3_000)
        assertEquals(listOf("COIN", "Wall"), controller.typeNames)
    }

    @Test
    fun generatedFilesPutBackOutsideAreGeneratedAgainBeforeABuildButNotThoseChangedByHand() = runTest {
        prepare()
        val registry = File(root, "$GENERATED/GeneratedActorTypes.kt")
        val coin = File(root, "$GENERATED/Coin.kt")
        val wall = File(root, "$GENERATED/Wall.kt")
        val built = ArrayList<String>()
        val controller = open(onBuild = { built += "Coin is ${if (coin.exists() || "Coin" in registry.readText()) "back" else "gone"}, Wall is ${wall.readLines().last()}" })
        advance(2_000)
        controller.commands.dispatch(Invocation(DeleteActorType, DeleteActorType.Input("Coin")))
        advance(2_000)
        git("checkout", "--quiet", "HEAD", "--", GENERATED)
        assertTrue(coin.exists() && "Coin" in registry.readText())
        wall.appendText("// changed by hand\n")
        advance(5_000)
        controller.playing.play()
        advance(2_000)
        assertEquals(listOf("Coin is gone, Wall is // changed by hand"), built)
    }

    @Test
    fun aTypeWrittenOutsideWhileTheProjectOpensIsShown() = runTest {
        prepare()
        val controller = open(watcherDispatcher = StandardTestDispatcher(testScheduler))
        assertEquals(listOf("Coin", "Wall"), controller.typeNames)
        write(".kubriko/actors/Door.json", """{"name":"Door"}""")
        advance(10_000)
        assertEquals(listOf("Coin", "Door", "Wall"), controller.typeNames)
    }

    private companion object {
        const val SCENE = "src/commonMain/composeResources/files/scenes/a.json"
        const val GENERATED = "src/commonMain/kotlin/com/example/game/generated"
    }
}
