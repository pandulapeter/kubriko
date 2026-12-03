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
 * [this] Property or parameter starting as the Actor type [newName] if it does as [oldName].
 */
internal fun PropertyDefinition.withActorTypeRenamed(oldName: String, newName: String): PropertyDefinition =
    if (this is PropertyDefinition.ActorType && initialValue == oldName) copy(initialValue = newName) else this

/**
 * [this] parameter starting as the new name of the Scene it starts as, if [renamed] (each old name with its new one) has it.
 */
internal fun PropertyDefinition.withScenesRenamed(renamed: Map<String, String>): PropertyDefinition =
    if (this is PropertyDefinition.Scene && initialValue in renamed) copy(initialValue = renamed.getValue(initialValue)) else this

/**
 * [this] Property or parameter starting as the sound or music at [newPath] if it does as the one at [oldPath].
 */
internal fun PropertyDefinition.withResourceRenamed(oldPath: String, newPath: String): PropertyDefinition =
    if (this is PropertyDefinition.AudioFile && initialValue == oldPath) withInitialValue(newPath) else this

/**
 * The custom Event with its parameters starting as the Actor type [newName] wherever they did as [oldName].
 */
internal fun CustomEventDefinition.withActorTypeRenamed(oldName: String, newName: String): CustomEventDefinition =
    copy(parameters = parameters.map { it.withActorTypeRenamed(oldName, newName) })

/**
 * The custom Event with its parameters starting as the new name of each Scene of [renamed] (each old name with its new one).
 */
public fun CustomEventDefinition.withScenesRenamed(renamed: Map<String, String>): CustomEventDefinition =
    copy(parameters = parameters.map { it.withScenesRenamed(renamed) })

/**
 * The custom Event with its parameters starting as the sound or music at [newPath] wherever they did as the one at [oldPath].
 */
public fun CustomEventDefinition.withResourceRenamed(oldPath: String, newPath: String): CustomEventDefinition =
    copy(parameters = parameters.map { it.withResourceRenamed(oldPath, newPath) })
