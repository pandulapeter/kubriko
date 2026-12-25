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

import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.RoutineBlock
import com.pandulapeter.kubrikoCreator.actors.RoutineNaming
import com.pandulapeter.kubrikoCreator.actors.codegen.BlockCodeGenerator.INDENT
import com.pandulapeter.kubrikoCreator.actors.codegen.BlockCodeGenerator.REMOVED_FIELD

/**
 * What a class has for its named routines ([RoutineCode]): where each has got to, and what runs, starts, and stops it.
 */
internal object NamedRoutineCode {
    /**
     * Declares the fields of [routines] ([RoutineNaming.stepFieldOf]), none of which runs yet.
     */
    fun StringBuilder.appendFields(routines: List<String>, visibility: String) = routines.forEach { routine ->
        appendLine()
        appendLine("    /**")
        appendLine("     * Where $routine has got to, ${RoutineCode.ENDED} while it doesn't run, and how many times it was started or stopped.")
        appendLine("     */")
        appendLine("    $visibility var ${RoutineNaming.stepFieldOf(routine)} = ${RoutineCode.ENDED}")
        appendLine("    $visibility var ${RoutineNaming.runFieldOf(routine)} = 0")
    }

    /**
     * The lines of the update noting the run of each of [routines] before any routine runs (the state's too), which
     * [appendCalls] then checks, so one that a routine starts, stops, or starts again begins on the next frame,
     * whatever their names' order.
     */
    fun StringBuilder.appendNotes(routines: List<String>) {
        routines.forEach { routine -> appendLine("        val ${runBeforeOf(routine)} = ${RoutineNaming.runFieldOf(routine)}") }
    }

    /**
     * The lines of the update running each of [routines] that runs, through its function's call, unless an earlier
     * one removed the Actor (where there is one: [isActor]), and its run is still the one [appendNotes] noted.
     */
    fun StringBuilder.appendCalls(routines: List<Pair<String, String>>, isActor: Boolean) {
        routines.forEach { (routine, call) ->
            val isRunning = "${RoutineNaming.stepFieldOf(routine)} != ${RoutineCode.ENDED} && ${RoutineNaming.runFieldOf(routine)} == ${runBeforeOf(routine)}"
            appendLine("        if ($isRunning${if (isActor) " && !$REMOVED_FIELD" else ""}) $call")
        }
    }

    /**
     * [appendNotes] then [appendCalls], where no other routine runs in between (a Manager type's update).
     */
    fun StringBuilder.appendNotesAndCalls(routines: List<Pair<String, String>>) {
        appendNotes(routines.map { it.first })
        appendCalls(routines, isActor = false)
    }

    private fun runBeforeOf(routine: String) = "${RoutineNaming.runFieldOf(routine)}Before"

    /**
     * The code of [block], which starts or stops one of the type's routines, or a comment while it names none of
     * [BlockScope.routineNames].
     */
    fun codeOf(block: RoutineBlock, scope: BlockScope): BlockCode {
        val step = RoutineNaming.stepFieldOf(block.routine)
        val run = RoutineNaming.runFieldOf(block.routine)
        return BlockCode(
            when {
                block.routine !in scope.routineNames -> listOf("// Choose one of the routines of ${scope.typeName} for this Block.")
                block is RoutineBlock.StopRoutine -> listOf("$step = ${RoutineCode.ENDED}", "$run++")
                block is RoutineBlock.StartRoutine && block.restarts -> listOf("$step = 0", "$run++")
                else -> listOf("if ($step == ${RoutineCode.ENDED}) {", "$INDENT$step = 0", "$INDENT$run++", "}")
            },
        )
    }
}
