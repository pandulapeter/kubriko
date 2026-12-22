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
    artifactId = "plugin-shaders"
}

kotlin {
    android {
        namespace = "com.pandulapeter.kubriko.shaders"
    }
    sourceSets {
        commonMain.dependencies {
            api(projects.engine)
        }
        // What the blur does to pixels is tested offscreen, which needs Skia's native library.
        desktopTest.dependencies {
            implementation(compose.desktop.currentOs)
        }
    }
}
