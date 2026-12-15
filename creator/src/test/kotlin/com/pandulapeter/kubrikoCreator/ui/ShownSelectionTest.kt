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

import com.pandulapeter.kubrikoCreator.sceneRuntime.SceneEditingState
import com.pandulapeter.kubrikoCreator.workspace.WorkspaceSelection
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

class ShownSelectionTest {

    @Test
    fun aTypeRenamedBeforeTheSelectionFollowsIsShownUnderItsNewName() {
        assertEquals(WorkspaceSelection.BlockType("Puck"), WorkspaceSelection.BlockType("Ball").withTypeNamed("Puck"))
    }

    @Test
    fun aTypeDeselectedStaysShownUntilTheSelectionFollows() {
        assertEquals(WorkspaceSelection.BlockType("Ball"), WorkspaceSelection.BlockType("Ball").withTypeNamed(null))
    }

    @Test
    fun whatIsNoTypeIsShownAsItIs() {
        assertEquals(WorkspaceSelection.Page("cave"), WorkspaceSelection.Page("cave").withTypeNamed("Ball"))
        assertEquals(WorkspaceSelection.None, WorkspaceSelection.None.withTypeNamed("Ball"))
    }

    @Test
    fun aRenamedSpriteFadesNothingInAndAnotherOneDoes() {
        val ball = shownContentKey(WorkspaceSelection.Sprite("drawable/ball.png"), 0, SceneEditingState.Closed, spriteIdentity = "first")
        assertEquals(ball, shownContentKey(WorkspaceSelection.Sprite("drawable/orb.png"), 0, SceneEditingState.Closed, spriteIdentity = "first"))
        assertNotEquals(ball, shownContentKey(WorkspaceSelection.Sprite("drawable/wall.png"), 0, SceneEditingState.Closed, spriteIdentity = "second"))
    }

    @Test
    fun aRenamedTypeFadesNothingInAndAnotherOneDoes() {
        val ball = shownContentKey(WorkspaceSelection.BlockType("Ball"), 1, SceneEditingState.Closed)
        assertEquals(ball, shownContentKey(WorkspaceSelection.BlockType("Puck"), 1, SceneEditingState.Closed))
        assertNotEquals(ball, shownContentKey(WorkspaceSelection.BlockType("Wall"), 2, SceneEditingState.Closed))
    }
}
