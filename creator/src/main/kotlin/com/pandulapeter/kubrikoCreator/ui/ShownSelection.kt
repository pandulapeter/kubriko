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

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import com.pandulapeter.kubrikoCreator.actors.store.BlockTypesController
import com.pandulapeter.kubrikoCreator.workspace.SelectionController
import com.pandulapeter.kubrikoCreator.workspace.WorkspaceSelection

/**
 * What the workspace shows: what is selected, with a type called what it is now. The [selection] follows [blockTypes] a
 * dispatch later, and a rename drawn in between would find no type of the old name and close its editor.
 */
@Composable
internal fun shownSelectionOf(selection: SelectionController, blockTypes: BlockTypesController?): WorkspaceSelection =
    selection.current.collectAsState().value.withTypeNamed(blockTypes?.selectedName?.collectAsState()?.value)

/**
 * This selection with the type it shows, if it shows one, called [name], or left as it is while no type is selected (null).
 */
internal fun WorkspaceSelection.withTypeNamed(name: String?) = if (this is WorkspaceSelection.BlockType && name != null) WorkspaceSelection.BlockType(name) else this
