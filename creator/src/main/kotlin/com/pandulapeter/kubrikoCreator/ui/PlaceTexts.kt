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
import com.pandulapeter.kubrikoCreator.actors.ProjectCustomBlocks
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.project_custom_blocks
import kubriko.creator.generated.resources.usage_place_block
import kubriko.creator.generated.resources.usage_place_event
import org.jetbrains.compose.resources.stringResource

/**
 * Where a place of the type [typeName] is, for people: the type, its Event at [eventIndex], or that Event's Block at
 * [blockIndex], counted from 1, as the editor lists them.
 */
@Composable
internal fun typePlaceText(typeName: String, eventIndex: Int? = null, blockIndex: Int? = null): String {
    val name = if (typeName == ProjectCustomBlocks.TYPE_NAME) stringResource(Res.string.project_custom_blocks) else typeName
    return when {
        eventIndex == null -> name
        blockIndex == null -> stringResource(Res.string.usage_place_event, name, eventIndex + 1)
        else -> stringResource(Res.string.usage_place_block, name, eventIndex + 1, blockIndex + 1)
    }
}
