/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands

/**
 * What a command reads or changes, so that the editor can show it while the AI works on it.
 */
public sealed interface CommandTarget {

    /**
     * An Actor type or Manager type.
     *
     * @param eventIndex The Event the command is about, if it is about one.
     * @param blockIndex The Block of that Event the command is about, if it is about one.
     */
    public data class BlockType(
        val name: String,
        val eventIndex: Int? = null,
        val blockIndex: Int? = null,
    ) : CommandTarget

    /**
     * A Scene.
     *
     * @param actorIds The Actors of it the command is about, if it is about some that are still there afterwards.
     */
    public data class Scene(
        val name: String,
        val actorIds: List<String> = emptyList(),
    ) : CommandTarget

    /**
     * The description of the Scene called [name], a target of its own since the descriptions of every Scene share one file: a
     * change to another Scene's is no change to this one.
     */
    public data class SceneDescription(
        val name: String,
    ) : CommandTarget

    /**
     * A page of the screenplay, by its name (`hero`, `levels/cave`).
     */
    public data class Page(
        val name: String,
    ) : CommandTarget

    /**
     * One of the project's Markdown files that aren't pages, by its path from the project's root (`docs/combat.md`).
     */
    public data class Document(
        val path: String,
    ) : CommandTarget

    /**
     * Any other file of the project, such as a Kotlin one, a sprite, or a folder, by its path from the project's root.
     */
    public data class File(
        val path: String,
    ) : CommandTarget

    /**
     * One of the project's custom Events, by its name.
     */
    public data class CustomEvent(
        val name: String,
    ) : CommandTarget

    /**
     * One of the project's cast, by its name.
     */
    public data class CastMember(
        val name: String,
    ) : CommandTarget

    public data object VersionControl : CommandTarget

    public data object Game : CommandTarget

    /**
     * What the project's other files follow, like its template and build files: a change that may touch any of them, so it is
     * neither compared with what is on disk nor kept when some are rewritten.
     */
    public data object Project : CommandTarget
}
