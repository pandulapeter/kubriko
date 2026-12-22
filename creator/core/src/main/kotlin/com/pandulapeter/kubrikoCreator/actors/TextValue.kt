/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.actors

import com.pandulapeter.kubrikoCreator.schema.Description
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * A text a Block or a condition takes: a fixed text, the value of a text Property, an item of a text list one, or what a custom Block works out, as
 * [NumberValue] is for numbers.
 *
 * A fixed text is written as a bare string, as those fields were before they could be anything else, and a Property's as
 * an object naming its kind in `type` ([TextValueSerializer]).
 */
@Serializable(with = TextValueSerializer::class)
public sealed interface TextValue {

    /**
     * The same text every time.
     */
    public data class Fixed(val text: String) : TextValue

    @Serializable
    @SerialName("property")
    @Description("The value of a text Property, of the type itself or of a Manager type, as it is when the Block runs.")
    public data class Property(
        @Description("The name of one of the text Properties of the type itself, or of the Manager type in manager.")
        @SerialName("property") val property: String = "",
        @Description(MANAGER_DESCRIPTION)
        @SerialName("manager") val manager: String? = null,
    ) : TextValue

    @Serializable
    @SerialName("item")
    @Description("The item at a position of a text list Property, or an empty text where it has none.")
    public data class Item(
        @Description("The text list Property\'s name.")
        @SerialName("property") val property: String = "",
        @Description("Which item, counting from 0.")
        @SerialName("position") @Serializable(with = WholeNumberValueSerializer::class) val position: NumberValue = NumberValue.Fixed(0f),
        @Description(MANAGER_DESCRIPTION)
        @SerialName("manager") val manager: String? = null,
    ) : TextValue

    @Serializable
    @SerialName("result")
    @Description("What a customBlock whose result is a text works out, called each time the Block runs.")
    public data class Result(
        @Description("As callBlock's.")
        @SerialName("block") override val block: String = "",
        @Description("As callBlock's.")
        @SerialName("manager") override val manager: String? = null,
        @Description("As callBlock's.")
        @SerialName("arguments") override val arguments: List<BlockArgument> = emptyList(),
    ) : TextValue, CallsCustomBlock {
        override val readsResult: CustomBlockResult get() = CustomBlockResult.TEXT

        public fun withCall(call: CustomBlockCall): Result = Result(call.block, call.manager, call.arguments)
    }

    /**
     * The prompt of what the Actor that interacts ([Interactor]) is offered, as an empty text while it is offered nothing:
     * only that Actor type and its children have it, so a Set text Block of theirs can show it in a Manager type's text.
     */
    @Serializable
    @SerialName("offered")
    @Description("The prompt of what the Actor is offered to interact with (offerInteraction), or an empty text while it is offered nothing. Only the Actor type that interacts (interacts) and its children have it.")
    public data object Offered : TextValue
}

/**
 * Whether [this] Block reads what the Actor that interacts is offered ([TextValue.Offered]).
 */
public val BlockDefinition.readsOffered: Boolean
    get() {
        var reads = false
        withValues(
            object : ValueTransform {
                override fun text(value: TextValue) = value.also { if (it == TextValue.Offered) reads = true }
            },
        )
        return reads
    }

/**
 * The text Property, or the text list one, [this] value reads, if it reads one.
 */
public val TextValue.propertyReference: PropertyReference?
    get() = when (this) {
        is TextValue.Property -> PropertyReference(property, PropertyKind.TEXT, manager)
        is TextValue.Item -> PropertyReference(property, PropertyKind.TEXT_LIST, manager)
        is TextValue.Fixed, is TextValue.Result, TextValue.Offered -> null
    }

/**
 * [this] value reading the Property [newName] instead, if it reads [oldName] of [manager] (the type's own one, if null).
 */
internal fun TextValue.withPropertyRenamed(oldName: String, newName: String, manager: String?) =
    if (propertyReference?.let { it.manager == manager && it.name == oldName } == true) withPropertyReference(manager, newName) else this

/**
 * [this] value reading its Property from the Manager type [newName] instead, if it reads one of [oldName].
 */
internal fun TextValue.withManagerRenamed(oldName: String, newName: String) =
    propertyReference?.takeIf { it.manager == oldName }?.let { withPropertyReference(newName, it.name) } ?: this

/**
 * [this] value reading the Property called [name] of [manager] instead, if it reads one.
 */
internal fun TextValue.withPropertyReference(manager: String?, name: String) = when (this) {
    is TextValue.Property -> copy(property = name, manager = manager)
    is TextValue.Item -> copy(property = name, manager = manager)
    is TextValue.Fixed, is TextValue.Result, TextValue.Offered -> this
}
