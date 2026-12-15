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

import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import com.pandulapeter.kubrikoCreator.context.HealthFinding
import com.pandulapeter.kubrikoCreator.ui.HealthFindingPlace
import com.pandulapeter.kubrikoCreator.ui.place
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.game_map_worth_a_look

/**
 * What about the game is worth a look, at the top of the map, each opening where it is fixed ([HealthFindingPlace]) on a
 * click.
 */
internal fun LazyGridScope.healthSection(
    findings: List<HealthFinding>,
    onTypeSelected: (String) -> Unit,
    onSceneSelected: (String) -> Unit,
    onPageSelected: (String) -> Unit,
    onGameSettingsSelected: () -> Unit,
    onCustomEventSelected: (String) -> Unit,
) {
    if (findings.isEmpty()) return
    fullWidthItem(key = "health") { SectionTitle(Res.string.game_map_worth_a_look) }
    items(findings, key = { "health:$it" }, span = { GridItemSpan(maxLineSpan) }) { finding ->
        Text(
            modifier = Modifier.gameMapRow {
                when (val place = finding.place) {
                    is HealthFindingPlace.Type -> onTypeSelected(place.name)
                    is HealthFindingPlace.Scene -> onSceneSelected(place.name)
                    is HealthFindingPlace.Page -> onPageSelected(place.name)
                    HealthFindingPlace.GameSettings -> onGameSettingsSelected()
                    is HealthFindingPlace.CustomEvent -> onCustomEventSelected(place.name)
                    null -> Unit
                }
            },
            text = finding.text(),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
        )
    }
}
