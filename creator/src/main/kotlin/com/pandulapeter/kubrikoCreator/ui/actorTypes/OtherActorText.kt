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
import com.pandulapeter.kubrikoCreator.actors.BlockKind
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.block_on_carried
import kubriko.creator.generated.resources.block_on_other
import kubriko.creator.generated.resources.block_remove_carried
import kubriko.creator.generated.resources.send_to_carried
import kubriko.creator.generated.resources.send_to_other
import org.jetbrains.compose.resources.stringResource

/**
 * What the Blocks of [scope] call their other Actor: what the state carrying it calls it, or the other Actor.
 */
@Composable
internal fun otherActorText(scope: BlockScope): String = scope.otherActor?.carriedName?.let { stringResource(Res.string.block_on_carried, it) } ?: stringResource(Res.string.block_on_other)

/**
 * What a Send Block of [scope] calls sending to its other Actor, as [otherActorText] does.
 */
@Composable
internal fun sendToOtherText(scope: BlockScope): String = scope.otherActor?.carriedName?.let { stringResource(Res.string.send_to_carried, it) } ?: stringResource(Res.string.send_to_other)

/**
 * The title of a Block of [kind] in [scope], the Remove Block naming the Actor a state carries as [otherActorText] does.
 */
@Composable
internal fun blockTitleIn(kind: BlockKind, scope: BlockScope): String {
    val carriedName = scope.otherActor?.carriedName
    return if (kind == BlockKind.REMOVE_OTHER && carriedName != null) stringResource(Res.string.block_remove_carried, carriedName) else stringResource(kind.title)
}
