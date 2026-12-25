/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui

import androidx.compose.runtime.Composable
import com.pandulapeter.kubrikoCreator.actors.StandIn
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.conversations
import kubriko.creator.generated.resources.conversations_hint
import kubriko.creator.generated.resources.project_custom_blocks
import kubriko.creator.generated.resources.project_custom_blocks_hint
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

internal val StandIn.title: StringResource
    get() = when (this) {
        StandIn.PROJECT_BLOCKS -> Res.string.project_custom_blocks
        StandIn.CONVERSATIONS -> Res.string.conversations
    }

/**
 * What the definitions [this] stands in for are, below their title.
 */
internal val StandIn.hint: StringResource
    get() = when (this) {
        StandIn.PROJECT_BLOCKS -> Res.string.project_custom_blocks_hint
        StandIn.CONVERSATIONS -> Res.string.conversations_hint
    }

/**
 * What the type the commands call [typeName] is called for people: a stand-in goes by what it stands in for, as in the sidebar.
 */
@Composable
internal fun shownTypeName(typeName: String): String = StandIn.called(typeName)?.let { stringResource(it.title) } ?: typeName
