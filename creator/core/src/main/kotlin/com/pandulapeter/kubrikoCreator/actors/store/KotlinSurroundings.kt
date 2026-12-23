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

import com.pandulapeter.kubrikoCreator.actors.KotlinText
import com.pandulapeter.kubrikoCreator.project.KotlinPackages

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
         * The full names of the top-level classes the Kotlin file holding [text] declares, which start their lines.
         */
        fun classNamesIn(text: String): Set<String> {
            val packageName = KotlinPackages.declaredPackage(text.lineSequence())
            return declaration.findAll(KotlinText.codeOf(text)).mapTo(HashSet()) { "$packageName.${it.groupValues[1]}" }
        }
    }
}
