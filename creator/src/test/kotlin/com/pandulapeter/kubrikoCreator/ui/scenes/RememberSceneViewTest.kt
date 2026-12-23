/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.scenes

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ExperimentalTestApi
import com.pandulapeter.kubriko.creator.CreatorEntryPoint
import com.pandulapeter.kubriko.manager.Manager
import com.pandulapeter.kubriko.sceneEditor.Editable
import com.pandulapeter.kubriko.sceneEditor.EditableMetadata
import com.pandulapeter.kubriko.serialization.SerializationManager
import com.pandulapeter.kubrikoCreator.project.ProjectResource
import com.pandulapeter.kubrikoCreator.project.ResourceGroup
import com.pandulapeter.kubrikoCreator.sceneRuntime.SceneClasses
import com.pandulapeter.kubrikoCreator.sceneRuntime.SceneEditingState
import com.pandulapeter.kubrikoCreator.sceneRuntime.SceneView
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class RememberSceneViewTest {

    @Test
    fun whatTheProjectsManagersThrowIsReportedRatherThanCrashingTheWindow() = uiTest {
        val failures = mutableListOf<Pair<Throwable, Int?>>()
        val state = openState(ThrowingEntryPoint)
        showing {
            rememberSceneView(state) { exception, olderRevision -> failures += exception to olderRevision }
        }
        waitUntil(timeoutMillis = 5_000) { failures.isNotEmpty() }
        assertEquals(listOf<Pair<String?, Int?>>(PROBLEM to null), failures.map { (exception, olderRevision) -> exception.message to olderRevision })
    }

    @Test
    fun anErrorWhileCreatingTheViewIsReportedToo() = uiTest {
        val failures = mutableListOf<Pair<Throwable, Int?>>()
        val state = openState(ErrorEntryPoint)
        showing {
            rememberSceneView(state) { exception, olderRevision -> failures += exception to olderRevision }
        }
        waitUntil(timeoutMillis = 5_000) { failures.isNotEmpty() }
        assertEquals(listOf<Pair<String?, Int?>>(PROBLEM to null), failures.map { (exception, olderRevision) -> exception.message to olderRevision })
    }

    @Test
    fun aViewKeptBecauseTheNewerOneFailedKeepsItsClassesUntilItIsGone() = uiTest {
        val older = openState(PlainEntryPoint)
        val newer = openState(ThrowingEntryPoint, revision = 2)
        val failures = mutableListOf<Int?>()
        val shown = mutableListOf<Int>()
        var state by mutableStateOf(older)
        var isShown by mutableStateOf(true)
        var view: SceneView? = null
        showing {
            view = if (isShown) rememberSceneView(state, onShown = { shown += it }) { _, olderRevision -> failures += olderRevision } else null
        }
        waitUntil(timeoutMillis = 5_000) { view != null }
        val olderView = view
        state = newer
        // As the controller does once it shows the newer classes, which the older view doesn't follow.
        older.classes.release()
        waitUntil(timeoutMillis = 5_000) { failures.isNotEmpty() }
        waitForIdle()
        assertEquals(listOf<Int?>(1), failures)
        mainClock.advanceTimeBy(SETTLING_TIME_IN_MILLISECONDS * 2)
        assertEquals(listOf(1), shown, "The view that failed was never shown.")
        assertSame(olderView, view)
        assertTrue(older.classes.isHeld(), "the older view is still on screen")
        newer.classes.release()
        assertFalse(newer.classes.isHeld(), "the view that failed doesn't hold its classes")
        isShown = false
        waitForIdle()
        assertFalse(older.classes.isHeld(), "the older view is gone")
    }

    @Test
    fun aViewReplacedByOneOfNewerClassesLetsItsOwnGo() = uiTest {
        val older = openState(PlainEntryPoint)
        val newer = openState(PlainEntryPoint, revision = 2)
        var state by mutableStateOf(older)
        var view: SceneView? = null
        showing {
            view = rememberSceneView(state) { exception, _ -> throw exception }
        }
        waitUntil(timeoutMillis = 5_000) { view != null }
        val olderView = view
        state = newer
        older.classes.release()
        waitUntil(timeoutMillis = 5_000) { view !== olderView }
        waitForIdle()
        assertFalse(older.classes.isHeld())
        newer.classes.release()
        assertTrue(newer.classes.isHeld(), "the newer view is on screen")
    }

    @Test
    fun aViewCountsAsShownOnlyOnceItWasOnTheScreenForAWhile() = uiTest {
        var state by mutableStateOf(openState(PlainEntryPoint))
        val shown = mutableListOf<Int>()
        var view: SceneView? = null
        mainClock.autoAdvance = false
        showing {
            view = rememberSceneView(state, onShown = { shown += it }) { exception, _ -> throw exception }
        }
        waitUntil(timeoutMillis = 5_000) { mainClock.advanceTimeByFrame().let { view != null } }
        mainClock.advanceTimeBy(SETTLING_TIME_IN_MILLISECONDS / 2)
        assertEquals(emptyList(), shown)
        val first = view
        state = openState(PlainEntryPoint, revision = 2)
        waitForIdle()
        waitUntil(timeoutMillis = 5_000) { mainClock.advanceTimeByFrame().let { view !== first } }
        mainClock.advanceTimeBy(SETTLING_TIME_IN_MILLISECONDS * 2)
        assertEquals(2, shown.last())
    }

    @Test
    fun aViewThatCantBeCreatedIsNeverShown() = uiTest {
        val state = openState(ThrowingEntryPoint)
        val shown = mutableListOf<Int>()
        val failures = mutableListOf<Throwable>()
        showing {
            rememberSceneView(state, onShown = { shown += it }) { exception, _ -> failures += exception }
        }
        waitUntil(timeoutMillis = 5_000) { failures.isNotEmpty() }
        mainClock.advanceTimeBy(SETTLING_TIME_IN_MILLISECONDS * 2)
        assertEquals(emptyList(), shown)
    }

    @Test
    fun noViewIsCreatedFromClassesAlreadyReleased() = uiTest {
        val state = openState(ThrowingEntryPoint)
        state.classes.release()
        val failures = mutableListOf<Throwable>()
        var view: SceneView? = null
        showing {
            view = rememberSceneView(state) { exception, _ -> failures += exception }
        }
        waitForIdle()
        assertNull(view)
        assertEquals(emptyList(), failures)
    }

    private fun openState(entryPoint: CreatorEntryPoint, revision: Int = 1) = SceneEditingState.Open(
        scene = ProjectResource(ResourceGroup.SCENES, File("main.json"), "main.json"),
        entryPoint = entryPoint,
        classes = testSceneClasses(),
        actors = emptyList(),
        revision = revision,
    )

    /**
     * Whether anything still holds these classes.
     */
    private fun SceneClasses.isHeld() = retain().also { isHeld -> if (isHeld) release() }

    private object PlainEntryPoint : CreatorEntryPoint {
        override fun createSerializationManager(): SerializationManager<EditableMetadata<*>, Editable<*>> = EditableMetadata.newSerializationManagerInstance()
    }

    private object ErrorEntryPoint : CreatorEntryPoint {
        override fun createSerializationManager(): SerializationManager<EditableMetadata<*>, Editable<*>> = EditableMetadata.newSerializationManagerInstance()

        override fun createCustomManagers(): List<Manager> = throw AssertionError(PROBLEM)
    }

    private object ThrowingEntryPoint : CreatorEntryPoint {
        override fun createSerializationManager(): SerializationManager<EditableMetadata<*>, Editable<*>> = EditableMetadata.newSerializationManagerInstance()

        override fun createCustomManagers(): List<Manager> = throw IllegalStateException(PROBLEM)
    }

    private companion object {
        const val PROBLEM = "The Lives Manager couldn't read its settings."
    }
}
