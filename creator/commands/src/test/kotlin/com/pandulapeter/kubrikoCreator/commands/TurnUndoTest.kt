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
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.SceneValue
import com.pandulapeter.kubrikoCreator.actors.store.BlockTypeStore
import com.pandulapeter.kubrikoCreator.commands.actorTypes.SetAppearance
import com.pandulapeter.kubrikoCreator.commands.screenplay.CreatePage
import com.pandulapeter.kubrikoCreator.context.ChangesSummary
import com.pandulapeter.kubrikoCreator.context.notation
import com.pandulapeter.kubrikoCreator.screenplay.PageNaming
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull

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

    private suspend fun TestScope.executor(): CommandExecutor {
        File(root, ".kubriko").mkdirs()
        File(root, ".kubriko/project.json").writeText("""{ "packageName": "io.game" }""")
        val store = BlockTypeStore.open(root)!!
        listOf("Ball", "Bat").forEach { store.save(ActorTypeDefinition(name = it), isReplacing = false) }
        val types = blockTypesController(repository = store)
        return CommandExecutor(commandContext(blockTypes = types, rootDirectory = root), testScope()).also { it.context.blockTypes!!.awaitWrites() }
    }

    private suspend fun CommandExecutor.setWidth(type: String, width: Int, origin: AiStepOrigin?) = call(SetAppearance.name, buildJsonObject { put("actorType", type); put("width", width) }, origin)

    private fun CommandExecutor.widthOf(type: String) = context.blockTypes!!.actorType(type)?.width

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
        assertEquals(0, executor.turns.undo("conversation", revision))
        assertEquals(10f, executor.widthOf("Ball"))
        assertFalse(File(root, "Notes.kt").exists())
        assertEquals(1, executor.history.value.undoable.size)
    }

    @Test
    fun aTurnIsUndoneOnceThoughUndoIsAskedForAgainMeanwhile() = runTest {
        val executor = executor()
        val revision = executor.changeLog.revision
        executor.turns.begin("conversation", revision)
        executor.setWidth("Ball", 20, assistant)
        executor.turns.end("conversation", revision)
        val undos = List(2) { async { executor.turns.undo("conversation", revision) } }.awaitAll()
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
        assertEquals(1, executor.turns.newMistakes("conversation", revision).size)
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
        assertContains(executor.turns.newMistakes("conversation", revision).single(), ".kubriko/actors/Bat.json")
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
        assertEquals(1, executor.turns.undo("conversation", revision))
        assertEquals(50f, executor.widthOf("Bat"))
        assertEquals(ActorTypeDefinition(name = "Ball").width, executor.widthOf("Ball"))
    }

    @Test
    fun whatTheUserChangesAfterTheTurnKeepsNoneOfItsFiles() = runTest {
        val executor = executor()
        val revision = executor.changeLog.revision
        executor.turns.begin("conversation", revision)
        executor.setWidth("Ball", 20, assistant)
        executor.context.blockTypes!!.awaitWrites()
        executor.context.scenes.ownWrites.record(ball)
        executor.turns.end("conversation", revision)
        executor.changeLog.record("set_project_settings", CommandTarget.Project)
        assertEquals(0, executor.turns.undo("conversation", revision))
        assertEquals(ActorTypeDefinition(name = "Ball").width, executor.widthOf("Ball"))
    }

    @Test
    fun aProjectSettingChangedDuringTheTurnKeepsNoneOfWhatItsToolsWrote() = runTest {
        val executor = executor()
        val revision = executor.changeLog.revision
        executor.turns.begin("conversation", revision)
        executor.setWidth("Ball", 20, assistant)
        executor.context.blockTypes!!.awaitWrites()
        executor.context.scenes.ownWrites.record(ball)
        executor.changeLog.record("set_project_settings", CommandTarget.Project)
        executor.turns.end("conversation", revision)
        executor.turns.undo("conversation", revision)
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
        val summary = ChangesSummary.of(executor.changeLog.since(afterTurn), afterTurn, "conversation")
        assertContains(summary.orEmpty(), "undid edit_files at Notes.kt")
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
}
