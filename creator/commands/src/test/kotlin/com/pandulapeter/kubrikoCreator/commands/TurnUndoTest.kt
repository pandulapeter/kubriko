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
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.DefinitionPaths
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.SceneValue
import com.pandulapeter.kubrikoCreator.actors.store.BlockTypeRepository
import com.pandulapeter.kubrikoCreator.actors.store.BlockTypeStore
import com.pandulapeter.kubrikoCreator.actors.store.BlockTypes
import com.pandulapeter.kubrikoCreator.commands.actorTypes.DeleteActorType
import com.pandulapeter.kubrikoCreator.commands.actorTypes.RenameActorType
import com.pandulapeter.kubrikoCreator.commands.actorTypes.SetAppearance
import com.pandulapeter.kubrikoCreator.commands.code.RenameFile
import com.pandulapeter.kubrikoCreator.commands.customEvents.CreateCustomEvent
import com.pandulapeter.kubrikoCreator.commands.scenes.MoveActor
import com.pandulapeter.kubrikoCreator.commands.screenplay.CreatePage
import com.pandulapeter.kubrikoCreator.context.ChangesSummary
import com.pandulapeter.kubrikoCreator.context.notation
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import com.pandulapeter.kubrikoCreator.project.KubrikoBuildFiles
import com.pandulapeter.kubrikoCreator.project.OwnWrites
import com.pandulapeter.kubrikoCreator.scenes.SceneActorEntry
import com.pandulapeter.kubrikoCreator.scenes.SceneDocument
import com.pandulapeter.kubrikoCreator.screenplay.PageNaming
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.io.File
import java.io.IOException
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Undoing an assistant's turn through the files it changed, in a project on disk.
 */
class TurnUndoTest {
    private val root = createTempDirectory().toFile()
    private val ball get() = File(root, ".kubriko/actors/Ball.json")
    private val assistant = AiStepOrigin(conversationId = "conversation")

    @AfterTest
    fun tearDown() {
        root.deleteRecursively()
    }

    private var isAwaitingWritesFailing = false
    private var isReloadingFailing = false
    private var isSavingFailing = false
    private var heldWrites: CompletableDeferred<Unit>? = null

    private suspend fun TestScope.executor(rescan: suspend () -> Unit = {}): CommandExecutor {
        File(root, ".kubriko").mkdirs()
        File(root, ".kubriko/project.json").writeText("""{ "packageName": "io.game" }""")
        val ownWrites = OwnWrites()
        val store = BlockTypeStore.open(root, ownWrites)!!
        listOf("Ball", "Bat").forEach { store.save(ActorTypeDefinition(name = it), isReplacing = false) }
        val repository = object : BlockTypeRepository by store {
            override fun save(definition: BlockTypeDefinition, isReplacing: Boolean) {
                if (isSavingFailing) throw IOException("The file is locked.")
                store.save(definition, isReplacing)
            }
        }
        val controller = blockTypesController(repository = repository)
        val types = object : BlockTypes by controller {
            override suspend fun awaitWrites(): Boolean {
                if (isAwaitingWritesFailing) throw IOException("The disk is gone.")
                heldWrites?.await()
                return controller.awaitWrites()
            }

            override suspend fun reload(isPartOfChange: Boolean): Boolean {
                if (isReloadingFailing) throw IOException("The disk is gone.")
                return controller.reload(isPartOfChange)
            }
        }
        return CommandExecutor(commandContext(blockTypes = types, rootDirectory = root, rescan = rescan, ownWrites = ownWrites), testScope()).also { it.context.blockTypes!!.awaitWrites() }
    }

    private suspend fun CommandExecutor.setWidth(type: String, width: Int, origin: AiStepOrigin?) = call(SetAppearance.name, buildJsonObject { put("actorType", type); put("width", width) }, origin)

    private fun CommandExecutor.widthOf(type: String) = context.blockTypes!!.actorType(type)?.width

    @OptIn(EditorMutation::class)
    private fun CommandContext.placeInMain(type: String) {
        scenes.write("main", SceneDocument.format(listOf(SceneActorEntry(type, """{"body":{"position":{"x":1.0,"y":2.0}}}""", type.lowercase()))))
        scenes.takeChanges()
    }

    private fun CommandContext.typesInMain() = scenes.read("main")?.let(SceneDocument::parse)?.map { it.typeId }

    @Test
    fun theFilesAreAsBeforeTheTurnHoweverTheAgentChangedThem() = runTest {
        val executor = executor()
        executor.setWidth("Ball", 10, origin = null)
        val revision = executor.changeLog.revision
        executor.turns.begin("conversation", revision)
        executor.setWidth("Ball", 20, assistant)
        ball.writeText(ball.readText().replace("20.0", "30.0"))
        File(root, "Notes.kt").writeText("new")
        executor.turns.end("conversation", revision)
        assertEquals(listOf("set_appearance at Ball", "edit_files at Notes.kt"), executor.changeLog.since(revision).map { "${it.commandName} at ${it.target?.notation()}" })
        assertEquals(0, executor.turns.undo("conversation", revision)?.leftFileCount)
        assertEquals(10f, executor.widthOf("Ball"))
        assertFalse(File(root, "Notes.kt").exists())
        assertEquals(1, executor.history.value.undoable.size)
    }

