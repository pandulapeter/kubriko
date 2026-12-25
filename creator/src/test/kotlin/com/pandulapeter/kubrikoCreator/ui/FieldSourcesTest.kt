/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui

import com.pandulapeter.kubrikoCreator.testing.creatorSourceRoots
import kotlin.test.Test
import kotlin.test.assertEquals

class FieldSourcesTest {

    /**
     * Only `CompactTextField` keeps what is typed while the change it asks for waits, and marks it.
     */
    @Test
    fun everyFieldOfAProjectIsACompactTextField() {
        val fields = Regex("\\bBasic\\w*TextField\\(|\\bOutlinedTextField\\(")
        val files = creatorSourceRoots().flatMap { root -> root.walkTopDown().filter { it.extension == "kt" && fields.containsMatchIn(it.readText()) }.map { it.name } }
        val beforeAProjectIsOpen = listOf("NewProjectScreen.kt", "ProjectStartChoice.kt")
        assertEquals(listOf("CodeEditor.kt", "CompactTextField.kt") + beforeAProjectIsOpen, files.sorted(), "Use CompactTextField, or a field built on it.")
    }
}
