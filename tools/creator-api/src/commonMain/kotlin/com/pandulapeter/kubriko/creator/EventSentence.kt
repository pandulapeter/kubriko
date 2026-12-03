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

/**
 * Makes an open function of a hand-written class an Event in Kubriko Creator, for the Actor types that have the class as their
 * parent. It reads as [sentence], where a parameter's name in braces is that parameter:
 * `@EventSentence("When it is struck by {attacker}")`.
 *
 * The Event happens whenever the class calls the function on an Actor that is in the game: what the function does itself runs
 * first, then the Event's Blocks. It has to be called while a frame is updated: a call from `onAdded`, which runs on another
 * thread, only does what the function does itself.
 *
 * The function can also be one of an interface the class implements. It has no result (one with `=` for a body says `: Unit`), its
 * code has to be in the class or the interface rather than left abstract, and its parameters can be numbers (`Float`, `Int`, or
 * `SceneUnit`), a `String`, a `Boolean`, a `Color`, a `Key`, a top-level enum of the same source folder (whose entry's name Blocks
 * read), and one Actor (`Actor`, `Positionable`, `Visible`, `Batched`, or the generated class of an Actor type), which is the other
 * Actor of the Blocks. The others are named as a Property could be, and not as an abstract property of the class. A function that
 * also has a [BlockSentence] is only a Block.
 *
 * Kubriko Creator reads it from the source, so it isn't in the compiled game.
 *
 * @param sentence What the Event reads as.
 * @param description What it means in the game, in one line.
 */
@Target(AnnotationTarget.FUNCTION)
@Retention(AnnotationRetention.SOURCE)
annotation class EventSentence(
    val sentence: String,
    val description: String = "",
)
