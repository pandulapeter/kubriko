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

/**
 * How far creating a project is.
 *
 * @param detail The file being downloaded, if one is.
 * @param fraction How much of it is downloaded, from 0 to 1, or null if its size isn't known.
 */
public data class CreationProgress(
    public val step: CreationStep,
    public val detail: String? = null,
    public val fraction: Float? = null,
)
