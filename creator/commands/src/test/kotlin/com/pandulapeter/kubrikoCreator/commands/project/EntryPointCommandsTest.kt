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

import com.pandulapeter.kubrikoCreator.commands.Applied
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.assertRoundTrip
import com.pandulapeter.kubrikoCreator.commands.commandContext
import com.pandulapeter.kubrikoCreator.project.EntryPointSettings
import com.pandulapeter.kubrikoCreator.project.ProjectFolderGoneException
import kotlinx.coroutines.test.runTest
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class EntryPointCommandsTest {

    @Test
    fun theDefaultAndTheRoleAreWrittenBesideEachOtherAndUndoneApart() = runTest {
        val context = commandContext()
        val root = context.project.rootDirectory
        context.assertRoundTrip(Invocation(SetDefaultEntryPoint, SetDefaultEntryPoint.Input("web", "web:demo"))) { EntryPointSettings.read(root) }
        val undoRole = checkNotNull(SetEntryPointRole.apply(context, SetEntryPointRole.Input("desktop:editor", isTool = true)).inverse)
        assertEquals(EntryPointSettings(listOf("web:demo"), mapOf("desktop:editor" to true)), EntryPointSettings.read(root))
        SetDefaultEntryPoint.apply(context, SetDefaultEntryPoint.Input("web", "web:game"))
        assertEquals(Invocation(SetEntryPointRole, SetEntryPointRole.Input("desktop:editor", isTool = null)), undoRole)
        SetEntryPointRole.apply(context, SetEntryPointRole.Input("desktop:editor", isTool = null))
        assertEquals(EntryPointSettings(listOf("web:game")), EntryPointSettings.read(root))
    }

    @Test
    fun goingBackToWhatTheBuildSuggestsLeavesNoFileAndChangingNothingIsNoStep() = runTest {
        val context = commandContext()
        val file = File(context.project.rootDirectory, EntryPointSettings.FILE)
        assertEquals(Applied(inverse = null, isUnchanged = true), SetDefaultEntryPoint.apply(context, SetDefaultEntryPoint.Input("web")))
        assertFalse(file.exists())
        assertFalse(SetDefaultEntryPoint.apply(context, SetDefaultEntryPoint.Input("web", "web:demo")).isUnchanged)
        assertTrue(file.isFile)
        assertEquals(Applied(inverse = null, isUnchanged = true), SetDefaultEntryPoint.apply(context, SetDefaultEntryPoint.Input("web", "web:demo")))
        SetDefaultEntryPoint.apply(context, SetDefaultEntryPoint.Input("web"))
        assertFalse(file.exists())
    }

    @Test
    fun aProjectWhoseFolderIsGoneIsntMadeAgain() = runTest {
        val context = commandContext()
        val root = context.project.rootDirectory
        root.deleteRecursively()
        assertFailsWith<ProjectFolderGoneException> { SetDefaultEntryPoint.apply(context, SetDefaultEntryPoint.Input("web", "web:demo")) }
        assertFalse(root.exists())
    }
}
