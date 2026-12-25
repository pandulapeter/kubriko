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
 * A kind of definition whose files the user can file in folders: the types of a [BlockTypeKind], or a [DefinitionKind] that
 * [has folders][DefinitionKind.hasFolders]. A definition's folder is where its file is, never part of what the file holds.
 */
public sealed interface FolderedKind {

    /**
     * The folder all of them are in, relative to the project's.
     */
    public val directory: String

    public companion object {

        /**
         * Every kind whose definitions can be filed in folders.
         */
        public val all: List<FolderedKind> by lazy { BlockTypeKind.entries + DefinitionKinds.all.filter { it.hasFolders } }
    }
}