    @Test
    fun anEndedTurnKeepsOnlyTheFilesItChanged() = runTest {
        val executor = executor()
        val other = File(root, "Other.kt").apply { writeText("held by nothing but a checkpoint of all files") }
        val revision = executor.changeLog.revision
        executor.turns.begin("conversation", revision)
        executor.setWidth("Ball", 20, assistant)
        File(root, "Notes.kt").writeText("new")
        executor.turns.end("conversation", revision)
        other.writeText("changed since")
        // The first take after a content was let go sees that no file holds it any more, and the second deletes it.
        repeat(2) { executor.context.checkpoints.release(executor.context.checkpoints.take()) }
        val kept = File(root, ".kubriko/local").walkTopDown().filter { it.isFile }.map { it.readText() }.toList()
        assertFalse("held by nothing but a checkpoint of all files" in kept)
        assertEquals(0, executor.turns.undo("conversation", revision)?.leftFileCount)
        assertNull(executor.widthOf("Ball"))
        assertFalse(File(root, "Notes.kt").exists())
        assertEquals("changed since", other.readText())
    }

    @Test
    fun aTurnIsUndoneOnceThoughUndoIsAskedForAgainMeanwhile() = runTest {
        val executor = executor()
        val revision = executor.changeLog.revision
        executor.turns.begin("conversation", revision)
        executor.setWidth("Ball", 20, assistant)
        executor.turns.end("conversation", revision)
        val undos = List(2) { async { executor.turns.undo("conversation", revision)?.leftFileCount } }.awaitAll()
        assertEquals(listOf(0, null), undos)
        assertEquals(1, executor.changeLog.since(revision).count { it.step == ChangeRecord.Step.UNDO })
        assertNull(executor.turns.undo("missing", revision))
    }

    @Test
    fun aKeptTurnAndTheTurnsOfAnEndedConversationAreForgotten() = runTest {
        val executor = executor()
        val revision = executor.changeLog.revision
        executor.turns.begin("conversation", revision)
        executor.setWidth("Ball", 20, assistant)
        executor.turns.end("conversation", revision)
        executor.turns.keep("conversation", revision)
        executor.turns.undo("conversation", revision)
        assertEquals(20f, executor.widthOf("Ball"))
        val nextRevision = executor.changeLog.revision
        executor.turns.begin("other", nextRevision)
        executor.setWidth("Bat", 30, AiStepOrigin(conversationId = "other"))
        executor.turns.end("other", nextRevision)
        executor.turns.forget("other")
        executor.turns.undo("other", nextRevision)
        assertEquals(30f, executor.widthOf("Bat"))
    }

    @Test
    fun aTurnBeginsWithoutCheckingWhenNothingChangedSinceTheLastCheck() = runTest {
        var checks = 0
        val executor = executor(rescan = { checks += 1 })
        File(root, ".kubriko/actors/Old.json").writeText("{")
        suspend fun turn(change: () -> Unit = {}): List<String> {
            val revision = executor.changeLog.revision
            executor.turns.begin("conversation", revision)
            change()
            return executor.turns.newMistakes("conversation", revision).also { executor.turns.end("conversation", revision) }
        }
        assertEquals(emptyList(), turn())
        assertEquals(2, checks)
        assertEquals(emptyList(), turn())
        assertEquals(3, checks)
        File(root, "Notes.kt").writeText("new")
        assertEquals(emptyList(), turn { File(root, "More.kt").writeText("more") })
        assertEquals(5, checks)
    }

    @Test
    fun aTurnEndingRightAfterItsMistakesWereCheckedWalksTheProjectOnce() = runTest {
        val executor = executor()
        val revision = executor.changeLog.revision
        executor.turns.begin("conversation", revision)
        File(root, "Notes.kt").writeText("new")
        assertEquals(emptyList(), executor.turns.newMistakes("conversation", revision))
        File(root, "Late.kt").writeText("after the check")
        executor.turns.end("conversation", revision)
        assertEquals(listOf("Notes.kt"), executor.changeLog.since(revision).map { it.target?.notation() })
        val next = executor.changeLog.revision
        executor.turns.begin("conversation", next)
        assertEquals(emptyList(), executor.turns.newMistakes("conversation", next))
        executor.setWidth("Bat", 30, origin = null)
        File(root, "Later.kt").writeText("after the user's change")
        executor.turns.end("conversation", next)
        assertEquals(listOf("Later.kt"), executor.changeLog.since(next).filter { it.origin != null }.map { it.target?.notation() })
    }

    @Test
    fun onlyTheNewestTurnsOfAConversationStayUndoable() = runTest {
        val executor = executor()
        fun notes(index: Int) = File(root, "Notes$index.kt")
        val forgotten = mutableListOf<Int>()
        val revisions = List(AssistantTurns.UNDOABLE_TURNS + 2) { index ->
            executor.changeLog.revision.also { revision ->
                executor.turns.begin("conversation", revision)
                notes(index).writeText("new")
                forgotten += executor.turns.end("conversation", revision)
            }
        }
        val otherRevision = executor.changeLog.revision
        executor.turns.begin("other", otherRevision)
        File(root, "Other.kt").writeText("other")
        assertEquals(emptyList(), executor.turns.end("other", otherRevision))
        assertEquals(revisions.take(2), forgotten)
        assertNull(executor.turns.undo("conversation", revisions[1]))
        assertEquals(0, executor.turns.undo("conversation", revisions[2])?.leftFileCount)
        assertFalse(notes(2).exists())
        assertTrue(notes(1).exists())
    }

