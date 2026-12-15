/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.gradle

import java.io.File
import kotlin.time.Duration

/**
 * Something that happened during a Gradle build run by Kubriko Creator.
 */
public sealed interface GradleBuildEvent {

    /**
     * One line of the build's console output.
     */
    public data class Output(
        public val line: String,
        public val isError: Boolean,
    ) : GradleBuildEvent

    /**
     * Gradle didn't confirm within [timeout] that it stopped the cancelled build, which may still be running, and isn't
     * waited for any longer: nothing else is heard of it.
     */
    public data class NotStopped(
        public val timeout: Duration,
    ) : GradleBuildEvent

    /**
     * An error reported through Gradle's Problems API, such as a Kotlin compiler error.
     */
    public data class Problem(
        public val message: String,
        public val file: File?,
        public val line: Int?,
        public val column: Int?,
    ) : GradleBuildEvent
}
