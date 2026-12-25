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

import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.beat_fact_items
import kubriko.creator.generated.resources.beat_fact_toggle
import kubriko.creator.generated.resources.beat_fact_value
import kubriko.creator.generated.resources.parameter_if_not_given
import kubriko.creator.generated.resources.parameter_toggle_on_if_not_given
import kubriko.creator.generated.resources.property_initial_items
import kubriko.creator.generated.resources.property_initial_value
import kubriko.creator.generated.resources.property_toggle_initially_on
import org.jetbrains.compose.resources.StringResource

/**
 * What an [InitialValueField] calls the value it sets: of a [value] typed in, of a [toggle], and of a list's [items].
 */
internal enum class InitialValueWording(
    val value: StringResource,
    val toggle: StringResource,
    val items: StringResource,
) {
    PROPERTY(Res.string.property_initial_value, Res.string.property_toggle_initially_on, Res.string.property_initial_items),

    /**
     * What a parameter is when a call or a Send gives it nothing.
     */
    PARAMETER(Res.string.parameter_if_not_given, Res.string.parameter_toggle_on_if_not_given, Res.string.property_initial_items),

    /**
     * What a fact of a story is as one of its beats starts.
     */
    AT_BEAT(Res.string.beat_fact_value, Res.string.beat_fact_toggle, Res.string.beat_fact_items),
}
