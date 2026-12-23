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

import com.pandulapeter.kubrikoCreator.workspace.SelectionController
import com.pandulapeter.kubrikoCreator.workspace.WorkspaceSelection

/**
 * Shows [selection] in the center, returning false, with nothing changed, for a type or a Scene that is gone.
 */
internal fun SelectionController.show(selection: WorkspaceSelection): Boolean {
    when (selection) {
        is WorkspaceSelection.BlockType -> return selectType(selection.name)
        is WorkspaceSelection.Scene -> return openScene(selection.name)
        is WorkspaceSelection.Page -> openPage(selection.name)
        is WorkspaceSelection.Document -> openDocument(selection.path)
        is WorkspaceSelection.Sprite -> openSprite(selection.path)
        WorkspaceSelection.CustomEvents -> openCustomEvents()
        WorkspaceSelection.GameMap -> openGameMap()
        WorkspaceSelection.None -> clear()
    }
    return true
}
