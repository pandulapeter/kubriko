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
    id("kubriko-creator-module")
}

dependencies {
    api(projects.creator.core)
    implementation(libs.jgit)
    testFixturesImplementation(libs.jgit)
    testImplementation(testFixtures(projects.creator.foundation))
}

// Neither JGit nor the git program may read the configuration of whoever runs the tests, which may sign commits or run hooks.
tasks.test {
    val home = layout.buildDirectory.dir("test-home").get().asFile
    systemProperty("user.home", home.path)
    listOf("HOME", "USERPROFILE", "XDG_CONFIG_HOME").forEach { environment(it, home.path) }
    environment("GIT_CONFIG_GLOBAL", File(home, ".gitconfig").path)
    environment("GIT_CONFIG_NOSYSTEM", "1")
}
