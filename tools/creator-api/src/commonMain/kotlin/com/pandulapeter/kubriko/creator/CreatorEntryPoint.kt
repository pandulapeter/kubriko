/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.creator

import com.pandulapeter.kubriko.Kubriko
import com.pandulapeter.kubriko.actor.Actor
import com.pandulapeter.kubriko.manager.Manager
import com.pandulapeter.kubriko.sceneEditor.Editable
import com.pandulapeter.kubriko.sceneEditor.EditableMetadata
import com.pandulapeter.kubriko.serialization.SerializationManager

/**
 * The opt-in contract between a game and Kubriko Creator.
 *
 * Kubriko Creator draws a project's Scenes with the project's own classes, built by the project's own build and loaded
 * into Creator, and plays the game in a process of its own, so it cannot know how the game creates its
 * [SerializationManager] or which Managers its Actors need. A project hands these over
 * by implementing this interface with a public class that has a no-argument constructor, and registering that class
 * as a Java service: a file named `META-INF/services/com.pandulapeter.kubriko.creator.CreatorEntryPoint` in the desktop
 * resources, containing the class's fully qualified name. Kubriko Creator generates both for the projects it manages.
 *
 * Projects that are never opened in Kubriko Creator do not need this module.
 */
interface CreatorEntryPoint {

    /**
     * Creates a new [SerializationManager] that knows every Actor type that can be placed in a Scene.
     *
     * Called whenever Kubriko Creator shows a Scene with a new build of the project's classes. Kubriko Creator disposes
     * the returned instance when it stops showing them, so this must return a new instance on every call.
     */
    fun createSerializationManager(): SerializationManager<EditableMetadata<*>, Editable<*>>

    /**
     * Creates the additional Managers that the [Editable] Actors need to work in the Scene editor (for example a
     * `SpriteManager` for Actors that draw sprites). Like [createSerializationManager], it must return new instances
     * on every call. Returns no Managers by default.
     */
    fun createCustomManagers(): List<Manager> = emptyList()

    /**
     * The [Kubriko] instances the game is running while Kubriko Creator plays it, so that Creator can tell when the game has
     * drawn its first Scene (before taking a screenshot of it, for example).
     *
     * Kubriko Creator creates an instance of this class of its own, in the game's process, so an implementation reads the
     * instances from wherever the game keeps them (a top-level property, for example). It is called from any thread (a
     * background one, or the one the game's window runs on), at any time while the game is played, also before the game has
     * created its instances (return an empty list then), and never in the Scene editor. Returns null by default, meaning
     * that the game doesn't report its instances.
     */
    fun getRunningInstances(): List<Kubriko>? = null

    /**
     * What [actor], which is in one of the [getRunningInstances], is doing, for Kubriko Creator to show while it plays the
     * game: the name of its state as [ACTOR_STATE], and what decided it as [ACTOR_RULE]. Both are optional, and Kubriko
     * Creator ignores the keys it doesn't know. Returns null by default, meaning that there is nothing to tell.
     *
     * It is called on the thread the game's window runs on, between two ticks, for every Actor up to ten times a second while
     * Kubriko Creator shows what they are doing, and never otherwise, so an implementation may allocate the map it returns.
     */
    fun describeActor(actor: Actor): Map<String, String>? = null

    /**
     * What the game as a whole remembers in [instance], one of the [getRunningInstances] (where its story is, for example), for
     * Kubriko Creator to show while it plays the game. The keys are an agreement between Kubriko Creator and the code it
     * generates, and it ignores those it doesn't know. Returns null by default, meaning that there is nothing to tell.
     *
     * It is called on the thread the game's window runs on, between two ticks, up to ten times a second while Kubriko Creator
     * shows it, and never otherwise, so an implementation may allocate the map it returns.
     */
    fun describeGame(instance: Kubriko): Map<String, String>? = null

    companion object {

        /**
         * The key [describeActor] gives the name of the Actor's state under.
         */
        const val ACTOR_STATE: String = "state"

        /**
         * The key [describeActor] gives the rule that decided the Actor's state under: where it is among the rules of the
         * Actor's type, from 0, in decimal digits. It is left out when no rule did.
         */
        const val ACTOR_RULE: String = "rule"
    }
}
