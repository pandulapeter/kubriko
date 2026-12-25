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
 * The Block palette's own categories, by the ID a custom Block's [EventDefinition.category] names one with.
 */
public enum class PaletteCategory(public val id: String) {
    MOVEMENT("movement"),
    ACTORS("actors"),
    PROPERTIES("properties"),
    FLOW("flow"),
    TIMERS("timers"),
    STORY("story"),
    SCENES("scenes"),
    AUDIO("audio"),
    CAMERA("camera"),
    CUSTOM("custom"),
    CODE("code"),
    ;

    public companion object {

        /**
         * The category whose ID is [id], ignoring case, or null for a category of the project's own.
         */
        public fun of(id: String): PaletteCategory? = entries.firstOrNull { it.id.equals(id, ignoreCase = true) }

        /**
         * The IDs of every category, as the AI is told them.
         */
        public val ids: String = entries.joinToString { it.id }
    }
}
