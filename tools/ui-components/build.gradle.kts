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
    id("kubriko-public-artifact")
}

artifactMetadata {
    artifactId = "tool-ui-components"
}

kotlin {
    android {
        namespace = "com.pandulapeter.kubriko.uiComponents"
    }
    sourceSets {
        commonMain.dependencies {
            api(libs.compose.material3)
            implementation(libs.compose.resources)
        }
        // The text fields are tested offscreen, which needs Compose's UI tests and Skia's native library.
        desktopTest.dependencies {
            implementation(compose.desktop.uiTestJUnit4)
            implementation(compose.desktop.currentOs)
        }
    }
}