    private fun storedContents() = File(root, ".kubriko/local/checkpoints").walk().filter { it.isFile && it.name != ".gitignore" }.map { it.readText() }.toSet()

    @Test
    fun keepingATurnReleasesItsCheckpoints() = runTest {
        val executor = executor()
        val notes = File(root, "Notes.kt").apply { writeText("before the turn") }
        val revision = executor.changeLog.revision
        executor.turns.begin("conversation", revision)
        notes.writeText("the turn's")
        assertEquals(emptyList(), executor.turns.newMistakes("conversation", revision))
        executor.turns.end("conversation", revision)
        executor.turns.keep("conversation", revision)
        notes.writeText("the user's")
        // The first take still knows the file as the turn left it, without reading it again.
        repeat(2) { executor.context.checkpoints.take() }
        assertTrue("the user's" in storedContents())
        assertFalse("before the turn" in storedContents())
        assertFalse("the turn's" in storedContents())
    }

    @Test
    fun aConversationEndingWhileItsTurnIsCheckedLeavesNoCheckpoints() = runTest {
        var check: CompletableDeferred<Unit>? = CompletableDeferred()
        val executor = executor(rescan = { check?.await() })
        val notes = File(root, "Notes.kt").apply { writeText("before the turn") }
        val revision = executor.changeLog.revision
        val beginning = launch { executor.turns.begin("conversation", revision) }
        runCurrent()
        beginning.cancelAndJoin()
        executor.turns.forget("conversation")
        notes.writeText("between the turns")
        check = null
        executor.turns.begin("conversation", revision)
        notes.writeText("the turn's")
        check = CompletableDeferred()
        val checking = launch { executor.turns.newMistakes("conversation", revision) }
        runCurrent()
        checking.cancelAndJoin()
        executor.turns.forget("conversation")
        notes.writeText("the user's")
        repeat(2) { executor.context.checkpoints.take() }
        assertTrue("the user's" in storedContents())
        assertEquals(emptySet(), storedContents().intersect(setOf("before the turn", "between the turns", "the turn's")))
    }

    @Test
    fun aTurnForgottenWhileItIsUndoneStaysForgottenAndLeavesNoCheckpoints() = runTest {
        val executor = executor()
        val notes = File(root, "Notes.kt").apply { writeText("before the turn") }
        val more = File(root, "More.kt").apply { writeText("more before the turn") }
        val revision = executor.changeLog.revision
        executor.turns.begin("conversation", revision)
        notes.writeText("the turn's")
        more.writeText("more of the turn's")
        executor.turns.end("conversation", revision)
        more.writeText("the user's")
        val writes = CompletableDeferred<Unit>().also { heldWrites = it }
        val undoing = async { executor.turns.undo("conversation", revision) }
        runCurrent()
        executor.turns.forget("conversation")
        heldWrites = null
        writes.complete(Unit)
        assertEquals(UndoneTurn(leftFileCount = 1, isRestUndoable = true), undoing.await())
        assertEquals("before the turn", notes.readText())
        more.writeText("more of the turn's")
        assertNull(executor.turns.undo("conversation", revision))
        listOf(notes, more).forEach { it.writeText("the user's") }
        repeat(2) { executor.context.checkpoints.take() }
        assertTrue("the user's" in storedContents())
        assertEquals(emptySet(), storedContents().intersect(setOf("before the turn", "the turn's", "more before the turn", "more of the turn's")))
    }

    @Test
    fun aFailedUndoKeepsItsCheckpoints() = runTest {
        val executor = executor()
        val notes = File(root, "Notes.kt").apply { writeText("before the turn") }
        val revision = executor.changeLog.revision
        executor.turns.begin("conversation", revision)
        notes.writeText("the turn's")
        executor.turns.end("conversation", revision)
        isAwaitingWritesFailing = true
        assertFailsWith<IOException> { executor.turns.undo("conversation", revision) }
        isAwaitingWritesFailing = false
        executor.context.checkpoints.take()
        assertEquals(0, executor.turns.undo("conversation", revision)?.leftFileCount)
        assertEquals("before the turn", notes.readText())
    }

    @Test
    fun aTurnWhoseEndFailsRunsNoMoreAndLeavesWhatItChangedToApprove() = runTest {
        val executor = executor()
        val revision = executor.changeLog.revision
        executor.turns.begin("conversation", revision)
        File(root, "Notes.kt").writeText("the turn's")
        isAwaitingWritesFailing = true
        assertFailsWith<IOException> { executor.turns.end("conversation", revision) }
        isAwaitingWritesFailing = false
        assertTrue(executor.runApprovals.needsApproval.value)
        assertNull(executor.turns.undo("conversation", revision))
        executor.runApprovals.approveCurrent()
        assertFalse(executor.runApprovals.needsApproval.value)
    }

    @Test
    fun keepingTheTurnAfterTheLastCheckStillLetsTheNextTurnBeUndone() = runTest {
        val executor = executor()
        val notes = File(root, "Notes.kt")
        suspend fun turn(text: String): Int = executor.changeLog.revision.also { revision ->
            executor.turns.begin("conversation", revision)
            notes.writeText(text)
            assertEquals(emptyList(), executor.turns.newMistakes("conversation", revision))
            executor.turns.end("conversation", revision)
        }
        executor.turns.keep("conversation", turn("first"))
        val second = turn("second")
        executor.context.checkpoints.take()
        assertEquals(0, executor.turns.undo("conversation", second)?.leftFileCount)
        assertEquals("first", notes.readText())
    }

