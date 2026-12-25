/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.screenplay

import androidx.compose.runtime.compositionLocalOf
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.commands.CommandTarget

/**
 * The beats each page describes, for the page to show ([PageBeatsRow]), by the page's name, each with where it is.
 */
internal val LocalBeatsOfPages = compositionLocalOf<Map<String, List<BeatOfPage>>> { emptyMap() }

/**
 * The beat called [name], which is at [target].
 */
internal data class BeatOfPage(
    val name: String,
    val target: CommandTarget,
)

/**
 * The beats of [types] that name a page, by the page, in their storylines' order.
 */
internal fun beatsOfPages(types: List<BlockTypeDefinition>): Map<String, List<BeatOfPage>> = types.flatMap { type ->
    type.events.mapIndexedNotNull { index, event ->
        val beat = event.trigger.beat ?: return@mapIndexedNotNull null
        event.page?.let { page -> page to BeatOfPage(beat, CommandTarget.BlockType(type.name, eventIndex = index)) }
    }
}.groupBy({ it.first }, { it.second })
