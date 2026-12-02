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

import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject

/**
 * Turns the message of a failed decoding of a command's input into one sentence that says what to change, without
 * kotlinx.serialization's advice to the programmer (registering serializers, ignoring unknown keys) and the echoed input.
 */
internal object InputProblem {

    private const val PATH = " at path: "
    private val offsetPrefix = Regex("""^Unexpected JSON token at offset \d+: """)
    private val unknownType = Regex("""Serializer for subclass '([^']*)' is not found in the polymorphic scope of '[^']*'(?: at path: (\S+))?""")
    private val missingType = Regex("""Class discriminator was missing .*?(?: at path: (\S+))?$""")
    private val unknownKey = Regex("""Encountered an unknown key '([^']*)'(?: at path: (\S+))?""")
    private val wrongValue = Regex("""Failed to parse literal '(.*)' as an? (\w+) value(?: at path: (\S+))?""")
    private val missingField = Regex("""Fields? (.*) (?:is|are) required for type with serial name '[^']*', but (?:it was|they were) missing(?: at path: (\S+))?""")

    /**
     * Describes why [deserializer] failed to decode [arguments] with [failure]. Decoding a tree, kotlinx.serialization leaves
     * out where some problems are, so the arguments are decoded again as text, which names more places, and a missing type,
     * which neither names, is found by walking what [deserializer] expects ([MissingTypePath]).
     */
    fun describe(json: Json, deserializer: DeserializationStrategy<*>, arguments: JsonObject, failure: Exception): String {
        val message = firstLine(failure.message)
        if (PATH in message) return describe(message)
        val decodedAsText = try {
            json.decodeFromString(deserializer, arguments.toString())
            null
        } catch (exception: Exception) {
            firstLine(exception.message)
        }
        if (decodedAsText != null && PATH in decodedAsText) return describe(decodedAsText)
        val missingTypePath = if (missingType.containsMatchIn(message)) {
            MissingTypePath.of(deserializer.descriptor, arguments, json.configuration.classDiscriminator)
        } else {
            null
        }
        return describe(missingTypePath?.let { message.removeSuffix(".") + PATH + it } ?: message)
    }

    fun describe(message: String?): String {
        val line = firstLine(message)
        unknownType.find(line)?.let { return "There is no type called '${it.groupValues[1]}'${at(it.groupValues[2])}." }
        missingType.find(line)?.let { return "A type is missing${at(it.groupValues[1])}." }
        unknownKey.find(line)?.let { return "There is no property called '${it.groupValues[1]}'${at(it.groupValues[2])}." }
        wrongValue.find(line)?.let { return "${it.groupValues[1]}${at(it.groupValues[3])} isn't a ${it.groupValues[2]}." }
        missingField.find(line)?.let { return "Missing${at(it.groupValues[2])}: ${it.groupValues[1].removePrefix("[").removeSuffix("]").removeSurrounding("'")}." }
        return line
    }

    private fun firstLine(message: String?) = message.orEmpty().lineSequence().first().replace(offsetPrefix, "").trim()

    private fun at(path: String) = if (path.isEmpty() || path == "$") "" else " at '${path.removePrefix("$.")}'"
}
