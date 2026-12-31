/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.pressKey
import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.NumberValue
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.project.CreatorProject
import com.pandulapeter.kubrikoCreator.testing.FakeBlockTypeRepository
import com.pandulapeter.kubrikoCreator.testing.saveSnapshot
import com.pandulapeter.kubrikoCreator.testing.testDirectory
import com.pandulapeter.kubrikoCreator.testing.uiTest
import com.pandulapeter.kubrikoCreator.workspace.workspaceController
import kotlinx.coroutines.Dispatchers
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Random editing in a window that is resized, scaled, and squeezed by side panels at random, also in the middle of a drag and of
 * typing, against the same editing in a roomy window left alone: what is on the disk after every step has to be the same.
 */
@OptIn(ExperimentalTestApi::class)
class RandomWindowTest {
    private val roomy = OddWindow(1600, 1000)
    private val outOfReach = sortedMapOf<String, String>()

    private enum class Act { SELECT_EVENT, EDIT_NUMBER, RENAME_PROPERTY, ADD_PROPERTY, DRAG_BLOCK, EDIT_KOTLIN, UNDO, REDO, TOGGLE_PANEL }

    private fun velocity(number: Float) = BlockDefinition.SetVelocity(NumberValue.Fixed(number), NumberValue.Fixed(number + 1))

    private fun puck() = ActorTypeDefinition(
        name = "Puck",
        width = 21f,
        height = 22f,
        properties = listOf(PropertyDefinition.Number("speed", 301f), PropertyDefinition.Number("lives", 311f)),
        events = listOf(
            EventDefinition(EventType.ADDED_TO_SCENE, blocks = listOf(velocity(401f), velocity(411f), velocity(421f))),
            EventDefinition(EventType.EVERY_FRAME, blocks = listOf(velocity(501f), velocity(511f))),
            EventDefinition(EventType.EDGE_TOUCHED, blocks = listOf(velocity(601f))),
            EventDefinition(EventType.REMOVED_FROM_SCENE, blocks = listOf(BlockDefinition.Kotlin("end()"))),
        ),
    )

    /**
     * What the tests change of a type: its Properties, and the Blocks of each Event by their numbers.
     */
    private fun ActorTypeDefinition.inShort() = properties.joinToString() + events.map { event -> event.blocks.map { block -> (block as? BlockDefinition.SetVelocity)?.let { "${it.x} ${it.y}" } ?: "$block" } }

    private fun Random.window() = OddWindow(
        width = nextInt(960, 1901),
        height = nextInt(600, 1181),
        interfaceScale = listOf(0.75f, 0.85f, 1f, 1.15f, 1.3f).random(this),
    )

    /**
     * Makes [STEPS] random acts of [seed], returning what each was and left on the disk. The window is changed by [windows],
     * or left as it is for null.
     */
    private fun edit(seed: Int, windows: Random?): List<String> {
        val repository = FakeBlockTypeRepository(listOf(puck()))
        val steps = mutableListOf<String>()
        uiTest(1900, 1180) {
            resize(roomy)
            val directory = testDirectory()
            showingWorkspace(
                directory = directory,
                createController = { scope ->
                    workspaceController(
                        project = CreatorProject(rootDirectory = directory, name = "Breakout"),
                        parentScope = scope,
                        ioDispatcher = Dispatchers.IO,
                        blockTypeRepository = repository,
                        openGitRepository = { null },
                        startWatching = { _, _ -> AutoCloseable {} },
                    )
                },
            ) {
                awaitText("Puck")
                onNodeWithText("Puck").performClick()
                awaitText(EVENTS.first())
                val editing = Editing(this, repository, windows)
                repeat(STEPS) { step ->
                    val random = Random(seed * 1_000 + step)
                    val act = Act.entries.random(random)
                    val done = runCatching { editing.make(act, random, step) }.getOrElse {
                        saveSnapshot("random-window-failure-$seed")
                        throw AssertionError("Seed $seed, step $step, $act in ${editing.window}, changed to ${editing.changes}: ${it.message}", it)
                    }
                    steps += "$step $done: ${(repository.stored.getValue("Puck") as ActorTypeDefinition).inShort()}${editing.window.takeIf { windows != null }?.let { WINDOW_MARK + it + editing.changes }.orEmpty()}"
                    controlsOutOfReach().forEach {
                        if (outOfReach.putIfAbsent(it.substringBefore(" ("), "Seed $seed, step $step, ${editing.window}: $it") == null) saveSnapshot("out-of-reach-${outOfReach.size}")
                    }
                }
            }
        }
        return steps
    }

