/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands.actorTypes

import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.CustomBlockResult
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.KotlinWord
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandExecutor
import com.pandulapeter.kubrikoCreator.commands.CommandOutcome
import com.pandulapeter.kubrikoCreator.commands.CommandTarget
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.NoInput
import com.pandulapeter.kubrikoCreator.commands.blockTypesController
import com.pandulapeter.kubrikoCreator.commands.commandContext
import com.pandulapeter.kubrikoCreator.commands.testScope
import com.pandulapeter.kubrikoCreator.context.HealthFinding
import com.pandulapeter.kubrikoCreator.context.RelationSubject
import com.pandulapeter.kubrikoCreator.context.findUsages
import com.pandulapeter.kubrikoCreator.context.healthFindings
import com.pandulapeter.kubrikoCreator.context.isInProject
import com.pandulapeter.kubrikoCreator.context.missingReferences
import com.pandulapeter.kubrikoCreator.context.projectMistakes
import com.pandulapeter.kubrikoCreator.testing.FakeBlockTypeRepository
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class FollowKotlinWordsTest {
    private val sing = KotlinWord("game.sing", null, "Words.kt", emptyList(), "Sing")
    private val ball = typeCalling("Ball", "game.sing")
    private val repository = FakeBlockTypeRepository(listOf(ball, ActorTypeDefinition("Wall"))).apply { words = listOf(sing) }

    private fun typeCalling(name: String, word: String) = ActorTypeDefinition(name, events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.CallBlock(word)))))

    private suspend fun TestScope.contextAfter(words: List<KotlinWord>): CommandContext {
        val blockTypes = blockTypesController(repository = repository)
        blockTypes.reload()
        repository.words = words
        blockTypes.reload()
        return commandContext(blockTypes = blockTypes)
    }

    @Test
    fun theBlocksCallARenamedFunctionByItsNewNameAndOnlyTheirTypesAreChanged() = runTest {
        val context = contextAfter(listOf(sing.copy(qualifiedName = "game.hum")))
        assertTrue(FollowKotlinWords.isNeeded(context))
        assertEquals(emptyList(), context.missingReferences(), "It is about to be followed.")
        assertEquals(emptyList(), context.projectMistakes())
        val commands = CommandExecutor(context, testScope())
        commands.dispatch(Invocation(FollowKotlinWords, NoInput))
        assertEquals(listOf(typeCalling("Ball", "game.hum"), ActorTypeDefinition("Wall")), context.requireBlockTypes.types.value)
        assertFalse(FollowKotlinWords.isNeeded(context))
        assertEquals(listOf<CommandTarget?>(null), commands.changeLog.since(0).map { it.target }, "An AI turn that changed the type could no longer undo it.")
        assertEquals(emptyList(), commands.history.value.undoable)
    }

    @Test
    fun theTypesReactingToAnEventInKotlinAreFoundByIt() = runTest {
        val hit = KotlinWord("game.Walker.onHit", null, "Walker.kt", emptyList(), "When hit", owner = "game.Walker", isEvent = true)
        repository.save(ActorTypeDefinition("Bat", parent = "game.Walker", events = listOf(EventDefinition(EventType.CUSTOM_EVENT, customEvent = hit.qualifiedName))))
        val context = contextAfter(listOf(sing, hit))
        val subject = RelationSubject.CustomEvent(hit.qualifiedName)
        assertTrue(context.isInProject(subject))
        assertEquals(1, context.findUsages(subject).size)
        assertFalse(context.isInProject(RelationSubject.CustomEvent(sing.qualifiedName)), "A Block calls it.")
    }

    @Test
    fun earlierStepsCanStillBeUndoneAndCallTheFunctionByItsNewName() = runTest {
        val blockTypes = blockTypesController(repository = repository)
        blockTypes.reload()
        val commands = CommandExecutor(commandContext(blockTypes = blockTypes), testScope())
        commands.dispatch(Invocation(RemoveBlock, RemoveBlock.Input("Ball", eventIndex = 0, blockIndex = 0)))
        commands.dispatch(Invocation(AddBlock, AddBlock.Input("Ball", eventIndex = 0, block = BlockDefinition.CallBlock("game.sing"))))
        blockTypes.awaitWrites()
        repository.words = listOf(sing.copy(qualifiedName = "game.hum"))
        blockTypes.reload()
        commands.dispatch(Invocation(FollowKotlinWords, NoInput))
        assertIs<CommandOutcome.Success>(commands.step(isUndo = true))
        assertIs<CommandOutcome.Success>(commands.step(isUndo = true))
        assertEquals(typeCalling("Ball", "game.hum"), blockTypes["Ball"])
        assertFalse(FollowKotlinWords.isNeeded(commands.context))
        assertIs<CommandOutcome.Success>(commands.step(isUndo = false))
    }

    @Test
    fun whatIsUndoneAndRedoneCallsTheFunctionItCalledWhoeverHasItsNameNow() = runTest {
        val rest = KotlinWord("game.rest", null, "Words.kt", emptyList(), "Rest")
        fun singCalled(name: String) = sing.copy(qualifiedName = "game.$name")
        fun restCalled(name: String) = rest.copy(qualifiedName = "game.$name")
        listOf(
            listOf(listOf(singCalled("hum"), rest), listOf(singCalled("hum"), restCalled("sing"))) to "hum",
            listOf(listOf(singCalled("t"), rest), listOf(singCalled("t"), restCalled("sing")), listOf(singCalled("rest"), restCalled("sing"))) to "rest",
            listOf(listOf(singCalled("hum"), rest), listOf(singCalled("hum"), rest, sing.copy(sentence = "Shout"))) to "hum",
        ).forEach { (reads, name) ->
            val repository = FakeBlockTypeRepository(listOf(ball)).apply { words = listOf(sing, rest) }
            val blockTypes = blockTypesController(repository = repository)
            blockTypes.reload()
            val commands = CommandExecutor(commandContext(blockTypes = blockTypes), testScope())
            val now = typeCalling("Ball", "game.$name")
            commands.dispatch(Invocation(SetAppearance, SetAppearance.Input("Ball", width = 7f)))
            commands.dispatch(Invocation(EditBlock, EditBlock.Input("Ball", eventIndex = 0, blockIndex = 0, BlockDefinition.RemoveSelf)))
            commands.dispatch(Invocation(RemoveBlock, RemoveBlock.Input("Ball", eventIndex = 0, blockIndex = 0)))
            commands.dispatch(Invocation(DeleteActorType, DeleteActorType.Input("Ball")))
            reads.forEach {
                repository.words = it
                blockTypes.reload()
                if (FollowKotlinWords.isNeeded(commands.context)) commands.dispatch(Invocation(FollowKotlinWords, NoInput))
            }
            repeat(2) {
                while (commands.history.value.undoable.isNotEmpty()) assertIs<CommandOutcome.Success>(commands.step(isUndo = true))
                assertEquals(now, blockTypes["Ball"])
                assertIs<CommandOutcome.Success>(commands.step(isUndo = false))
                assertEquals(now.copy(width = 7f), blockTypes["Ball"])
                while (commands.history.value.redoable.isNotEmpty()) assertIs<CommandOutcome.Success>(commands.step(isUndo = false))
                assertEquals(null, blockTypes["Ball"])
            }
        }
    }

    @Test
    fun aStepMadeBeforeTheBlocksFollowedARenameFollowsItToo() = runTest {
        val blockTypes = blockTypesController(repository = repository)
        blockTypes.reload()
        val commands = CommandExecutor(commandContext(blockTypes = blockTypes), testScope())
        val hum = sing.copy(qualifiedName = "game.hum")
        repository.words = listOf(hum)
        blockTypes.reload()
        commands.dispatch(Invocation(RemoveBlock, RemoveBlock.Input("Ball", eventIndex = 0, blockIndex = 0)))
        repository.words = listOf(hum, sing.copy(sentence = "Shout"))
        blockTypes.reload()
        assertIs<CommandOutcome.Success>(commands.step(isUndo = true))
        assertEquals(typeCalling("Ball", "game.hum"), blockTypes["Ball"])
    }

    @Test
    fun aFunctionThatIsGoneIsReportedByItsLastSentence() = runTest {
        val context = contextAfter(emptyList())
        assertFalse(FollowKotlinWords.isNeeded(context))
        assertEquals("\"Sing\" (Kotlin function game.sing)", context.missingReferences().single().usage)
    }

    @Test
    fun twoFunctionsOfOneSentenceAreReportedWhereTheSecondIsDeclared() = runTest {
        val other = sing.copy(qualifiedName = "game.yodel", path = "Yodel.kt", sentence = "sing")
        val context = contextAfter(listOf(sing, other))
        val taken = HealthFinding(HealthFinding.Kind.KOTLIN_SENTENCE_TAKEN, RelationSubject.CustomBlock(KotlinWord.OWNER, "game.yodel"), "Yodel.kt", usage = "game.sing")
        assertContains(context.healthFindings(), taken)
        assertEquals("Yodel.kt", context.projectMistakes().single().path)
        val apart = contextAfter(listOf(sing.copy(receiver = "Ball"), other.copy(receiver = "Wall")))
        assertEquals(emptyList(), apart.projectMistakes(), "No type's Blocks can call both.")
        val values = listOf(sing.copy(isProperty = true, result = CustomBlockResult.NUMBER), other.copy(isProperty = true, result = CustomBlockResult.TOGGLE))
        assertEquals(emptyList(), contextAfter(values).healthFindings().filter { it.kind == HealthFinding.Kind.KOTLIN_SENTENCE_TAKEN }, "No list offers both.")
    }
}
