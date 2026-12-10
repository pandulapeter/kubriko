/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.actors.store

import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition

/**
 * The code [BlockTypeStore] last generated for each type, kept while the [ProjectShape] stays the same, so that a batch
 * changing one type generates only that one's code again (and the code of the families, which read each other's Blocks).
 * Made for the store's synchronized regeneration, so it isn't safe to share between threads.
 */
internal class GeneratedTypeCode {
    private var shape: ProjectShape? = null
    private val texts = HashMap<String, Known>()

    private class Known(val definition: BlockTypeDefinition, val text: String)

    /**
     * Starts a regeneration of a project of [shape], forgetting every text if it changed since the last one.
     */
    fun begin(shape: ProjectShape) {
        if (shape != this.shape) texts.clear()
        this.shape = shape
    }

    /**
     * The code of [definition]: the one kept for it if [isCached] and it didn't change since, or what [generate] gives.
     */
    fun textOf(definition: BlockTypeDefinition, isCached: Boolean, generate: () -> String): String {
        if (!isCached) return generate().also { texts.remove(definition.name) }
        texts[definition.name]?.takeIf { it.definition == definition }?.let { return it.text }
        return generate().also { texts[definition.name] = Known(definition, it) }
    }
}
