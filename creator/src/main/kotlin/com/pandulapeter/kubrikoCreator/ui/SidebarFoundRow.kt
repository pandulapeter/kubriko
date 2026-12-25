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

import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.runtime.Composable
import com.pandulapeter.kubrikoCreator.ui.components.Accent
import org.jetbrains.compose.resources.DrawableResource

/**
 * The row of [item], [depth] levels in, which goes to it ([LocalPlaceOpening]).
 */
@Composable
internal fun LazyItemScope.SidebarFoundRow(
    item: SidebarFoundItem,
    icon: DrawableResource,
    accent: Accent,
    depth: Int,
) {
    val opening = LocalPlaceOpening.current
    SidebarItem(
        modifier = sidebarItemMotion(),
        icon = icon,
        text = item.name,
        onClick = { opening.open(item.target) },
        depth = depth,
        accent = accent,
    )
}