    @Test
    fun whatAnAgentPromptedAgainChangesIsTheTurnsToo() = runTest {
        val executor = executor()
        val revision = executor.changeLog.revision
        executor.turns.begin("conversation", revision)
        val theme = File(root, "Theme.kt").apply { writeText("first") }
        assertEquals(emptyList(), executor.turns.newMistakes("conversation", revision, goesOn = true))
        val menu = File(root, "Menu.kt").apply { writeText("second") }
        theme.writeText("corrected")
        executor.turns.end("conversation", revision)
        executor.turns.undo("conversation", revision)
        assertEquals(listOf(false, false), listOf(theme.exists(), menu.exists()))
    }

    @Test
    fun onlyMistakesTheTurnMadeAreItsOwn() = runTest {
        val executor = executor()
        File(root, ".kubriko/actors/Old.json").writeText("{")
        val revision = executor.changeLog.revision
        executor.turns.begin("conversation", revision)
        assertEquals(emptyList(), executor.turns.newMistakes("conversation", revision))
        ball.writeText(ball.readText().replace("\"Ball\"", "\"Bull\""))
        assertEquals(listOf(".kubriko/actors/Ball.json: holds \"Bull\", which has to be the file's name."), executor.turns.newMistakes("conversation", revision))
    }

    @Test
    fun aMistakeThatOnlyMovedIsNotTheTurns() = runTest {
        val executor = executor()
        val event = EventDefinition(EventType.ADDED_TO_SCENE, blocks = listOf(BlockDefinition.GoToScene(SceneValue.Fixed("nowhere"))))
        fun write(vararg events: EventDefinition) = BlockTypeStore.open(root)!!.save(ActorTypeDefinition(name = "Ball", events = events.toList()), isReplacing = true)
        write(event)
        val revision = executor.changeLog.revision
        executor.turns.begin("conversation", revision)
        write(EventDefinition(EventType.EDGE_TOUCHED), event)
        assertEquals(emptyList(), executor.turns.newMistakes("conversation", revision))
        write(event, event.copy(type = EventType.EDGE_TOUCHED))
        assertEquals(1, executor.turns.newMistakes("conversation", revision).count { it.startsWith(".kubriko/") })
    }

    @Test
    fun aMistakeIsTheTurnsThoughItFixedTheSameOneInAnotherFile() = runTest {
        val executor = executor()
        val event = EventDefinition(EventType.ADDED_TO_SCENE, blocks = listOf(BlockDefinition.GoToScene(SceneValue.Fixed("nowhere"))))
        fun write(type: String, vararg events: EventDefinition) = BlockTypeStore.open(root)!!.save(ActorTypeDefinition(name = type, events = events.toList()), isReplacing = true)
        write("Ball", event)
        val revision = executor.changeLog.revision
        executor.turns.begin("conversation", revision)
        write("Ball")
        write("Bat", event)
        val mistakes = executor.turns.newMistakes("conversation", revision)
        assertContains(mistakes.single { it.startsWith(".kubriko/") }, ".kubriko/actors/Bat.json")
        assertContains(mistakes.last(), "rename and delete tools")
    }

    @Test
    fun onlyThePagesTheTurnChangedAreHeldToTheWritingRules() = runTest {
        val executor = executor()
        fun page(name: String) = File(root, PageNaming.pathOf(name)).apply { parentFile.mkdirs() }
        val history = "# Page\n\nThe door used to be red.\n"
        listOf("kept", "edited", "old/moved").forEach { page(it).writeText(history) }
        val revision = executor.changeLog.revision
        executor.turns.begin("conversation", revision)
        page("edited").writeText(history + "It opens.\n")
        page("new/moved").also { page("old/moved").renameTo(it) }
        executor.execute(Invocation(CreatePage, CreatePage.Input("users", history)))
        assertEquals(emptyList(), executor.turns.newMistakes("conversation", revision))
        page("created").writeText("# New\n\nThe gate used to be open.\n")
        assertContains(executor.turns.newMistakes("conversation", revision).single(), "screenplay/created.md line 3")
    }

    @Test
    fun aPageWasAsUndoingTheTurnBringsItBack() = runTest {
        val executor = executor()
        fun page(name: String) = File(root, PageNaming.pathOf(name)).apply { parentFile.mkdirs() }
        listOf("edited", "kept", "touched", "moved", "old/rewritten").forEach { page(it).writeText("before $it") }
        val revision = executor.changeLog.revision
        executor.turns.begin("conversation", revision)
        page("edited").writeText("after")
        page("touched").writeText("after")
        page("created").writeText("new")
        page("moved").renameTo(page("elsewhere"))
        page("old/rewritten").delete()
        page("new/rewritten").writeText("after")
        executor.turns.end("conversation", revision)
        page("touched").writeText("the user's")
        suspend fun before(name: String) = executor.turns.pageBefore("conversation", revision, name)
        assertEquals("before edited", before("edited"))
        assertEquals("", before("created"))
        assertEquals("before old/rewritten", before("new/rewritten"))
        listOf("kept", "touched", "elsewhere").forEach { assertNull(before(it), it) }
        executor.turns.undo("conversation", revision)
        assertNull(before("edited"))
    }

