/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.story

import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition

/**
 * The storylines the Story overview lists from when it is opened until it is left: one whose last beat is deleted meanwhile
 * stays, so that another beat can be added to it, though only its Manager type is left.
 */
internal class ListedStorylines {
    private val names = HashSet<String>()

    /**
     * The storylines among [types], those listed before included.
     */
    fun among(types: List<BlockTypeDefinition>): List<Storyline> = storylinesOf(types, alsoListed = names).also { storylines -> storylines.forEach { keep(it.name) } }

    /**
     * Goes on listing the storyline called [name], which one of them is about to be.
     */
    fun keep(name: String) {
        names += name
    }
}
