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
 * The topmost Actor types of families whose class, changed by hand in an earlier version, lacks what the classes of their children would use.
 *
 * @param notingNoRule Those with nothing to note the deciding rule in ([RuleCode.DECIDED_BY_FIELD]).
 * @param startingAsAdded Those that run their Events as the Actors are added ([StartsCode]).
 */
internal data class OlderRoots(
    val notingNoRule: Set<String> = emptySet(),
    val startingAsAdded: Set<String> = emptySet(),
) {
    companion object {
        /**
         * @param isKeptWithout Whether the class of a type is kept as it is, without a text in it.
         */
        fun of(roots: Set<String>, isKeptWithout: (String, String) -> Boolean) = OlderRoots(
            notingNoRule = roots.filterTo(HashSet()) { isKeptWithout(it, RuleCode.DECIDED_BY_FIELD) },
            startingAsAdded = roots.filterTo(HashSet()) { isKeptWithout(it, StartsCode.MEMBER) },
        )
    }
}