    @Test
    fun whatTheUserChangedMeanwhileStays() = runTest {
        val executor = executor()
        executor.setWidth("Bat", 10, origin = null)
        val revision = executor.changeLog.revision
        executor.turns.begin("conversation", revision)
        executor.setWidth("Ball", 20, assistant)
        executor.setWidth("Bat", 50, origin = null)
        executor.turns.end("conversation", revision)
        assertEquals(UndoneTurn(leftFileCount = 1, isRestUndoable = false), executor.turns.undo("conversation", revision))
        assertEquals(50f, executor.widthOf("Bat"))
        assertEquals(ActorTypeDefinition(name = "Ball").width, executor.widthOf("Ball"))
    }

    @Test
    fun aTurnWhoseEveryFileSomeoneElseChangedTooIsNotSaidToBeUndone() = runTest {
        val executor = executor()
        val revision = executor.changeLog.revision
        executor.turns.begin("conversation", revision)
        executor.setWidth("Bat", 20, assistant)
        executor.setWidth("Bat", 50, origin = null)
        executor.turns.end("conversation", revision)
        val ended = executor.changeLog.revision
        val generated = root.walkTopDown().single { it.name == "Bat.kt" }
        val code = generated.readText()
        assertEquals(UndoneTurn(leftFileCount = 1, isRestUndoable = false), executor.turns.undo("conversation", revision))
        assertEquals(ended, executor.changeLog.revision)
        executor.context.blockTypes!!.awaitWrites()
        assertEquals(code, generated.readText())
        assertEquals(2, executor.history.value.undoable.size)
    }

    @Test
    fun whatALaterTurnChangedAgainIsUndoneOnceThatTurnIs() = runTest {
        val executor = executor()
        val first = executor.changeLog.revision
        executor.turns.begin("conversation", first)
        executor.setWidth("Bat", 10, assistant)
        executor.setWidth("Ball", 20, assistant)
        executor.turns.end("conversation", first)
        val second = executor.changeLog.revision
        executor.turns.begin("conversation", second)
        executor.setWidth("Bat", 30, assistant)
        executor.turns.end("conversation", second)
        val ended = executor.changeLog.revision
        fun undone() = executor.changeLog.since(ended).map { "${it.step} ${it.target?.notation()}" }
        assertEquals(UndoneTurn(leftFileCount = 1, isRestUndoable = true), executor.turns.undo("conversation", first))
        assertEquals(listOf(null, 30f), listOf("Ball", "Bat").map { executor.widthOf(it) })
        assertEquals(listOf("UNDO Ball"), undone())
        assertEquals(2, executor.history.value.undoable.size)
        val partlyUndone = executor.changeLog.revision
        assertEquals(UndoneTurn(leftFileCount = 1, isRestUndoable = true), executor.turns.undo("conversation", first))
        assertEquals(partlyUndone, executor.changeLog.revision, "Nothing was put back.")
        assertEquals(2, executor.history.value.undoable.size)
        assertEquals(UndoneTurn(leftFileCount = 0, isRestUndoable = false), executor.turns.undo("conversation", second))
        assertEquals(10f, executor.widthOf("Bat"))
        assertEquals(1, executor.history.value.undoable.size)
        assertEquals(UndoneTurn(leftFileCount = 0, isRestUndoable = false), executor.turns.undo("conversation", first))
        // The two in a row for Bat read the same, so they are kept as one.
        assertEquals(listOf("UNDO Ball", "UNDO Bat"), undone())
        assertEquals(0, executor.history.value.undoable.size)
        assertNull(executor.widthOf("Bat"))
        assertNull(executor.turns.undo("conversation", first))
    }

    @Test
    fun generatedCodeThatChangedSinceIsNothingLeft() = runTest {
        val executor = executor()
        executor.setWidth("Bat", 10, origin = null)
        executor.context.blockTypes!!.awaitWrites()
        val generated = root.walkTopDown().single { it.name == "Ball.kt" }
        val before = generated.readText()
        val revision = executor.changeLog.revision
        executor.turns.begin("conversation", revision)
        executor.setWidth("Ball", 20, assistant)
        executor.turns.end("conversation", revision)
        assertFalse(generated.readText() == before)
        generated.delete()
        assertEquals(UndoneTurn(leftFileCount = 0, isRestUndoable = false), executor.turns.undo("conversation", revision))
        assertNull(executor.widthOf("Ball"))
        executor.context.blockTypes!!.awaitWrites()
        assertEquals(before, generated.readText())
    }

    @Test
    fun generatedCodeChangedByHandSinceIsNothingLeftAndStaysTheUsers() = runTest {
        val executor = executor()
        val revision = executor.changeLog.revision
        executor.turns.begin("conversation", revision)
        executor.setWidth("Ball", 20, assistant)
        executor.turns.end("conversation", revision)
        val generated = root.walkTopDown().single { it.name == "Ball.kt" }
        generated.appendText("// The user's.\n")
        val changed = generated.readText()
        assertEquals(UndoneTurn(leftFileCount = 0, isRestUndoable = false), executor.turns.undo("conversation", revision))
        assertNull(executor.widthOf("Ball"))
        executor.context.blockTypes!!.awaitWrites()
        assertEquals(changed, generated.readText())
    }

