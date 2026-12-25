/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.template

/**
 * What it takes for a project made without Kubriko Creator to have types built from Blocks.
 */
public sealed interface OptInChange {

    /**
     * The exact changes Kubriko Creator can make, shown before they are made.
     *
     * @param byHand What the user has to do afterwards for the game to use the types, with the file each is about, relative to the
     *   project's root.
     */
    public data class Proposed(
        public val changes: List<ProposedFileChange>,
        public val byHand: List<Pair<OptInStep, String>>,
    ) : OptInChange {
        /**
         * Names exactly these changes, so that the user confirming them can be told from the files having changed since.
         */
        public val id: String by lazy { changes.digest() }
    }

    /**
     * Why it can't be done, with the arguments of the message.
     */
    public data class Refused(
        public val problem: OptInProblem,
        public val arguments: List<String> = emptyList(),
    ) : OptInChange
}
