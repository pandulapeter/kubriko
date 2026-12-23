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

import com.pandulapeter.kubrikoCreator.actors.KotlinScanner
import com.pandulapeter.kubrikoCreator.actors.KotlinText
import com.pandulapeter.kubrikoCreator.project.KotlinPackages

/**
 * The [text] of a Kotlin file with what everything reading it needs to know, worked out once.
 */
internal class KotlinSource(val text: String) {
    private val scanner by lazy { KotlinScanner(text) }

    /**
     * The text with its comments and strings blanked out, each other character being where it was.
     */
    val code by lazy { KotlinText.codeOf(scanner) }

    /**
     * The text with only its comments blanked out.
     */
    val codeWithStrings by lazy { KotlinText.withoutComments(scanner) }

    /**
     * The package the file declares, or empty for none.
     */
    val packageName by lazy { KotlinPackages.packageIn(code).orEmpty() }
}