    /**
     * The editor of the Puck as the user sees it, in a window that [windows] changes.
     */
    private inner class Editing(private val ui: ComposeUiTest, private val repository: FakeBlockTypeRepository, private val windows: Random?) {
        var window = roomy
            private set
        private val puck get() = repository.stored.getValue("Puck") as ActorTypeDefinition

        /**
         * The windows shown during the act made last.
         */
        val changes = mutableListOf<OddWindow>()

        /**
         * @param keepsScale Leaves the interface's scale as it is, which the user can't change with a button held.
         */
        private fun changeWindow(keepsScale: Boolean = false) {
            if (windows == null || windows.nextInt(3) == 0) return
            window = windows.window().let { if (keepsScale) it.copy(interfaceScale = window.interfaceScale) else it }
            changes += window
            ui.resize(window)
            if (ui.mainClock.autoAdvance) ui.waitForIdle() else ui.mainClock.advanceTimeBy(500)
        }

        private fun awaitChange(change: () -> Unit) {
            val before = repository.writes.size
            change()
            ui.waitUntil(timeoutMillis = 5_000) { repository.writes.size > before }
            settle()
        }

        private fun settle() {
            var quiet = 0
            var known = repository.writes.size
            while (quiet < 8) {
                ui.waitForIdle()
                Thread.sleep(10)
                quiet = if (repository.writes.size == known) quiet + 1 else 0
                known = repository.writes.size
            }
        }

        private fun showTab(title: String) {
            val tab = ui.onAllNodes(hasText(title) and isSelectable())
            if (tab.fetchSemanticsNodes().isNotEmpty()) tab.onFirst().performClick()
            ui.waitForIdle()
        }

        private fun selectEvent(index: Int) = selectEvent(EVENTS[index])

        private fun selectEvent(title: String) {
            showTab("Events")
            val row = hasText(title) and hasClickAction()
            ui.bringIntoView(row)
            ui.onAllNodes(row).onFirst().performClick()
            ui.waitForIdle()
        }

        private fun type(old: String, new: String) = awaitChange {
            val field = hasSetTextAction() and hasText(old)
            ui.bringIntoView(field)
            ui.onNode(field).performClick()
            ui.onNode(field).performTextReplacement(new)
            changeWindow()
            ui.onNode(hasSetTextAction() and hasText(new)).performKeyInput { pressKey(Key.Enter) }
        }

        fun make(act: Act, random: Random, step: Int): String {
            changes.clear()
            changeWindow()
            return when (act) {
                Act.SELECT_EVENT -> "select".also { selectEvent(random.nextInt(EVENTS.size)) }
                Act.EDIT_NUMBER -> editNumber(random, step)
                Act.RENAME_PROPERTY -> {
                    val name = puck.properties.random(random).name
                    showTab("Details")
                    type(name, "renamed$step")
                    "rename $name"
                }
                Act.ADD_PROPERTY -> {
                    showTab("Details")
                    val add = hasContentDescription("Add a Property") and hasClickAction()
                    ui.bringIntoView(add)
                    awaitChange {
                        ui.onNode(add).performClick()
                        val kind = ui.onAllNodes(hasText("Number") and hasClickAction()).onLast().assertExists("The menu didn't open.")
                        changeWindow()
                        // Not by the mouse, which a window resized under it leaves resting on the button: its tooltip is over the menu then.
                        kind.performSemanticsAction(SemanticsActions.OnClick)
                    }
                    "add a Property"
                }
                Act.DRAG_BLOCK -> dragBlock(random)
                Act.EDIT_KOTLIN -> "type Kotlin".also { editKotlin(step) }
                Act.UNDO, Act.REDO -> step(if (act == Act.UNDO) "Undo" else "Redo")
                Act.TOGGLE_PANEL -> listOf("Search", "Version control", "AI").random(random).also {
                    // The two runs differ in this alone, which changes nothing but the room the editor has.
                    if (windows != null) ui.onAllNodes(hasText(it) and hasClickAction()).onFirst().performClick()
                    ui.waitForIdle()
                }
            }
        }

        private fun step(name: String): String {
            val button = ui.onNode(hasContentDescription(name, substring = true) and hasClickAction())
            if (SemanticsProperties.Disabled in button.fetchSemanticsNode().config) return "no $name"
            awaitChange { button.performClick() }
            return name
        }

        private fun editNumber(random: Random, step: Int): String {
            val numbers = puck.events.flatMapIndexed { index, event -> event.blocks.filterIsInstance<BlockDefinition.SetVelocity>().flatMap { listOf(index to it.x, index to it.y) } } +
                puck.properties.filterIsInstance<PropertyDefinition.Number>().filter { it.initialValue > 0 }.map { null to NumberValue.Fixed(it.initialValue) }
            val (event, value) = numbers.random(random)
            val shown = (value as NumberValue.Fixed).value.toInt().toString()
            if (event == null) showTab("Details") else selectEvent(event)
            type(shown, "${10_000 + step}")
            return "number $shown"
        }

        /**
         * Types into the code editor of the Kotlin Block, the window changing while it is open.
         */
        private fun editKotlin(step: Int) {
            selectEvent(KOTLIN_EVENT)
            val open = hasContentDescription("Edit in the code editor") and hasClickAction()
            ui.bringIntoView(open)
            ui.onNode(open).performClick()
            ui.waitForIdle()
            val editor = hasSetTextAction() and hasContentDescription("Kotlin Block of Puck")
            ui.onNode(editor).performTextInput("a$step()\n")
            changeWindow()
            ui.onNode(editor and hasText("a$step()", substring = true)).performTextInput("b$step()\n")
            changeWindow()
            // Not by the mouse: a dialog is placed as in the window the test started with, whose size never changes.
            awaitChange { ui.onNode(hasText("Done") and hasClickAction()).performSemanticsAction(SemanticsActions.OnClick) }
        }

        /**
         * Drags one of an Event's Blocks onto another Event, the window changing while it is held.
         */
        private fun dragBlock(random: Random): String {
            val from = random.nextInt(EVENTS.size)
            val blocks = puck.events[from].blocks.size
            if (blocks == 0) return "nothing to drag"
            val index = random.nextInt(blocks)
            val to = (EVENTS.indices - from).random(random)
            selectEvent(from)
            val number = (puck.events[from].blocks[index] as BlockDefinition.SetVelocity).x as NumberValue.Fixed
            val field = hasSetTextAction() and hasText(number.value.toInt().toString())
            ui.bringIntoView(field)
            val top = ui.onNode(field).fetchSemanticsNode().positionInRoot.y
            // The handle is above the fields of its Block, maybe scrolled out of a low window.
            val handles = ui.onAllNodesWithContentDescription("Drag to move")
            val handle = handles.fetchSemanticsNodes().map { it.positionInRoot.y }.withIndex().filter { it.value < top }.maxBy { it.value }.index
            handles[handle].performScrollTo()
            val grip = handles[handle].fetchSemanticsNode().boundsInRoot.center
            val pointer = ui.onAllNodes(isRoot()).onFirst()
            ui.mainClock.autoAdvance = false
            pointer.performMouseInput {
                moveTo(grip)
                press()
                moveBy(Offset(0f, 12f))
            }
            ui.mainClock.advanceTimeByFrame()
            changeWindow(keepsScale = true)
            val target = hasText(EVENTS[to]) and hasClickAction()
            if (ui.onAllNodes(target).fetchSemanticsNodes().none { it.boundsInRoot.height > 10f }) {
                window = roomy.copy(interfaceScale = window.interfaceScale)
                changes += window
                ui.resize(window)
                ui.mainClock.advanceTimeBy(500)
            }
            pointer.performMouseInput { moveTo(ui.onAllNodes(target).onFirst().fetchSemanticsNode().boundsInRoot.center) }
            repeat(3) { ui.mainClock.advanceTimeByFrame() }
            pointer.performMouseInput { release() }
            ui.mainClock.autoAdvance = true
            settle()
            return "drag Block $index of $from to $to"
        }
    }

