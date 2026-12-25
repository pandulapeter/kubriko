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

import com.pandulapeter.kubrikoCreator.actors.ResourceKind
import com.pandulapeter.kubrikoCreator.actors.SavedNames
import com.pandulapeter.kubrikoCreator.context.RelationSubject
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import kotlinx.serialization.KSerializer

/**
 * Notes that things saved games keep are deleted ([SavedNames.deleted]), so that a new one of the same name doesn't start with what
 * an old saved game has for the last, or that they are back: a part of every delete ([deleteWithUsages]) in a game that saves.
 */
@OptIn(EditorMutation::class)
internal object DeleteInSavedGames : WriteCommand<DeleteInSavedGames.Input> {
    override val name = "delete_in_saved_games"
    override val description = ""
    override val inputSerializer: KSerializer<Input> = NotATool("DeleteInSavedGames")

    override fun target(context: CommandContext, input: Input): CommandTarget? = null

    override fun validate(context: CommandContext, input: Input): Rejection? = null

    override fun retainedBytes(input: Input): Long = 0

    override suspend fun apply(context: CommandContext, input: Input): Applied {
        context.changeSavedNames(input::noted)?.let { return Applied.failed(it) }
        context.blockTypes?.regenerate()
        return Applied(inverse = Invocation(DeleteInSavedGames, input.reversed))
    }

    data class Input(
        val things: List<Thing>,
        val isBack: Boolean = false,
    ) {
        val reversed get() = Input(things.asReversed(), isBack = !isBack)

        fun noted(names: SavedNames): SavedNames = things.fold(names) { changed, thing ->
            if (isBack) changed.restored(thing.kind, thing.name, thing.owner) else changed.deleted(thing.kind, thing.name, thing.owner)
        }
    }

    /**
     * @param owner The type declaring the Property, for one of those.
     */
    data class Thing(
        val kind: SavedNames.Kind,
        val name: String,
        val owner: String? = null,
    ) {
        companion object {

            /**
             * What saved games keep of [subject], or null for what they know nothing of.
             */
            fun of(subject: RelationSubject): Thing? = when (subject) {
                is RelationSubject.Type -> Thing(SavedNames.Kind.TYPE, subject.name)
                is RelationSubject.CastMember -> Thing(SavedNames.Kind.TYPE, subject.name)
                is RelationSubject.Property -> Thing(SavedNames.Kind.PROPERTY, subject.name, subject.owner)
                is RelationSubject.Beat -> Thing(SavedNames.Kind.BEAT, subject.name)
                is RelationSubject.Scene -> Thing(SavedNames.Kind.SCENE, subject.name)
                is RelationSubject.Resource -> if (ResourceKind.of(subject.path) in AUDIO) Thing(SavedNames.Kind.FILE, subject.path) else null
                else -> null
            }

            private val AUDIO = setOf(ResourceKind.SOUND, ResourceKind.MUSIC)
        }
    }
}
