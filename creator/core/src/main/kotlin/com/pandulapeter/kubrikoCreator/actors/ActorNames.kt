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
 * The names the Actors of the Scenes may have, by which a With Actors section finds them ([WhichActors.NAMED]). Several may
 * share one. What Kubriko Creator addresses an Actor by is its ID, which stays the same when it is renamed.
 */
public object ActorNames {

    /**
     * What an Actor's name is saved as, and is called in the generated Actor classes, so it is a reserved Property name.
     */
    public const val PROPERTY: String = "actorName"

    private val property = PropertyDefinition.Text(PROPERTY)

    /**
     * What the generated class of an Actor type with [properties] saves: they and its name, which is no Property of the type.
     */
    internal fun savedWith(properties: List<PropertyDefinition>): List<PropertyDefinition> = listOf(property) + properties
}
