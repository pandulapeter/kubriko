/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.context

import com.pandulapeter.kubrikoCreator.actors.NameUse

/**
 * A name used at a place of the project, in the type [typeName], whose own things it means when [use] names no other type.
 */
internal data class NamedPlace(
    val place: RelationPlace,
    val typeName: String,
    val use: NameUse,
)
