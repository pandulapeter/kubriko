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

import androidx.compose.ui.geometry.Offset

/**
 * What a right-click on the Scene canvas was made on: the Actors [actorIds], none on empty space, at [point], in scene
 * units.
 */
internal data class SceneMenuTarget(
    val actorIds: List<String>,
    val point: Offset,
)

/**
 * The Actors the menu of [actorId] is for, as in a file manager: all of [selectedIds] when it is one of them, and
 * otherwise it alone, which is then selected; none on empty space (null).
 */
internal fun menuTargetOf(selectedIds: List<String>, actorId: String?): List<String> = when (actorId) {
    null -> emptyList()
    in selectedIds -> selectedIds
    else -> listOf(actorId)
}
