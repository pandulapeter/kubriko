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

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class FolderPathsTest {

    @Test
    fun theNamesWindowsKeepsForDevicesAreRefusedForFoldersAndPages() {
        listOf("nul", "Con", "COM1").forEach { assertEquals(NameProblem.NAME_RESERVED_ON_WINDOWS, FolderPaths.validateName(it), it) }
        assertEquals(NameProblem.FOLDER_END_SPACE, FolderPaths.validateName("aux "))
        assertEquals(NameProblem.NAME_RESERVED_ON_WINDOWS, FolderPaths.validatePath("enemies/aux/flying"))
        assertNull(FolderPaths.validatePath("enemies/auxiliary/com10"))
    }
}
