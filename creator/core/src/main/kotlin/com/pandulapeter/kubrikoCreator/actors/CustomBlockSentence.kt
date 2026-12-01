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

/**
 * The sentence a custom Block reads as ([EventDefinition.sentence]), such as "Shake the camera by {strength} for
 * {seconds} seconds", whose placeholders are its parameters' fields on every call, so a custom Block reads like the
 * built-in Blocks. A placeholder naming no parameter (one renamed in a file by hand) stays as it is written.
 */
public object CustomBlockSentence {

    /**
     * The longest sentence, in characters.
     */
    public const val MAXIMUM_LENGTH: Int = 120

    /**
     * A piece of a sentence: words, or the field of a parameter.
     */
    public sealed interface Part {
        public data class Words(val text: String) : Part

        public data class Parameter(val parameter: PropertyDefinition) : Part
    }

    /**
     * [sentence] cut into its words and the fields of [parameters] it names, in order.
     */
    public fun partsOf(sentence: String, parameters: List<PropertyDefinition>): List<Part> = buildList {
        var end = 0
        PropertyPlaceholders.find(sentence).forEach { placeholder ->
            val parameter = parameters.firstOrNull { it.name == placeholder.name }.takeIf { placeholder.manager == null } ?: return@forEach
            if (placeholder.range.first > end) add(Part.Words(sentence.substring(end, placeholder.range.first)))
            add(Part.Parameter(parameter))
            end = placeholder.range.last + 1
        }
        if (end < sentence.length) add(Part.Words(sentence.substring(end)))
    }

    /**
     * The names [sentence]'s placeholders give, in order, with a Manager type's (`{Hud.score}`) as written.
     */
    public fun placeholdersOf(sentence: String): List<String> = PropertyPlaceholders.find(sentence).map { placeholder ->
        placeholder.manager?.let { "$it.${placeholder.name}" } ?: placeholder.name
    }.toList()

    /**
     * Those of [parameters] that [sentence] doesn't name, which a call shows after it, each by its name.
     */
    public fun parametersAfter(sentence: String?, parameters: List<PropertyDefinition>): List<PropertyDefinition> {
        val named = sentence?.let(::placeholdersOf).orEmpty().toSet()
        return parameters.filter { it.name !in named }
    }

    /**
     * [sentence] with its placeholder of the parameter [oldName] naming [newName].
     */
    public fun withParameterRenamed(sentence: String, oldName: String, newName: String): String =
        PropertyPlaceholders.withPropertyRenamed(sentence, manager = null, oldName = oldName, newName = newName)

    /**
     * [sentence] with its placeholder of the parameter [name], which is gone, written as the plain name, so it still reads.
     */
    public fun withParameterAsText(sentence: String, name: String): String =
        PropertyPlaceholders.withPlaceholdersAsText(sentence) { it.manager == null && it.name == name }
}
