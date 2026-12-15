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
import androidx.compose.runtime.remember
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.custom_events
import kubriko.creator.generated.resources.project_custom_blocks
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * A row of the sidebar that is there whatever the project holds, opening what the whole project shares.
 */
internal enum class SidebarFixedRow(val title: StringResource) {

    /**
     * The project's own custom Blocks, which every Actor type calls, edited as one type's Events are.
     */
    SHARED_CUSTOM_BLOCKS(Res.string.project_custom_blocks),

    /**
     * The project's custom Events, which every type sends and receives, edited in an editor of their own.
     */
    CUSTOM_EVENTS(Res.string.custom_events),
}

/**
 * The [SidebarFixedRow]s the sidebar's filter [query] finds by their titles, as it finds items by their names.
 */
@Composable
internal fun rememberMatchingFixedRows(query: String): Set<SidebarFixedRow> {
    val titles = SidebarFixedRow.entries.map { stringResource(it.title) }
    return remember(titles, query) { SidebarFixedRow.entries.filterTo(HashSet()) { matchesSidebarFilter(titles[it.ordinal], query) } }
}
