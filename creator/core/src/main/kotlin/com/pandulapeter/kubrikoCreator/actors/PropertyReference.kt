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
 * The Property a Block uses.
 *
 * @param name Empty until one is chosen.
 * @param manager The type it belongs to: a Manager type, an Actor type for a Property of the other Actor ([OtherActor]),
 *   or null for the type's own Property.
 * @param otherKind Another kind the Property may be of instead, for what reads any list.
 */
public data class PropertyReference(
    val name: String,
    val kind: PropertyKind,
    val manager: String? = null,
    val otherKind: PropertyKind? = null,
) {
    /**
     * Whether [property] is of a kind this can use.
     */
    public fun fits(property: PropertyDefinition): Boolean = PropertyKind.of(property).let { it == kind || it == otherKind }

    public companion object {

        /**
         * The Property of something that takes a list of any kind.
         */
        public fun ofAnyList(name: String, manager: String?): PropertyReference = PropertyReference(name, PropertyKind.NUMBER_LIST, manager, otherKind = PropertyKind.TEXT_LIST)
    }
}
