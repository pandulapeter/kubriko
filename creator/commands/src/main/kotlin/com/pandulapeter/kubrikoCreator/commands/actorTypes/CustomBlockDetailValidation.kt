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
import com.pandulapeter.kubrikoCreator.actors.CustomBlockSentence
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.project.validateDescription
import com.pandulapeter.kubrikoCreator.project.hasLineBreak

/**
 * Why the custom Block [event] can't read as it does: its description, its sentence, or its category.
 */
internal fun validateCustomBlockDetails(event: EventDefinition): Rejection? = validateCustomBlockDetails(event.description, event.sentence, event.category, event.parameters.map { it.name })

/**
 * Why a custom Block with [parameters] can't have those of [description], [sentence], and [category] that are given.
 */
internal fun validateCustomBlockDetails(description: String?, sentence: String?, category: String?, parameters: List<String>): Rejection? = description?.let(::validateDescription)
    ?: sentence?.let { validateSentence(it, parameters) }
    ?: category?.takeIf { it.length > CustomBlockCategories.MAXIMUM_LENGTH || it.hasLineBreak() }?.let { Rejection(CommandProblem.CATEGORY_INVALID, CustomBlockCategories.MAXIMUM_LENGTH.toString()) }

private fun validateSentence(sentence: String, parameters: List<String>): Rejection? {
    if (sentence.length > CustomBlockSentence.MAXIMUM_LENGTH || sentence.hasLineBreak()) return Rejection(CommandProblem.SENTENCE_INVALID, CustomBlockSentence.MAXIMUM_LENGTH.toString())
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
