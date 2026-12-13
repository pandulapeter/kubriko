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
    artifactId = "plugin-pointer-input"
}

kotlin {
    android {
        namespace = "com.pandulapeter.kubriko.pointerInput"
    }
    sourceSets {
        commonMain.dependencies {
            api(projects.engine)
        }
        // The manager's handlers are tested with the events of an offscreen scene, which needs Compose's UI tests and Skia's native library.
        desktopTest.dependencies {
            implementation(compose.desktop.uiTestJUnit4)
            implementation(compose.desktop.currentOs)
        }
    }
}
