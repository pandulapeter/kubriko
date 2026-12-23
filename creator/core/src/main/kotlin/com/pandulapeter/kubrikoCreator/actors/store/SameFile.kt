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

import java.io.File
import java.nio.file.Files

/**
 * Whether [other] is this file, also when it names it in another case, on a disk that ignores case.
 */
internal fun File.isSameFileAs(other: File?) = other != null && (this == other || (exists() && other.exists() && Files.isSameFile(toPath(), other.toPath())))
