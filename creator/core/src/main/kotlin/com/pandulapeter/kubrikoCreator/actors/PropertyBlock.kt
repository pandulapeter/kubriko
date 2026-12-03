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

import kotlinx.serialization.Serializable

/**
 * A Block that changes a Property: one of the type's own, or of the Manager type or other Actor it names.
 */
@Serializable
public sealed interface PropertyBlock : BlockDefinition {
    public val property: String
    public val manager: String?
}

/**
 * The kind of Property [this] Block changes.
 */
public val PropertyBlock.propertyKind: PropertyKind
    get() = when (this) {
        is BlockDefinition.SetNumber, is BlockDefinition.ChangeNumber -> PropertyKind.NUMBER
        is BlockDefinition.SetText -> PropertyKind.TEXT
        is BlockDefinition.SetToggle -> PropertyKind.TOGGLE
        is BlockDefinition.SetColorProperty -> PropertyKind.COLOR
        is ListBlock.ChangeNumberList -> PropertyKind.NUMBER_LIST
        is ListBlock.ChangeTextList -> PropertyKind.TEXT_LIST
    }

/**
 * [this] Block changing the Property called [name] of [manager] (the type's own one, if null) instead.
 */
internal fun PropertyBlock.changing(manager: String?, name: String): PropertyBlock = when (this) {
    is BlockDefinition.SetNumber -> copy(manager = manager, property = name)
    is BlockDefinition.ChangeNumber -> copy(manager = manager, property = name)
    is BlockDefinition.SetText -> copy(manager = manager, property = name)
    is BlockDefinition.SetToggle -> copy(manager = manager, property = name)
    is BlockDefinition.SetColorProperty -> copy(manager = manager, property = name)
    is ListBlock.ChangeNumberList -> copy(manager = manager, property = name)
    is ListBlock.ChangeTextList -> copy(manager = manager, property = name)
}
