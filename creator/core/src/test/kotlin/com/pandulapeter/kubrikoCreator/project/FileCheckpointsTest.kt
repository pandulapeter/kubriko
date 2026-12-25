/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.project

import com.pandulapeter.kubrikoCreator.foundation.writeBytesAtomically
import com.pandulapeter.kubrikoCreator.testing.withoutListing
import com.pandulapeter.kubrikoCreator.testing.withoutOpening
import com.pandulapeter.kubrikoCreator.testing.withoutSearching
import java.io.File
import java.io.IOException
import kotlin.concurrent.thread
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class FileCheckpointsTest {
    private val root = createTempDirectory().toFile()
    private val checkpoints = FileCheckpoints(root, File(root, ".kubriko/local/checkpoints"))

    private fun file(path: String) = File(root, path)

    private fun write(path: String, text: String) = file(path).apply { parentFile.mkdirs() }.writeText(text)

    /**
     * In two steps, since one that only changes letter case may do nothing.
     */
    private fun rename(path: String, newPath: String) {
        assertTrue(file(path).renameTo(file("between")))
        assertTrue(file("between").renameTo(file(newPath)))
        assertTrue(file(newPath).name in file(newPath).parentFile.list().orEmpty())
    }

    @AfterTest
    fun tearDown() {
        root.deleteRecursively()
    }

    @Test
    fun whatIntelliJsRunConfigurationsHoldIsComparedButNeverPutBack() {
        fun workspace(value: String, rest: String) = write(
            ".idea/workspace.xml",
            """<project><component name="Tabs">$rest</component><component name="RunManager">
                <configuration name="Clicked" temporary="true"><option value="$rest" /></configuration>
                <configuration name="Cheats" type="GradleRunConfiguration"><option value="-Pcheats=$value" /></configuration>
            </component></project>""",
        )
        workspace("false", rest = "1")
        write(".idea/runConfigurations/Game.xml", "<component />")
        write(".idea/misc.xml", "<project />")
        val before = checkpoints.take()
        workspace("false", rest = "2")
        write(".idea/misc.xml", "<project></project>")
        assertEquals(emptyList(), before.runConfigurationChangesUntil(checkpoints.takeForComparing()))
        workspace("true", rest = "2")
        file(".idea/runConfigurations/Game.xml").delete()
        write(".idea/runConfigurations/Other.xml", "<component />")
        val after = checkpoints.take()
        listOf(before, before.forComparing(), checkpoints.keepOnly(before, emptySet())).forEach { from ->
            assertEquals(listOf(".idea/runConfigurations/Game.xml", ".idea/runConfigurations/Other.xml", ".idea/workspace.xml"), from.runConfigurationChangesUntil(after))
        }
        assertEquals(emptyList(), before.changesUntil(after))
        assertEquals(emptyList(), checkpoints.restore(before, after))
        assertTrue(file(".idea/runConfigurations/Other.xml").exists())
    }

    @Test
    fun aConfigurationThatCantBeToldFromTheRestOfTheWorkspaceCountsAsAWhole() {
        write(".idea/workspace.xml", "<project><configuration name=\"a\"><option value=\"1\" /></project>")
        val before = checkpoints.takeForComparing()
        write(".idea/workspace.xml", "<project><configuration name=\"a\"><option value=\"2\" /></project>")
        assertEquals(listOf(".idea/workspace.xml"), before.runConfigurationChangesUntil(checkpoints.takeForComparing()))
    }

    @Test
    fun aConfigurationHiddenBehindACommentStillCounts() {
        val before = checkpoints.takeForComparing()
        write(".idea/workspace.xml", "<project><component name=\"RunManager\"></component></project>")
        val without = checkpoints.takeForComparing()
        write(
            ".idea/workspace.xml",
            """<?xml version="1.0"?><project><component name="RunManager"><!-- <configuration temporary="true"> --><configuration name="Cheats"><option value="1" /></configuration></component></project>""",
        )
        listOf(before, without).forEach { assertEquals(listOf(".idea/workspace.xml"), it.runConfigurationChangesUntil(checkpoints.takeForComparing())) }
    }

    @Test
    fun whatChangedIsPutBackByteForByte() {
        write("src/Game.kt", "a\r\nb")
        write("deleted.txt", "gone")
        file("image.png").writeBytes(byteArrayOf(0, -1, 13, 10))
        val before = checkpoints.take()
        write("src/Game.kt", "changed")
        file("deleted.txt").delete()
        file("image.png").writeBytes(byteArrayOf(1))
        write("new/file.txt", "new")
        val after = checkpoints.take()
        assertEquals(listOf("deleted.txt", "image.png", "new/file.txt", "src/Game.kt"), before.changesUntil(after))
        assertEquals(emptyList(), checkpoints.restore(before, after))
        assertEquals("a\r\nb", file("src/Game.kt").readText())
        assertEquals("gone", file("deleted.txt").readText())
        assertContentEquals(byteArrayOf(0, -1, 13, 10), file("image.png").readBytes())
        assertFalse(file("new/file.txt").exists())
        assertEquals(emptyList(), before.changesUntil(checkpoints.take()))
    }

    @Test
    fun aFileIsCoveredWhereACheckpointHoldsIt() {
        listOf("src/Game.kt", "src/build/Game.kt", "new/file.txt", file("src/Game.kt").path, file("src/Game.kt").canonicalPath, "src/../Game.kt").forEach { assertTrue(checkpoints.covers(it), it) }
        listOf("node_modules/a/b.js", "app/build/Game.class", ".gradle/tool.jar", "kotlin-js-store/yarn.lock", ".kubriko/local/notes.txt", "../other/Game.kt", "src/../build/Game.kt", File(root.parentFile, "Game.kt").path)
            .forEach { assertFalse(checkpoints.covers(it), it) }
    }

    @Test
    fun onlyWhatIsPutBackIsForcedToTheDisk() {
        val writes = mutableListOf<Pair<File, Boolean>>()
        val checkpoints = FileCheckpoints(root, File(root, ".kubriko/local/checkpoints")) { file, content, isDurable ->
            writes += file to isDurable
            file.writeBytesAtomically(content, isDurable = isDurable)
        }
        write("a.txt", "a")
        write("b.txt", "b")
        val before = checkpoints.take()
        write("a.txt", "changed")
        val after = checkpoints.take()
        assertEquals(listOf(false, false, false), writes.map { it.second })
        writes.clear()
        checkpoints.restore(before, after)
        assertEquals(listOf(file("a.txt") to true), writes)
        assertEquals("a", file("a.txt").readText())
    }

    @Test
    fun whatCannotBeReadAtEitherMomentIsLeftAloneWhileTheRestIsPutBack() {
        listOf("unlisted/a.txt", "unsearched/a.txt", "unopened.txt", "b.txt").forEach { write(it, "before") }
        lateinit var before: FileCheckpoint
        withoutListing(file("unlisted")) { withoutSearching(file("unsearched"), "a.txt") { withoutOpening(file("unopened.txt")) { before = checkpoints.take() } } }
        assertEquals(setOf("unlisted", "unsearched/a.txt", "unopened.txt"), before.unreadPaths)
        assertEquals(setOf("unlisted", "unsearched/a.txt"), before.unknownPaths)
        write("b.txt", "after")
        val after = checkpoints.take()
        assertEquals(emptySet(), after.unreadPaths)
        assertEquals(listOf("unlisted", "unopened.txt", "unsearched/a.txt"), before.unreadChangesUntil(after))
        assertEquals(listOf("b.txt"), before.changesUntil(after))
        assertEquals(setOf("unlisted", "unsearched/a.txt", "unopened.txt"), checkpoints.restore(before, after).toSet())
        listOf("unlisted/a.txt", "unsearched/a.txt", "unopened.txt", "b.txt").forEach { assertEquals("before", file(it).readText(), it) }
    }

    @Test
    fun aFileThatCanNeverBeReadChangesWithItsSizeAndTime() {
        val file = file("locked.txt")
        write("locked.txt", "before")
        withoutOpening(file) {
            val before = checkpoints.take()
            write("b.txt", "new")
            val after = checkpoints.take()
            assertEquals(emptyList(), before.unreadChangesUntil(after))
            assertEquals(emptyList(), checkpoints.restore(before, after))
            file.setReadable(true)
            assertTrue(file.setLastModified(file.lastModified() + 2_000))
            file.setReadable(false)
            val changed = checkpoints.take()
            assertEquals(listOf("locked.txt"), before.unreadChangesUntil(changed))
            assertEquals(emptyList(), before.changesUntil(changed))
            assertEquals(listOf("locked.txt"), checkpoints.restore(before, changed))
        }
    }

    @Test
    fun filesAreComparedByWhatTheyHoldWithoutKeepingIt() {
        write("a.txt", "a")
        write("same.txt", "same")
        val before = checkpoints.takeForComparing()
        assertFalse(file(".kubriko").exists())
        assertEquals(emptyList(), before.changesUntil(checkpoints.takeForComparing()))
        write("a.txt", "b")
        write("b.txt", "new")
        assertTrue(file("same.txt").setLastModified(file("same.txt").lastModified() + 2_000))
        assertEquals(listOf("a.txt", "b.txt"), before.changesUntil(checkpoints.takeForComparing()))
        assertFalse(file(".kubriko").exists())
    }

    @Test
    fun aFileWrittenAgainAtTheSameTimeWithTheSameLengthIsSeenToChange() {
        write("a.txt", "a")
        val time = file("a.txt").lastModified()
        val before = checkpoints.take()
        val compared = checkpoints.takeForComparing()
        write("a.txt", "b")
        assertTrue(file("a.txt").setLastModified(time))
        assertEquals(listOf("a.txt"), compared.changesUntil(checkpoints.takeForComparing()))
        assertEquals(listOf("a.txt"), before.changesUntil(checkpoints.take()))
    }

    @Test
    fun aFileOnlyComparedBeforeIsKeptByTheNextCheckpoint() {
        write("a.txt", "a")
        assertTrue(file("a.txt").setLastModified(System.currentTimeMillis() - 60_000))
        val compared = checkpoints.takeForComparing()
        val before = checkpoints.take()
        assertEquals(emptyList(), compared.changesUntil(before))
        write("a.txt", "longer")
        assertEquals(emptyList(), checkpoints.restore(before, checkpoints.take()))
        assertEquals("a", file("a.txt").readText())
    }

    @Test
    fun aFileOrFolderCaughtWhileItIsRenamedIsKeptUnderItsName() {
        write("pages/.boss.md.1a2b3c4d.renaming.creator-write.tmp", "boss")
        write(".enemies.1a2b3c4d.renaming.creator-write.tmp/Bat.json", "bat")
        write("pages/.new.md.1a2b3c4d.creator-write.tmp", "half")
        val before = checkpoints.take()
        assertTrue(file("pages/.boss.md.1a2b3c4d.renaming.creator-write.tmp").renameTo(file("pages/Boss.md")))
        assertTrue(file(".enemies.1a2b3c4d.renaming.creator-write.tmp").renameTo(file("Enemies")))
        val after = checkpoints.take()
        assertEquals(listOf("Enemies/Bat.json", "enemies/Bat.json", "pages/Boss.md", "pages/boss.md"), before.changesUntil(after))
        assertEquals("boss", checkpoints.contentAt(before, "pages/boss.md")?.decodeToString())
        assertEquals(emptyList(), checkpoints.restore(before, after))
        assertEquals("boss", file("pages/boss.md").readText())
        assertEquals("bat", file("enemies/Bat.json").readText())
    }

    @Test
    fun aFileRenamedWhileTheProjectIsWalkedIsNotMissing() {
        val names = listOf("a.txt", "b.txt")
        names.forEach { write(it, it) }
        var isRenamed = false
        val checkpoints = FileCheckpoints(root, File(root, ".kubriko/local/checkpoints")) { target, content, isDurable ->
            target.writeBytesAtomically(content, isDurable = isDurable)
            if (!isRenamed) assertTrue(file((names - content.decodeToString()).single()).renameTo(file("later.txt")))
            isRenamed = true
        }
        val checkpoint = checkpoints.take()
        assertTrue("later.txt" in checkpoint)
        assertEquals(emptyList(), checkpoint.changesUntil(checkpoints.take()))
    }

    @Test
    fun aFolderNeverReadIsntCountedAsLeftAlone() {
        write("unlisted/a.txt", "a")
        write("b.txt", "before")
        withoutListing(file("unlisted")) {
            val before = checkpoints.take()
            write("b.txt", "after")
            assertEquals(emptyList(), checkpoints.restore(before, checkpoints.take()))
        }
        assertEquals("before", file("b.txt").readText())
    }

    @Test
    fun aProjectFolderThatCannotBeListedFailsTheCheckpoint() {
        write("a.txt", "a")
        checkpoints.take()
        withoutListing(root) { assertFailsWith<IOException> { checkpoints.take() } }
    }

    @Test
    fun whatChangedSinceOrIsExcludedIsLeftAlone() {
        listOf("turn", "later", "users").forEach { write("$it.txt", "before") }
        val before = checkpoints.take()
        listOf("turn", "later", "users").forEach { write("$it.txt", "changed") }
        val after = checkpoints.take()
        write("later.txt", "changed again")
        assertEquals(listOf("later.txt", "users.txt"), checkpoints.restore(before, after, excluded = setOf("users.txt")))
        assertEquals(listOf("before", "changed again", "changed"), listOf("turn", "later", "users").map { file("$it.txt").readText() })
    }

    @Test
    fun aFolderThatIsGoneIsNeitherKeptNorBroughtBack() {
        val away = File(root.path + "-away")
        try {
            assertTrue(root.renameTo(away))
            assertFailsWith<ProjectFolderGoneException> { checkpoints.take() }
            assertFalse(root.exists())
        } finally {
            away.renameTo(root)
        }
        write("deleted.txt", "gone")
        val before = checkpoints.take()
        file("deleted.txt").delete()
        val after = checkpoints.take()
        assertTrue(root.deleteRecursively())
        assertFailsWith<ProjectFolderGoneException> { checkpoints.restore(before, after) }
        assertFalse(root.exists())
    }

    @Test
    fun aFileOrFolderRenamedOnlyByLetterCaseGetsItsNameBack() {
        write("pages/boss.md", "before")
        write("enemies/bat.md", "bat")
        val before = checkpoints.take()
        rename("pages/boss.md", "pages/Boss.md")
        file("pages/Boss.md").writeText("after")
        rename("enemies", "Enemies")
        val after = checkpoints.take()
        assertEquals(emptyList(), checkpoints.restore(before, after))
        assertEquals(emptyList(), before.changesUntil(checkpoints.take()))
    }

    @Test
    fun aFileRenamedOnlyByLetterCaseAndChangedSinceKeepsWhatItHolds() {
        write("boss.md", "before")
        val before = checkpoints.take()
        rename("boss.md", "Boss.md")
        val after = checkpoints.take()
        file("Boss.md").writeText("the user's")
        assertContains(checkpoints.restore(before, after), "Boss.md")
        assertEquals("the user's", file("Boss.md").readText())
    }

    @Test
    fun aFileThatCantBePutBackIsLeftAndTheRestIsStillRestored() {
        write("a/blocked.txt", "before")
        write("kept.txt", "before")
        val before = checkpoints.take()
        file("a").deleteRecursively()
        write("kept.txt", "after")
        write("new.txt", "new")
        val after = checkpoints.take()
        write("a", "a file where the folder was")
        assertEquals(setOf("a/blocked.txt", "new.txt"), checkpoints.restore(before, after).toSet())
        assertEquals("before", file("kept.txt").readText())
        assertEquals("new", file("new.txt").readText(), "It may be all that is left of the file that couldn't be put back.")
    }

    @Test
    fun withoutWhatWasKeptNothingIsLost() {
        write("old.txt", "text")
        val before = checkpoints.take()
        assertTrue(file("old.txt").renameTo(file("new.txt")))
        val after = checkpoints.take()
        file(".kubriko/local/checkpoints").deleteRecursively()
        assertEquals(setOf("old.txt", "new.txt"), checkpoints.restore(before, after).toSet())
        assertEquals("text", file("new.txt").readText())
    }

    private fun storedContents() = file(".kubriko/local/checkpoints").walk().filter { it.isFile && it.name != ".gitignore" }.map { it.readText() }.toSet()

    @Test
    fun aReleasedCheckpointsContentIsDeletedByTheNextTake() {
        write("a.txt", "first")
        val first = checkpoints.take()
        write("a.txt", "second")
        checkpoints.take()
        assertEquals(setOf("first", "second"), storedContents())
        checkpoints.release(first)
        checkpoints.release(first)
        checkpoints.take()
        assertEquals(setOf("second"), storedContents())
    }

    @Test
    fun contentStillKnownIsKeptAfterItsCheckpointIsReleased() {
        write("a.txt", "same")
        // A file written a moment ago is read again, so its content wouldn't have to be known.
        assertTrue(file("a.txt").setLastModified(System.currentTimeMillis() - 60_000))
        checkpoints.release(checkpoints.take())
        val before = checkpoints.take()
        assertEquals(setOf("same"), storedContents())
        write("a.txt", "changed")
        assertEquals(emptyList(), checkpoints.restore(before, checkpoints.take()))
        assertEquals("same", file("a.txt").readText())
    }

    @Test
    fun restoringFromAnUnreleasedCheckpointStillWorks() {
        write("a.txt", "shared")
        val released = checkpoints.take()
        val kept = checkpoints.take()
        checkpoints.release(released)
        write("a.txt", "changed")
        val after = checkpoints.take()
        checkpoints.take()
        assertEquals(emptyList(), checkpoints.restore(kept, after))
        assertEquals("shared", file("a.txt").readText())
    }

    @Test
    fun releasingWhileATakeRunsDoesNotWaitForIt() {
        write("a.txt", "text")
        val checkpoint = checkpoints.take()
        // The monitor take holds for its whole walk.
        synchronized(checkpoints) {
            val releasing = thread { checkpoints.release(checkpoint) }
            releasing.join(10_000)
            assertFalse(releasing.isAlive)
        }
    }

    @Test
    fun aComparingCopyNeverHoldsContent() {
        write("a.txt", "text")
        val checkpoint = checkpoints.take()
        val copy = checkpoint.forComparing()
        assertEquals(emptyList(), copy.changesUntil(checkpoint))
        assertFailsWith<IllegalArgumentException> { checkpoints.contentAt(copy, "a.txt") }
        assertFailsWith<IllegalArgumentException> { checkpoints.restore(copy, checkpoint) }
        checkpoints.release(copy)
        write("a.txt", "changed")
        checkpoints.take()
        checkpoints.take()
        assertEquals("text", checkpoints.contentAt(checkpoint, "a.txt")?.decodeToString())
    }

    @Test
    fun buildFoldersAreNotKept() {
        write("build/out.txt", "a")
        val before = checkpoints.take()
        write("build/out.txt", "b")
        assertEquals(emptyList(), before.changesUntil(checkpoints.take()))
    }

    @Test
    fun onlyFilesWrittenAMomentAgoAreReadAgainNotThoseDatedAhead() {
        val now = System.currentTimeMillis()
        mapOf("old.txt" to now - 60_000, "ahead.txt" to now + 3_600_000, "new.txt" to now).forEach { (name, time) ->
            write(name, "text")
            assertTrue(file(name).setLastModified(time))
        }
        val reads = ArrayList<String>()
        fun checkpoints() = FileCheckpoints(root, File(root, ".kubriko/local/checkpoints"), currentTimeMillis = { now }, readFile = { it.readBytes().also { _ -> reads += it.name } })
        listOf(checkpoints().let { { it.take() } }, checkpoints().let { { it.takeForComparing() } }).forEach { take ->
            val first = take()
            assertEquals(setOf("ahead.txt", "new.txt", "old.txt"), reads.toSet())
            reads.clear()
            assertEquals(emptyList(), first.changesUntil(take()))
            assertEquals(listOf("new.txt"), reads)
            reads.clear()
        }
    }

    @Test
    fun aFileDatedAheadIsReadAgainOnceThatTimeComes() {
        val time = System.currentTimeMillis() + 60_000
        var now = time - 30_000
        val checkpoints = FileCheckpoints(root, File(root, ".kubriko/local/checkpoints"), currentTimeMillis = { now })
        write("a.txt", "early")
        assertTrue(file("a.txt").setLastModified(time))
        val before = checkpoints.take()
        now = time
        write("a.txt", "later")
        assertTrue(file("a.txt").setLastModified(time))
        assertEquals(listOf("a.txt"), before.changesUntil(checkpoints.take()))
        assertEquals(listOf("a.txt"), before.changesUntil(checkpoints.takeForComparing()))
    }
}
