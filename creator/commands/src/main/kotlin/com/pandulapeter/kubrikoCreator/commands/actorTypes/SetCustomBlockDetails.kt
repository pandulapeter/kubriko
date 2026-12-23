/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands.actorTypes

import com.pandulapeter.kubrikoCreator.actors.CustomBlockCategories
import com.pandulapeter.kubrikoCreator.actors.CustomBlockIcon
import com.pandulapeter.kubrikoCreator.actors.CustomBlockResult
import com.pandulapeter.kubrikoCreator.actors.CustomBlockSentence
import com.pandulapeter.kubrikoCreator.actors.withCustomBlockDetails
import com.pandulapeter.kubrikoCreator.commands.Applied
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.CommandTarget
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.WriteCommand
import com.pandulapeter.kubrikoCreator.commands.project.SetDescription
import com.pandulapeter.kubrikoCreator.commands.retainedBytesOf
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@OptIn(EditorMutation::class)
public object SetCustomBlockDetails : WriteCommand<SetCustomBlockDetails.Input> {
    override val name: String = "set_custom_block_details"
    override val inputSerializer: KSerializer<Input> = Input.serializer()

    override fun target(context: CommandContext, input: Input): CommandTarget? = CommandTarget.BlockType(input.actorType)

    /**
     * Typing the description or the sentence; the category, the icon, and the result are each a step.
     */
    override fun mergeKey(input: Input): Any? {
        val isChoice = input.category != null || input.icon != null || input.result != null
        return if (isChoice) null else listOf(input.actorType, input.customBlock, input.description != null, input.sentence != null)
    }

    override fun validate(context: CommandContext, input: Input): Rejection? = context.validateCustomBlock(input.actorType, input.customBlock) ?: when {
        input.description != null && (input.description.length > SetDescription.MAXIMUM_LENGTH || '\n' in input.description) ->
            Rejection(CommandProblem.DESCRIPTION_INVALID, SetDescription.MAXIMUM_LENGTH.toString())
        input.sentence != null -> validateSentence(input.sentence, context.declarationOf(context.customBlockTarget(input.actorType, input.customBlock)).parameters.map { it.name })
        else -> null
    } ?: input.category?.takeIf { it.length > CustomBlockCategories.MAXIMUM_LENGTH || '\n' in it }?.let {
        Rejection(CommandProblem.CATEGORY_INVALID, CustomBlockCategories.MAXIMUM_LENGTH.toString())
    } ?: input.result?.let { context.validateResultChange(context.customBlockTarget(input.actorType, input.customBlock), it.result) }

    override fun retainedBytes(input: Input): Long = retainedBytesOf(input)

    override suspend fun apply(context: CommandContext, input: Input): Applied {
        val target = context.customBlockTarget(input.actorType, input.customBlock)
        val others = context.requireBlockTypes.types.value.map { type ->
            if (type.name in target.declarers) type.withEvents(type.events.filterNot { it.type.isCustomBlock && it.name == target.name }) else type
        }
        val categories = CustomBlockCategories.ownCategoriesOf(others) + context.requireBlockTypes.words.value.mapNotNull { it.category }
        val category = input.category?.let { CustomBlockCategories.canonicalOf(it, categories) }
        return context.changeCustomBlock(target) { type ->
            if (type.name !in target.declarers) return@changeCustomBlock type
            type.withCustomBlockDetails(input.customBlock) { event ->
                event.copy(
                    description = if (input.description == null) event.description else input.description.trim().ifEmpty { null },
                    sentence = if (input.sentence == null) event.sentence else input.sentence.trim().ifEmpty { null },
                    category = if (input.category == null) event.category else category,
                    icon = if (input.icon == null) event.icon else input.icon.takeIf { it != CustomBlockIcon.BLOCK },
                    result = if (input.result == null) event.result else input.result.result,
                )
            }
        }
    }

    private fun validateSentence(sentence: String, parameters: List<String>): Rejection? {
        if (sentence.length > CustomBlockSentence.MAXIMUM_LENGTH || '\n' in sentence) return Rejection(CommandProblem.SENTENCE_INVALID, CustomBlockSentence.MAXIMUM_LENGTH.toString())
        val placeholders = CustomBlockSentence.placeholdersOf(sentence)
        placeholders.firstOrNull { it !in parameters }?.let { unknown ->
            return if (parameters.isEmpty()) {
                Rejection(CommandProblem.SENTENCE_PARAMETER_UNKNOWN_NO_PARAMETERS, unknown)
            } else {
                Rejection(CommandProblem.SENTENCE_PARAMETER_UNKNOWN, unknown, parameters.joinToString())
            }
        }
        return placeholders.groupingBy { it }.eachCount().entries.firstOrNull { it.value > 1 }?.let { Rejection(CommandProblem.SENTENCE_PARAMETER_REPEATED, it.key) }
    }

    /**
     * What a custom Block works out, as the tool takes it: none, too.
     */
    @Serializable
    public enum class ResultChoice(public val result: CustomBlockResult?) {
        @SerialName("none")
        NONE(null),

        @SerialName("number")
        NUMBER(CustomBlockResult.NUMBER),

        @SerialName("text")
        TEXT(CustomBlockResult.TEXT),

        @SerialName("toggle")
        TOGGLE(CustomBlockResult.TOGGLE),
        ;

        public companion object {
            public fun of(result: CustomBlockResult?): ResultChoice = entries.first { it.result == result }
        }
    }

    @Serializable
    public data class Input(
        @SerialName("actorType") val actorType: String,
        @SerialName("customBlock") val customBlock: String,
        @SerialName("description") val description: String? = null,
        @SerialName("sentence") val sentence: String? = null,
        @SerialName("category") val category: String? = null,
        @SerialName("icon") val icon: CustomBlockIcon? = null,
        @SerialName("result") val result: ResultChoice? = null,
    )
}