    @Test
    fun undoingATurnKeepsTheUndoStepsOfTheTurnsAfterIt() = runTest {
        val executor = executor()
        val first = executor.changeLog.revision
        executor.turns.begin("conversation", first)
        executor.setWidth("Ball", 20, assistant)
        executor.turns.end("conversation", first)
        executor.step(isUndo = true)
        executor.step(isUndo = false)
        val second = executor.changeLog.revision
        executor.turns.begin("conversation", second)
        executor.setWidth("Bat", 30, assistant)
        executor.turns.end("conversation", second)
        assertEquals(2, executor.history.value.undoable.size)
        assertEquals(0, executor.turns.undo("conversation", first)?.leftFileCount)
        assertEquals(1, executor.history.value.undoable.size)
        executor.step(isUndo = true)
        assertNull(executor.widthOf("Bat"))
        assertNull(executor.widthOf("Ball"))
    }

    @Test
    fun buildFilesSyncedDuringTheTurnArePutBackWhileTheUsersSettingsStay() = runTest {
        val build = File(root, KubrikoBuildFiles.BUILD_FILE).apply { writeText("before") }
        val settings = File(root, KubrikoBuildFiles.SETTINGS_FILE).apply { writeText("before") }
        val properties = File(root, "gradle.properties").apply { writeText("before") }
        val executor = executor()
        val ownWrites = executor.context.scenes.ownWrites
        val revision = executor.changeLog.revision
        executor.turns.begin("conversation", revision)
        ownWrites.editing(listOf(build), writers = emptySet()) { build.writeText("synced") }
        settings.writeText("edited by the agent")
        ownWrites.editing(listOf(settings), writers = emptySet()) { settings.writeText("edited by the agent, synced") }
        ownWrites.editing(listOf(properties), writers = setOf(OwnWrites.USER)) { properties.writeText("the user's") }
        executor.turns.end("conversation", revision)
        assertEquals(listOf("edit_files at settings.gradle.kts"), executor.changeLog.since(revision).map { "${it.commandName} at ${it.target?.notation()}" })
        assertEquals(1, executor.turns.undo("conversation", revision)?.leftFileCount)
        assertEquals(listOf("before", "before", "the user's"), listOf(build, settings, properties).map { it.readText() })
    }

    @Test
    fun aTypeTheUserRenamedDuringTheTurnStaysRenamed() = runTest {
        val executor = executor()
        executor.context.placeInMain("Bat")
        val revision = executor.changeLog.revision
        executor.turns.begin("conversation", revision)
        executor.setWidth("Ball", 20, assistant)
        executor.execute(Invocation(RenameActorType, RenameActorType.Input("Bat", "Racket")))
        executor.turns.end("conversation", revision)
        executor.turns.undo("conversation", revision)
        assertTrue(File(root, ".kubriko/actors/Racket.json").isFile)
        assertFalse(File(root, ".kubriko/actors/Bat.json").exists())
        assertEquals(listOf("Racket"), executor.context.typesInMain())
        assertEquals(ActorTypeDefinition(name = "Ball").width, executor.widthOf("Ball"))
    }

    @Test
    fun aTypeTheUserRenamedOnlyInCapitalsDuringTheTurnStaysRenamed() = runTest {
        val executor = executor()
        val revision = executor.changeLog.revision
        executor.turns.begin("conversation", revision)
        executor.setWidth("Ball", 20, assistant)
        executor.execute(Invocation(RenameActorType, RenameActorType.Input("Bat", "BAT")))
        executor.context.blockTypes!!.awaitWrites()
        executor.turns.end("conversation", revision)
        assertEquals(emptyList(), executor.changeLog.since(revision).filter { it.commandName == "edit_files" }.map { it.target?.notation() }, "No agent edited the files the user renamed.")
        executor.turns.undo("conversation", revision)
        assertEquals(setOf("Ball.json", "BAT.json"), File(root, ".kubriko/actors").list()?.toSet())
        assertEquals(setOf("BAT", "Ball"), executor.context.blockTypes!!.types.value.map { it.name }.toSet())
        assertNull(executor.widthOf("Ball"))
    }

    @Test
    fun aFileTheUserRenamedOnlyInCapitalsDuringTheTurnStaysRenamed() = runTest {
        val executor = executor()
        File(root, "lists/first.txt").apply { parentFile.mkdirs() }.writeText("1")
        val revision = executor.changeLog.revision
        executor.turns.begin("conversation", revision)
        executor.setWidth("Ball", 20, assistant)
        executor.execute(Invocation(RenameFile, RenameFile.Input("lists/first.txt", "lists/First.txt")))
        executor.turns.end("conversation", revision)
        executor.turns.undo("conversation", revision)
        assertEquals(listOf("First.txt"), File(root, "lists").list()?.toList())
        assertNull(executor.widthOf("Ball"))
    }

    @Test
    fun aTypeTheUserDeletedDuringTheTurnStaysDeleted() = runTest {
        val executor = executor()
        val revision = executor.changeLog.revision
        executor.turns.begin("conversation", revision)
        executor.setWidth("Ball", 20, assistant)
        executor.execute(Invocation(DeleteActorType, DeleteActorType.Input("Bat")))
        executor.turns.end("conversation", revision)
        executor.turns.undo("conversation", revision)
        assertFalse(File(root, ".kubriko/actors/Bat.json").exists())
        assertNull(executor.context.blockTypes!!["Bat"])
        assertEquals(ActorTypeDefinition(name = "Ball").width, executor.widthOf("Ball"))
    }

