/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.buildLogic.extensions

import com.android.build.api.dsl.KotlinMultiplatformAndroidLibraryTarget
import org.gradle.api.Project
import org.gradle.api.tasks.testing.Test
import org.gradle.jvm.toolchain.JavaLanguageVersion
import org.gradle.kotlin.dsl.configure
import org.jetbrains.kotlin.gradle.ExperimentalKotlinGradlePluginApi
import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension
import org.jetbrains.kotlin.gradle.plugin.mpp.TestExecutable
import org.jetbrains.kotlin.gradle.targets.js.ir.KotlinJsIrLink
import org.jetbrains.kotlin.gradle.targets.js.testing.KotlinJsTest
import org.jetbrains.kotlin.gradle.targets.native.tasks.KotlinNativeTest
import org.jetbrains.kotlin.gradle.tasks.KotlinNativeLink

internal fun Project.configureKotlinMultiplatform(
    extension: KotlinMultiplatformExtension
) = extension.apply {
    configureDesktopKotlinMultiplatform(this)
    extension.configure<KotlinMultiplatformAndroidLibraryTarget> {
        minSdk = libs.findVersion("android-minSdk").get().toString().toInt()
        compileSdk {
            version = release(libs.findVersion("android-compileSdk").get().toString().toInt()) {
                minorApiLevel = libs.findVersion("android-compileSdkMinor").get().toString().toInt()
            }
        }
        androidResources.enable = true
        withHostTest { }
        packaging {
            resources {
                excludes += "/META-INF/{AL2.0,LGPL2.1}"
            }
        }
    }
    iosArm64()
    iosSimulatorArm64()
    @OptIn(ExperimentalWasmDsl::class)
    wasmJs {
        browser()
    }
    @OptIn(ExperimentalKotlinGradlePluginApi::class)
    applyDefaultHierarchyTemplate {
        common {
            group("skiko") {
                withJvm()
                group("ios")
                group("web")
            }
        }
    }
    // Running these needs a browser or an iOS simulator; their compilations still run, so commonTest must compile everywhere.
    // A disabled task's dependencies still run, so the runs also drop their dependencies (the repo-wide npm install) and
    // the test binaries they would have consumed are not linked.
    tasks.withType(KotlinJsTest::class.java).configureEach {
        enabled = false
        setDependsOn(emptyList<Any>())
    }
    tasks.withType(KotlinNativeTest::class.java).configureEach {
        enabled = false
        setDependsOn(emptyList<Any>())
    }
    tasks.withType(KotlinNativeLink::class.java).matching { it.binary is TestExecutable }.configureEach { enabled = false }
    tasks.withType(KotlinJsIrLink::class.java).matching { it.name.startsWith("compileTest") }.configureEach { enabled = false }
    tasks.matching { it.name.startsWith("wasmJsTestTest") && it.name.endsWith("ExecutableCompileSync") }.configureEach { enabled = false }
    // The Android host compilation is declared only so that commonTest compiles for Android too; its tests run on the desktop JVM.
    tasks.matching { it.name == "testAndroidHostTest" }.configureEach {
        enabled = false
        setDependsOn(emptyList<Any>())
    }
    // Libraries declare no Wasm executable, which this Compose check demands only for the browser test runs disabled above.
    tasks.matching { it.name == "checkComposeUiTestConfigurationForWasmJs" }.configureEach { enabled = false }
}

/**
 * The desktop (JVM) target alone, with the toolchain and test dependencies every Kubriko library shares.
 */
internal fun Project.configureDesktopKotlinMultiplatform(
    extension: KotlinMultiplatformExtension
) = extension.apply {
    jvmToolchain {
        languageVersion.set(JavaLanguageVersion.of(21))
    }
    jvm("desktop")
    sourceSets.getByName("commonTest").dependencies {
        implementation(libs.findLibrary("kotlin-test").get())
        implementation(libs.findLibrary("kotlinx-coroutines-test").get())
    }
    // Gradle doesn't know that the tests read it, and would take a stress run right after an ordinary one for up to date.
    tasks.withType(Test::class.java).configureEach {
        inputs.property("KUBRIKO_STRESS", providers.environmentVariable("KUBRIKO_STRESS").orElse(""))
    }
    if (path != ":tools:test-fixtures") {
        sourceSets.getByName("desktopTest").dependencies {
            implementation(project(":tools:test-fixtures"))
        }
    }
}
