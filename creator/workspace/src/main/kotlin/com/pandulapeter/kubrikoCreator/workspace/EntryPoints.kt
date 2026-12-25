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
import com.pandulapeter.kubrikoCreator.project.EntryPointSettings

/**
 * What the project can start, and the entry point of each kind Kubriko Creator starts.
 *
 * @param available Every entry point the project's build has, in Gradle's order.
 * @param chosen The one of each kind that is used, for the kinds the project has.
 * @param suggested The [available] ones as the build suggests them, whatever the project says about which of them are tools.
 * @param defaults The one of each kind that is used on a computer nothing was chosen on.
 * @param namedDefaults The IDs of those of the [defaults] the project itself names.
 */
public data class EntryPoints(
    val available: List<EntryPoint>,
    val chosen: Map<EntryPoint.Kind, EntryPoint>,
    internal val suggested: List<EntryPoint> = available,
    val defaults: Map<EntryPoint.Kind, EntryPoint> = chosen,
    internal val namedDefaults: List<String> = emptyList(),
) {
    /** The desktop entry points, the game's and the tools' beside it. */
    public val desktop: List<EntryPoint> get() = available.filter { it.kind == EntryPoint.Kind.DESKTOP }

    /** The entry point whose module is built, played on the desktop, and loaded into the Scene editor, or null if there is none. */
    public val chosenDesktop: EntryPoint? get() = chosen[EntryPoint.Kind.DESKTOP]

    /** The desktop entry points beside the game: the project's own tools, but for one chosen to be played as the game. */
    public val tools: List<EntryPoint> get() = desktop.filter { it.isTool && it != chosenDesktop }

    /** The desktop entry points that can be the game: all but the [tools]. */
    public val games: List<EntryPoint> get() = desktop - tools.toSet()

    /**
     * Whether [entryPoint] is a tool as long as the project doesn't say: the build suggests it, or for one
     * with a setup, the one it starts is a tool, and it isn't what everyone plays.
     */
    public fun isSuggestedAsTool(entryPoint: EntryPoint): Boolean =
        (if (entryPoint.setup == null) suggested else available).any { it.id == entryPoint.plainId && it.isTool } && entryPoint.id !in namedDefaults

    /** These entry points with [entryPoint] used among those of its kind, if it is still there. */
    internal fun choosing(entryPoint: EntryPoint) = available.firstOrNull { it.id == entryPoint.id }?.let { copy(chosen = chosen + (it.kind to it)) } ?: this

    internal companion object {
        /**
         * The [found] ones and the [setups] of them, as [settings] tell the tools from the game, with the entry point of each kind
         * whose ID comes first in [chosenIds] used, or without one, the project's default, one of [idsInUse], or else the game's first. A tool is used
         * only where it was chosen, or where there is nothing else, and the project's default is none unless the project says so.
         */
        fun of(
            found: List<EntryPoint>,
            chosenIds: List<String>,
            settings: EntryPointSettings = EntryPointSettings(),
            idsInUse: List<String> = emptyList(),
            setups: List<EntryPoint> = emptyList(),
        ): EntryPoints {
            fun isTool(entryPoint: EntryPoint) = settings.tools[entryPoint.id]
                ?: if (entryPoint.id in settings.defaults) false else settings.tools[entryPoint.plainId] ?: (entryPoint.isTool && entryPoint.plainId !in settings.defaults)
            val available = (found + setups).map { it.copy(isTool = it.kind == EntryPoint.Kind.DESKTOP && isTool(it)) }
            fun firstOf(ids: List<String>, chosenIds: List<String> = emptyList()) = available.groupBy { it.kind }.mapValues { (_, ofKind) ->
                val games = ofKind.filter { !it.isTool }
                chosenIds.firstNotNullOfOrNull { id -> ofKind.firstOrNull { it.id == id } } ?: ids.firstNotNullOfOrNull { id -> games.firstOrNull { it.id == id } } ?: games.firstOrNull() ?: ofKind.first()
            }
            return EntryPoints(
                available = available,
                chosen = firstOf(settings.defaults + idsInUse, chosenIds),
                suggested = found,
                defaults = firstOf(settings.defaults),
                namedDefaults = settings.defaults,
            )
        }
    }
}
