/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.actors.store

/**
 * What the rest of a project says about the types a word's parameters name.
 *
 * @param enums The enums a parameter may be.
 * @param generatedPackage The package of the Actor types' classes, or null where there is none.
 * @param classNames The full names of the hand-written classes, which hide those a whole package's import brings into their own.
 */
internal data class KotlinSurroundings(
    val enums: List<KotlinEnum> = emptyList(),
    val generatedPackage: String? = null,
    val classNames: Set<String> = emptySet(),
) {
    companion object {
        private val declaration = Regex("(?mU)^(?:${KotlinWordReader.ANNOTATION_PATTERN}\\s+|[a-z]+[ \\t]+)*(?:class|interface|object|typealias)[ \\t]+(\\w+)")

        /**
         * The full names of the top-level classes the Kotlin file holding [source] declares, which start their lines.
         */
        fun classNamesIn(source: KotlinSource): Set<String> =
            declaration.findAll(source.code).mapTo(HashSet()) { "${source.packageName}.${it.groupValues[1]}" }
    }
}
