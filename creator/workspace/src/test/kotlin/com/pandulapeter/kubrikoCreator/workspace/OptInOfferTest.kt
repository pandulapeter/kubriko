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

import com.pandulapeter.kubrikoCreator.project.LocalProjectStore
import com.pandulapeter.kubrikoCreator.template.OptInChange
import com.pandulapeter.kubrikoCreator.template.ProjectOptIn
import com.pandulapeter.kubrikoCreator.testing.HandMadeProject
import com.pandulapeter.kubrikoCreator.testing.testDirectory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class OptInOfferTest {
    private val root = testDirectory()

    private fun TestScope.offer() = UnconfinedTestDispatcher(testScheduler).let { dispatcher ->
        OptInOffer(root, ProjectOptIn(root, "1.2.3"), CoroutineScope(backgroundScope.coroutineContext + dispatcher), dispatcher)
    }

    @Test
    fun itIsPointedOutOnceTheProjectIsKnownToHaveAGame() = runTest {
        val offer = offer()
        assertNull(offer.instances.value)
        offer.refresh()
        assertEquals(emptyList(), offer.instances.value)
        assertFalse(offer.isShown.value)
        HandMadeProject.writeTo(root)
        offer.refresh()
        assertTrue(offer.isShown.value)
        assertIs<OptInChange.Proposed>(offer.changeFor(offer.instances.value!!.single()))
    }

    @Test
    fun turningItDownIsKeptOnThisComputer() = runTest {
        HandMadeProject.writeTo(root)
        val offer = offer().also { it.refresh() }
        offer.dismiss()
        assertFalse(offer.isShown.value)
        assertTrue(File(root, "${LocalProjectStore.FOLDER}/opt-in-offer.json").isFile)
        assertFalse(offer().also { it.refresh() }.isShown.value)
    }

    @Test
    fun settingsThatAppearFromElsewhereTakeIt() = runTest {
        HandMadeProject.writeTo(root)
        val offer = offer().also { it.refresh() }
        assertFalse(offer.isTaken.value)
        val settings = File(root, ".kubriko/project.json").apply { parentFile.mkdirs() }
        settings.writeText("<<<<<<< HEAD\n")
        offer.refresh()
        assertFalse(offer.isTaken.value, "a project whose settings can't be read doesn't open")
        settings.writeText("{ \"packageName\": \"com.example.caves\" }")
        offer.refresh()
        assertTrue(offer.isTaken.value)
    }
}
