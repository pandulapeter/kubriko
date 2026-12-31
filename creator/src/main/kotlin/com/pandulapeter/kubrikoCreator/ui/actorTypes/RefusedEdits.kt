/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.actorTypes

import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.staticCompositionLocalOf
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.FollowedType
import com.pandulapeter.kubrikoCreator.commands.AskedAndRefused
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.Rejection
import org.jetbrains.compose.resources.StringResource

/**
 * What was asked for in the editors of a project's types and wasn't made after all, each kept until it is dismissed, whatever is
 * shown meanwhile: one may be refused, or still be there to copy what was typed from, once its type is shown again.
 */
@Stable
internal class RefusedEdits {
    private val edits = mutableStateListOf<RefusedEdit>()

    /**
     * Those asked for in [area] of [type], newest first.
     */
    fun of(type: BlockTypeDefinition, area: EditorArea): List<RefusedEdit> = edits.filter { it.isIn(type, area) }.asReversed()

    /**
     * Keeps [edit], in the place of the one before it about the same thing: each letter typed is refused on its own.
     */
    fun add(edit: RefusedEdit) {
        val index = edits.indexOfFirst { it.isIn(edit.shown, edit.area) && it.subject == edit.subject }
        if (index >= 0) {
            edits[index] = edit
            return
        }
        edits += edit
        val kept = edits.filter { it.isIn(edit.shown, edit.area) }
        if (kept.size > MAXIMUM_COUNT) edits.remove(kept.firstOrNull { it.typed == null } ?: kept.first())
    }

    /**
     * Keeps the [code] typed for [thing] in [area] of the type [shown], which [commandName] would have saved had it not been
     * changed elsewhere meanwhile.
     */
    fun addCode(shown: BlockTypeDefinition, area: EditorArea, commandName: String, thing: EditedThing?, code: String) = add(
        RefusedEdit(area, shown, AskedAndRefused(commandName, Rejection(CommandProblem.CHANGED_MEANWHILE, shown.name), changedBy = null), thing, typed = code.ifBlank { null }),
    )

    /**
     * Forgets what was asked for before about [subject] in [area] of [type], since something else was made of it now.
     */
    fun onMade(type: BlockTypeDefinition, area: EditorArea, subject: EditSubject) {
        edits.removeAll { it.isIn(type, area) && it.subject == subject }
    }

    fun dismiss(edit: RefusedEdit) {
        edits.remove(edit)
    }

    private companion object {
        const val MAXIMUM_COUNT = 20
    }
}

/**
 * The [RefusedEdits] of the project shown, or null outside one, where each editor keeps its own.
 */
internal val LocalRefusedEdits = staticCompositionLocalOf<RefusedEdits?> { null }

/**
 * The part of a type's editor something is asked for in.
 */
internal enum class EditorArea {
    DETAILS,
    EVENTS,
    BLOCKS,
}

/**
 * What of a type a change is about, and its [key], which tells it apart from everything else of its kind there.
 */
internal sealed interface EditedThing {
    val key: Any

    /**
     * What has a [name], or a text saying what it is.
     */
    data class Named(val name: String, override val key: Any = name) : EditedThing

    /**
     * An Event or a Block, which goes by the [title] of its kind.
     */
    data class Titled(val title: StringResource, override val key: Any) : EditedThing
}

/**
 * What a change is about, which another one asked for in its place is too.
 *
 * @param commandName The change, as its command is called.
 * @param thing The key of the [EditedThing] it changes, or null if that is the type itself.
 * @param field What tells the field it was typed into apart from the others, or null if it was chosen.
 */
internal data class EditSubject(val commandName: String, val thing: Any?, val field: Any?)

/**
 * A change asked for in [area] of the type [shown] that was [refused].
 *
 * @param thing What of the type it was to change, or null if that is the type itself.
 * @param field What tells the field it was typed into apart from the others.
 * @param typed What was typed for it, or null if it was only chosen.
 */
internal class RefusedEdit(
    val area: EditorArea,
    val shown: BlockTypeDefinition,
    val refused: AskedAndRefused,
    val thing: EditedThing? = null,
    field: Any? = null,
    val typed: String? = null,
) {
    val subject = EditSubject(refused.commandName, thing?.key, field)

    fun isIn(type: BlockTypeDefinition, area: EditorArea) = this.area == area && FollowedType.isSame(shown, type)
}
