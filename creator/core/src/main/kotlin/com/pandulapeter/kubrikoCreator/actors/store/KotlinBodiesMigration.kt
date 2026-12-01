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
 * Format version 33 let a custom Block be written in Kotlin, in a file of the project's own its calls reach,
 * which an older Kubriko Creator would refuse or drop. It only adds to the format, so nothing is rewritten.
 */
internal object KotlinBodiesMigration : FormatMigration {

    override fun migrate(rootDirectory: File) = Unit
}
