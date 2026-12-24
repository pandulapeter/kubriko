/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.actorTypes

import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import com.pandulapeter.kubrikoCreator.ui.components.IconActionButton
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.action_show_as_cards
import kubriko.creator.generated.resources.action_show_as_page
import kubriko.creator.generated.resources.ic_block
import kubriko.creator.generated.resources.ic_page

/**
 * Whether types are shown as pages rather than as cards, one Creator setting, which [onChange] keeps.
 */
internal data class PageViewSetting(
    val isPage: Boolean,
    val onChange: (Boolean) -> Unit,
)

internal val LocalPageViewSetting = compositionLocalOf { PageViewSetting(isPage = false, onChange = {}) }

/**
 * Switches the type shown between a page and cards.
 */
@Composable
internal fun PageViewButton() {
    val setting = LocalPageViewSetting.current
    IconActionButton(
        icon = if (setting.isPage) Res.drawable.ic_block else Res.drawable.ic_page,
        label = if (setting.isPage) Res.string.action_show_as_cards else Res.string.action_show_as_page,
        onClick = { setting.onChange(!setting.isPage) },
    )
}
