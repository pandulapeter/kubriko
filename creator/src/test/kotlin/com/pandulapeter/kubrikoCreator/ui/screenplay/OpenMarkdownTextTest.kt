/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.screenplay

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.pandulapeter.kubrikoCreator.commands.screenplay.CreateDocument
import com.pandulapeter.kubrikoCreator.commands.screenplay.CreatePage
import com.pandulapeter.kubrikoCreator.commands.screenplay.EditDocument
import com.pandulapeter.kubrikoCreator.commands.screenplay.EditPage
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import com.pandulapeter.kubrikoCreator.screenplay.DocumentStore
import com.pandulapeter.kubrikoCreator.screenplay.MovedFiles
import com.pandulapeter.kubrikoCreator.screenplay.ScreenplayStore
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.testDirectory
import com.pandulapeter.kubrikoCreator.testing.uiTest
import com.pandulapeter.kubrikoCreator.workspace.WorkspaceSelection
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

@OptIn(ExperimentalTestApi::class, EditorMutation::class)
class OpenMarkdownTextTest {
    private val root = testDirectory()
    private val movedFiles = MovedFiles()
    private val screenplay = ScreenplayStore(root, movedFiles = movedFiles)
    private val documents = DocumentStore(root, movedFiles = movedFiles)

    @Test
    fun aDocumentShowsItsTextFollowsChangesAndClosesOnceItIsGone() = uiTest {
        File(root, "docs").mkdirs()
        File(root, "docs/combat.md").writeText("Swords.")
        documents.refresh(listOf("docs/combat.md"))
        var goneCount = 0
        showing { Text(rememberOpenMarkdown(screenplay, documents, movedFiles, WorkspaceSelection.Document("docs/combat.md"), onMoved = {}) { goneCount++ }?.text ?: "Nothing") }
        waitUntil { onAllNodesWithText("Swords.").fetchSemanticsNodes().isNotEmpty() }
        documents.write("docs/combat.md", "Spears.")
        waitUntil { onAllNodesWithText("Spears.").fetchSemanticsNodes().isNotEmpty() }
        assertEquals(0, goneCount)
        documents.refresh(emptyList())
        waitForIdle()
        assertEquals(0, goneCount, "A document the scan missed but that is still there isn't gone.")
        File(root, "docs/combat.md").delete()
        documents.refresh(listOf("docs/other.md"))
        waitUntil { goneCount == 1 }
    }

    @Test
    fun whatWasGoneBeforeItWasOpenedIsToldApartFromWhatWasDeletedWhileShown() = uiTest {
        screenplay.write("hero", "A knight.")
        var selection by mutableStateOf<WorkspaceSelection>(WorkspaceSelection.Page("hero"))
        val wasShown = ArrayList<Pair<WorkspaceSelection, Boolean>>()
        showing { Text(rememberOpenMarkdown(screenplay, documents, movedFiles, selection, onMoved = {}) { wasShown += selection to it }?.text ?: "Nothing") }
        waitUntil { onAllNodesWithText("A knight.").fetchSemanticsNodes().isNotEmpty() }
        screenplay.delete("hero")
        waitUntil { wasShown.size == 1 }
        selection = WorkspaceSelection.Document("docs/gone.md")
        waitUntil { wasShown.size == 2 }
        assertEquals(listOf(WorkspaceSelection.Page("hero") to true, WorkspaceSelection.Document("docs/gone.md") to false), wasShown)
    }

    @Test
    fun aPageShowsItsText() = uiTest {
        File(root, "screenplay").mkdirs()
        File(root, "screenplay/hero.md").writeText("A knight.")
        screenplay.refresh()
        showing { Text(rememberOpenMarkdown(screenplay, documents, movedFiles, WorkspaceSelection.Page("hero"), onMoved = {}) {}?.text ?: "Nothing") }
        waitUntil { onAllNodesWithText("A knight.").fetchSemanticsNodes().isNotEmpty() }
    }

