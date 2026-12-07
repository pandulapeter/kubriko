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

import com.pandulapeter.kubrikoCreator.actors.GeneratedNames

/**
 * The Marker Scenes place (`codegen/SceneMarker.kt` among the resources, which Creator's own tests compile and run): a named
 * point the game draws nothing for, found through `GeneratedActorLists` as Actors of a type are.
 */
public object SceneMarkerCode {
    /**
     * The Marker's class, and the type its Scene files name.
     */
    public const val NAME: String = GeneratedNames.MARKER

    /**
     * The Marker named [name] (a Kotlin expression) nearest to ([x], [y]) (Kotlin expressions of `Float`s), or null.
     */
    internal fun nearestCall(name: String, x: String, y: String) = "$NAME.nearest(${ActorListsCode.of(NAME)}, $name, $x, $y)"

    internal val needs = setOf(BlockNeed.ACTOR_LISTS)
}
