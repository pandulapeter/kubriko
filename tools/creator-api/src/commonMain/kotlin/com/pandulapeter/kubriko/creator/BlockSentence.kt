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
 * Makes a hand-written function a Block in Kubriko Creator, or a property a value, reading as [sentence], where a
 * parameter's name in braces is its field: `@BlockSentence("Walk to {x}, {y} at {speed}")`.
 *
 * The function has to be in the source folder Kubriko Creator generates code into, and either a top-level one or a
 * member of a class that Actor types have as their parent, or of an interface that class implements, which is offered
 * to those types as long as overrides keep its parameters' names. An extension of an engine type every Actor is
 * (`Positionable`, `Visible`) or of `Manager` is offered to the types it fits, one of a generated class to that type,
 * and any other function to every type. Its parameters can be numbers (`Float`, `Int`, or `SceneUnit`), a `String`, a
 * `Boolean`, a `Color`, a `Key`, a place (`SceneOffset`: a point, where the Actor started, the other Actor, or the
 * nearest Actor of a type), a top-level enum of the same source folder, or an Actor (`Actor`, `Positionable`,
 * `Visible`, `Batched`, or the generated class of an Actor type), which Blocks give their own or the other one; others
 * need a default, which Blocks then always use. A field starts as its parameter's default when that is a plain number,
 * text, Boolean, or enum entry. One returning a `Float`, a `String`, or a `Boolean` is also a value or a condition.
 *
 * It can also be a public member of a public class of that folder extending `Manager`, whose constructor needs nothing,
 * and is then offered to every type. The generated `KubrikoWiring` creates such a Manager for the game, unless
 * hand-written code of that folder does, which then has to give it to `Kubriko.newInstance` before the Managers of
 * `KubrikoWiring`, whose Blocks may call it as soon as the game starts.
 *
 * A property, with its type declared, that is a `Float`, a `String`, or a `Boolean` is a value or a condition too.
 *
 * Kubriko Creator reads it from the source, so it isn't in the compiled game.
 *
 * @param sentence What the Block reads as.
 * @param category The Palette category it is in, which can be one of the project's own, or empty for the custom
 *   Blocks'.
 * @param icon The name of the icon it has, as custom Blocks name theirs (`moveTowards`), or empty for the default one.
 * @param description What it does, shown where a built-in Block's description is.
 * @param isExpensive Whether it takes long to work out (a path search, a line of sight), so that an if Block using it
 *   every frame checks its condition only every so often, which the Block shows and can change.
 * @param step The name of a function beside it, of the same receiver or class, that makes the Block take time, as a
 *   Wait does: it takes the frame's milliseconds (`deltaTimeInMilliseconds: Int`) and returns whether the Block goes
 *   on, and is called on every frame after the one this is called on until it returns `false`, once for each routine
 *   waiting, so a step several Actors may wait on at once reports a state (the rain stopped) rather than counting time
 *   it keeps itself. Such a Block works only in a routine, or in a custom Block that one calls, and this function
 *   returns nothing. Empty for a Block that is done as soon as it is called.
 */
@Target(AnnotationTarget.FUNCTION, AnnotationTarget.PROPERTY)
@Retention(AnnotationRetention.SOURCE)
annotation class BlockSentence(
    val sentence: String,
    val category: String = "",
    val icon: String = "",
    val description: String = "",
    val isExpensive: Boolean = false,
    val step: String = "",
)
