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

/**
 * Where a relation is made: a type itself (its parent), one of its Events or Blocks, a text or the Kotlin UI of a
 * Manager type, or a Scene. Written as tool results address it, with indexes from 0: `Ball#2.1` is Block 1 of
 * Event 2 of Ball.
 */
public sealed interface RelationPlace {

    /**
     * The type or Scene the place belongs to.
     */
    public val owner: RelationSubject

    public data class Type(
        val name: String,
        val eventIndex: Int? = null,
        val blockIndex: Int? = null,
    ) : RelationPlace {
        override val owner: RelationSubject get() = RelationSubject.Type(name)

        override fun toString(): String = when {
            eventIndex == null -> name
            blockIndex == null -> "$name#$eventIndex"
            else -> "$name#$eventIndex.$blockIndex"
        }
    }

    /**
     * @param isCondition True for the condition the text is shown while, false for its words.
     */
    public data class Text(
        val manager: String,
        val textIndex: Int,
        val isCondition: Boolean = false,
    ) : RelationPlace {
        override val owner: RelationSubject get() = RelationSubject.Type(manager)

        override fun toString(): String = "$manager text $textIndex" + if (isCondition) " condition" else ""
    }

    public data class KotlinUi(
        val manager: String,
    ) : RelationPlace {
        override val owner: RelationSubject get() = RelationSubject.Type(manager)

        override fun toString(): String = "$manager Kotlin UI"
    }

    /**
     * A custom Event, whose parameters may start as something.
     */
    public data class CustomEvent(
        val name: String,
    ) : RelationPlace {
        override val owner: RelationSubject get() = RelationSubject.CustomEvent(name)

        override fun toString(): String = owner.toString()
    }

    /**
     * A member of the cast, which is of an Actor type and may have values and a portrait of its own.
     */
    public data class CastMember(
        val name: String,
    ) : RelationPlace {
        override val owner: RelationSubject get() = RelationSubject.CastMember(name)

        override fun toString(): String = owner.toString()
    }

    public data class Scene(
        val name: String,
    ) : RelationPlace {
        override val owner: RelationSubject get() = RelationSubject.Scene(name)

        override fun toString(): String = "Scene $name"
    }
}
