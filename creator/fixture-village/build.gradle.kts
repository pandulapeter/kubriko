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
 * Creator's commands and code generator, with the fixture projects of their tests.
 */
val projectWriter: Configuration by configurations.creating

dependencies {
    projectWriter(testFixtures(projects.creator.commands))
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

val writtenDirectory = layout.buildDirectory.dir("written")
val projectDirectory = writtenDirectory.map { it.dir("village") }

val writeProject by tasks.registering(JavaExec::class) {
    description = "Makes the Village's project and generates its code."
    classpath = projectWriter
    mainClass = "com.pandulapeter.kubrikoCreator.context.VillageProject"
    val directory = writtenDirectory.get().asFile
    args(directory.absolutePath)
    inputs.files(projectWriter)
    outputs.dir(directory)
}

kotlin.sourceSets.main {
    kotlin.srcDir(files(projectDirectory.map { it.dir("src/commonMain/kotlin") }).builtBy(writeProject))
    // The rest of the template reads what the project's own build script generates.
    kotlin.exclude("com/example/village/*.kt")
}

compose.resources {
    packageOfResClass = "com.example.village.resources"
    publicResClass = true
    customDirectory("main", projectDirectory.map { it.dir("src/commonMain/composeResources") })
}

// Compose's resource tasks read the written project's resources without taking them from the task.
tasks.matching { it.name.contains("Resources") }.configureEach {
    dependsOn(writeProject)
}
