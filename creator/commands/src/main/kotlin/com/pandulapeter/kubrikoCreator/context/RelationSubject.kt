/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.context

import com.pandulapeter.kubrikoCreator.actors.KotlinWord
import com.pandulapeter.kubrikoCreator.commands.folders.FolderGroup

/**
 * What a relation refers to: an Actor type or Manager type, one of their Properties, a member of the cast, a conversation, a beat, a Scene, a page of the screenplay,
 * a Timer, a routine, a custom Block, a sprite, sound, or music file, an image next to the pages, or a folder of the sidebar.
 */
public sealed interface RelationSubject {

    public data class Type(
        val name: String,
    ) : RelationSubject {
        override fun toString(): String = name
    }

    /**
     * @param owner The type that declares the Property.
     */
    public data class Property(
        val owner: String,
        val name: String,
    ) : RelationSubject {
        override fun toString(): String = "$owner.$name"
    }

    public data class Scene(
        val name: String,
    ) : RelationSubject {
        override fun toString(): String = "Scene $name"
    }

    /**
     * A page of the screenplay, by its name (`levels/cave`).
     */
    public data class Page(
        val name: String,
    ) : RelationSubject {
        override fun toString(): String = "Page $name"
    }

    /**
     * A Timer, by the type it was asked about through ([owner]): the Timers of an Actor type are its whole family's.
     */
    public data class Timer(
        val owner: String,
        val name: String,
    ) : RelationSubject {
        override fun toString(): String = "Timer $name of $owner"
    }

    /**
     * A state, by the topmost type of the family whose type declares it ([owner]), since no two types of a family name one alike.
     */
    public data class State(
        val owner: String,
        val name: String,
    ) : RelationSubject {
        override fun toString(): String = "state $name of $owner"
    }

    /**
     * A routine with a name, by the type it was asked about through ([owner]): like Timers, the routines of an Actor type are
     * its whole family's.
     */
    public data class Routine(
        val owner: String,
        val name: String,
    ) : RelationSubject {
        override fun toString(): String = "routine $name of $owner"
    }

    /**
     * A custom Block, by the type that declares it ([owner]): the topmost type of an Actor type's family that has one of
     * its name, since its children's replace it and their calls reach them all, or a Manager type. A hand-written function Blocks call is one
     * of [KotlinWord.OWNER].
     */
    public data class CustomBlock(
        val owner: String,
        val name: String,
    ) : RelationSubject {
        override fun toString(): String = if (owner == KotlinWord.OWNER) "Kotlin function $name" else "custom Block $name of $owner"
    }

    /**
     * A custom Event, by its name.
     */
    public data class CustomEvent(
        val name: String,
    ) : RelationSubject {
        override fun toString(): String = "custom Event $name"
    }

    /**
     * A member of the cast, by its name.
     */
    public data class CastMember(
        val name: String,
    ) : RelationSubject {
        override fun toString(): String = "$name of the cast"
    }

    /**
     * A conversation, by its name.
     */
    public data class Conversation(
        val name: String,
    ) : RelationSubject {
        override fun toString(): String = "conversation $name"
    }

    /**
     * A beat of a storyline, by its name.
     */
    public data class Beat(
        val name: String,
    ) : RelationSubject {
        override fun toString(): String = "beat $name"
    }

    /**
     * A sprite, sound, or music file, by its path from `composeResources` (`drawable/ball.png`).
     */
    public data class Resource(
        val path: String,
    ) : RelationSubject {
        override fun toString(): String = path
    }

    /**
     * An image file among the pages, by its path from the project's root.
     */
    public data class Image(
        val path: String,
    ) : RelationSubject {
        override fun toString(): String = path
    }

    /**
     * A folder of the sidebar or of the custom Events, by its path (`enemies/flying`), with everything in it.
     */
    public data class Folder(
        val group: FolderGroup,
        val path: String,
    ) : RelationSubject {
        override fun toString(): String = "folder $path"
    }
}
