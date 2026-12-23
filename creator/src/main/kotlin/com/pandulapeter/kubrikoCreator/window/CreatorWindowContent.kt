/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.window

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.key
import androidx.compose.ui.window.FrameWindowScope
import androidx.compose.ui.window.WindowState
import com.pandulapeter.kubrikoCreator.settings.CreatorSettings
import com.pandulapeter.kubrikoCreator.ui.AppActions
import com.pandulapeter.kubrikoCreator.ui.FileChoosing
import com.pandulapeter.kubrikoCreator.ui.LocalAppActions
import com.pandulapeter.kubrikoCreator.ui.LocalFileChoosing
import com.pandulapeter.kubrikoCreator.ui.components.LocalIsAiEnabled
import com.pandulapeter.kubrikoCreator.ui.components.LocalOpenDialogs
import com.pandulapeter.kubrikoCreator.ui.components.ProvideSystemOpening
import com.pandulapeter.kubrikoCreator.ui.theme.CreatorTheme
import com.pandulapeter.kubrikoCreator.ui.theme.ProvideInterfaceScale

/**
 * What every screen of the app is shown in: the menu bar, the insets of the title bar, the theme and the interface scale
 * of [settings], and what the window gives all of its [content] through composition locals.
 *
 * @param recoveries How many times the content was thrown away after it threw, each of which builds it again from nothing.
 */
@Composable
internal fun FrameWindowScope.CreatorWindowContent(
    actions: AppActions,
    fileChoosing: FileChoosing,
    settings: CreatorSettings,
    titleBar: ExtendedTitleBar?,
    windowState: WindowState,
    recoveries: Int,
    content: @Composable () -> Unit,
) {
    CreatorMenuBar(actions = actions, isAiEnabled = settings.isAiEnabled)
    TitleBarInsets(
        titleBar = titleBar,
        isFullscreen = rememberIsFullscreen(window = window, windowState = windowState),
    ) {
        key(recoveries) {
            ProvideInterfaceScale(settings.interfaceScale) {
                CreatorTheme(settings.theme) {
                    titleBar?.let { TitleBarAppearance(window = window, titleBar = it) }
                    CompositionLocalProvider(
                        LocalIsAiEnabled provides settings.isAiEnabled,
                        LocalAppActions provides actions,
                        LocalOpenDialogs provides actions.openDialogs,
                        LocalFileChoosing provides fileChoosing,
                    ) {
                        ProvideTrackpadPinches(window.rootPane) { ProvideSystemOpening(content = content) }
                    }
                }
            }
        }
    }
}
