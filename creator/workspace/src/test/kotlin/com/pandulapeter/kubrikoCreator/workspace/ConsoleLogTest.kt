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

import com.pandulapeter.kubrikoCreator.console.ConsoleEntry
import com.pandulapeter.kubrikoCreator.console.ConsoleLines
import kotlinx.coroutines.runBlocking
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class ConsoleLogTest {
    private fun line(number: Int) = ConsoleEntry.BuildOutput("Line $number")

    private fun ConsoleLog.texts() = lines.value.entries.map { (it as ConsoleEntry.BuildOutput).line }

    @Test
    fun theNewestLinesAreKeptOldestFirstWithTheNumberOfTheFirst() {
        val log = ConsoleLog(capacity = 3)
        (1..7).forEach { log.append(line(it)) }
        assertEquals(listOf("Line 5", "Line 6", "Line 7"), log.texts())
        assertEquals(4L, log.lines.value.firstNumber)
        assertEquals(7L, log.lines.value.revision)
    }

    @Test
    fun linesOnceShownNeverChangeWhileMoreArrive() {
        val log = ConsoleLog(capacity = 3)
        (1..2).forEach { log.append(line(it)) }
        val shown = log.lines.value
        (3..20).forEach { log.append(line(it)) }
        assertEquals(listOf(line(1), line(2)), shown.entries)
        assertEquals(listOf("Line 18", "Line 19", "Line 20"), log.texts())
    }

    @Test
    fun theSameLineAgainIsStillANewRevision() {
        val log = ConsoleLog(capacity = 3)
        log.append(line(1))
        val before = log.lines.value
        log.append(line(1))
        log.append(line(1))
        log.append(line(1))
        assertNotEquals(before, log.lines.value)
        assertEquals(List(3) { line(1) }, log.lines.value.entries)
    }

    @Test
    fun clearingEmptiesTheLinesAndNumbersOnFromWhereTheyEnded() {
        val log = ConsoleLog(capacity = 3)
        (1..5).forEach { log.append(line(it)) }
        val shown = log.lines.value
        log.clear()
        assertEquals(ConsoleLines(revision = 6, firstNumber = 5), log.lines.value)
        log.append(line(6))
        assertEquals(listOf("Line 6"), log.texts())
        assertEquals(5L, log.lines.value.firstNumber)
        assertEquals(listOf("Line 3", "Line 4", "Line 5"), shown.entries.map { (it as ConsoleEntry.BuildOutput).line })
    }

    @Test
    fun linesFromManyThreadsAreAllCounted() {
        val log = ConsoleLog(capacity = 100)
        val start = CountDownLatch(1)
        val threads = List(4) { index ->
            thread {
                start.await()
                repeat(1_000) { log.append(line(index)) }
            }
        }
        start.countDown()
        threads.forEach { it.join(TimeUnit.SECONDS.toMillis(10)) }
        assertEquals(4_000L, log.lines.value.revision)
        assertEquals(100, log.lines.value.entries.size)
        assertEquals(3_900L, log.lines.value.firstNumber)
    }

    @Test
    fun readingOutsideTheLinesFails() {
        val log = ConsoleLog(capacity = 3)
        log.append(line(1))
        assertTrue(runCatching { log.lines.value.entries[1] }.exceptionOrNull() is IndexOutOfBoundsException)
    }

    @Test
    fun theLatestProblemIsKeptUntilSomethingGoesWellAfterItOrItIsDropped() {
        val log = ConsoleLog(capacity = 3)
        val problem = ConsoleEntry.Problem("Unresolved reference: speed", "Ball.kt:12")
        log.append(ConsoleEntry.Status(WorkspaceStatus.BUILT))
        log.append(problem)
        log.append(ConsoleEntry.BuildOutput("FAILURE"))
        log.append(ConsoleEntry.Status(WorkspaceStatus.BUILT, isError = true))
        assertEquals(problem, log.lines.value.latestProblem)
        log.append(ConsoleEntry.Log("Tick", source = null, isImportant = false))
        log.append(ConsoleEntry.Log("Tick", source = null, isImportant = false))
        assertEquals(null, log.lines.value.latestProblem, "dropped with the oldest lines")
        log.append(ConsoleEntry.SessionFailure("The game stopped"))
        assertEquals(ConsoleEntry.SessionFailure("The game stopped"), log.lines.value.latestProblem)
        log.append(ConsoleEntry.Status(WorkspaceStatus.BUILT))
        assertEquals(null, log.lines.value.latestProblem)
        log.append(problem)
        log.clear()
        assertEquals(null, log.lines.value.latestProblem)
    }

    @Test
    fun theProblemsOfABuildAreCountedFromItsFirstUntilTheNextStarts() {
        val log = ConsoleLog(capacity = 10)
        val first = ConsoleEntry.Problem("Unresolved reference: speed", "Ball.kt:12")
        val second = ConsoleEntry.Problem("Type mismatch", "Paddle.kt:3")
        fun problems() = log.lines.value.let { Triple(it.problemCount, it.firstProblem, it.firstProblemNumber) }
        assertEquals(Triple(0, null, null), problems())
        log.append(line(0))
        log.append(first)
        log.append(ConsoleEntry.BuildOutput("FAILURE"))
        log.append(second)
        log.append(ConsoleEntry.Status(WorkspaceStatus.BUILT, isError = true))
        log.append(ConsoleEntry.Status(WorkspaceStatus.SESSION_STOPPED))
        assertEquals(Triple(2, first, 1L), problems())
        log.startBuild()
        assertEquals(Triple(0, null, null), problems())
        log.append(second)
        assertEquals(Triple(1, second, 6L), problems())
        log.clear()
        assertEquals(Triple(0, null, null), problems())
    }

    @Test
    fun aGameThatFailedToStartIsNeverCountedWithTheProblemsOfABuild() {
        val log = ConsoleLog(capacity = 10)
        val failure = ConsoleEntry.SessionFailure("There is no main function")
        val problem = ConsoleEntry.Problem("Unresolved reference: speed", "Ball.kt:12")
        fun problems() = log.lines.value.let { Triple(it.problemCount, it.firstProblem, it.firstProblemNumber) }
        log.append(ConsoleEntry.SessionFailure("The first one"))
        log.append(failure)
        log.append(ConsoleEntry.Status(WorkspaceStatus.SESSION_STOPPED))
        assertEquals(Triple(1, failure, 1L), problems())
        log.append(problem)
        assertEquals(Triple(1, problem, 3L), problems())
        log.append(failure)
        assertEquals(failure, log.lines.value.latestProblem)
        log.append(problem)
        assertEquals(Triple(2, problem, 3L), problems(), "a game that fails while the build runs takes none of its problems away")
    }

    @Test
    fun theFirstProblemsNumberIsGoneWithItsLineWhileItAndTheCountStay() {
        val log = ConsoleLog(capacity = 3)
        val problems = (1..4).map { ConsoleEntry.Problem("Problem $it", location = null) }
        problems.take(3).forEach { log.append(it) }
        assertEquals(problems.first(), log.lines.value.firstProblem)
        log.append(problems.last())
        assertEquals(4, log.lines.value.problemCount)
        assertEquals(problems.first(), log.lines.value.firstProblem)
        assertEquals(null, log.lines.value.firstProblemNumber)
        assertEquals(problems.last(), log.lines.value.latestProblem)
    }

    @Test
    fun theFirstImportantLineTheGameLogsInEachPlaySessionIsNumbered() {
        val log = ConsoleLog(capacity = 10)
        val tick = ConsoleEntry.Log("Tick", source = null, isImportant = true)
        log.append(ConsoleEntry.Log("The story is at the beat Opening.", source = "Story", isImportant = false))
        log.append(tick)
        log.append(tick)
        assertEquals(1L, log.lines.value.firstLogNumber)
        log.startPlaySession()
        log.append(line(3))
        assertEquals(1L, log.lines.value.firstLogNumber, "until the game logs again")
        log.append(tick)
        assertEquals(4L, log.lines.value.firstLogNumber)
    }

    @Test
    fun buildOutputAndErrorStatusesAreNoProblemsOfTheirOwn() {
        val log = ConsoleLog(capacity = 10)
        log.append(ConsoleEntry.BuildOutput("FAILURE"))
        log.append(ConsoleEntry.Status(WorkspaceStatus.BUILT, isError = true))
        log.append(ConsoleEntry.Log("Tick", source = null, isImportant = true))
        assertEquals(null, log.lines.value.latestProblem)
    }

    @Test
    fun clearingMakesTheNextLoggedLineTheFirstAgain() {
        val log = ConsoleLog(capacity = 10)
        val tick = ConsoleEntry.Log("Tick", source = null, isImportant = true)
        log.append(tick)
        log.append(tick)
        log.clear()
        assertEquals(null, log.lines.value.firstLogNumber)
        log.append(tick)
        assertEquals(2L, log.lines.value.firstLogNumber)
    }

    @Test
    fun consoleLinesAreComparedWithoutTheirLinesWhenTheyDifferOtherwise() {
        val lines = ConsoleLines(revision = 1, entries = listOf(line(1)))
        assertEquals(lines, ConsoleLines(revision = 1, entries = listOf(line(1))))
        assertEquals(lines.hashCode(), ConsoleLines(revision = 1, entries = listOf(line(1))).hashCode())
        assertNotEquals(lines, ConsoleLines(revision = 1, entries = listOf(line(2))))
        assertNotEquals(lines, ConsoleLines(revision = 2, entries = listOf(line(1))))
    }

    @Test
    fun aConsoleKeepsAtLeastOneLine() {
        assertTrue(runCatching { ConsoleLog(capacity = 0) }.exceptionOrNull() is IllegalArgumentException)
    }

    @Test
    fun aLineOfMegabytesIsCutBetweenItsCharacters() = listOf("", "a").forEach { start ->
        val log = ConsoleLog(capacity = 3)
        val text = start + "😀".repeat(1_500_000)
        log.append(ConsoleEntry.BuildOutput(text))
        val shown = log.texts().single()
        assertTrue(shown.length in 1_000..20_000, "${shown.length} characters are shown.")
        val (first, last) = shown.split("…")
        assertTrue(text.startsWith(first) && text.endsWith(last) && minOf(first.length, last.length) > 500)
        assertFalse(first.last().isHighSurrogate() || last.first().isLowSurrogate(), "Half a character is left at the cut.")
    }

    @Test
    fun everyKindOfLineIsKeptWithoutWhatIsMeantForATerminal() {
        val log = ConsoleLog(capacity = 10)
        fun entries(text: String) = listOf(
            ConsoleEntry.Status(WorkspaceStatus.SESSION_STOPPED, arguments = listOf(text)),
            ConsoleEntry.Problem(text, "Ball.kt:12", path = "Ball.kt", line = 12),
            ConsoleEntry.BuildOutput(text),
            ConsoleEntry.Log(text, source = "Ball", isImportant = true),
            ConsoleEntry.SessionFailure(text),
        )
        entries("\u001B[1;31mFAILED\u001B[0m in \u001B]8;;https://example.com\u0007Ball.kt\u001B]8;;\u0007").forEach(log::append)
        assertEquals(entries("FAILED in Ball.kt"), log.lines.value.entries)
        log.append(ConsoleEntry.BuildOutput("50%\r100%\r"))
        assertEquals(ConsoleEntry.BuildOutput("100%"), log.lines.value.entries.last())
    }

    @Test
    fun problemsAndRecordingsHoldWhatTheConsoleShows() = runBlocking {
        val log = ConsoleLog(capacity = 10)
        val (_, recorded) = log.record { log.append(ConsoleEntry.Problem("\u001B[31mType mismatch\u001B[0m", "Ball.kt:12")) }
        val shown = ConsoleEntry.Problem("Type mismatch", "Ball.kt:12")
        assertEquals(listOf<ConsoleEntry>(shown), recorded)
        assertEquals<Any?>(listOf(shown, shown), log.lines.value.let { listOf(it.latestProblem, it.firstProblem) })
    }

    @Test
    fun aTextOfManyLinesKeepsItsFirstAndLastOnesWholeAndTheAiIsToldMoreOfIt() = runBlocking {
        val log = ConsoleLog(capacity = 3)
        val lines = List(20_000) { "Line $it" }
        val problem = ConsoleEntry.Problem(lines.take(2_000).joinToString("\n"), location = null)
        val (_, recorded) = log.record {
            log.append(problem)
            log.append(ConsoleEntry.Log(lines.joinToString("\n"), source = null, isImportant = false))
        }
        val shown = (log.lines.value.entries.last() as ConsoleEntry.Log).message.lines()
        val cut = shown.indexOf("…")
        assertEquals(lines.take(cut) + "…" + lines.takeLast(shown.size - cut - 1), shown)
        assertTrue(cut > 100 && shown.size - cut > 100, "$cut of ${shown.size}")
        assertEquals<ConsoleEntry>(problem, recorded.first(), "told in full")
        assertTrue((recorded.last() as ConsoleEntry.Log).message.length < lines.sumOf { it.length }, "but not without end")
    }

    @Test
    fun aCarriageReturnBreaksTheLineOfWhatIsNoProgress() {
        val log = ConsoleLog(capacity = 10)
        fun entries(text: String) = listOf(
            ConsoleEntry.Problem(text, location = null),
            ConsoleEntry.Log(text, source = null, isImportant = false),
            ConsoleEntry.SessionFailure(text),
        )
        entries("Expected: a\rActual: b\r\nDone\r").forEach(log::append)
        assertEquals(entries("Expected: a\nActual: b\nDone"), log.lines.value.entries)
    }

    @Test
    fun anActionsRecordingIsBoundedHoweverMuchTheGamePrints() = runBlocking {
        val log = ConsoleLog(capacity = 3)
        val problem = ConsoleEntry.Problem("Type mismatch", "Ball.kt:12")
        fun dump(number: Int) = ConsoleEntry.Log("$number ".repeat(5_000), source = null, isImportant = false)
        val (_, recorded) = log.record {
            repeat(200) { log.append(if (it == 100) problem else dump(it)) }
        }
        assertEquals(listOf<ConsoleEntry>(dump(0), dump(199)), listOf(recorded.first(), recorded.last()))
        assertTrue(problem in recorded)
        assertTrue(recorded.filterIsInstance<ConsoleEntry.Log>().sumOf { it.message.length } <= 100_000)
    }
}
