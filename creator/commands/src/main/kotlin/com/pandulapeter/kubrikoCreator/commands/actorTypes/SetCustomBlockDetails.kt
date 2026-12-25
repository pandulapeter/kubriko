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
import com.pandulapeter.kubrikoCreator.actors.FollowedType
import com.pandulapeter.kubrikoCreator.actors.PlacementProblem
import com.pandulapeter.kubrikoCreator.actors.customBlocksTakingTime
import com.pandulapeter.kubrikoCreator.actors.withCustomBlockDetails
import com.pandulapeter.kubrikoCreator.commands.Applied
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.CommandTarget
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.WriteCommand
import com.pandulapeter.kubrikoCreator.commands.retainedBytesOf
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import com.pandulapeter.kubrikoCreator.schema.Description
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@OptIn(EditorMutation::class)
public object SetCustomBlockDetails : WriteCommand<SetCustomBlockDetails.Input> {
    override val name: String = "set_custom_block_details"
    override val inputSerializer: KSerializer<Input> = Input.serializer()

    override fun target(context: CommandContext, input: Input): CommandTarget? = CommandTarget.BlockType(input.actorType)

    /**
     * Typing the description or the sentence; the category, the icon, the result, and the other Actor are each a step.
     */
    override fun mergeKey(input: Input): Any? {
        val isChoice = input.category != null || input.icon != null || input.result != null || input.otherActorType != null
        return if (isChoice) null else listOf(input.actorType, input.customBlock, input.description != null, input.sentence != null)
    }

    override fun validate(context: CommandContext, input: Input): Rejection? = context.validateCustomBlock(input.actorType, input.customBlock) ?: run {
        val target = context.customBlockTarget(input.actorType, input.customBlock)
        validateCustomBlockDetails(input.description, input.sentence, input.category, context.declarationOf(target).parameters.map { it.name })
            ?: input.result?.let { context.validateResultChange(target, it.result) }
            ?: input.otherActorType?.let { context.validateOtherChange(target, it.ifEmpty { null }) }
    }

    /**
     * Why [target] can't be given an Actor of [actorType] rather than what it is given now, or none if that is null. Kotlin
     * calling it would no longer compile, and can't follow by itself.
     */
    private fun CommandContext.validateOtherChange(target: CustomBlockTarget, actorType: String?): Rejection? =
        if (declarationOf(target).otherActorType == actorType) {
            null
        } else {
            actorType?.let { validateOther(target, it) } ?: kotlinCallerOf(target)?.let { Rejection(CommandProblem.OTHER_ACTOR_CALLED_IN_KOTLIN, it, target.name) }
        }

    /**
     * Why [target] can't be given an Actor of [actorType]. Its calls where there is none are said to be wrong where they are, as a
     * Block that needs what its Event no longer has is.
     */
    private fun CommandContext.validateOther(target: CustomBlockTarget, actorType: String): Rejection? = validateActorType(actorType) ?: when {
        declarationOf(target).kotlinBody -> Rejection(CommandProblem.KOTLIN_BODY_WITH_OTHER, target.name)
        target.name in scopeOf(requireType(target.owner)).customBlocksTakingTime -> Rejection(PlacementProblem.BLOCK_TAKES_TIME_IN_CUSTOM_BLOCK_WITH_OTHER)
        else -> null
    }

    override fun followed(input: Input, type: FollowedType): Input? = input.copy(actorType = type.now.name)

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
                    otherActorType = if (input.otherActorType == null) event.otherActorType else input.otherActorType.ifEmpty { null },
                )
            }
        }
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
        @Description("The Actor type of the other Actor its calls give it, or empty for none.")
        @SerialName("otherActorType") val otherActorType: String? = null,
    )
}
