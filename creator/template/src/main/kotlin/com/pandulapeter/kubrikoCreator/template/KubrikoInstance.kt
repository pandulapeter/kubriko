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
 * A place in a project's code that creates a Kubriko instance, where the types built in Kubriko Creator can join the game.
 *
 * @param path The Kotlin file, relative to the project's root.
 * @param line The line of `Kubriko.newInstance`, counted from 1.
 * @param module The Gradle module the file is in, by its folder (empty for the root project).
 */
public data class KubrikoInstance(
    public val path: String,
    public val line: Int,
    public val module: String,
)
