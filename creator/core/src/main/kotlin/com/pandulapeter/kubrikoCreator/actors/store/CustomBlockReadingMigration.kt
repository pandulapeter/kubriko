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

import com.pandulapeter.kubrikoCreator.project.FormatMigration
import java.io.File

/**
 * Format version 28 added how a custom Block reads: the sentence its calls read as, its palette category, and its icon,
 * which an older Kubriko Creator would drop when it saved the type. It only adds to the format, so nothing is rewritten.
 */
internal object CustomBlockReadingMigration : FormatMigration {

    override fun migrate(rootDirectory: File) = Unit
}
