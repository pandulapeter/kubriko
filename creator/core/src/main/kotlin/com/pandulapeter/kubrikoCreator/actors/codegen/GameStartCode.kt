/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.actors.codegen

import com.pandulapeter.kubrikoCreator.actors.codegen.BlockCodeGenerator.STATE_MANAGER_FIELD

/**
 * How a Manager type starts in a game that saves its progress ([SavingCode]): its game started Blocks may ask whether there is a saved
 * game, which is only known a few frames later, so neither they nor its frames run before.
 */
internal object GameStartCode {
    private const val WAITING_FIELD = "_waitingToStart"
    private const val START_FUNCTION = "_start"

    /**
     * What the start needs, until it ran.
     */
    const val FIELD = "private var $WAITING_FIELD: Kubriko? = null"

    /**
     * The line of `onInitialize` starting a game that waits for nothing, and having any other wait.
     */
    const val START_OR_WAIT = "if (${SavingCode.IS_OPEN}) $START_FUNCTION(kubriko) else $WAITING_FIELD = kubriko"

    /**
     * The function running [lines], what the Manager type starts with, once.
     */
    fun StringBuilder.appendStart(lines: List<String>) {
        appendLine()
        appendLine("    private fun $START_FUNCTION(kubriko: Kubriko) {")
        appendLine("        $WAITING_FIELD = null")
        lines.forEach { appendLine("        $it") }
        appendLine("    }")
    }

    /**
     * What the Manager type's update begins with, which starts it if it [startsLater]. Its Events only follow if it [runsEveryFrame].
     */
    fun guardsOf(usesSaving: Boolean, startsLater: Boolean, runsEveryFrame: Boolean): List<String> {
        val isPaused = "!$STATE_MANAGER_FIELD.isRunning.value"
        val isWaiting = "!${SavingCode.IS_OPEN}"
        if (!startsLater) return listOf("if (isInSceneEditor || ${if (usesSaving) "$isWaiting || " else ""}$isPaused) return")
        return listOfNotNull(
            "if (isInSceneEditor || $isWaiting) return",
            "$WAITING_FIELD?.let(::$START_FUNCTION)",
            "if ($isPaused) return".takeIf { runsEveryFrame },
        )
    }
}
