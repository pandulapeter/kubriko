/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.demoNavigation.implementation

import androidx.compose.runtime.Composable
import com.pandulapeter.kubriko.shared.StateHolder
import com.pandulapeter.kubriko.uiComponents.utilities.preloadedImageVector
import com.pandulapeter.kubriko.uiComponents.utilities.preloadedString
import kubriko.examples.demo_navigation.generated.resources.Res
import kubriko.examples.demo_navigation.generated.resources.description
import kubriko.examples.demo_navigation.generated.resources.ic_paths
import kubriko.examples.demo_navigation.generated.resources.paths

sealed interface NavigationDemoStateHolder : StateHolder {

    companion object {
        @Composable
        fun areResourcesLoaded() = preloadedImageVector(Res.drawable.ic_paths).value != null &&
                preloadedString(Res.string.description).value.isNotBlank() &&
                preloadedString(Res.string.paths).value.isNotBlank()
    }
}
