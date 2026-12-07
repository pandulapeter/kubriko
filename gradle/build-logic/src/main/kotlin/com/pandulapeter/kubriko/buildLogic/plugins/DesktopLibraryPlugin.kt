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

import com.pandulapeter.kubriko.buildLogic.extensions.configureDesktopKotlinMultiplatform
import com.pandulapeter.kubriko.buildLogic.extensions.libs
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension

/**
 * A Kotlin Multiplatform library with only the desktop (JVM) target, for code that can't run anywhere else: a module
 * with no common sources would otherwise publish empty variants for the other targets, which Kotlin/Native no longer
 * builds a klib for.
 */
class DesktopLibraryPlugin : Plugin<Project> {

    override fun apply(target: Project): Unit = with(target) {
        pluginManager.apply(libs.findPlugin("kotlin-multiplatform").get().get().pluginId)
        pluginManager.apply(StylePlugin::class.java)
        extensions.configure<KotlinMultiplatformExtension>(::configureDesktopKotlinMultiplatform)
    }
}
