/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.template

import com.pandulapeter.kubrikoCreator.project.VersionCatalog

/**
 * Template version 14: Compose Multiplatform 1.13, which Kubriko is built with, needs the Android API 37.1, a minor API
 * level the plain `compileSdk = …` line can't name, so the game's Android library target and `androidApp` set it through a
 * `compileSdk { … }` block reading a new `android-compileSdkMinor` entry of the catalog. A project compiling against API 37
 * gets its minor level 1, any other 0, since a minor level only exists for the API levels that have one. A build file
 * without the template's line counts as done: it has no Android target, or sets it in its own way.
 */
internal object AndroidCompileSdkUpgrade {
    private const val VERSION = 14
    private const val MAJOR_ALIAS = "android-compileSdk"
    private const val COMPILE_SDK_LINE = "compileSdk = libs.versions.android.compileSdk.get().toInt()"
    private const val API_LEVEL_WITH_MINOR = "37"
    private const val MINOR_COMPOSE_NEEDS = 1

    /**
     * The catalog entry holding the minor API level the game compiles against.
     */
    const val MINOR_ALIAS = "android-compileSdkMinor"

    /**
     * Where the module packaging the Android app keeps its build file.
     */
    const val ANDROID_APP_BUILD_FILE = "androidApp/build.gradle.kts"

    /**
     * How the template's build files set the API level, without their indentation.
     */
    val COMPILE_SDK_BLOCK = listOf(
        "compileSdk {",
        "    version = release(libs.versions.android.compileSdk.get().toInt()) {",
        "        minorApiLevel = libs.versions.android.compileSdkMinor.get().toInt()",
        "    }",
        "}",
    )

    /**
     * This version's step of the game's build file and of `androidApp`'s.
     */
    object BuildFileStep : TemplateStep {
        override val version = VERSION

        override fun isDone(text: String, context: TemplateContext) = text.lines().none { it.trim() == COMPILE_SDK_LINE }

        override fun change(text: String, context: TemplateContext) = text.lines().flatMap { line ->
            if (line.trim() == COMPILE_SDK_LINE) COMPILE_SDK_BLOCK.map { line.takeWhile(Char::isWhitespace) + it } else listOf(line)
        }.joinToString("\n")
    }

    /**
     * This version's step of the version catalog, which has nothing to add to a project without an Android target.
     */
    object CatalogStep : TemplateStep {
        override val version = VERSION

        override fun isDone(text: String, context: TemplateContext) =
            majorOf(text) == null || VersionCatalog.hasEntry(text, VersionCatalog.VERSIONS, MINOR_ALIAS)

        override fun change(text: String, context: TemplateContext): String {
            val minor = if (majorOf(text) == API_LEVEL_WITH_MINOR) MINOR_COMPOSE_NEEDS else 0
            return VersionCatalog.withEntry(text, VersionCatalog.VERSIONS, MINOR_ALIAS, "\"$minor\"")
        }

        private fun majorOf(text: String) = VersionCatalog.valueOf(text, VersionCatalog.VERSIONS, MAJOR_ALIAS)?.substringBefore('#')?.trim()?.trim('"')
    }
}
