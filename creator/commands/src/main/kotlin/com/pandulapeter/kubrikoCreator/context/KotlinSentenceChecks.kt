/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.context

import com.pandulapeter.kubrikoCreator.actors.KotlinWord
import com.pandulapeter.kubrikoCreator.actors.ProjectModel

/**
 * Hand-written functions with one sentence that the Blocks of one type can call, which read the same there.
 */
internal object KotlinSentenceChecks {
    private val placeholder = Regex("\\{[^{}]*\\}")

    fun of(project: ProjectModel): List<HealthFinding> =
        project.words.groupBy { it.isEvent to it.sentence.replace(placeholder, "{}").trim().lowercase() }.values.filter { it.size > 1 }.flatMap { alike ->
            alike.mapIndexedNotNull { index, word ->
                val other = alike.take(index).firstOrNull { other -> !isOverride(word, other) && areChosenTogether(word, other) && project.typesWithProjectBlocks.any { word.fits(it, project.family) && other.fits(it, project.family) } }
                other?.let { HealthFinding(HealthFinding.Kind.KOTLIN_SENTENCE_TAKEN, RelationSubject.CustomBlock(KotlinWord.OWNER, word.qualifiedName), word.path, it.qualifiedName) }
            }
        }

    /**
     * Whether one list offers both: the Blocks', which has every function, or the one of the values of a kind.
     */
    private fun areChosenTogether(word: KotlinWord, other: KotlinWord) = (!word.isProperty && !other.isProperty) || (word.result != null && word.result == other.result)

    private fun isOverride(word: KotlinWord, other: KotlinWord) = word.owner != null && other.owner != null && word.functionName == other.functionName && !word.isInManager
}
