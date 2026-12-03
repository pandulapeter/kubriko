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

import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition

/**
 * A Property an Actor type gets from its parent, with the initial value it has in the type.
 *
 * @param owner The nearest ancestor declaring it.
 * @param hasOwnValue Whether the type gives it an initial value of its own, in place of the [owner]'s.
 */
internal data class InheritedProperty(
    val property: PropertyDefinition,
    val owner: String,
    val hasOwnValue: Boolean = false,
)
