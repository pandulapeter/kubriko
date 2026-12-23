/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands

/**
 * What becomes of a change that was [Asked] for once its turn comes.
 */
internal sealed interface Followed<I> {

    /**
     * It is made as [invocation], about what it was asked for where that is now.
     *
     * @param edit What it changes, if it is an edit.
     */
    class To<I>(val invocation: Invocation<I>, val edit: FollowedEdit<I, *>? = null) : Followed<I>

    /**
     * It isn't made, as [rejection] says.
     */
    class Refused<I>(val rejection: Rejection) : Followed<I>
}
