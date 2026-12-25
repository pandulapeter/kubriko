/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.actors

/**
 * Where a project's Kotlin is: its source folder (relative to the project root) and the package of its code, whose
 * `generated` subpackage holds the code Kubriko Creator generates.
 *
 * @param resourcesPackage The package of the `Res` class that code reads the game's sprites, sounds, Scenes, and texts through.
 */
public data class GeneratedCodeLocation(
    val sourceDirectory: String,
    val packageName: String,
    val resourcesPackage: String = "$packageName.$RESOURCES_PACKAGE",
) {
    /**
     * The folder of the project's package itself, relative to the project root.
     */
    public val packageDirectory: String get() = "$sourceDirectory/${packageName.replace('.', '/')}"

    /**
     * The folder of [subpackage] of the project's package (`generated`, `ui`), relative to the project root.
     */
    public fun directoryOf(subpackage: String): String = "$packageDirectory/$subpackage"

    /**
     * The path of the generated file called [name], relative to the project root.
     */
    public fun generatedPathOf(name: String): String = if (name == GeneratedNames.TEXTS) textsPath else "$generatedDirectory/${fileNameOf(name)}"

    /**
     * Whether the file at [path], relative to the project root, is one Kubriko Creator generates.
     */
    public fun isGenerated(path: String): Boolean = path.startsWith("$generatedDirectory/") || path == textsPath

    private val generatedDirectory get() = directoryOf("generated")
    private val textsPath get() = "${sourceDirectory.substringBeforeLast('/', missingDelimiterValue = "").let { if (it.isEmpty()) "" else "$it/" }}composeResources/values/$TEXTS_FILE"

    public companion object {
        private const val TEXTS_FILE = "generated_texts.xml"

        /**
         * The subpackage of the project's package that the template puts the `Res` class in.
         */
        public const val RESOURCES_PACKAGE: String = "resources"

        /**
         * What the file of the generated file called [name] is called.
         */
        public fun fileNameOf(name: String): String = if (name == GeneratedNames.TEXTS) TEXTS_FILE else "$name.kt"
    }
}