    @Test
    fun aFileThatIsntUtf8TextIsToldApartFromOneNotReadYetAndFromOneThatIsGone() = uiTest {
        val latin1 = "# Café\n".toByteArray(Charsets.ISO_8859_1)
        File(root, "screenplay").mkdirs()
        File(root, "screenplay/menu.md").writeBytes(latin1)
        File(root, "screenplay/hero.md").writeText("A knight.")
        File(root, "notes.md").writeBytes(latin1)
        screenplay.refresh()
        documents.refresh(listOf("notes.md"))
        var selection by mutableStateOf<WorkspaceSelection>(WorkspaceSelection.Page("hero"))
        val seen = ArrayList<Pair<WorkspaceSelection, OpenMarkdown?>>()
        showing { seen += selection to rememberOpenMarkdown(screenplay, documents, movedFiles, selection, onMoved = {}) {} }
        waitUntil { seen.last() == WorkspaceSelection.Page("hero") to OpenMarkdown.Text("A knight.") }
        selection = WorkspaceSelection.Page("menu")
        waitUntil { seen.last() == WorkspaceSelection.Page("menu") to OpenMarkdown.NotUtf8 }
        selection = WorkspaceSelection.Document("notes.md")
        waitUntil { seen.last() == WorkspaceSelection.Document("notes.md") to OpenMarkdown.NotUtf8 }
        File(root, "notes.md").writeText("# Café\n")
        documents.onChangedOutside()
        waitUntil { seen.last().second == OpenMarkdown.Text("# Café\n") }
        selection = WorkspaceSelection.Page("hero")
        waitUntil { seen.last() == WorkspaceSelection.Page("hero") to OpenMarkdown.Text("A knight.") }
        assertEquals(emptyList(), seen.filter { it.first == WorkspaceSelection.Page("hero") && it.second == OpenMarkdown.NotUtf8 }, "A page that can be read never shows the notice.")
        assertEquals(null, seen.first().second, "Nothing is said about a file before it is read.")
    }

    @Test
    fun whatWasReadIsTextOrNotUtf8OrNothing() {
        assertEquals(OpenMarkdown.Text("# Café\n"), openMarkdownOf("# Café\n".toByteArray()))
        assertEquals(OpenMarkdown.Text(""), openMarkdownOf(ByteArray(0)))
        assertEquals(OpenMarkdown.NotUtf8, openMarkdownOf("# Café\n".toByteArray(Charsets.ISO_8859_1)))
        assertNull(openMarkdownOf(null))
        assertNull(OpenMarkdown.NotUtf8.text)
    }

    @Test
    fun aPageOrDocumentKubrikoCreatorMovedStaysOpenUnderItsNewName() = uiTest {
        File(root, "screenplay").mkdirs()
        File(root, "screenplay/hero.md").writeText("A knight.")
        File(root, "docs").mkdirs()
        File(root, "docs/combat.md").writeText("Swords.")
        screenplay.refresh()
        documents.refresh(listOf("docs/combat.md"))
        var selection by mutableStateOf<WorkspaceSelection>(WorkspaceSelection.Page("hero"))
        var goneCount = 0
        showing { Text(rememberOpenMarkdown(screenplay, documents, movedFiles, selection, onMoved = { selection = it }) { goneCount++ }?.text ?: "Nothing") }
        waitUntil { onAllNodesWithText("A knight.").fetchSemanticsNodes().isNotEmpty() }
        screenplay.move("hero", "cast/hero")
        waitUntil { selection == WorkspaceSelection.Page("cast/hero") }
        selection = WorkspaceSelection.Document("docs/combat.md")
        waitUntil { onAllNodesWithText("Swords.").fetchSemanticsNodes().isNotEmpty() }
        documents.move("docs/combat.md", "screenplay/combat.md")
        screenplay.refresh()
        waitUntil { selection == WorkspaceSelection.Page("combat") }
        waitUntil { onAllNodesWithText("Swords.").fetchSemanticsNodes().isNotEmpty() }
        screenplay.move("combat", "Combat")
        waitUntil { selection == WorkspaceSelection.Page("Combat") }
        assertEquals(0, goneCount)
    }

    /**
     * The page or document [selection] shows, in the page editor, as the workspace's center wires it.
     */
    @Composable
    private fun OpenPage(selection: WorkspaceSelection, onMoved: (WorkspaceSelection) -> Unit, onGone: (wasShown: Boolean) -> Unit = {}) {
        val identity = rememberMarkdownIdentity(selection, movedFiles)
        val markdown = rememberOpenMarkdown(screenplay, documents, movedFiles, selection, onMoved, onGone) as? OpenMarkdown.Text ?: return
        PageEditor(
            name = markdownTitleOf(selection).orEmpty(),
            text = markdown.text,
            isGone = markdown.isGone,
            identity = identity,
            onSave = { text, onResult ->
                val name = (selection as WorkspaceSelection.Page).name
                val isThere = screenplay.fileOf(name).isFile
                if (isThere) screenplay.write(name, text)
                onResult(isThere)
            },
            onPutBack = { text, onResult ->
                screenplay.write((selection as WorkspaceSelection.Page).name, text)
                onResult(true)
            },
        )
    }

    private fun ComposeUiTest.typeIntoTheParagraph() {
        waitUntil { onAllNodesWithText("A knight.").fetchSemanticsNodes().isNotEmpty() }
        onNodeWithText("A knight.").performClick()
        waitForIdle()
        onNode(hasSetTextAction()).performTextInput(" Jumps.")
    }

