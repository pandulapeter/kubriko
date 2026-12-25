/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.code

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.withKeyDown
import androidx.compose.ui.text.TextRange
import com.pandulapeter.kubrikoCreator.actors.KotlinWord
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.code.CodeFiles
import com.pandulapeter.kubrikoCreator.commands.code.WriteCode
import com.pandulapeter.kubrikoCreator.console.ConsoleEntry
import com.pandulapeter.kubrikoCreator.console.ConsoleLines
import com.pandulapeter.kubrikoCreator.context.RelationSubject
import com.pandulapeter.kubrikoCreator.screenplay.MovedFiles
import com.pandulapeter.kubrikoCreator.testing.saveSnapshot
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.testDirectory
import com.pandulapeter.kubrikoCreator.testing.uiTest
import com.pandulapeter.kubrikoCreator.ui.KotlinWordMaker
import com.pandulapeter.kubrikoCreator.ui.LocalKotlinWordMaker
import com.pandulapeter.kubrikoCreator.ui.LocalKotlinWords
import com.pandulapeter.kubrikoCreator.ui.LocalOpenEdits
import com.pandulapeter.kubrikoCreator.ui.LocalUsageFinder
import com.pandulapeter.kubrikoCreator.ui.shortcutKey
import com.pandulapeter.kubrikoCreator.workspace.OpenEdits
import com.pandulapeter.kubrikoCreator.workspace.RevealedPlace
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class CodeCenterTest {
    private val root = testDirectory()
    private val tabs = CodeTabs()
    private var shown by mutableStateOf<String?>(GAME)
    private var console by mutableStateOf(ConsoleLines())
    private var reveal by mutableStateOf<RevealedPlace.InCode?>(null)
    private var words by mutableStateOf(emptyList<KotlinWord>())
    private var maker: KotlinWordMaker? = null
    private val asked = mutableListOf<RelationSubject>()
    private val saves = mutableListOf<WriteCode.Input>()
    private val openEdits = OpenEdits()
    private val movedFiles = MovedFiles()
    private val openedOutside = mutableListOf<File>()

    init {
        write(GAME, "package com.example\n\n// The game.\nclass Game(val speed: Int = 3) {\n    fun start() {\n        println(\"Speed: \$speed\")\n    }\n}\n")
        write(MENU, "class Menu\n")
    }

    private fun write(path: String, text: String) = File(root, path).apply { parentFile.mkdirs() }.writeText(text)

    private fun read(path: String) = File(root, path).readText()

    private fun ComposeUiTest.showingCode() {
        showing {
            val path = shown ?: return@showing
            CompositionLocalProvider(LocalOpenEdits provides openEdits, LocalKotlinWords provides words, LocalUsageFinder provides { asked += it }, LocalKotlinWordMaker provides maker) {
                CodeCenter(
                    modifier = Modifier.fillMaxSize(),
                    path = path,
                    tabs = tabs,
                    files = CodeFiles(root),
                    movedFiles = movedFiles,
                    rootDirectory = root,
                    console = console,
                    reveal = reveal,
                    revealKey = reveal,
                    onSave = { saved, onResult ->
                        saves += saved
                        write(saved.path, saved.text.orEmpty())
                        onResult(true)
                    },
                    onSelect = { shown = it },
                    onMoved = { from, to -> if (shown == from) shown = to },
                    onLeave = openEdits::leave,
                    onNothingLeft = { shown = null },
                    onOpenOutside = { openedOutside += it },
                )
            }
        }
        waitUntil { shown?.let(tabs::stateOf) != null }
        waitForIdle()
    }

    private fun ComposeUiTest.editor(path: String = GAME): SemanticsNodeInteraction = onNodeWithContentDescription(path)

    private fun state(path: String = GAME) = assertNotNull(tabs.stateOf(path))

    private fun caretAfter(text: String) = state().reveal(TextRange(state().draft.text.indexOf(text) + text.length))

    @Test
    fun aFileIsShownWithItsLinesAndItsProblems() = uiTest(width = 700, height = 360) {
        console = ConsoleLines(
            revision = 1,
            entries = listOf(ConsoleEntry.Problem("Unresolved reference: speed", location = null, path = GAME, line = 6, column = 27)),
            problemCount = 1,
            firstProblem = ConsoleEntry.Problem("Unresolved reference: speed", location = null, path = GAME, line = 6, column = 27),
        )
        tabs.open(MENU)
        showingCode()
        editor().assertIsFocused()
        onNodeWithText("Unresolved reference: speed").assertExists()
        onNodeWithContentDescription("Go to the next problem").performClick()
        waitForIdle()
        onNodeWithText("Line 6, column 27").assertExists()
        saveSnapshot("code-editor")
    }

    @Test
    fun aPlaceAskedForIsScrolledTo() = uiTest(width = 500, height = 300) {
        write(GAME, (1..400).joinToString("\n") { "val line$it = $it" })
        reveal = RevealedPlace.InCode(GAME, 300, 5)
        showingCode()
        waitUntil { !state().isRevealing }
        onNodeWithText("Line 300, column 5").assertExists()
        assertTrue(state().verticalScroll.value > 200 * 20, "${state().verticalScroll.value}")
        saveSnapshot("code-editor-scrolled")
    }

    @Test
    fun typingWaitsForASaveThatLeavingTheTextAsksForToo() = uiTest(width = 700, height = 300) {
        showingCode()
        caretAfter("class Game")
        editor().performTextInput("Loop")
        waitForIdle()
        assertFalse("GameLoop" in read(GAME))
        editor().performKeyInput { withKeyDown(shortcutKey) { pressKey(Key.S) } }
        waitForIdle()
        assertTrue("class GameLoop(" in read(GAME))
        editor().performTextInput("s")
        tabs.open(MENU)
        waitForIdle()
        onNodeWithText("Menu.kt").performClick()
        waitForIdle()
        shown = MENU
        waitForIdle()
        state(GAME).save()
        assertTrue("class GameLoops(" in read(GAME))
    }

    @Test
    fun aFileThatIsMovedStaysOpenWithWhatIsTypedIntoIt() = uiTest(width = 700, height = 300) {
        val moved = "src/Moved.kt"
        showingCode()
        caretAfter("class Game")
        editor().performTextInput("Loop")
        waitForIdle()
        File(root, GAME).renameTo(File(root, moved).apply { parentFile.mkdirs() })
        movedFiles.record(GAME, moved)
        waitUntil { shown == moved }
        waitForIdle()
        assertEquals(listOf(moved), tabs.paths)
        assertTrue("class GameLoop(" in state(moved).draft.text)
        state(moved).save()
        waitForIdle()
        assertTrue("class GameLoop(" in read(moved))
        assertFalse(File(root, GAME).exists())
    }

    @Test
    fun theKeysIndentCommentAndUndoEachInOneStep() = uiTest(width = 700, height = 300) {
        showingCode()
        val before = state().draft.text.toString()
        caretAfter("fun start() {")
        waitForIdle()
        editor().performKeyInput { pressKey(Key.Enter) }
        waitForIdle()
        assertTrue("fun start() {\n        \n        println" in state().draft.text)
        editor().performKeyInput { pressKey(Key.Tab) }
        waitForIdle()
        assertTrue("fun start() {\n            \n" in state().draft.text)
        editor().performKeyInput { withKeyDown(Key.ShiftLeft) { pressKey(Key.Tab) } }
        waitForIdle()
        assertTrue("fun start() {\n        \n" in state().draft.text)
        caretAfter("println")
        waitForIdle()
        editor().performKeyInput { withKeyDown(shortcutKey) { pressKey(Key.Slash) } }
        waitForIdle()
        assertTrue("        // println(" in state().draft.text)
        editor().performKeyInput { withKeyDown(shortcutKey) { repeat(4) { pressKey(Key.Z) } } }
        waitForIdle()
        assertEquals(before, state().draft.text.toString())
        editor().performKeyInput { withKeyDown(shortcutKey) { withKeyDown(Key.ShiftLeft) { pressKey(Key.Z) } } }
        waitForIdle()
        assertTrue("fun start() {\n        \n" in state().draft.text)
    }

    @Test
    fun aClosingBracketGoesUnderTheLineItCloses() = uiTest(width = 700, height = 300) {
        write(GAME, "fun start() {\n    ")
        showingCode()
        state().reveal(TextRange(state().draft.text.length))
        editor().performTextInput("}")
        waitForIdle()
        assertEquals("fun start() {\n}", state().draft.text.toString())
        state().undo()
        assertEquals("fun start() {\n    ", state().draft.text.toString())
    }

    @Test
    fun whatIsFoundIsGoneThroughAndReplaced() = uiTest(width = 700, height = 360) {
        showingCode()
        state().find.open("speed")
        waitForIdle()
        onNodeWithText("0 of 3").assertExists()
        onNodeWithContentDescription("Next match").performClick()
        waitForIdle()
        onNodeWithText("1 of 3").assertExists()
        saveSnapshot("code-editor-find")
        state().find.replacement = "pace"
        onNodeWithText("Replace").performClick()
        waitForIdle()
        assertTrue("val pace: Int" in state().draft.text)
        onNodeWithText("Replace all").performClick()
        waitForIdle()
        assertTrue("Speed: \$pace" !in state().draft.text && "pace: \$pace" in state().draft.text)
        onNodeWithText("None found").assertExists()
    }

    @Test
    fun aConflictShowsWhatDiffersAndIsSettled() = uiTest(width = 700, height = 420) {
        showingCode()
        caretAfter("class Game")
        editor().performTextInput("Loop")
        write(GAME, read(GAME).replace("speed: Int = 3", "speed: Int = 4"))
        waitUntil { state().theirs != null }
        waitForIdle()
        onNodeWithText("This was changed elsewhere").assertExists()
        saveSnapshot("code-editor-conflict")
        onNodeWithText("Load that change").performClick()
        waitForIdle()
        assertTrue("speed: Int = 4" in state().draft.text)
        assertFalse(state().hasUnsavedText)
    }

    @Test
    fun closingTheTabShownGoesToTheNextOneAndTheLastLeavesNothing() = uiTest(width = 700, height = 300) {
        tabs.open(GAME)
        tabs.open(MENU)
        showingCode()
        onNodeWithContentDescription("Close Game.kt").performClick()
        waitUntil { tabs.stateOf(MENU) != null }
        assertEquals(MENU, shown)
        onNodeWithContentDescription("Close Menu.kt").performClick()
        waitForIdle()
        assertEquals(null, shown)
        assertEquals(emptyList(), tabs.paths)
    }

    @Test
    fun aDeletedFileClosesUnlessSomethingTypedIntoItIsntSaved() = uiTest(width = 700, height = 300) {
        tabs.open(GAME)
        tabs.open(MENU)
        showingCode()
        caretAfter("class Game")
        editor().performTextInput("Loop")
        File(root, GAME).delete()
        waitUntil { state().isGone }
        waitForIdle()
        onNodeWithText("This file was deleted").assertExists()
        onNodeWithText("Put it back").performClick()
        waitForIdle()
        assertTrue("class GameLoop(" in read(GAME))
        shown = MENU
        waitUntil { tabs.stateOf(MENU) != null }
        File(root, MENU).delete()
        waitUntil(timeoutMillis = 5_000) { shown == GAME }
        assertEquals(listOf(GAME), tabs.paths)
    }

    @Test
    fun whatWasReplacedIsUndoneAndTheFileSavedFromTheFindBar() = uiTest(width = 700, height = 360) {
        showingCode()
        val before = state().draft.text.toString()
        state().find.open("speed")
        waitForIdle()
        state().find.replacement = "pace"
        onNodeWithText("Replace all").performClick()
        waitForIdle()
        assertNotEquals(before, state().draft.text.toString())
        onNodeWithText("speed").performKeyInput { withKeyDown(shortcutKey) { pressKey(Key.S) } }
        waitForIdle()
        assertTrue("val pace: Int" in read(GAME))
        editor().assertIsFocused().performKeyInput { withKeyDown(shortcutKey) { pressKey(Key.Z) } }
        waitForIdle()
        assertEquals(before, state().draft.text.toString())
    }

    @Test
    fun aFileThatIsNoTextAnyMoreKeepsWhatIsTyped() = uiTest(width = 700, height = 300) {
        showingCode()
        caretAfter("class Game")
        editor().performTextInput("Loop")
        File(root, GAME).writeBytes(byteArrayOf(0xC3.toByte(), 0x28))
        waitUntil { state().isUneditable }
        waitForIdle()
        assertTrue("class GameLoop(" in state().draft.text)
        saveSnapshot("code-editor-uneditable")
        onNodeWithContentDescription("Close Game.kt").performClick()
        waitForIdle()
        onNodeWithText("Leave $GAME without saving?").assertExists()
        onNodeWithText("Cancel").performClick()
        waitForIdle()
        assertEquals(listOf(GAME), tabs.paths)
        onNodeWithText("Don't save").performClick()
        waitForIdle()
        assertEquals(emptyList(), tabs.paths)
        assertEquals(emptyList(), saves)
    }

    @Test
    fun leavingAConflictAsksWhichOfTheTwoStays() = uiTest(width = 700, height = 420) {
        tabs.open(GAME)
        tabs.open(MENU)
        showingCode()
        caretAfter("class Game")
        editor().performTextInput("Loop")
        write(GAME, read(GAME).replace("speed: Int = 3", "speed: Int = 4"))
        waitUntil { state().theirs != null }
        onNodeWithContentDescription("Close Game.kt").performClick()
        waitForIdle()
        saveSnapshot("code-editor-leaving-conflict")
        onAllNodesWithText("Keep mine").onLast().performClick()
        waitForIdle()
        assertTrue("class GameLoop(val speed: Int = 3)" in read(GAME))
        assertEquals(MENU, shown)
    }

    @Test
    fun aDeletedFileIsPutBackWithTheLineBreaksItHad() = uiTest(width = 700, height = 300) {
        write(GAME, "class Game\r\n")
        showingCode()
        caretAfter("class Game")
        editor().performTextInput("Loop")
        File(root, GAME).delete()
        waitUntil { state().isGone }
        waitForIdle()
        onNodeWithText("Put it back").performClick()
        waitForIdle()
        assertEquals(listOf(WriteCode.Input(GAME, "class GameLoop\n", known = null, hasWindowsLineBreaks = true)), saves)
    }

    @Test
    fun aFunctionBlocksCallFindsThemFromTheGutter() = uiTest(width = 700, height = 300) {
        write(GAME, "package com.example\n\n@BlockSentence(\"Start\")\nfun start() = Unit\n\nabstract class Walker {\n    @EventSentence(\"When hit\")\n    open fun onHit() = Unit\n}\n")
        words = listOf(KotlinWord("com.example.start", null, GAME, emptyList(), "Start"), KotlinWord("com.example.Walker.onHit", null, GAME, emptyList(), "When hit", owner = "com.example.Walker", isEvent = true), KotlinWord("com.example.stop", null, MENU, emptyList(), "Stop"))
        showingCode()
        waitUntil { onAllNodesWithContentDescription("Find usages of start").fetchSemanticsNodes().isNotEmpty() }
        saveSnapshot("code-editor-words")
        onNodeWithContentDescription("Find usages of stop").assertDoesNotExist()
        onNodeWithContentDescription("Find usages of start").performClick()
        onNodeWithContentDescription("Find usages of onHit").performClick()
        assertEquals(listOf(RelationSubject.CustomBlock(KotlinWord.OWNER, "com.example.start"), RelationSubject.CustomEvent("com.example.Walker.onHit")), asked)
        words = emptyList()
        waitForIdle()
        onNodeWithContentDescription("Find usages of start").assertDoesNotExist()
    }

    @Test
    fun aFunctionIsMadeABlockAtItsLine() = uiTest(width = 700, height = 560) {
        write(GAME, "package com.example\n\nfun shake(amount: Float) = Unit\n\nprivate fun hide() = Unit\n")
        var others = emptyList<KotlinWord>()
        maker = object : KotlinWordMaker {
            override fun canHaveWords(path: String) = path == GAME

            override suspend fun wordsWith(path: String, text: String) = if ("@BlockSentence(\"shake\")" !in text) others else others + listOf(
                KotlinWord("com.example.shake", null, path, listOf(KotlinWord.Parameter(PropertyDefinition.Number("amount", 2f), "Float")), "shake"),
            )
        }
        showingCode()
        others = listOf(KotlinWord("com.example.shake", null, MENU, emptyList(), "Shake"))
        caretAfter("fun shake")
        waitUntil { onAllNodesWithContentDescription("Make a Block of shake").fetchSemanticsNodes().isNotEmpty() }
        onNodeWithContentDescription("Make a Block of shake").performClick()
        waitUntil { onAllNodesWithText("Blocks can't use shake as it is.", substring = true).fetchSemanticsNodes().isNotEmpty() }
        others = emptyList()
        state().onRead(read(GAME) + "\n")
        waitForIdle()
        onNodeWithText("Cancel").assertDoesNotExist()
        state().onRead(read(GAME))
        state().goTo(1)
        waitUntil { onAllNodesWithContentDescription("Make a Block of shake").fetchSemanticsNodes().isEmpty() }
        caretAfter("fun shake")
        waitUntil { onAllNodesWithContentDescription("Make a Block of shake").fetchSemanticsNodes().isNotEmpty() }
        onNodeWithContentDescription("Make a Block of shake").performClick()
        waitUntil { onAllNodesWithText("How it will read").fetchSemanticsNodes().isNotEmpty() }
        onNode(hasSetTextAction() and hasText("Shake")).performTextReplacement("Shake by {strength}")
        waitForIdle()
        onNodeWithText("Make a Block").assertIsNotEnabled()
        onNode(hasSetTextAction() and hasText("Shake by {strength}")).performTextReplacement("Shake by {amount}")
        waitForIdle()
        saveSnapshot("make-word-dialog")
        onNodeWithText("Make a Block").performClick()
        waitForIdle()
        assertEquals(
            "package com.example\n\nimport com.pandulapeter.kubriko.creator.BlockSentence\n\n@BlockSentence(\"Shake by {amount}\")\nfun shake(amount: Float) = Unit\n\nprivate fun hide() = Unit\n",
            read(GAME),
        )
        editor().assertIsFocused()
        caretAfter("fun hide")
        waitUntil { onAllNodesWithContentDescription("Make a Block of hide").fetchSemanticsNodes().isNotEmpty() }
        onNodeWithContentDescription("Make a Block of hide").performClick()
        waitUntil { onAllNodesWithText("Blocks can't use hide as it is.", substring = true).fetchSemanticsNodes().isNotEmpty() }
        onNodeWithText("Make a Block").assertIsNotEnabled()
        onNodeWithText("Cancel").performClick()
        waitForIdle()
        assertEquals(1, saves.size)
    }

    @Test
    fun whatCantBeEditedSaysWhy() = uiTest(width = 500, height = 300) {
        File(root, "data.txt").writeBytes(byteArrayOf(0xC3.toByte(), 0x28))
        shown = "data.txt"
        showing {
            CodeCenter(
                modifier = Modifier.fillMaxSize(),
                path = "data.txt",
                tabs = tabs,
                files = CodeFiles(root),
                movedFiles = movedFiles,
                rootDirectory = root,
                console = console,
                reveal = null,
                revealKey = null,
                onSave = { _, _ -> },
                onSelect = {},
                onMoved = { _, _ -> },
                onLeave = { it() },
                onNothingLeft = { shown = null },
                onOpenOutside = { openedOutside += it },
            )
        }
        waitUntil { runCatching { onNodeWithText("This file isn't UTF-8 text, so it can't be edited here.").assertExists() }.isSuccess }
        onNodeWithText("Open in the system editor").performClick()
        assertEquals(listOf(File(root, "data.txt")), openedOutside)
    }

    @Test
    fun aClickPutsTheCaretWhereItIs() = uiTest(width = 700, height = 300) {
        showingCode()
        editor().performMouseInput { click(center) }
        waitForIdle()
        assertTrue(state().draft.selection.collapsed)
    }

    private companion object {
        const val GAME = "src/commonMain/kotlin/Game.kt"
        const val MENU = "src/commonMain/kotlin/Menu.kt"
    }
}
