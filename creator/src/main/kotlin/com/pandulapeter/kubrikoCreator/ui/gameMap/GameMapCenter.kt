/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.gameMap

import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Modifier
import com.pandulapeter.kubrikoCreator.workspace.GameMap
import com.pandulapeter.kubrikoCreator.workspace.SelectionController
import kotlinx.coroutines.flow.StateFlow

/**
 * The Game map as the workspace's center shows it, opening what is clicked in its own place through [selection].
 *
 * @param gameMap The map, which is worked out only while it is collected, so only while this is shown.
 * @param scroll Where it is scrolled to, kept by whoever outlasts it.
 * @param onGameSettingsSelected Opens the game's settings, which name the Scene it starts with.
 */
@Composable
internal fun GameMapCenter(
    gameMap: StateFlow<GameMap?>,
    selection: SelectionController,
    scroll: LazyGridState,
    onGameSettingsSelected: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val map = gameMap.collectAsState().value
    GameMapView(
        modifier = modifier,
        scroll = scroll,
        digest = map?.digest,
        findings = map?.findings.orEmpty(),
        pages = map?.pages.orEmpty(),
        onTypeSelected = { selection.selectType(it) },
        onSceneSelected = { selection.openScene(it) },
        onPageSelected = selection::openPage,
        onGameSettingsSelected = onGameSettingsSelected,
        onCustomEventSelected = selection::openCustomEvents,
    )
}
