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
    alias(libs.plugins.kotlin.desktop)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.compose)
    alias(libs.plugins.compose.compiler)
    id("kubriko-style")
}

/**
 * Creator's code generator, with the fixture projects of its tests.
 */
val projectWriter: Configuration by configurations.creating

dependencies {
    projectWriter(testFixtures(projects.creator.core))
    // Every published module a project can use, as a project made from the templates may.
    api(projects.engine)
    api(projects.plugins.audioPlayback)
    api(projects.plugins.collision)
    api(projects.plugins.gamepadInput)
    api(projects.plugins.keyboardInput)
    api(projects.plugins.navigation)
    api(projects.plugins.particles)
    api(projects.plugins.persistence)
    api(projects.plugins.physics)
    api(projects.plugins.pointerInput)
    api(projects.plugins.serialization)
    api(projects.plugins.shaders)
    api(projects.plugins.sprites)
    api(projects.tools.creatorApi)
    api(projects.tools.sceneEditorApi)
    api(libs.compose.resources)
    implementation(libs.kotlinx.serialization)
}

val projectDirectory = layout.buildDirectory.dir("project")

val writeProject by tasks.registering(JavaExec::class) {
    description = "Writes the Every Block project and generates its code."
    classpath = projectWriter
    mainClass = "com.pandulapeter.kubrikoCreator.actors.FixtureProjectWriter"
    val directory = projectDirectory.get().asFile
    args("every-block", directory.absolutePath)
    inputs.files(projectWriter)
    outputs.dir(directory)
}

kotlin.sourceSets.main {
    kotlin.srcDir(files(projectDirectory.map { it.dir("src/commonMain/kotlin") }).builtBy(writeProject))
}

compose.resources {
    packageOfResClass = "com.example.integration.resources"
    publicResClass = true
    customDirectory("main", projectDirectory.map { it.dir("src/commonMain/composeResources") })
}

// Compose's resource tasks read the written project's resources without taking them from the task.
tasks.matching { it.name.contains("Resources") }.configureEach {
    dependsOn(writeProject)
}
