/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.actors.codegen

/**
 * What in the game needs a plugin ([PluginUse]).
 */
public enum class PluginReason {
    /**
     * An Actor type's collision Event with another Actor type.
     */
    COLLISION_EVENT,

    /**
     * An Actor type being solid.
     */
    SOLID,

    /**
     * A Block walking a solid Actor to a place around the others.
     */
    GOES_AROUND,

    /**
     * An Event reacting to a key: pressed, released, or held.
     */
    KEY_EVENT,

    /**
     * An if Block checking whether a key is held.
     */
    KEY_HELD_CONDITION,

    /**
     * A Move with keys Block.
     */
    MOVES_WITH_KEYS,

    /**
     * The Actor type that interacts, by its key.
     */
    INTERACTS_BY_KEY,

    /**
     * The Actor type that interacts, by a gamepad button.
     */
    INTERACTS_BY_BUTTON,

    /**
     * A Block playing a sound.
     */
    PLAYS_SOUND,

    /**
     * A Block playing music.
     */
    PLAYS_MUSIC,

    /**
     * A Block playing the sound a Property holds.
     */
    PLAYS_SOUND_PROPERTY,

    /**
     * A Block playing the music a Property holds.
     */
    PLAYS_MUSIC_PROPERTY,

    /**
     * A Block stopping the music.
     */
    STOPS_MUSIC,

    /**
     * A Scene's music.
     */
    SCENE_MUSIC,

    /**
     * A Block saving or loading the game, or starting it over, or a condition asking whether there is a saved one.
     */
    SAVES_GAME,

    /**
     * An Actor type drawn as a sprite.
     */
    SPRITE,
}
