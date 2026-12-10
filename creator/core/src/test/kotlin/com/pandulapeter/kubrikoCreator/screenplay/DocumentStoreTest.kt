/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.screenplay

import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import com.pandulapeter.kubrikoCreator.project.OwnWrites
import com.pandulapeter.kubrikoCreator.testing.testDirectory
import java.io.File
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(EditorMutation::class)
class DocumentStoreTest {
    private val root = testDirectory()
    private val store = DocumentStore(root, OwnWrites()).apply { refresh(listOf("README.md", "docs/guide.md")) }
    private val scanned = store.revision.value

    @Test
    fun onlyTheScannedDocumentsAreKnown() {
        assertTrue(store.isKnown("docs/guide.md"))
        assertFalse(store.isKnown("notes.md"))
        assertEquals(listOf("README.md", "docs/guide.md"), store.paths())
    }

    @Test
    fun aWriteKeepsTheFilesLineBreaksAndRaisesTheRevision() {
        File(root, "README.md").writeText("# Game\r\n\r\nOld.\r\n")
        store.write("README.md", "# Game\n\nNew.\n")
        assertEquals("# Game\r\n\r\nNew.\r\n", File(root, "README.md").readText())
        assertEquals(scanned + 1, store.revision.value)
        assertEquals(0, store.structureRevision.value)
        assertEquals("# Game\r\n\r\nNew.\r\n", store.read("README.md"))
        assertNull(store.read("missing.md"))
    }

    @Test
    fun aFileThatIsntUtf8TextIsNeitherReadNorWrittenButDeletedAndRestoredByItsBytes() {
        val latin1 = "# Café\n".toByteArray(Charsets.ISO_8859_1)
        File(root, "README.md").writeBytes(latin1)
        assertNull(store.read("README.md"))
        assertFailsWith<IOException> { store.write("README.md", "# Game\n") }
        assertContentEquals(latin1, File(root, "README.md").readBytes())
        assertEquals(scanned, store.revision.value)
        assertContentEquals(latin1, store.readBytes("README.md"))
        store.delete("README.md")
        assertNull(store.readBytes("README.md"))
        assertFalse(store.isKnown("README.md"))
        assertTrue(store.restore("README.md", latin1))
        assertContentEquals(latin1, File(root, "README.md").readBytes())
        assertTrue(store.isKnown("README.md"))
        assertFalse(store.restore("README.md", byteArrayOf(0x23)))
        assertContentEquals(latin1, File(root, "README.md").readBytes())
    }

    @Test
    fun creatingAndDeletingKnowsThePathAtOnceAndAsksForAScan() {
        assertTrue(store.create("docs/new/combat.md", "# Combat\r\n"))
        assertEquals("# Combat\r\n", File(root, "docs/new/combat.md").readText())
        assertTrue(store.isKnown("docs/new/combat.md"))
        assertEquals(1, store.structureRevision.value)
        assertFalse(store.create("docs/new/combat.md", "Other"))
        assertEquals("# Combat\r\n", File(root, "docs/new/combat.md").readText())
        store.delete("docs/new/combat.md")
        assertFalse(File(root, "docs/new/combat.md").exists())
        assertTrue(File(root, "docs/new").isDirectory)
        assertFalse(store.isKnown("docs/new/combat.md"))
        assertEquals(2, store.structureRevision.value)
    }

    @Test
    fun aMoveCreatesTheFoldersItNeedsAndNeverReplacesAFile() {
        File(root, "docs").mkdirs()
        File(root, "docs/guide.md").writeText("# Guide\n")
        assertTrue(store.move("docs/guide.md", "screenplay/guide.md"))
        assertEquals("# Guide\n", File(root, "screenplay/guide.md").readText())
        assertFalse(File(root, "docs/guide.md").exists())
        assertEquals(listOf("README.md"), store.paths())
        File(root, "README.md").writeText("# Game\n")
        assertFalse(store.move("README.md", "screenplay/guide.md"))
        assertEquals("# Guide\n", File(root, "screenplay/guide.md").readText())
        assertTrue(File(root, "README.md").isFile)
        assertTrue(store.move("screenplay/guide.md", "docs/guide.md"))
        assertEquals(listOf("README.md", "docs/guide.md"), store.paths())
    }

    @Test
    fun aMoveChangingOnlyTheCaseRenamesTheFile() {
        File(root, "docs").mkdirs()
        File(root, "docs/guide.md").writeText("# Guide\n")
        assertTrue(store.move("docs/guide.md", "docs/Guide.md"))
        assertEquals(listOf("Guide.md"), File(root, "docs").list()?.toList())
        assertEquals(listOf("README.md", "docs/Guide.md"), store.paths())
    }

    @Test
    fun aScanRaisesTheRevisionOnlyWhenThePathsChanged() {
        store.refresh(listOf("README.md", "docs/guide.md"))
        assertEquals(scanned, store.revision.value)
        store.refresh(listOf("README.md"))
        assertEquals(scanned + 1, store.revision.value)
        assertFalse(store.isKnown("docs/guide.md"))
    }

    @Test
    fun aScanThatStartedBeforeAnOwnChangeKeepsIt() {
        val ownWrites = OwnWrites()
        val store = DocumentStore(root, ownWrites).apply { refresh(listOf("README.md")) }
        val scannedAt = ownWrites.generation
        store.create("docs/combat.md", "# Combat\n")
        store.delete("README.md")
        store.refresh(listOf("README.md"), scannedAt)
        assertEquals(listOf("docs/combat.md"), store.paths())
        File(root, "docs/combat.md").delete()
        store.refresh(emptyList(), ownWrites.generation)
        assertEquals(emptyList(), store.paths(), "A scan after the own changes is taken as it is")
    }

    @Test
    fun aChangeOutsideRaisesTheRevision() {
        store.onChangedOutside()
        assertEquals(scanned + 1, store.revision.value)
    }
}
