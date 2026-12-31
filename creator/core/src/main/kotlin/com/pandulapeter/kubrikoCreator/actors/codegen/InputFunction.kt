/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.actors.codegen

/**
 * A function of an input Trait that a hand-written parent may override. Overloads share a [name], so the parent's
 * overrides name each by its [key].
 *
 * @param parameters Its parameters' names and types, with the packages of the types, which its file may not import.
 * @param isPolled Whether its Manager calls it on every frame, whether or not anything changed.
 */
internal data class InputFunction(
    val name: String,
    val parameters: List<Pair<String, String>>,
    val key: String = name,
    val isPolled: Boolean = false,
)
