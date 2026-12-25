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

import com.pandulapeter.kubrikoCreator.sceneRuntime.SceneEditingState
import com.pandulapeter.kubrikoCreator.scenes.SceneStore

/**
 * What the workspace's center shows: one type, one Scene (being prepared, open, or failed), one page of the screenplay, one
 * other Markdown document, one sprite in the sprite editor, the project's custom Events, its cast, its story, the Game map, or
 * nothing.
 */
public sealed interface WorkspaceSelection {

    /**
     * Nothing is shown.
     */
    public data object None : WorkspaceSelection

    /**
     * The block type [name] is shown.
     */
    public data class BlockType(
        public val name: String,
    ) : WorkspaceSelection

    /**
     * The Scene [name] is shown, whether it is being prepared, open, or failed.
     */
    public data class Scene(
        public val name: String,
    ) : WorkspaceSelection

    /**
     * The page [name] of the screenplay is shown.
     */
    public data class Page(
        public val name: String,
    ) : WorkspaceSelection

    /**
     * The document at [path] (from the project's root) is shown in the page editor.
     */
    public data class Document(
        public val path: String,
    ) : WorkspaceSelection

    /**
     * The text file at [path] (from the project's root) is shown in the code editor.
     */
    public data class Code(
        public val path: String,
    ) : WorkspaceSelection

    /**
     * The sprite at [path] (from `composeResources`, like `drawable/ship.png`) is shown in the sprite editor.
     */
    public data class Sprite(
        public val path: String,
    ) : WorkspaceSelection

    /**
     * The project's custom Events are shown in their editor, which chooses the one it shows itself (or the one revealed).
     */
    public data object CustomEvents : WorkspaceSelection

    /**
     * The project's cast is shown in its editor, which chooses the member it shows itself (or the one revealed).
     */
    public data object Cast : WorkspaceSelection

    /**
     * The storylines of the game are shown with their beats, by an overview that chooses the one it shows itself (or the
     * one revealed).
     */
    public data object Story : WorkspaceSelection

    /**
     * The Game map is shown: what the game is made of, and what about it is worth a look ([GameMapState]).
     */
    public data object GameMap : WorkspaceSelection
}

/**
 * The name of the Scene this state shows, whether it is being prepared, open, or failed, or null when it is closed.
 */
internal val SceneEditingState.sceneName: String?
    get() = when (this) {
        SceneEditingState.Closed -> null
        is SceneEditingState.Preparing -> SceneStore.nameOf(scene.file)
        is SceneEditingState.Failed -> SceneStore.nameOf(scene.file)
        is SceneEditingState.Unsupported -> SceneStore.nameOf(scene.file)
        is SceneEditingState.Open -> sceneName
    }
