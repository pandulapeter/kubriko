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

import kotlinx.serialization.KSerializer

/**
 * What an edit that gives a whole value does to it: what was changed of the value [shown] goes onto the one there is [now]
 * ([withChangesOf]).
 *
 * @param key What tells what is edited apart from everything else in its type, or null if nothing does.
 * @param input The edit's input, once it is to leave a value.
 */
public class FollowedEdit<I, T : Any>(
    internal val serializer: KSerializer<T>,
    internal val key: Any?,
    internal val shown: T,
    internal val changed: T,
    internal val now: T,
    internal val input: (T) -> I,
) {
    /**
     * This as one that made [changed] of [shown].
     */
    internal fun of(shown: T, changed: T) = FollowedEdit(serializer, key, shown, changed, now, input)
}
