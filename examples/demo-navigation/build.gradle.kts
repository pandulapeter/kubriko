/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
plugins {
    id("kubriko-compose-library")
}

kotlin {
    android {
        namespace = "com.pandulapeter.kubriko.demoNavigation"
    }
    sourceSets {
        commonMain.dependencies {
            api(projects.examples.shared)
            implementation(projects.engine)
            implementation(projects.plugins.navigation)
            implementation(projects.plugins.pointerInput)
            implementation(projects.tools.uiComponents)
            implementation(libs.compose.resources)
        }
        getByName("desktopTest").dependencies {
            implementation(projects.tools.gameTesting)
        }
    }
}
