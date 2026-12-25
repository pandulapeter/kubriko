/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.workspace

import com.pandulapeter.kubrikoCreator.gradle.EntryPoint

/**
 * What the project can start, and the entry point of each kind Kubriko Creator starts.
 *
 * @param available Every entry point the project's build has, in Gradle's order.
 * @param chosen The one of each kind that is used, for the kinds the project has.
 */
public data class EntryPoints(
    val available: List<EntryPoint>,
    val chosen: Map<EntryPoint.Kind, EntryPoint>,
) {
    /** The desktop entry points, the game's and the tools' beside it. */
    public val desktop: List<EntryPoint> get() = available.filter { it.kind == EntryPoint.Kind.DESKTOP }

    /** The entry point whose module is built, played on the desktop, and loaded into the Scene editor, or null if there is none. */
    public val chosenDesktop: EntryPoint? get() = chosen[EntryPoint.Kind.DESKTOP]

    /** The desktop entry points beside the game: the project's own tools, but for one chosen to be played as the game. */
    public val tools: List<EntryPoint> get() = desktop.filter { it.isTool && it != chosenDesktop }

    /** These entry points with [entryPoint] used among those of its kind. */
    internal fun choosing(entryPoint: EntryPoint) = copy(chosen = chosen + (entryPoint.kind to entryPoint))

    internal companion object {
        /**
         * [available] with the entry point of each kind whose ID comes first in [chosenIds] used, or without one, the game's
         * first, before any tool.
         */
        fun of(available: List<EntryPoint>, chosenIds: List<String>) = EntryPoints(
            available = available,
            chosen = available.groupBy { it.kind }.mapValues { (_, ofKind) ->
                chosenIds.firstNotNullOfOrNull { id -> ofKind.firstOrNull { it.id == id } } ?: ofKind.firstOrNull { !it.isTool } ?: ofKind.first()
            },
        )
    }
}