    @Test
    fun aPageMovedWhileItIsTypedIntoKeepsWhatWasTyped() = uiTest(width = 900) {
        screenplay.write("hero", "A knight.")
        var selection by mutableStateOf<WorkspaceSelection>(WorkspaceSelection.Page("hero"))
        showing { OpenPage(selection, onMoved = { selection = it }) }
        typeIntoTheParagraph()
        screenplay.move("hero", "cast/hero")
        waitUntil { selection == WorkspaceSelection.Page("cast/hero") }
        onNode(hasSetTextAction()).assertTextEquals("A knight. Jumps.")
        mainClock.advanceTimeBy(1_000)
        waitUntil { screenplay.read("cast/hero") == "A knight. Jumps." }
        assertNull(screenplay.read("hero"))
    }

    @Test
    fun aPageDeletedWhileItIsTypedIntoOffersToPutItBack() = uiTest(width = 900) {
        screenplay.write("hero", "A knight.")
        var goneCount = 0
        showing { OpenPage(WorkspaceSelection.Page("hero"), onMoved = {}, onGone = { goneCount++ }) }
        typeIntoTheParagraph()
        screenplay.delete("hero")
        waitUntil { goneCount == 1 }
        waitForIdle()
        onNode(hasSetTextAction()).assertTextEquals("A knight. Jumps.")
        onNodeWithText("This file was deleted").assertExists()
        assertNull(screenplay.read("hero"))
        onNodeWithText("Put it back").performClick()
        waitUntil { screenplay.read("hero") == "A knight. Jumps." }
        waitUntil { onAllNodesWithText("This file was deleted").fetchSemanticsNodes().isEmpty() }
    }

    @Test
    fun oneCreatedWhereAnotherWasMovedFromClosesOnceItIsDeleted() = uiTest {
        screenplay.write("hero", "A knight.")
        documents.create("docs/combat.md", "Swords.")
        screenplay.move("hero", "cast/hero")
        documents.move("docs/combat.md", "docs/old/combat.md")
        screenplay.write("hero", "A wizard.")
        documents.create("docs/combat.md", "Spears.")
        var selection by mutableStateOf<WorkspaceSelection>(WorkspaceSelection.Page("hero"))
        val gone = ArrayList<WorkspaceSelection>()
        showing { Text(rememberOpenMarkdown(screenplay, documents, movedFiles, selection, onMoved = { selection = it }) { gone += selection }?.text ?: "Nothing") }
        waitUntil { onAllNodesWithText("A wizard.").fetchSemanticsNodes().isNotEmpty() }
        screenplay.delete("hero")
        waitUntil { gone.isNotEmpty() || selection != WorkspaceSelection.Page("hero") }
        selection = WorkspaceSelection.Document("docs/combat.md")
        waitUntil { onAllNodesWithText("Spears.").fetchSemanticsNodes().isNotEmpty() }
        documents.delete("docs/combat.md")
        waitUntil { gone.size == 2 || selection != WorkspaceSelection.Document("docs/combat.md") }
        assertEquals(listOf(WorkspaceSelection.Page("hero"), WorkspaceSelection.Document("docs/combat.md")), gone)
    }

    @Test
    fun aPageIsSavedByEditPageAndADocumentByEditDocument() {
        assertEquals(EditPage, markdownEditOf(WorkspaceSelection.Page("hero"), "Text")?.command)
        assertEquals(EditDocument.Input("README.md", "Text"), markdownEditOf(WorkspaceSelection.Document("README.md"), "Text")?.input)
        assertNull(markdownEditOf(WorkspaceSelection.None, "Text"))
        assertEquals(CreatePage.Input("hero", "Text"), markdownCreationOf(WorkspaceSelection.Page("hero"), "Text")?.input)
        assertEquals(CreateDocument.Input("README.md", "Text"), markdownCreationOf(WorkspaceSelection.Document("README.md"), "Text")?.input)
        assertEquals("docs/combat.md", markdownTitleOf(WorkspaceSelection.Document("docs/combat.md")))
        assertEquals("hero", markdownTitleOf(WorkspaceSelection.Page("hero")))
        assertNull(markdownTitleOf(WorkspaceSelection.Scene("level")))
        assertEquals(WorkspaceSelection.Page("levels/cave"), markdownSelectionOf("screenplay/levels/cave.md"))
        assertEquals(WorkspaceSelection.Document("screenplay/notes.txt.md.bak"), markdownSelectionOf("screenplay/notes.txt.md.bak"))
        assertEquals(WorkspaceSelection.Document("README.md"), markdownSelectionOf("README.md"))
    }
}
