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
import com.pandulapeter.kubrikoCreator.actors.store.BlockTypeStore
import com.pandulapeter.kubrikoCreator.commands.actorTypes.FollowKotlinWords
import com.pandulapeter.kubrikoCreator.commands.actorTypes.SetAppearance
import com.pandulapeter.kubrikoCreator.context.notation
import com.pandulapeter.kubrikoCreator.project.OwnWrites
import com.pandulapeter.kubrikoCreator.testing.testDirectory
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * What becomes of a file written while an assistant's turn runs, by who wrote it ([OwnWrites]).
 */
class TurnWritersTest {
    private val root = testDirectory()

    private suspend fun TestScope.executor(root: File, vararg types: ActorTypeDefinition): CommandExecutor {
        File(root, ".kubriko/project.json").apply { parentFile.mkdirs() }.writeText("""{ "packageName": "com.example.game" }""")
        val ownWrites = OwnWrites()
        val store = BlockTypeStore.open(root, ownWrites)!!
        types.forEach { store.save(it, isReplacing = false) }
        return CommandExecutor(commandContext(blockTypes = blockTypesController(repository = store), rootDirectory = root, ownWrites = ownWrites), testScope())
            .also { it.context.blockTypes!!.awaitWrites() }
    }

    /**
     * What the three that ask who wrote a type during a turn make of it.
     *
     * @param isPutBack Whether undoing the turn puts the file back.
     * @param isMistakeHandedBack Whether a mistake in it is handed to the turn's agent.
     * @param isAskedAbout Whether the user is asked before it runs.
     */
    private data class Answers(val isPutBack: Boolean, val isMistakeHandedBack: Boolean, val isAskedAbout: Boolean)

    /**
     * By the writer, or null for the agent's own tools, whose writes Creator doesn't make.
     */
    private val answers = mapOf(
        null to Answers(isPutBack = true, isMistakeHandedBack = true, isAskedAbout = true),
        TURN to Answers(isPutBack = true, isMistakeHandedBack = true, isAskedAbout = true),
        OTHER_CONVERSATION to Answers(isPutBack = false, isMistakeHandedBack = true, isAskedAbout = true),
        OwnWrites.USER to Answers(isPutBack = false, isMistakeHandedBack = false, isAskedAbout = false),
        OwnWrites.CREATOR to Answers(isPutBack = true, isMistakeHandedBack = true, isAskedAbout = false),
        OwnWrites.OUTSIDE_CLIENT to Answers(isPutBack = false, isMistakeHandedBack = true, isAskedAbout = true),
        OwnWrites.UNAPPROVED to Answers(isPutBack = false, isMistakeHandedBack = true, isAskedAbout = true),
    )

    @Test
    fun everyWriterHasItsAnswers() {
        val writers = OwnWrites::class.java.fields.filter { it.type == String::class.java }.map { it.get(null) as String }
        assertEquals(writers.toSet(), answers.keys.filterNotNull().toSet() - TURN - OTHER_CONVERSATION)
    }

    @Test
    fun whoWroteATypeDuringATurnDecidesWhatBecomesOfIt() = runTest {
        answers.forEach { (writer, expected) -> assertEquals(expected, answersTo(writer), "written by ${writer ?: "the agent's own tools"}") }
    }

    private suspend fun TestScope.answersTo(writer: String?): Answers {
        val root = testDirectory()
        val executor = executor(root, ActorTypeDefinition("Ball"))
        val ball = File(root, ".kubriko/actors/Ball.json")
        val before = ball.readText()
        val revision = executor.changeLog.revision
        executor.turns.begin(TURN, revision)
        // Something of the turn's own to undo, which no run asks about.
        File(root, "screenplay/Notes.md").apply { parentFile.mkdirs() }.writeText("# Notes\n")
        ball.writeText(before.replace("\"Ball\"", "\"Bullet\""))
        if (writer != null) executor.context.scenes.ownWrites.record(ball, setOf(writer))
        val mistakes = executor.turns.newMistakes(TURN, revision)
        executor.turns.end(TURN, revision)
        val isAskedAbout = executor.runApprovals.needsApproval.value
        executor.turns.undo(TURN, revision)
        return Answers(isPutBack = ball.readText() == before, isMistakeHandedBack = mistakes.any { "Ball.json" in it }, isAskedAbout = isAskedAbout)
    }

    private fun typeCalling(name: String, function: String) =
        ActorTypeDefinition(name, events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.CallBlock("game.$function")))))

    @Test
    fun theTypesThatFollowedAFunctionTheTurnRenamedArePutBackWithIt() = runTest {
        val words = File(root, "src/commonMain/kotlin/game/Words.kt").apply { parentFile.mkdirs() }
        fun declare(function: String) = words.writeText("package game\n\n@BlockSentence(\"Act\")\nfun $function() {}\n")
        declare("jump")
        val before = listOf("Ball", "Bat", "Wall").map { typeCalling(it, "jump") }
        val executor = executor(root, *before.toTypedArray())
        val types = executor.context.blockTypes!!
        val revision = executor.changeLog.revision
        executor.turns.begin(TURN, revision)
        executor.call(SetAppearance.name, buildJsonObject { put("actorType", "Ball"); put("width", 20) }, AiStepOrigin(TURN))
        types.awaitWrites()
        BlockTypeStore.open(root)!!.save(typeCalling("Bat", "jump").copy(width = 30f), isReplacing = true)
        declare("leapOver")
        types.reload()
        executor.execute(Invocation(FollowKotlinWords, NoInput))
        types.awaitWrites()
        assertEquals(listOf(typeCalling("Ball", "leapOver").copy(width = 20f), typeCalling("Bat", "leapOver").copy(width = 30f), typeCalling("Wall", "leapOver")), types.types.value)
        executor.turns.end(TURN, revision)
        assertEquals(
            setOf("Ball", "Bat", "src/commonMain/kotlin/game/Words.kt"),
            executor.changeLog.since(revision).filter { it.origin?.conversationId == TURN }.map { it.target?.notation() }.toSet(),
            "Only what the agent changed is the turn's, whatever followed it.",
        )
        assertEquals(UndoneTurn(leftFileCount = 0, isRestUndoable = false), executor.turns.undo(TURN, revision))
        assertEquals(before, types.types.value)
    }

    private companion object {
        const val TURN = "conversation"
        const val OTHER_CONVERSATION = "other"
    }
}
