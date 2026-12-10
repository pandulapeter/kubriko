/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.project

import java.io.File
import java.io.IOException

/**
 * Thrown by a write when the project's folder is gone, which leaves everything as it was.
 */
public class ProjectFolderGoneException(rootDirectory: File) : IOException("The project's folder is gone: ${rootDirectory.path}")
