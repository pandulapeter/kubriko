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

import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.NumberValue
import com.pandulapeter.kubrikoCreator.commands.AskedAndRefused
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.actorTypes.EditBlock
import com.pandulapeter.kubrikoCreator.commands.actorTypes.MoveBlock
import kotlinx.coroutines.CompletableDeferred
import kotlin.test.Test
import kotlin.test.assertEquals

class RefusedEditsTest {
    private val ball = ActorTypeDefinition("Ball")
    private val edits = RefusedEdits()

    private fun edit(thing: String, typed: String?, area: EditorArea = EditorArea.BLOCKS, type: ActorTypeDefinition = ball, field: Any? = null, commandName: String = EditBlock.name) = RefusedEdit(
        area = area,
        shown = type,
        refused = AskedAndRefused(commandName, Rejection(CommandProblem.CHANGED_MEANWHILE, type.name), changedBy = null),
        thing = EditedThing.Named(thing),
        field = field,
        typed = typed,
    )

    private fun typedIn(area: EditorArea, type: ActorTypeDefinition = ball) = edits.of(type, area).map { it.typed }

    @Test
    fun eachLetterRefusedTakesThePlaceOfTheOneBefore() {
        edits.add(edit("first", "a"))
        edits.add(edit("second", "x"))
        edits.add(edit("first", "ab"))
        edits.add(edit("first", "c", EditorArea.DETAILS))
        assertEquals(listOf<String?>("x", "ab"), typedIn(EditorArea.BLOCKS), "the newest first, each where it was first refused")
        assertEquals(listOf<String?>("c"), typedIn(EditorArea.DETAILS))
    }

    @Test
    fun oneGoesOnceTheSameIsAskedForAgainAndMade() {
        val shown = BlockDefinition.AddActor(x = NumberValue.Fixed(1f), isRelative = true)
        val edited = EditedType(ActorTypeDefinition("Ball", events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = listOf(shown)))))
        fun actions() = BlockTypeEditorActions(edited.current, edited.commands::dispatch, edited.commands::dispatchIfValid, edits)
        val gate = CompletableDeferred<Unit>()
        edited.changeByAi(gate, Invocation(EditBlock, EditBlock.Input("Ball", 0, 0, shown.copy(isRelative = false))))
        actions().editBlock(0, 0, shown.copy(x = NumberValue.Fixed(9f)))
        gate.complete(Unit)
        val refused = edits.of(edited.current, EditorArea.BLOCKS).single().refused
        assertEquals(CommandProblem.CHANGED_BESIDE, refused.rejection.reason)
        assertEquals(true, refused.changedBy?.isByAi)
        actions().editBlock(0, 0, shown.copy(x = NumberValue.Fixed(9f), isRelative = false))
        assertEquals(emptyList(), edits.of(edited.current, EditorArea.BLOCKS))
    }

    @Test
    fun whatIsTypedIntoOneFieldLeavesWhatWasTypedIntoAnotherAndWhatWasChosen() {
        val fields = List(2) { Any() }
        edits.add(edit("first", "a", field = fields[0]))
        edits.add(edit("first", "b", field = fields[1]))
        edits.add(edit("first", null, commandName = MoveBlock.name))
        assertEquals(listOf(null, "b", "a"), typedIn(EditorArea.BLOCKS))
    }

    @Test
    fun eachTypeHasItsOwn() {
        val brick = ActorTypeDefinition("Brick")
        edits.add(edit("first", "a"))
        edits.add(edit("first", "b", type = brick))
        assertEquals(listOf<String?>("a"), typedIn(EditorArea.BLOCKS))
        assertEquals(listOf<String?>("b"), typedIn(EditorArea.BLOCKS, brick))
        repeat(100) { edits.add(edit("$it", "$it", type = brick)) }
        assertEquals(listOf<String?>("a"), typedIn(EditorArea.BLOCKS), "however many another type has")
    }

    @Test
    fun oneIsKeptUntilItIsDismissedOrTooManyCameAfterIt() {
        edits.add(edit("first", "a"))
        edits.dismiss(edits.of(ball, EditorArea.BLOCKS).single())
        assertEquals(emptyList(), typedIn(EditorArea.BLOCKS))
        edits.add(edit("first", "a"))
        repeat(19) { edits.add(edit("$it", typed = null)) }
        edits.add(edit("last", "z"))
        assertEquals(20, typedIn(EditorArea.BLOCKS).size)
        assertEquals(listOf<String?>("z", "a"), typedIn(EditorArea.BLOCKS).filter { it != null }, "what was only chosen goes first")
    }
}
