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

import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.schema.Description
import com.pandulapeter.kubrikoCreator.schema.SummarizedSchema
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals

class JsonSchemaTest {

    @Serializable
    @Description("A sample.")
    private data class Sample(
        @Description("A name.")
        @SerialName("name") val name: String,
        @Description("A count.")
        @SerialName("count") val count: Int = 1,
        @Description("A ratio.")
        @SerialName("ratio") val ratio: Float? = null,
        @Description("Some flags.")
        @SerialName("flags") val flags: List<Boolean> = emptyList(),
        @Description("A choice.")
        @SerialName("choice") val choice: Choice = Choice.FIRST,
    )

    @Serializable
    private enum class Choice {
        @Description("The first one.")
        @SerialName("first")
        FIRST,

        @SerialName("second")
        SECOND,
    }

    @Serializable
    private sealed interface Shape {

        @Serializable
        @SerialName("circle")
        data class Circle(
            @SerialName("radius") val radius: Float,
        ) : Shape

        @Serializable
        @SerialName("square")
        data object Square : Shape
    }

    @Serializable
    @SummarizedSchema("The sound it makes.")
    private sealed interface Sound {

        @Serializable
        @SerialName("bark")
        data class Bark(
            @SerialName("volume") val volume: Float,
        ) : Sound

        @Serializable
        @SerialName("meow")
        data object Meow : Sound
    }

    @Test
    fun classesBecomeClosedObjectsWhosePropertiesWithoutDefaultsAreRequired() {
        val expected = """
            {"type":"object","properties":{
            "name":{"type":"string","description":"A name."},
            "count":{"type":"integer","description":"A count."},
            "ratio":{"type":["number","null"],"description":"A ratio."},
            "flags":{"type":"array","items":{"type":"boolean"},"description":"Some flags."},
            "choice":{"type":"string","enum":["first","second"],"description":"A choice. first: The first one."}},
            "required":["name"],"additionalProperties":false,"description":"A sample."}
        """.trimIndent().replace("\n", "")
        assertEquals(Json.parseToJsonElement(expected), JsonSchema.of(Sample.serializer().descriptor))
    }

    @Test
    fun sealedTypesBecomeOneSchemaPerSubclassTellingThemApartByType() {
        val options = JsonSchema.of(Shape.serializer().descriptor)["oneOf"]!!.jsonArray.map { it.jsonObject }
        assertEquals(listOf("circle", "square"), options.map { it["properties"]!!.jsonObject["type"]!!.jsonObject["const"]!!.jsonPrimitive.content })
        assertEquals(listOf("type", "radius"), options[0]["required"]!!.jsonArray.map { it.jsonPrimitive.content })
        assertEquals(listOf("type", "radius"), options[0]["properties"]!!.jsonObject.keys.toList())
    }

    @Test
    fun summarizedSealedTypesListOnlyTheirSubclassNames() {
        val expected = """
            {"type":"object","properties":{"type":{"type":"string","enum":["bark","meow"],"description":"The sound it makes."}},"required":["type"]}
        """.trimIndent()
        assertEquals(Json.parseToJsonElement(expected), JsonSchema.of(Sound.serializer().descriptor))
    }

    @Test
    fun customSerializersKeepTheirOwnFormat() {
        val color = JsonSchema.of(PropertyDefinition.Color.serializer().descriptor)["properties"]!!.jsonObject["initialValue"]!!.jsonObject
        assertEquals("string", color["type"]!!.jsonPrimitive.content)
    }
}
