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
    alias(libs.plugins.compose.compiler)
}

// A folder on the tests' classpath that starts empty, so that a test can make a Scene's file appear while its game runs.
val appearingResources: File = layout.buildDirectory.dir("appearing-resources").get().asFile

dependencies {
    api(projects.creator.core)
    api(projects.creator.gradleSession)
    api(projects.engine)
    api(libs.compose.ui)
    // Every published module a project could use, so that a project's classes loaded next to Creator's share them
    // (sceneRuntime/ClassLoaderEntryPointLoader.kt).
    implementation(projects.plugins.audioPlayback)
    implementation(projects.plugins.collision)
    implementation(projects.plugins.gamepadInput)
    implementation(projects.plugins.keyboardInput)
    implementation(projects.plugins.navigation)
    implementation(projects.plugins.particles)
    implementation(projects.plugins.persistence)
    implementation(projects.plugins.physics)
    implementation(projects.plugins.pointerInput)
    implementation(projects.plugins.serialization)
    implementation(projects.plugins.shaders)
    implementation(projects.plugins.sprites)
    api(projects.tools.creatorApi)
    testImplementation(testFixtures(projects.creator.foundation))
    // How the text box of the conversations is looked at offscreen.
    testImplementation(testFixtures(projects.creator.uiComponents))
    testImplementation(projects.tools.testFixtures)
    // The games generated for the playable fixture and the Village, which the tests in the played package tick.
    testImplementation(projects.creator.fixturePlayable)
    testImplementation(projects.creator.fixtureVillage)
    testImplementation(projects.tools.gameTesting)
    testImplementation(libs.compose.foundation)
    // Skia's native library, which decoding a sprite needs; the app brings its own through compose.desktop.currentOs.
    testRuntimeOnly(org.jetbrains.compose.ComposePlugin.DesktopDependencies.currentOs)
    testRuntimeOnly(files(appearingResources))
}

tasks.test {
    systemProperty("kubrikoCreator.appearingResources", appearingResources.absolutePath)
    systemProperty("java.util.prefs.PreferencesFactory", "com.pandulapeter.kubrikoCreator.sceneRuntime.played.InMemoryPreferencesFactory")
    doFirst {
        appearingResources.deleteRecursively()
        appearingResources.mkdirs()
    }
}

// The Managers Kubriko Creator generates word for word into every project, compiled and run against this engine.
sourceSets.test {
    kotlin.srcDir(rootProject.layout.projectDirectory.dir("creator/core/src/main/resources/codegen"))
}
