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

import java.io.IOException

/**
 * A confirmed change to the project's files that wasn't made, since the file at [path] (from the project's root) couldn't
 * be written or deleted; [reason] is what the system said.
 */
public class FileChangeException(
    public val path: String,
    cause: IOException,
) : IOException("$path: ${cause.message ?: cause}", cause) {
    public val reason: String = cause.message ?: cause.toString()
}