    @Test
    fun aSceneTheUserEditedDuringTheTurnStays() = runTest {
        val executor = executor()
        executor.context.placeInMain("Bat")
        val revision = executor.changeLog.revision
        executor.turns.begin("conversation", revision)
        executor.setWidth("Ball", 20, assistant)
        executor.execute(Invocation(MoveActor, MoveActor.Input("main", "bat", 5f, 6f)))
        executor.turns.end("conversation", revision)
        val moved = executor.context.scenes.read("main")
        executor.turns.undo("conversation", revision)
        assertEquals(moved, executor.context.scenes.read("main"))
        assertEquals(ActorTypeDefinition(name = "Ball").width, executor.widthOf("Ball"))
    }

    @Test
    fun aCustomEventTheUserSavedDuringTheTurnStays() = runTest {
        val executor = executor()
        val revision = executor.changeLog.revision
        executor.turns.begin("conversation", revision)
        executor.setWidth("Ball", 20, assistant)
        executor.execute(Invocation(CreateCustomEvent, CreateCustomEvent.Input("Scored")))
        executor.turns.end("conversation", revision)
        executor.turns.undo("conversation", revision)
        assertTrue(File(root, DefinitionPaths.customEventPath("Scored")).isFile)
        assertEquals(listOf("Scored"), executor.context.blockTypes!!.customEvents.value.map { it.name })
        assertEquals(ActorTypeDefinition(name = "Ball").width, executor.widthOf("Ball"))
    }

    @Test
    fun theUsersChangesStayBeyondTheChangeLogsCapacity() = runTest {
        val executor = executor()
        val revision = executor.changeLog.revision
        executor.turns.begin("conversation", revision)
        executor.setWidth("Bat", 1, origin = null)
        executor.setWidth("Ball", 20, assistant)
        repeat(250) { executor.execute(Invocation(CreatePage, CreatePage.Input("page-$it", "# Page $it\n"))) }
        executor.turns.end("conversation", revision)
        executor.turns.undo("conversation", revision)
        assertEquals(1f, executor.widthOf("Bat"))
        assertTrue(File(root, PageNaming.pathOf("page-0")).isFile)
        assertEquals(ActorTypeDefinition(name = "Ball").width, executor.widthOf("Ball"))
    }

    @Test
    fun theUsersChangesDuringTheTurnStayHoweverManyFollowIt() = runTest {
        val executor = executor()
        val revision = executor.changeLog.revision
        executor.turns.begin("conversation", revision)
        executor.setWidth("Ball", 20, assistant)
        executor.setWidth("Bat", 50, origin = null)
        executor.turns.end("conversation", revision)
        repeat(300) { executor.changeLog.record("build", null) }
        executor.turns.undo("conversation", revision)
        assertEquals(50f, executor.widthOf("Bat"))
    }

    @Test
    fun theAgentIsToldWhatWasUndone() = runTest {
        val executor = executor()
        val revision = executor.changeLog.revision
        executor.turns.begin("conversation", revision)
        File(root, "Notes.kt").writeText("new")
        executor.turns.end("conversation", revision)
        val afterTurn = executor.changeLog.revision
        executor.turns.undo("conversation", revision)
        val summary = ChangesSummary.of(executor.changeLog, afterTurn, "conversation")
        assertContains(summary.orEmpty(), "undid edit_files at Notes.kt")
    }

    @Test
    fun whatIsUndoneWhileAnotherTurnRunsIsNotThatTurnsChange() = runTest {
        val executor = executor()
        val notes = File(root, "Notes.kt").apply { writeText("before") }
        executor.turns.begin("first", 0)
        notes.writeText("the first's")
        executor.turns.end("first", 0)
        val revision = executor.changeLog.revision
        executor.turns.begin("second", revision)
        executor.turns.undo("first", 0)
        File(root, "Other.kt").writeText("the second's")
        executor.turns.end("second", revision)
        executor.turns.undo("second", revision)
        assertEquals("before", notes.readText())
        assertFalse(File(root, "Other.kt").exists())
    }

    @Test
    fun aTurnThatChangedNothingItselfLeavesItsRevisionToTheNext() = runTest {
        val executor = executor()
        val notes = File(root, "Notes.kt").apply { writeText("before") }
        val revision = executor.changeLog.revision
        executor.turns.begin("other", revision)
        executor.turns.begin("conversation", revision)
        executor.turns.noteEdits("other", revision, listOf("Notes.kt"))
        notes.writeText("the other's")
        executor.turns.end("conversation", revision)
        assertEquals(revision, executor.changeLog.revision)
        assertNull(executor.turns.undo("conversation", revision))
        executor.turns.begin("conversation", revision)
        File(root, "Mine.kt").writeText("new")
        executor.turns.end("conversation", revision)
        assertEquals(0, executor.turns.undo("conversation", revision)?.leftFileCount)
        assertFalse(File(root, "Mine.kt").exists())
        assertEquals("the other's", notes.readText())
    }

