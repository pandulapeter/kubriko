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
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.KotlinWord
import com.pandulapeter.kubrikoCreator.context.RelationSubject
import com.pandulapeter.kubrikoCreator.ui.LocalKotlinCodeOpener
import com.pandulapeter.kubrikoCreator.ui.LocalUsageFinder
import com.pandulapeter.kubrikoCreator.ui.components.ContextAction
import com.pandulapeter.kubrikoCreator.ui.open
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.action_find_usages
import kubriko.creator.generated.resources.action_open_code
import kubriko.creator.generated.resources.ic_code
import kubriko.creator.generated.resources.ic_search
import org.jetbrains.compose.resources.stringResource

/**
 * What a hand-written function offers besides being called.
 */
@Composable
internal fun kotlinWordActions(word: KotlinWord): List<ContextAction> = listOfNotNull(
    LocalUsageFinder.current?.let { find -> ContextAction(stringResource(Res.string.action_find_usages), Res.drawable.ic_search) { find(RelationSubject.CustomBlock(KotlinWord.OWNER, word.qualifiedName)) } },
    LocalKotlinCodeOpener.current?.let { opener -> ContextAction(stringResource(Res.string.action_open_code), Res.drawable.ic_code) { opener.open(word) } },
)

/**
 * The [kotlinWordActions] of the hand-written function [block] calls in [scope], or nothing when it calls none.
 */
@Composable
internal fun calledWordActions(block: BlockDefinition, scope: BlockScope): List<ContextAction> =
    (block as? BlockDefinition.CallBlock)?.let { call -> scope.customBlockOf(call.block, call.manager)?.word }?.let { kotlinWordActions(it) }.orEmpty()
