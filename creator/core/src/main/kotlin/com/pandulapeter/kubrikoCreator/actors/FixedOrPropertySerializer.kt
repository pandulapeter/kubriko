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
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.InternalSerializationApi
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationException
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.descriptors.PolymorphicKind
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.descriptors.SerialKind
import kotlinx.serialization.descriptors.buildSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonEncoder
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlin.reflect.KClass

/**
 * Reads and writes a value a Block takes that is either fixed or a Property's ([ColorValue], [ActorTypeValue], and the
 * like) in JSON: a fixed one as a bare JSON primitive, as those fields were before they could be anything else, a
 * Property's as an object whose `type` is `property`. Its descriptor is a sealed one whose first variant is that bare
 * value, which the tools' schemas and the persisted shape read like any other sealed type.
 *
 * @param valueClass The value's sealed type, which names the descriptor.
 * @param summary How the tools' schemas summarize the value ([SummarizedSchema]).
 * @param fixedName The name of the fixed variant in the descriptor.
 * @param fixedKind The kind of JSON primitive a fixed value is.
 * @param noun What the value is called in errors, with its article: "a color value".
 * @param fixedForm How a fixed value is written, for errors: "#RRGGBB".
 * @param objectVariants The other kinds of value written as objects, beside a Property's, by the `type` naming them.
 */
@OptIn(ExperimentalSerializationApi::class, InternalSerializationApi::class)
internal abstract class FixedOrPropertySerializer<V : Any, P : V>(
    valueClass: KClass<V>,
    fixedName: String,
    fixedKind: PrimitiveKind,
    private val propertyClass: KClass<P>,
    private val propertySerializer: KSerializer<P>,
    private val noun: String,
    private val fixedForm: String,
    private val objectVariants: List<ObjectVariant<out V>> = emptyList(),
) : KSerializer<V> {

    /**
     * A kind of value written as an object whose `type` is [name].
     */
    class ObjectVariant<T : Any>(
        val name: String,
        val valueClass: KClass<T>,
        val serializer: KSerializer<T>,
    )

    private val objectTypes = (listOf(PROPERTY_NAME) + objectVariants.map { it.name }).let { names ->
        if (names.size == 1) names.single() else names.dropLast(1).joinToString() + " or " + names.last()
    }

    override val descriptor: SerialDescriptor = checkNotNull(valueClass.qualifiedName).let { serialName ->
        buildSerialDescriptor(serialName, PolymorphicKind.SEALED) {
            annotations = listOf(Description("Written as it is (${fixedForm.trimEnd('.')}), or as an object."))
            element("type", String.serializer().descriptor)
            element(
                "value",
                buildSerialDescriptor("$serialName<${valueClass.simpleName}>", SerialKind.CONTEXTUAL) {
                    element(fixedName, PrimitiveSerialDescriptor("$serialName.$fixedName", fixedKind))
                    element(PROPERTY_NAME, propertySerializer.descriptor)
                    objectVariants.forEach { element(it.name, it.serializer.descriptor) }
                },
            )
        }
    }

    /**
     * [value], which isn't a Property's, as the bare primitive it is written as.
     */
    protected abstract fun encodeFixed(json: Json, value: V): JsonElement

    /**
     * The fixed value [element] is, throwing [notAValue] if it is none.
     */
    protected abstract fun decodeFixed(json: Json, element: JsonPrimitive): V

    protected fun notAValue(element: JsonElement): SerializationException = SerializationException("$element isn't $noun: it is $fixedForm, or an object of the type $objectTypes.")

    final override fun serialize(encoder: Encoder, value: V) {
        val json = (encoder as? JsonEncoder)?.json ?: throw SerializationException("${noun.capitalized()} is only written as JSON.")
        encoder.encodeJsonElement(
            when {
                propertyClass.isInstance(value) -> {
                    @Suppress("UNCHECKED_CAST")
                    JsonObject(mapOf(TYPE_KEY to JsonPrimitive(PROPERTY_NAME)) + json.encodeToJsonElement(propertySerializer, value as P).jsonObject)
                }
                else -> objectVariants.firstOrNull { it.valueClass.isInstance(value) }?.let { variant -> variant.encode(json, value) } ?: encodeFixed(json, value)
            },
        )
    }

    final override fun deserialize(decoder: Decoder): V {
        val json = (decoder as? JsonDecoder)?.json ?: throw SerializationException("${noun.capitalized()} is only read from JSON.")
        return when (val element = decoder.decodeJsonElement()) {
            is JsonPrimitive -> decodeFixed(json, element)
            is JsonObject -> when (val type = (element[TYPE_KEY] as? JsonPrimitive)?.contentOrNull) {
                PROPERTY_NAME -> json.decodeFromJsonElement(propertySerializer, JsonObject(element - TYPE_KEY))
                null -> throw SerializationException("${noun.capitalized()} written as an object needs a type: $objectTypes.")
                else -> objectVariants.firstOrNull { it.name == type }?.let { json.decodeFromJsonElement(it.serializer, JsonObject(element - TYPE_KEY)) }
                    ?: throw SerializationException("There is no ${noun.substringAfter(' ')} of the type '$type': it is $fixedForm, or an object of the type $objectTypes.")
            }
            else -> throw notAValue(element)
        }
    }

    private fun String.capitalized() = replaceFirstChar { it.uppercaseChar() }

    @Suppress("UNCHECKED_CAST")
    private fun <T : Any> ObjectVariant<T>.encode(json: Json, value: Any): JsonObject =
        JsonObject(mapOf(TYPE_KEY to JsonPrimitive(name)) + json.encodeToJsonElement(serializer, value as T).jsonObject)

    private companion object {
        const val TYPE_KEY = "type"
        const val PROPERTY_NAME = "property"
    }
}