    @Test
    fun turnsRunningAtOnceKeepToTheirOwnFiles() = runTest {
        val executor = executor()
        val bat = File(root, ".kubriko/actors/Bat.json")
        val revision = executor.changeLog.revision
        executor.turns.begin("first", revision)
        executor.turns.begin("second", revision)
        executor.turns.noteEdits("first", revision, listOf(ball.path))
        executor.turns.noteEdits("second", revision, listOf(".kubriko/actors/Bat.json"))
        ball.writeText("{")
        bat.writeText(bat.readText().replace("\"Bat\"", "\"Cat\""))
        assertContains(executor.turns.newMistakes("second", revision).single(), "Bat.json")
        executor.turns.end("second", revision)
        ball.writeText("{}")
        executor.turns.end("first", revision)
        fun changesOf(conversation: String) = executor.changeLog.since(revision).filter { it.origin?.conversationId == conversation }.map { it.target?.notation() }
        assertEquals(listOf<String?>("Bat"), changesOf("second"))
        assertEquals(listOf<String?>("Ball"), changesOf("first"))
        executor.turns.undo("second", revision)
        assertEquals("{}", ball.readText())
        assertContains(bat.readText(), "\"Bat\"")
        executor.turns.undo("first", revision)
        assertContains(ball.readText(), "\"Ball\"")
    }

    @Test
    fun aConversationEndingWhileItsTurnEndsLeavesNoCheckpoints() = runTest {
        val executor = executor()
        val notes = File(root, "Notes.kt").apply { writeText("before the turn") }
        val revision = executor.changeLog.revision
        executor.turns.begin("conversation", revision)
        notes.writeText("the turn's")
        val writes = CompletableDeferred<Unit>().also { heldWrites = it }
        val ending = async { executor.turns.end("conversation", revision) }
        runCurrent()
        executor.turns.forget("conversation")
        heldWrites = null
        writes.complete(Unit)
        assertEquals(emptyList(), ending.await())
        assertTrue(executor.runApprovals.needsApproval.value, "what it changed is compared all the same")
        assertNull(executor.turns.undo("conversation", revision))
        notes.writeText("the user's")
        repeat(2) { executor.context.checkpoints.take() }
        assertTrue("the user's" in storedContents())
        assertEquals(emptySet(), storedContents().intersect(setOf("before the turn", "the turn's")))
    }

    @Test
    fun aChangeThatNamesNoFileIsNotSaidToBeUndoneWhileAFileOfTheUsersIsLeft() = runTest {
        suspend fun undoneAfter(executor: CommandExecutor, duringTurn: suspend () -> Unit): List<String?> {
            val revision = executor.changeLog.revision
            executor.turns.begin("conversation", revision)
            executor.setWidth("Ball", 20, assistant)
            executor.changeLog.record("commit", CommandTarget.VersionControl, assistant, isByAi = true)
            duringTurn()
            executor.turns.end("conversation", revision)
            val ended = executor.changeLog.revision
            executor.turns.undo("conversation", revision)
            return executor.changeLog.since(ended).filter { it.step == ChangeRecord.Step.UNDO }.map { it.target?.notation() }
        }
        val executor = executor()
        assertEquals(listOf("Ball"), undoneAfter(executor) { executor.setWidth("Bat", 50, origin = null) })
        assertEquals(listOf("Ball", CommandTarget.VersionControl.notation()), undoneAfter(executor) {})
    }

    @Test
    fun nothingIsUndoneWhileATypeCanNotBeWrittenWhichWouldBeWrittenOverIt() = runTest {
        val executor = executor()
        val notes = File(root, "Notes.kt")
        val revision = executor.changeLog.revision
        executor.turns.begin("conversation", revision)
        executor.setWidth("Ball", 20, assistant)
        notes.writeText("the turn's")
        executor.turns.end("conversation", revision)
        isSavingFailing = true
        executor.setWidth("Ball", 40, origin = null)
        assertEquals(UndoneTurn(leftFileCount = 2, isRestUndoable = true, isWaitingForWrites = true), executor.turns.undo("conversation", revision))
        assertEquals("the turn's", notes.readText())
        isSavingFailing = false
        advanceTimeBy(3_000)
        assertTrue(executor.context.blockTypes!!.awaitWrites())
        assertEquals(UndoneTurn(leftFileCount = 1, isRestUndoable = true), executor.turns.undo("conversation", revision))
        assertFalse(notes.exists())
        assertEquals(40f, executor.widthOf("Ball"), "What was changed since stays.")
    }

    @Test
    fun anUndoWhoseTypesCanNotBeReadAgainIsNotedAllTheSame() = runTest {
        val executor = executor()
        val notes = File(root, "Notes.kt").apply { writeText("before the turn") }
        val revision = executor.changeLog.revision
        executor.turns.begin("conversation", revision)
        notes.writeText("the turn's")
        executor.turns.end("conversation", revision)
        assertTrue(executor.runApprovals.needsApproval.value)
        isReloadingFailing = true
        assertFailsWith<IOException> { executor.turns.undo("conversation", revision) }
        isReloadingFailing = false
        assertEquals("before the turn", notes.readText())
        assertEquals(ChangeRecord.Step.UNDO, executor.changeLog.since(revision).last().step, "the agent is told")
        assertFalse(executor.runApprovals.needsApproval.value)
        assertNull(executor.turns.undo("conversation", revision))
    }

    @Test
    fun aMistakeInAFileTheUserPutBackDuringTheTurnIsNotTheTurns() = runTest {
        val executor = executor()
        val revision = executor.changeLog.revision
        executor.turns.begin("conversation", revision)
        ball.writeText(ball.readText().replace("\"Ball\"", "\"Bull\""))
        assertEquals(1, executor.turns.newMistakes("conversation", revision).size)
        executor.context.scenes.ownWrites.record(ball, setOf(OwnWrites.USER))
        assertEquals(emptyList(), executor.turns.newMistakes("conversation", revision))
    }
}
