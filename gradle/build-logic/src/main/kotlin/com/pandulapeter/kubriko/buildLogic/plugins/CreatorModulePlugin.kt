/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.buildLogic.plugins

import com.pandulapeter.kubriko.buildLogic.extensions.libs
import com.pandulapeter.kubriko.buildLogic.extensions.pluginId
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.plugins.BasePluginExtension
import org.gradle.api.tasks.testing.Test
import org.gradle.api.tasks.testing.logging.TestExceptionFormat
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.dependencies
import org.gradle.kotlin.dsl.withType
import org.jetbrains.kotlin.gradle.dsl.KotlinJvmProjectExtension
import java.io.File

/**
 * The system property that tells a Kubriko Creator test where the `creator` folder is, for the tests that read the sources of
 * every module.
 */
const val CREATOR_DIRECTORY_PROPERTY = "kubrikoCreator.directory"

/**
 * The system property that moves Kubriko Creator's settings folder (foundation's `SETTINGS_DIRECTORY_PROPERTY`).
 */
const val CREATOR_SETTINGS_DIRECTORY_PROPERTY = "kubriko.creator.settingsDirectory"

/**
 * Gives the tests of this task a settings folder of their own under the build folder, emptied before each run, so that
 * a test reaching Kubriko Creator's settings never reads or writes the user's.
 */
fun Test.useOwnCreatorSettingsDirectory() {
    val directory = File(temporaryDir, "creator-settings")
    systemProperty(CREATOR_SETTINGS_DIRECTORY_PROPERTY, directory.absolutePath)
    doFirst { directory.deleteRecursively() }
}

/**
 * Prints the messages and causes of this task's failed tests, not only their classes: `gradlew_retrying.sh` finds a refused
 * download of a Gradle build a test started by its message.
 */
fun Test.logFailuresInFull() {
    testLogging.exceptionFormat = TestExceptionFormat.FULL
}

/**
 * Runs the tests again once `KUBRIKO_STRESS` is set or no longer is, which Gradle doesn't know that they read: it would take a
 * stress run right after an ordinary one for up to date.
 */
fun Test.runAgainUnderStress() {
    inputs.property("KUBRIKO_STRESS", project.providers.environmentVariable("KUBRIKO_STRESS").orElse(""))
}

/**
 * A module of Kubriko Creator (a plain JVM library the `:creator` app depends on): Kotlin with serialization, the style check,
 * test fixtures, and explicit API mode, so that what a module offers the others is written `public` on purpose.
 */
class CreatorModulePlugin : Plugin<Project> {

    override fun apply(target: Project): Unit = with(target) {
        with(pluginManager) {
            apply(libs.pluginId("kotlin-desktop"))
            apply(libs.pluginId("kotlin-serialization"))
            apply("java-test-fixtures")
        }
        pluginManager.apply(StylePlugin::class.java)
        extensions.configure<KotlinJvmProjectExtension> { explicitApi() }
        extensions.configure<BasePluginExtension> { archivesName.set("kubriko-creator-${project.name}") }
        dependencies {
            add("implementation", libs.findLibrary("kotlinx-coroutines").get())
            add("implementation", libs.findLibrary("kotlinx-serialization").get())
            add("testImplementation", libs.findLibrary("kotlin-test").get())
            add("testImplementation", libs.findLibrary("kotlinx-coroutines-test").get())
            // A module's own implementation dependencies don't reach its test fixtures (they see only its API).
            listOf("kotlinx-coroutines", "kotlinx-serialization", "kotlin-test", "kotlinx-coroutines-test").forEach {
                add("testFixturesImplementation", libs.findLibrary(it).get())
            }
        }
        tasks.withType<Test>().configureEach {
            systemProperty(CREATOR_DIRECTORY_PROPERTY, rootProject.file("creator").absolutePath)
            // Gradle doesn't know that the tests read it, and would take a stress run right after an ordinary one for up to date.
            inputs.property("KUBRIKO_STRESS", providers.environmentVariable("KUBRIKO_STRESS").orElse(""))
            useOwnCreatorSettingsDirectory()
            logFailuresInFull()
            runAgainUnderStress()
        }
    }
}
