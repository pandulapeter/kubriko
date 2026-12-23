/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands.scenes

import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.LookupProblem
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.assertRoundTrip
import com.pandulapeter.kubrikoCreator.commands.commandContext
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(EditorMutation::class)
class DuplicateSceneTest {
    private val content = "[\r\n  {\"typeId\": \"Wall\", \"state\": \"{}\", \"id\": \"a\"}\r\n]\r\n"

    private fun TestScope.context() = commandContext().apply {
        scenes.create("levels/cave", content, "The dark one.")
        scenes.takeChanges()
    }

    private fun CommandContext.contents() = scenes.names().associateWith { scenes.read(it) to scenes.descriptions.of(it) }

    @Test
    fun aCopyHasTheSameTextAndDescriptionAndIsOneUndoStep() = runTest {
        val copied = context().run { assertRoundTrip(Invocation(DuplicateScene, DuplicateScene.Input("levels/cave", "levels/cave-copy"))) { contents() } }
        val cave: Pair<String?, String?> = content to "The dark one."
        assertEquals(mapOf("levels/cave" to cave, "levels/cave-copy" to cave), copied)
    }

    @Test
    fun aFolderMadeForTheCopyGoesWithIt() = runTest {
        val context = context()
        context.assertRoundTrip(Invocation(DuplicateScene, DuplicateScene.Input("levels/cave", "far/cave"))) { context.scenes.folders() }
        assertEquals(setOf("far", "levels"), context.scenes.folders())
    }

    @Test
    fun aCopyNeedsASceneThatCanBeReadAndAFreeName() = runTest {
        val context = context()
        context.scenes.write("broken", "{")
        fun problemOf(scene: String, newName: String) = DuplicateScene.validate(context, DuplicateScene.Input(scene, newName))
        assertEquals(Rejection(CommandProblem.SCENE_NAME_TAKEN), problemOf("levels/cave", "Levels/CAVE"))
        assertEquals(Rejection(CommandProblem.SCENE_FOLDER_RESERVED, "build"), problemOf("levels/cave", "levels/build/cave"))
        assertEquals(Rejection(CommandProblem.SCENE_INVALID, "broken"), problemOf("broken", "whole"))
        assertEquals(Rejection(LookupProblem.SCENE_MISSING, "zzz"), problemOf("zzz", "ocean"))
    }
}
