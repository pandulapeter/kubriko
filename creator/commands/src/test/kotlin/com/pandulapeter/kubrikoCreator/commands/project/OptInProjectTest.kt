/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands.project

import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.assertWritesAreItsOwn
import com.pandulapeter.kubrikoCreator.commands.commandContext
import com.pandulapeter.kubrikoCreator.foundation.englishWith
import com.pandulapeter.kubrikoCreator.template.OptInChange
import com.pandulapeter.kubrikoCreator.template.OptInProblem
import com.pandulapeter.kubrikoCreator.template.OptInStep
import com.pandulapeter.kubrikoCreator.template.OptInSteps
import com.pandulapeter.kubrikoCreator.template.ProjectOptIn
import com.pandulapeter.kubrikoCreator.testing.HandMadeProject
import com.pandulapeter.kubrikoCreator.testing.testDirectory
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import java.io.File
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class OptInProjectTest {
    private val root = testDirectory()
    private val optIn = ProjectOptIn(root, "1.2.3")
    private var checks = 0

    @Test
    fun theChangeShownIsMadeAndTheProjectLookedAtAgain() = runTest {
        HandMadeProject.writeTo(root)
        val context = context()
        assertNull(OptInProject.validate(context, input()))
        val applied = context.assertWritesAreItsOwn { OptInProject.apply(context, input(shownId())) }
        assertNull(applied.failure)
        assertNull(applied.inverse)
        assertTrue(applied.isRewritingFiles)
        assertTrue(optIn.isOptedIn)
        assertContains(File(root, HandMadeProject.INSTANCE_PATH).readText(), "*KubrikoWiring.createManagers().toTypedArray(),")
        assertEquals(1, checks)
        assertEquals(Rejection(OptInProblem.ALREADY_OPTED_IN), OptInProject.apply(context, input()).failure)
    }

    @Test
    fun aChangeThatIsNoLongerTheOneShownIsNotMade() = runTest {
        HandMadeProject.writeTo(root)
        val context = context()
        val shown = shownId()
        File(root, "game/build.gradle.kts").appendText("// Changed in IntelliJ.\n")
        assertEquals(Rejection(OptInProblem.CHANGED_SINCE_SHOWN), OptInProject.apply(context, input(shown)).failure)
        File(root, HandMadeProject.INSTANCE_PATH).let { it.writeText("\n" + it.readText()) }
        assertEquals(Rejection(OptInProblem.CHANGED_SINCE_SHOWN), OptInProject.apply(context, input(shown)).failure)
        assertEquals(Rejection(OptInProblem.NO_KUBRIKO_INSTANCE), OptInProject.apply(context, input()).failure)
        assertFalse(optIn.isOptedIn)
        assertEquals(3, checks)
    }

    @Test
    fun whatIsLeftToDoIsToldAndKeptForWhenTheProjectOpensAgain() = runTest {
        HandMadeProject.writeTo(root)
        File(root, HandMadeProject.INSTANCE_PATH).let { it.writeText(it.readText().replace("clock,", "createSerializationManager(),")) }
        val applied = OptInProject.apply(context(), input())
        val step = OptInStep.COMPLETE_SERIALIZATION
        assertEquals("""{"leftToDo":["${step.englishWith(listOf(HandMadeProject.INSTANCE_PATH))}"]}""", applied.details.toString())
        assertEquals(listOf(step to HandMadeProject.INSTANCE_PATH), OptInSteps(root).take())
    }

    @Test
    fun aProjectThatHasTypesAlreadyIsLeftAlone() = runTest {
        assertEquals(Rejection(OptInProblem.ALREADY_OPTED_IN), OptInProject.validate(commandContext(rootDirectory = root), input()))
    }

    private fun TestScope.context() = commandContext(rootDirectory = root, blockTypes = null, optIn = optIn, onProjectUpgraded = { checks++ })

    private fun shownId() = assertIs<OptInChange.Proposed>(optIn.changeFor(optIn.findInstances().single())).id

    private fun input(changeId: String? = null) = OptInProject.Input(HandMadeProject.INSTANCE_PATH, HandMadeProject.INSTANCE_LINE, changeId)
}
