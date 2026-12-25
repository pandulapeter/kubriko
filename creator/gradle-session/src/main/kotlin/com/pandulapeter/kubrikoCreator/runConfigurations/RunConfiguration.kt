/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.runConfigurations

/**
 * Something IntelliJ runs of the project, as far as it tells which entry point it starts.
 */
internal sealed interface RunConfiguration {
    /**
     * What the user called it.
     */
    val name: String

    /**
     * Runs the Gradle task at [taskPath].
     *
     * @param arguments The properties it is given ([GradleParameters]).
     */
    data class Gradle(override val name: String, val taskPath: String, val arguments: List<String> = emptyList()) : RunConfiguration

    /**
     * Runs an Android app.
     *
     * @param module IntelliJ's name of its module, made of the project's and the Gradle path (`Game.app.android`), and for some
     *   of the source set.
     */
    data class Android(override val name: String, val module: String) : RunConfiguration

    /**
     * Runs an iOS app.
     *
     * @param project The Xcode project's name, without its extension.
     */
    data class Ios(override val name: String, val project: String, val scheme: String) : RunConfiguration
}
