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

    /**
     * [code] and [codeWithStrings], from a scan nothing of which is kept.
     */
    private val views by lazy { KotlinScanner(text).let { KotlinText.codeOf(it) to KotlinText.withoutComments(it) } }

    /**
     * The text with its comments and strings blanked out, each other character being where it was.
     */
    val code get() = views.first

    /**
     * The text with only its comments blanked out.
     */
    val codeWithStrings get() = views.second

    /**
     * The package the file declares, or empty for none.
     */
    val packageName by lazy { KotlinPackages.packageIn(code).orEmpty() }
}
