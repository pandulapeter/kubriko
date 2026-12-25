/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.project

/**
 * What changed in a project, outside Kubriko Creator or inside it.
 */
public enum class ProjectChange {

    /**
     * Files in `.kubriko/actors` and `.kubriko/managers`, those of the project-wide definitions, and `.kubriko/saves.json`.
     */
    BLOCK_TYPE_DEFINITIONS,

    /**
     * Files in `.kubriko/sprites`, the sprites' folders.
     */
    SPRITE_FOLDERS,

    /**
     * Files in `.kubriko/fonts`, the fonts' folders.
     */
    FONT_FOLDERS,

    /**
     * `.kubriko/project.json`.
     */
    SETTINGS,

    /**
     * Scene files.
     */
    SCENES,

    /**
     * `.kubriko/scenes.json`, the Scenes' descriptions.
     */
    SCENE_DESCRIPTIONS,

    /**
     * Anything else in the project's source folders (code and resources), apart from Creator's generated code.
     */
    SOURCES,

    /**
     * The screenplay's pages and their images, in `screenplay/`, and how it is kept (`.kubriko/screenplay.json`).
     */
    SCREENPLAY,

    /**
     * The project's other Markdown files ([ResourceGroup.DOCUMENTS]).
     */
    DOCUMENTS,

    /**
     * The build files that make folders Gradle modules, which the resource tree groups files by, the root settings file
     * that includes them, which together decide the game's module, and the version catalog, through which a module's
     * build file names the Kubriko libraries that make it one of the game's.
     */
    MODULES,

    /**
     * The root `gradle.properties`, holding the game's identity and settings (its first Scene among them).
     */
    GAME_SETTINGS,

    /**
     * What the project says about what its build can start (`.kubriko/entry-points.json`), and what IntelliJ calls it (`.run/`).
     */
    ENTRY_POINTS,

    /**
     * What nothing else follows ([ResourceGroup.OTHER]), outside the source folders, added or removed.
     */
    OTHER_FILES,
}
