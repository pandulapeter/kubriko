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

import com.pandulapeter.kubrikoCreator.actors.FollowedType
import com.pandulapeter.kubrikoCreator.actors.NameTransform
import com.pandulapeter.kubrikoCreator.console.ConsoleEntry
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.KSerializer
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject

/**
 * Changes made as one step: its parts in order, undone in reverse, with the result of the one it is about ([Input.main]) and
 * the lists in their details joined. A part that found nothing to change ([Applied.isUnchanged]) is left out of its undo and
 * its rollback, and a composite whose every part found nothing is itself unchanged. Kubriko Creator's own building block for
 * changes no single command makes; not a tool.
 */
internal object CompositeCommand : WriteCommand<CompositeCommand.Input> {
    override val name = "composite"
    override val description = ""
    override val inputSerializer: KSerializer<Input> = NotATool("CompositeCommand")

    override fun commandName(input: Input) = input.main.commandName

    override fun target(context: CommandContext, input: Input) = input.main.target(context)

    override fun targets(context: CommandContext, input: Input) = input.parts.flatMapTo(LinkedHashSet()) { it.targets(context) }

    /**
     * Follows each part from what was shown, before any of them is made ([asOneStep]).
     */
    override fun followed(input: Input, type: FollowedType): Input? = input.copy(parts = input.parts.map { it.followed(type) ?: return null })

    override fun withNames(input: Input, transform: NameTransform): Input = input.copy(parts = input.parts.map { it.withNames(transform) })

    override fun retainedBytes(input: Input): Long = input.parts.sumOf { it.retainedBytes }

    /**
     * Checks only the first part: the later ones are checked against what the earlier ones leave, while applying.
     */
    override fun validate(context: CommandContext, input: Input) = input.parts.first().validate(context)

    override fun validateRestoring(context: CommandContext, input: Input) = input.parts.first().copy(isRestoring = true).validate(context)

    override suspend fun restore(context: CommandContext, input: Input): Applied = apply(context, input.copy(parts = input.parts.map { it.copy(isRestoring = true) }))

    override suspend fun apply(context: CommandContext, input: Input): Applied {
        val made = ArrayList<MadePart>(input.parts.size)
        var isRewritingFiles = false
        var rewrittenPaths: Set<String>? = emptySet()
        var result: JsonElement = JsonNull
        val details = LinkedHashMap<String, JsonElement>()
        val broughtBack = ArrayList<ActorsBroughtBack>()
        input.parts.forEach { part ->
            part.validate(context)?.let { rejection -> return failedRollingBack(context, made, rejection) }
            val applied = try {
                part.apply(context)
            } catch (exception: Exception) {
                val notUndone = rollBack(context, made, exception)
                if (notUndone.isNotEmpty()) context.report(partlyUndone(notUndone))
                throw exception
            }
            applied.failure?.let { failure -> return failedRollingBack(context, made, failure) }
            if (!applied.isUnchanged) made += MadePart(part.commandName, applied.inverse?.copy(isRestoring = true), isMain = part === input.main)
            if (applied.isRewritingFiles) {
                isRewritingFiles = true
                rewrittenPaths = applied.rewrittenPaths?.let { paths -> rewrittenPaths?.plus(paths) }
            }
            if (part === input.main) result = applied.result
            applied.details?.forEach { (key, value) ->
                val earlier = details[key]
                details[key] = if (earlier is JsonArray && value is JsonArray) JsonArray(earlier + value) else value
            }
            applied.broughtBack?.let(broughtBack::add)
        }
        val undone = made.asReversed()
        val inverses = undone.mapNotNull { it.inverse }
        val inverse = if (inverses.isEmpty() || inverses.size < undone.size) {
            null
        } else {
            inverses.singleOrNull() ?: Invocation(CompositeCommand, Input(inverses, mainIndex = undone.indexOfFirst { it.isMain }.coerceAtLeast(0)))
        }
        return Applied(
            inverse = inverse,
            isUnchanged = made.isEmpty(),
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
    private suspend fun failedRollingBack(context: CommandContext, made: List<MadePart>, reason: Rejection): Applied {
        val notUndone = rollBack(context, made)
        if (notUndone.isEmpty()) return Applied.failed(reason)
        context.report(ConsoleEntry.Status(reason.reason, isError = true, arguments = reason.arguments))
        return Applied.failed(Rejection(CommandProblem.CHANGE_PARTLY_UNDONE, notUndone.joinToString()))
    }

    private fun partlyUndone(notUndone: List<String>) = ConsoleEntry.Status(CommandProblem.CHANGE_PARTLY_UNDONE, isError = true, arguments = listOf(notUndone.joinToString()))

    /**
     * Reverts the parts already [made], newest first, and returns the names of those that stay: one with no inverse, or
     * whose inverse is rejected, fails, or throws. Why each failed is added to [cause], if there is one.
     */
    private suspend fun rollBack(context: CommandContext, made: List<MadePart>, cause: Exception? = null): List<String> {
        val notUndone = ArrayList<String>()
        made.asReversed().forEach { part ->
            if (part.inverse?.let { inverse -> undo(context, inverse, cause) } != true) notUndone += part.name
        }
        return notUndone
    }

    /**
     * A part that changed something ([Applied.isUnchanged] is false), named by [name], and what undoes it, if anything can.
     */
    private class MadePart(val name: String, val inverse: Invocation<*>?, val isMain: Boolean)

    private suspend fun undo(context: CommandContext, inverse: Invocation<*>, cause: Exception?): Boolean = try {
        val problem = inverse.validate(context) ?: inverse.apply(context).failure
        problem?.let { cause?.addSuppressed(IllegalStateException("${inverse.commandName} couldn't be undone: $it")) }
        problem == null
    } catch (exception: Exception) {
        cause?.addSuppressed(exception)
        false
    }

    /**
     * @param mainIndex Which of [parts] the change is about, and named after.
     */
    data class Input(
        val parts: List<Invocation<*>>,
        val mainIndex: Int = 0,
    ) {
        init {
            require(mainIndex in parts.indices) { "A composite change is about one of its parts." }
        }

        val main: Invocation<*> get() = parts[mainIndex]
    }
}

/**
 * [parts] as one change, for the UI's actions that no single command makes: made in order as one step to undo, and none
 * of them if one is refused or fails. Only the first may name something by an index: the index in a later one would be of what
 * the ones before it leave, which can't be followed from what was shown ([Asked]).
 */
public fun asOneStep(parts: List<Invocation<*>>): Invocation<*> {
    require(parts.drop(1).none { it.command.namesAnIndex }) { "Only the first part of one step may name something by an index." }
    return parts.singleOrNull() ?: Invocation(CompositeCommand, CompositeCommand.Input(parts))
}

@OptIn(ExperimentalSerializationApi::class)
private val WriteCommand<*>.namesAnIndex get() = inputSerializer.descriptor.let { input -> (0 until input.elementsCount).any { isIndex(input, it) } }

/**
 * Whether the field at [element] of [input] says where something is by its number.
 */
@OptIn(ExperimentalSerializationApi::class)
internal fun isIndex(input: SerialDescriptor, element: Int): Boolean =
    input.getElementDescriptor(element).kind == PrimitiveKind.INT && input.getElementName(element).endsWith("index", ignoreCase = true)
