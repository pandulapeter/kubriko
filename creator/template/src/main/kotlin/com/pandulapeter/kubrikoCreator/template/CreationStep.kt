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

import com.pandulapeter.kubrikoCreator.foundation.DomainText

/**
 * What creating a project does, in the order it does it.
 */
public enum class CreationStep(override val english: String) : DomainText {
    CHECKING_KUBRIKO("Looking for the Kubriko libraries"),
    WRITING_FILES("Writing the project's files"),
    GENERATING_CODE("Generating the game's code"),
    DOWNLOADING_GRADLE("Setting up Gradle, which downloads itself for the first project"),
    STARTING_VERSION_CONTROL("Starting version control"),
}
