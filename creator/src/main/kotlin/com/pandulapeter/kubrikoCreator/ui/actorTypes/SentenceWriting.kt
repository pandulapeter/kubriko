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
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.KeyChoice
import com.pandulapeter.kubrikoCreator.actors.sentences.SentenceWriter
import org.jetbrains.compose.resources.stringResource

/**
 * What words the Events and Blocks of [scope]'s type, its keys called what the user is shown.
 */
@Composable
internal fun rememberSentenceWriter(scope: BlockScope): SentenceWriter {
    val keyName = rememberKeyName()
    return remember(scope, keyName) { SentenceWriter(scope, keyName) }
}

/**
 * What a key is called ([KeyChoice.text]), for what isn't a Composable.
 */
@Composable
internal fun rememberKeyName(): (KeyChoice) -> String {
    val titles = KeyChoice.common.mapNotNull { key -> key.title?.let { key to stringResource(it) } }.toMap()
    return remember(titles) { { key -> titles[key] ?: readableKeyName(key.composeKeyName) } }
}