    @Test
    fun whatIsEditedInAWindowThatChangesIsWhatIsEditedInOneThatDoesNot() {
        val seeds = if (System.getenv("KUBRIKO_STRESS").isNullOrEmpty()) 2 else 30
        val failures = mutableListOf<String>()
        for (seed in 0 until seeds) {
            runCatching {
                val expected = edit(seed, windows = null)
                val actual = edit(seed, windows = Random(seed))
                val differing = expected.indices.firstOrNull { expected[it] != actual[it].substringBefore(WINDOW_MARK) }
                if (differing != null) throw AssertionError("Seed $seed differs at\n${expected[maxOf(0, differing - 1)]}\n${expected[differing]}\n${actual[differing]}")
            }.onSuccess { println("Seed $seed: the same.") }.onFailure {
                println("Seed $seed: ${it.stackTraceToString().take(2_500)}")
                failures += it.message.orEmpty().take(1_500)
            }
        }
        outOfReach.values.forEach { println("Out of reach: $it") }
        assertEquals("", failures.joinToString("\n\n"))
        assertEquals("", outOfReach.values.joinToString("\n"))
    }

    private companion object {
        const val STEPS = 14
        const val WINDOW_MARK = " in "
        const val KOTLIN_EVENT = "When it is removed from the Scene"
        val EVENTS = listOf("When added to the Scene", "Every frame", "When it reaches an edge of the Scene")
    }
}
