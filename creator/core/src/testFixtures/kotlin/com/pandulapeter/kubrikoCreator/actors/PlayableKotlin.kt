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
 * The hand-written file of [PlayableProject]: Managers with functions the Blocks of [PlayableTypes] call, each counting its
 * calls.
 */
object PlayableKotlin {
    const val PACKAGE = "${PlayableProject.PACKAGE_NAME}.words"

    /**
     * Where the file is, from the project's root.
     */
    const val PATH = "src/commonMain/kotlin/com/example/playable/words/Words.kt"

    /**
     * `Clockwork` has a function that takes time, as many frames as it is told, and `Horizon` an expensive one, which
     * Blocks check only every so often.
     */
    val text = """
        package $PACKAGE

        import com.pandulapeter.kubriko.creator.BlockSentence
        import com.pandulapeter.kubriko.manager.Manager

        class Clockwork : Manager() {
            private var turnsLeft = 0f
            var windings = 0
                private set
            var steps = 0
                private set

            @BlockSentence("Wind the clockwork {turns} times", step = "unwind")
            fun wind(turns: Float) {
                turnsLeft = turns
                windings++
            }

            fun unwind(deltaTimeInMilliseconds: Int): Boolean {
                steps++
                turnsLeft -= 1f
                return turnsLeft > 0f && deltaTimeInMilliseconds >= 0
            }
        }

        class Horizon : Manager() {
            var hasShip = false
            var looks = 0
                private set

            @BlockSentence("there is a ship on the horizon", isExpensive = true)
            fun showsShip(): Boolean {
                looks++
                return hasShip
            }
        }
    """.trimIndent() + "\n"
}
