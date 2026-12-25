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

import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.PlacementProblem
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.PropertyKind
import com.pandulapeter.kubrikoCreator.actors.RoutineNaming
import com.pandulapeter.kubrikoCreator.actors.codegen.BlockCodeGenerator.INDENT
import com.pandulapeter.kubrikoCreator.actors.isInCustomBlockTakingTime
import com.pandulapeter.kubrikoCreator.actors.takesTime
import com.pandulapeter.kubrikoCreator.actors.waitProblem

/**
 * A custom Block that takes time ([com.pandulapeter.kubrikoCreator.actors.customBlocksTakingTime]) runs as a routine its
 * callers wait for: its call (its own function, named and taking what any custom Block's does) keeps its parameters in
 * fields and starts it from its first Block, and the routine calling it runs its steps ([functionOf]) each frame until it
 * ends, going on with its next Block on the frame it does. Calling it while it runs starts it again, and every routine
 * waiting for it waits for that run, going on once it ended even if another called it again on that frame
 * ([endsFieldOf]). It runs at most once a frame ([FRAME_FIELD]), however many routines wait for it, and
 * stays where it got to while none does.
 */
internal object CustomBlockRoutineCode {

    /**
     * How many frames the class has run its routines on, which a custom Block's run compares with its last.
     */
    const val FRAME_FIELD = "_frame"

    /**
     * The function running the steps of the custom Block [name]: the hook a family's types override.
     */
    fun functionOf(name: String) = "_${name}Block"

    /**
     * The field holding where the custom Block [name] has got to, [RoutineCode.ENDED] while it doesn't run.
     */
    fun stepFieldOf(name: String) = functionOf(name) + RoutineNaming.STEP_SUFFIX

    private fun runFieldOf(name: String) = functionOf(name) + RoutineNaming.RUN_SUFFIX

    private fun frameFieldOf(name: String) = functionOf(name) + "Frame"

    /**
     * The field counting how many times the custom Block [name] ended, which a routine notes as it calls it and waits for
     * to change.
     */
    fun endsFieldOf(name: String) = functionOf(name) + "Ends"

    /**
     * The field keeping [parameter] of the custom Block [name] while it runs.
     */
    private fun parameterFieldOf(name: String, parameter: String) = "${functionOf(name)}_$parameter"

    /**
     * Declares the frame count, and for each of [customBlocks] (one Event of each name) its fields and its call.
     */
    fun StringBuilder.appendMembers(customBlocks: List<EventDefinition>, visibility: String) {
        if (customBlocks.isEmpty()) return
        appendLine()
        appendLine("    /**")
        appendLine("     * How many frames the routines have run on, so a custom Block that several of them wait for runs once a frame.")
        appendLine("     */")
        appendLine("    $visibility var $FRAME_FIELD = 0")
        customBlocks.forEach { event ->
            val name = checkNotNull(event.name)
            appendLine()
            appendLine("    /**")
            appendLine("     * Where $name has got to, ${RoutineCode.ENDED} while it doesn't run, how many times it was started and ended, the frame it last ran on, and what it was given.")
            appendLine("     */")
            appendLine("    $visibility var ${stepFieldOf(name)} = ${RoutineCode.ENDED}")
            appendLine("    $visibility var ${runFieldOf(name)} = 0")
            appendLine("    $visibility var ${endsFieldOf(name)} = 0")
            appendLine("    $visibility var ${frameFieldOf(name)} = -1")
            event.parameters.forEach { appendLine("    $visibility var ${parameterFieldOf(name, it.name)}: ${PropertyKind.of(it).kotlinType} = ${BlockCodeGenerator.initialValueLiteral(it)}") }
            appendLine()
            appendLine("    $visibility fun ${event.parameters.joinToString(prefix = "$name(", postfix = ")") { "${it.name}: ${PropertyKind.of(it).kotlinType}" }} {")
            event.parameters.forEach { appendLine("$INDENT$INDENT${parameterFieldOf(name, it.name)} = ${it.name}") }
            appendLine("$INDENT$INDENT${stepFieldOf(name)} = 0")
            appendLine("$INDENT$INDENT${runFieldOf(name)}++")
            appendLine("$INDENT$INDENT${frameFieldOf(name)} = -1")
            appendLine("    }")
        }
    }

    /**
     * The lines of a routine's step waiting for the custom Block [name] its call started: they run its steps, once a
     * frame, and return while it hasn't ended since the call, when [awaitedField] was given its [endsFieldOf].
     */
    fun waitingLinesOf(name: String, awaitedField: String, deltaTime: String) = listOf(
        "if (${frameFieldOf(name)} != $FRAME_FIELD) {",
        "$INDENT${frameFieldOf(name)} = $FRAME_FIELD",
        "$INDENT${functionOf(name)}($deltaTime)",
        "${INDENT}if (${stepFieldOf(name)} == ${RoutineCode.ENDED}) ${endsFieldOf(name)}++",
        "}",
        "if (${endsFieldOf(name)} == $awaitedField) return",
    )

    /**
     * Wraps [lines], the steps of the custom Block [name] taking [parameters], in what reads its parameters from their
     * fields first, as locals of the names its Blocks know them by, and keeps those its Blocks may change ([changed]) for
     * its next frame.
     */
    fun withParameters(name: String, parameters: List<PropertyDefinition>, changed: Set<String>, lines: List<String>): List<String> {
        val reads = parameters.map { "${if (it.name in changed) "var" else "val"} ${it.name} = ${parameterFieldOf(name, it.name)}" }
        val kept = parameters.filter { it.name in changed }
        if (kept.isEmpty()) return reads + lines
        return reads + "try {" + lines.map { if (it.isEmpty()) it else INDENT + it } + "} finally {" + kept.map { "$INDENT${parameterFieldOf(name, it.name)} = ${it.name}" } + "}"
    }

    /**
     * Why [block] can't be where [scope] is, as the comment it becomes, for what only a custom Block that takes time decides:
     * a Block that takes time somewhere nothing can wait for it, a call of another type's custom Block that does, or a Run
     * the parent's Event in one, whose steps aren't its parent's. Null if it can be there.
     */
    fun misplacedCommentOf(block: BlockDefinition, scope: BlockScope): String? = when {
        block == BlockDefinition.RunParentEvent && scope.isInCustomBlockTakingTime -> "// A custom Block that takes time runs its own Blocks, never its parent's."
        !block.takesTime(scope) -> null
        block is BlockDefinition.CallBlock && !scope.isOwn(block.manager) -> "// A custom Block that takes time only works in its own type's routines."
        else -> when (scope.waitProblem) {
            null -> null
            PlacementProblem.BLOCK_TAKES_TIME_AMONG_ACTORS -> "// A With Actors section goes through its Actors in one frame, so this Block, which takes time, doesn't work in it."
            PlacementProblem.BLOCK_TAKES_TIME_IN_PROJECT_BLOCK -> "// A shared custom Block can't wait, so this Block, which takes time, doesn't work in it."
            PlacementProblem.BLOCK_TAKES_TIME_IN_CUSTOM_BLOCK_WITH_RESULT -> "// A custom Block with a result works it out at once, so this Block, which takes time, doesn't work in it."
            PlacementProblem.BLOCK_TAKES_TIME_IN_CUSTOM_BLOCK_WITH_OTHER -> "// The other Actor may be gone by the next frame, so this Block, which takes time, doesn't work in a custom Block given one."
            else -> "// This Block takes time, so it only works in a routine, or in a custom Block a routine calls."
        }
    }
}
