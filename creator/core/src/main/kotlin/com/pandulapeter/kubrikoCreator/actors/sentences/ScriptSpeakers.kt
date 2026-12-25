/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.actors.sentences

import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.Speaker

/**
 * What a script written elsewhere calls who speaks in it, besides the words of the sentences: a member of the cast by its title too.
 */
public object ScriptSpeakers {

    /**
     * Every name with whom it is, read in any case, where the Blocks see [scope].
     */
    public fun namesIn(scope: BlockScope): List<Pair<String, Speaker>> = listOf(
        "Narrator" to Speaker.Narrator,
        "The narrator" to Speaker.Narrator,
        "Player" to Speaker.Player,
        "The player" to Speaker.Player,
        "You" to Speaker.Player,
    ) + scope.cast.values.flatMap { member -> listOfNotNull(member.name, member.title?.ifBlank { null }).distinct().map { it to Speaker.Member(member.name) } }

    /**
     * The name [line] is alone, as a screenplay's cue is: with a colon after it, or how it is said in parentheses, or neither.
     */
    public fun cueIn(line: String, scope: BlockScope): String? {
        val cue = line.replace(PARENTHESES, "").trimEnd(':', ' ')
        return cue.takeIf { namesIn(scope).any { (name, _) -> name.equals(it, ignoreCase = true) } }
    }

    private val PARENTHESES = Regex("\\s*\\([^)]*\\)")
}
