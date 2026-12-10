/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands

import com.pandulapeter.kubrikoCreator.console.ConsoleEntry
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject

/**
 * Changes made as one step: its parts in order, undone in reverse, the lists in their details joined. Kubriko Creator's own building block for changes no
 * single command makes; not a tool.
 */
internal object CompositeCommand : WriteCommand<CompositeCommand.Input> {
    override val name = "composite"
    override val description = ""
    override val inputSerializer: KSerializer<Input> = NotATool("CompositeCommand")

    override fun commandName(input: Input) = input.parts.first().commandName

    override fun target(context: CommandContext, input: Input) = input.parts.first().target(context)

    override fun targets(context: CommandContext, input: Input) = input.parts.flatMapTo(LinkedHashSet()) { it.targets(context) }

    override fun retainedBytes(input: Input): Long = input.parts.sumOf { it.retainedBytes }

    /**
     * Checks only the first part: the later ones are checked against what the earlier ones leave, while applying.
     */
    override fun validate(context: CommandContext, input: Input) = input.parts.first().validate(context)

    override fun validateRestoring(context: CommandContext, input: Input) = input.parts.first().copy(isRestoring = true).validate(context)

    override suspend fun apply(context: CommandContext, input: Input): Applied {
        val inverses = ArrayList<Invocation<*>?>(input.parts.size)
        var isRewritingFiles = false
        var rewrittenPaths: Set<String>? = emptySet()
        var result: JsonElement = JsonNull
        val details = LinkedHashMap<String, JsonElement>()
        val broughtBack = ArrayList<ActorsBroughtBack>()
        input.parts.forEach { part ->
            part.validate(context)?.let { rejection -> return failedRollingBack(context, input, inverses, rejection) }
            val applied = try {
                part.apply(context)
            } catch (exception: Exception) {
                val notUndone = rollBack(context, input, inverses, exception)
                if (notUndone.isNotEmpty()) context.report(partlyUndone(notUndone))
                throw exception
            }
            applied.failure?.let { failure -> return failedRollingBack(context, input, inverses, failure) }
            inverses += applied.inverse?.copy(isRestoring = true)
            if (applied.isRewritingFiles) {
                isRewritingFiles = true
                rewrittenPaths = applied.rewrittenPaths?.let { paths -> rewrittenPaths?.plus(paths) }
            }
            result = applied.result
            applied.details?.forEach { (key, value) ->
                val earlier = details[key]
                details[key] = if (earlier is JsonArray && value is JsonArray) JsonArray(earlier + value) else value
            }
            applied.broughtBack?.let(broughtBack::add)
        }
        val inverse = if (null in inverses) null else inverses.filterNotNull().asReversed().let { reverted -> reverted.singleOrNull() ?: Invocation(CompositeCommand, Input(reverted)) }
        return Applied(
            inverse = inverse,
            result = result,
            isRewritingFiles = isRewritingFiles,
            rewrittenPaths = rewrittenPaths.takeIf { isRewritingFiles },
            details = details.takeIf { it.isNotEmpty() }?.let(::JsonObject),
            broughtBack = ActorsBroughtBack.merged(broughtBack),
        )
    }

    /**
     * Rolls back the parts already made because of [reason]: the change fails for it, or, if a part stays, for that, with
     * [reason] in the console, so that neither is lost.
     */
    private suspend fun failedRollingBack(context: CommandContext, input: Input, inverses: List<Invocation<*>?>, reason: Rejection): Applied {
        val notUndone = rollBack(context, input, inverses)
        if (notUndone.isEmpty()) return Applied.failed(reason)
        context.report(ConsoleEntry.Status(reason.reason, isError = true, arguments = reason.arguments))
        return Applied.failed(Rejection(CommandProblem.CHANGE_PARTLY_UNDONE, notUndone.joinToString()))
    }

    private fun partlyUndone(notUndone: List<String>) = ConsoleEntry.Status(CommandProblem.CHANGE_PARTLY_UNDONE, isError = true, arguments = listOf(notUndone.joinToString()))

    /**
     * Reverts the parts already made, newest first, and returns the names of those that stay: one with no inverse, or
     * whose inverse is rejected, fails, or throws. Why each failed is added to [cause], if there is one.
     */
    private suspend fun rollBack(context: CommandContext, input: Input, inverses: List<Invocation<*>?>, cause: Exception? = null): List<String> {
        val notUndone = ArrayList<String>()
        inverses.indices.reversed().forEach { index ->
            if (inverses[index]?.let { inverse -> undo(context, inverse, cause) } != true) notUndone += input.parts[index].commandName
        }
        return notUndone
    }

    private suspend fun undo(context: CommandContext, inverse: Invocation<*>, cause: Exception?): Boolean = try {
        val problem = inverse.validate(context) ?: inverse.apply(context).failure
        problem?.let { cause?.addSuppressed(IllegalStateException("${inverse.commandName} couldn't be undone: $it")) }
        problem == null
    } catch (exception: Exception) {
        cause?.addSuppressed(exception)
        false
    }

    data class Input(
        val parts: List<Invocation<*>>,
    ) {
        init {
            require(parts.isNotEmpty()) { "A composite change has at least one part." }
        }
    }
}
