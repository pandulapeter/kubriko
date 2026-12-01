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
 * The palette categories custom Blocks are in ([EventDefinition.category]): one of the palette's own ([PaletteCategory]),
 * by its ID, or one of the project's own, by its name, which every custom Block naming it shares as a tab of its own.
 * None is the Custom Blocks category.
 */
public object CustomBlockCategories {

    /**
     * The longest name of a category of the project's own, in characters.
     */
    public const val MAXIMUM_LENGTH: Int = 32

    /**
     * What [category] is stored as: none for the Custom Blocks category or an empty one, the ID of the palette's own,
     * the spelling of [existing] (the project's own categories) that differs from it only in case, so one category isn't
     * shown as two tabs, or else itself, trimmed.
     */
    public fun canonicalOf(category: String?, existing: Collection<String>): String? {
        val trimmed = category?.trim().orEmpty()
        if (trimmed.isEmpty()) return null
        PaletteCategory.of(trimmed)?.let { return if (it == PaletteCategory.CUSTOM) null else it.id }
        return existing.firstOrNull { it.equals(trimmed, ignoreCase = true) } ?: trimmed
    }

    /**
     * The categories of the project's own that [types]' custom Blocks name, sorted by name.
     */
    public fun ownCategoriesOf(types: Collection<BlockTypeDefinition>): List<String> = types.asSequence()
        .flatMap { it.customBlocks }
        .mapNotNull { it.category }
        .filter { PaletteCategory.of(it) == null }
        .distinct()
        .sortedWith(String.CASE_INSENSITIVE_ORDER)
        .toList()
}
