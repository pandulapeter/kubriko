/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.actorTypes

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.KeyChoice
import com.pandulapeter.kubrikoCreator.actors.OtherActor
import com.pandulapeter.kubrikoCreator.actors.needsOther
import com.pandulapeter.kubrikoCreator.actors.scopeAfter
import com.pandulapeter.kubrikoCreator.actors.sentences.SentenceReader
import com.pandulapeter.kubrikoCreator.actors.sentences.SentenceWriter

/**
 * The Blocks a line typed at the end of an Event may be of, and the sentences they read as.
 *
 * @param scope What a Block added there can refer to. One that needs another Actor is offered without one there too, since it
 *   goes where there is one ([gapFor]), while [isOtherAssumed].
 */
internal class TypedSentences(
    scope: BlockScope,
    keyName: (KeyChoice) -> String,
    isOtherAssumed: Boolean = true,
) {
    val writer = SentenceWriter(scope, keyName)
    private val reader by lazy { SentenceReader(scope, keyName) }
    private val readerWithOther by lazy { if (isOtherAssumed && scope.otherActor == null) SentenceReader(scope.copy(otherActor = OtherActor()), keyName) else null }

    /**
     * The Blocks [line] may be of, the nearest first.
     */
    fun matching(line: String): List<BlockDefinition> = reader.matching(line) + readerWithOther?.matching(line).orEmpty().filter { it.needsOther }
}

/**
 * What reads the lines typed after the last Block of [event], of the type [scope] is about.
 */
@Composable
internal fun rememberTypedSentences(scope: BlockScope, event: EventDefinition): TypedSentences {
    val keyName = rememberKeyName()
    return remember(scope, event, keyName) { TypedSentences(scope.forEvent(event).scopeAfter(event.blocks), keyName) }
}
