/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.workspace

import com.pandulapeter.kubrikoCreator.gradle.EntryPoint
import java.io.File

/**
 * What the console and the tools call this entry point of the project in [rootDirectory]: what the user calls it
 * in IntelliJ, or else its module's Gradle path without the first colon, or the project's folder for the root module.
 */
internal fun EntryPoint.nameIn(rootDirectory: File): String = name ?: modulePath.removePrefix(":").ifEmpty { rootDirectory.name }
