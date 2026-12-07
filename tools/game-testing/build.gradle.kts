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
    id("kubriko-library")
    id("kubriko-public-artifact")
}

artifactMetadata {
    artifactId = "tool-game-testing"
}

kotlin {
    android {
        namespace = "com.pandulapeter.kubriko.gameTesting"
    }
    sourceSets {
        getByName("desktopMain") {
            dependencies {
                api(projects.engine)
                api(projects.plugins.gamepadInput)
                api(projects.plugins.keyboardInput)
                api(projects.plugins.pointerInput)
                api(projects.plugins.serialization)
            }
        }
    }
}
