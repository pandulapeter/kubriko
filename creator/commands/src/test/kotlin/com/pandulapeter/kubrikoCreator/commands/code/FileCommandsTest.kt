/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands.code

import com.pandulapeter.kubrikoCreator.actors.GeneratedCodeLocation
import com.pandulapeter.kubrikoCreator.actors.GeneratedNames
import com.pandulapeter.kubrikoCreator.actors.NameProblem
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.assertRoundTrip
import com.pandulapeter.kubrikoCreator.commands.blockTypesController
import com.pandulapeter.kubrikoCreator.commands.commandContext
import com.pandulapeter.kubrikoCreator.console.ConsoleEntry
import com.pandulapeter.kubrikoCreator.project.ResourceScanner
import com.pandulapeter.kubrikoCreator.testing.FakeBlockTypeRepository
import com.pandulapeter.kubrikoCreator.testing.testDirectory
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assume.assumeTrue
import java.io.File
import java.io.RandomAccessFile
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class FileCommandsTest {
    private val root = testDirectory()
    private val reported = mutableListOf<ConsoleEntry>()

    private fun write(path: String, text: String) = File(root, path).apply { parentFile.mkdirs() }.writeText(text)

    private fun textAt(path: String) = File(root, path).takeIf { it.isFile }?.readText()

    /**
     * The project's files as they are now, which commands know as the last scan's.
     */
    private fun TestScope.scanned(): CommandContext = commandContext(rootDirectory = root, resources = ResourceScanner.scan(root), report = { reported += it })

    @Test
    fun aFileIsCreatedAndTheUndoLeavesWhatWasWrittenSince() = runTest {
        val context = scanned()
        assertEquals("package game\n\n", context.assertRoundTrip(Invocation(CreateFile, CreateFile.Input(GAME, "package game\n\n"))) { textAt(GAME) })
        File(root, GAME).delete()
        val undo = assertNotNull(CreateFile.apply(context, CreateFile.Input(GAME, "package game\n\n")).inverse)
        write(GAME, "package game\n\nclass Game\n")
        assertEquals(Rejection(CommandProblem.CODE_CHANGED, GAME), undo.apply(context).failure)
        assertEquals("package game\n\nclass Game\n", textAt(GAME))
    }

    @Test
    fun nothingIsCreatedOverAFileNorUnderANameThatCantBeUsed() = runTest {
        write("notes.txt", "mine")
        val context = scanned()
        assertEquals(Rejection(CommandProblem.FILE_TAKEN, "Notes.txt"), CreateFile.validate(context, CreateFile.Input("Notes.txt", "")))
        assertEquals(Rejection(NameProblem.FILE_NOT_TEXT), CreateFile.validate(context, CreateFile.Input("notes", "")))
        assertEquals(Rejection(NameProblem.FILE_FIRST_CHARACTER), CreateFile.validate(context, CreateFile.Input("../notes.txt", "")))
        write("since.txt", "theirs")
        assertNull(CreateFile.validate(context, CreateFile.Input("since.txt", "")))
        assertEquals(Rejection(CommandProblem.FILE_TAKEN, "since.txt"), CreateFile.apply(context, CreateFile.Input("since.txt", "")).failure)
        assertEquals("theirs", textAt("since.txt"))
    }

    @Test
    fun aRenamedFileKeepsWhatIsInItAndTheUndoPutsItBack() = runTest {
        write(GAME, "class Game\r\n")
        val context = scanned()
        val undo = assertNotNull(RenameFile.apply(context, RenameFile.Input(GAME, LOOP)).inverse)
        assertNull(textAt(GAME))
        assertEquals("class Game\r\n", textAt(LOOP))
        assertEquals(LOOP, context.movedFiles.whereIs(GAME))
        assertNull(undo.apply(context).failure)
        assertEquals("class Game\r\n", textAt(GAME))
        assertNull(textAt(LOOP))
        assertNull(context.movedFiles.whereIs(GAME))
    }

    @Test
    fun aFileIsRenamedToAnotherCaseOfItsNameButNeverOntoAnother() = runTest {
        write(GAME, "class Game")
        write(LOOP, "class Loop")
        val context = scanned()
        assertEquals(Rejection(CommandProblem.FILE_TAKEN, LOOP), RenameFile.validate(context, RenameFile.Input(GAME, LOOP)))
        assertEquals(Rejection(CommandProblem.FILE_TAKEN, LOOP), RenameFile.apply(context, RenameFile.Input(GAME, LOOP)).failure)
        assertEquals(Rejection(CommandProblem.FILE_MISSING, "src/Gone.kt"), RenameFile.validate(context, RenameFile.Input("src/Gone.kt", "src/Here.kt")))
        assertNull(RenameFile.validate(context, RenameFile.Input(GAME, "src/main/kotlin/game/GAME.kt")))
        assertNull(RenameFile.apply(context, RenameFile.Input(GAME, "src/main/kotlin/game/GAME.kt")).failure)
        assertEquals(setOf("GAME.kt", "Loop.kt"), File(root, "src/main/kotlin/game").list()?.toSet())
        assertEquals(RenameFile.apply(context, RenameFile.Input(LOOP, LOOP)).isUnchanged, true)
    }

    @Test
    fun thePagesMentioningARenamedFileFollowItAndAFileNamingItsClassIsTold() = runTest {
        write("src/main/kotlin/game/Main.kt", "package game\n\nfun main() = Unit")
        write("build.gradle.kts", "application { mainClass = \"game.MainKt\" }\n")
        write("gradle.properties", "other=DomainKt\n")
        write("screenplay/start.md", "The game starts in [Main](../src/main/kotlin/game/Main.kt).\n")
        val context = scanned()
        val undo = assertNotNull(RenameFile.apply(context, RenameFile.Input("src/main/kotlin/game/Main.kt", "src/main/kotlin/game/Desktop.kt")).inverse)
        assertEquals(true, textAt("screenplay/start.md")?.contains("(../src/main/kotlin/game/Desktop.kt)"))
        assertEquals(
            listOf<ConsoleEntry>(ConsoleEntry.Status(CommandProblem.FILE_CLASS_NAMED, isError = true, arguments = listOf("build.gradle.kts", "MainKt", "DesktopKt"))),
            reported.toList(),
        )
        assertNull(undo.apply(context).failure)
        assertEquals("The game starts in [Main](../src/main/kotlin/game/Main.kt).\n", textAt("screenplay/start.md"))
        assertEquals(1, reported.size)
    }

    @Test
    fun aDeletedFileComesBackWithItsBytesButNeverOverAnother() = runTest {
        val bytes = byteArrayOf(0, 1, -1, 13, 10)
        File(root, "data.bin").writeBytes(bytes)
        val context = scanned()
        val undo = assertNotNull(DeleteFile.apply(context, DeleteFile.Input("data.bin")).inverse)
        assertFalse(File(root, "data.bin").exists())
        val redo = assertNotNull(undo.apply(context).inverse)
        assertContentEquals(bytes, File(root, "data.bin").readBytes())
        assertNull(redo.apply(context).failure)
        write("data.bin", "another")
        assertEquals(Rejection(CommandProblem.FILE_TAKEN, "data.bin"), undo.apply(context).failure)
        assertEquals("another", textAt("data.bin"))
        assertEquals(Rejection(CommandProblem.FILE_MISSING, "gone.txt"), DeleteFile.apply(context, DeleteFile.Input("gone.txt")).failure)
    }

    @Test
    fun theOtherTextFilesAreThoseTheCodeEditorOpens() = runTest {
        write(GAME, "class Game")
        write("notes.md", "Notes")
        write("gradle.properties", "a=1\r\n")
        write("data.bin", "a")
        val location = GeneratedCodeLocation("src/main/kotlin", "game")
        write(location.generatedPathOf(GeneratedNames.TEXTS), "<resources />")
        val context = commandContext(
            rootDirectory = root,
            resources = ResourceScanner.scan(root),
            blockTypes = blockTypesController(repository = FakeBlockTypeRepository(emptyList(), codeLocation = location)),
        )
        assertEquals(mapOf("gradle.properties" to "a=1\n"), context.otherTextFiles())
        write("gradle.properties", "a=22\n")
        assertEquals(mapOf("gradle.properties" to "a=22\n"), context.otherTextFiles())
    }

    /**
     * The files known here stay those of the first scan, as they are until the next one is done.
     */
    @Test
    fun aDeletionAndARenameAreUndoneRightAway() = runTest {
        write(GAME, "class Game")
        assertEquals(emptyList(), scanned().assertRoundTrip(Invocation(DeleteFile, DeleteFile.Input(GAME))) { listOfNotNull(textAt(GAME)) })
        write(GAME, "class Game")
        assertEquals("class Game", scanned().assertRoundTrip(Invocation(RenameFile, RenameFile.Input(GAME, LOOP))) { textAt(LOOP) })
    }

    @Test
    fun aScriptThatIsDeletedComesBackExecutable() = runTest {
        write("gradlew", "echo")
        assumeTrue(File(root, "gradlew").setExecutable(true) && !File(root, "gradle.properties").apply { writeText("") }.canExecute())
        val undo = assertNotNull(DeleteFile.apply(scanned(), DeleteFile.Input("gradlew")).inverse)
        undo.apply(scanned())
        assertTrue(File(root, "gradlew").canExecute())
    }

    @Test
    fun aFileTooLargeToBringBackStays() = runTest {
        RandomAccessFile(File(root, "video.bin"), "rw").use { it.setLength(DeleteFile.MAXIMUM_LENGTH + 1) }
        assertEquals(Rejection(CommandProblem.FILE_TOO_LARGE_TO_DELETE, "video.bin"), DeleteFile.apply(scanned(), DeleteFile.Input("video.bin")).failure)
        assertTrue(File(root, "video.bin").exists())
    }

    @Test
    fun aFileNamingTheClassOfAnotherPackageIsNotTold() = runTest {
        write("web/src/main/kotlin/Main.kt", "package game.web\n\nfun main() = Unit")
        write("desktop/build.gradle.kts", "application { mainClass = \"game.desktop.MainKt\" }\n")
        assertNull(RenameFile.apply(scanned(), RenameFile.Input("web/src/main/kotlin/Main.kt", "web/src/main/kotlin/WebMain.kt")).failure)
        assertEquals(emptyList(), reported.toList())
    }

    private companion object {
        const val GAME = "src/main/kotlin/game/Game.kt"
        const val LOOP = "src/main/kotlin/game/Loop.kt"
    }
}
