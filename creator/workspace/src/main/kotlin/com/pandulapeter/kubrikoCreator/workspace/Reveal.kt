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

/**
 * A request to light up [place] in what the center shows, as quick open and find usages go to a place. It compares by
 * identity, so going to the same place again lights it up again.
 */
public class Reveal(
    public val place: RevealedPlace,
)

/**
 * A place in a type or a Scene that the center can light up.
 */
public sealed interface RevealedPlace {

    /**
     * A type, or one of its Events (with [eventIndex]) or Blocks (with [blockIndex] too), or one of its Properties.
     */
    public data class InType(
        val type: String,
        val eventIndex: Int? = null,
        val blockIndex: Int? = null,
        val property: String? = null,
    ) : RevealedPlace

    /**
     * The custom Event [name], in the custom Events' editor.
     */
    public data class CustomEvent(
        val name: String,
    ) : RevealedPlace

    /**
     * The member [name] of the cast, in the cast's editor.
     */
    public data class CastMember(
        val name: String,
    ) : RevealedPlace

    /**
     * The storyline [name], or its [beat], in the Story overview.
     */
    public data class Storyline(
        val name: String,
        val beat: String? = null,
    ) : RevealedPlace

    /**
     * The [line] of a text file, and the [column] in it if it is known, both counted from 1, in the code editor.
     */
    public data class InCode(
        val path: String,
        val line: Int,
        val column: Int? = null,
    ) : RevealedPlace

    /**
     * Actors of a Scene, by their IDs.
     */
    public data class InScene(
        val scene: String,
        val actorIds: List<String>,
    ) : RevealedPlace
}
