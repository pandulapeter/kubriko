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
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.BlockTypeKind
import com.pandulapeter.kubrikoCreator.ui.components.SearchableChoiceButton
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.block_on_this
import kubriko.creator.generated.resources.condition_state_of_other
import org.jetbrains.compose.resources.stringResource

/**
 * Whose state an inState condition checks, or whose time in it a number reads: the Actor itself (null), or the other Actor
 * as one of [owners] (by default the Actor types it can be here that have states, [stateOwnersOf]); one not among them is
 * shown as missing.
 */
@Composable
internal fun StateOwnerChoice(
    actorType: String?,
    scope: BlockScope,
    owners: List<String?> = stateOwnersOf(scope),
    onSelected: (String?) -> Unit,
) {
    val isMissing = actorType !in owners
    SearchableChoiceButton(
        label = if (isMissing) missingChoiceLabel(ownerText(actorType, scope)) else ownerText(actorType, scope),
        options = owners,
        optionText = { ownerText(it, scope) },
        onSelected = onSelected,
        isMissing = isMissing,
    )
}

/**
 * Whose states a Block of [scope] can check: the Actor's own (null) in an Actor type, then those of each Actor type the
 * other Actor can be here that has any, and those of the members of the cast, wherever they are.
 */
internal fun stateOwnersOf(scope: BlockScope): List<String?> =
    (if (scope.kind == BlockTypeKind.ACTOR) listOf(null) else emptyList()) + scope.actorTypeNames.filter { scope.canOtherBe(it) && scope.family?.statesOf(it).orEmpty().isNotEmpty() } +
        scope.cast.keys.sorted().filter { scope.statesOfNamed(it).isNotEmpty() }

/**
 * Whose time in its state a number of [scope] can read: those whose states it can check ([stateOwnersOf]), the Actor's own
 * only when it has states, since it would always read 0.
 */
internal fun timeOwnersOf(scope: BlockScope): List<String?> = stateOwnersOf(scope).filter { it != null || scope.stateNames.isNotEmpty() }

/**
 * The states an inState condition of [scope] checking [actorType]'s (the Actor's own, for null) offers.
 */
internal fun statesOfOwner(actorType: String?, scope: BlockScope): List<String> = if (actorType == null) scope.stateNames else scope.statesOfNamed(actorType)

private fun BlockScope.statesOfNamed(name: String): List<String> = actorTypeOf(name)?.let { family?.statesOf(it) }.orEmpty()

@Composable
private fun ownerText(actorType: String?, scope: BlockScope) =
    actorType?.let { if (it in scope.cast) it else stringResource(Res.string.condition_state_of_other, otherActorText(scope), it) } ?: stringResource(Res.string.block_on_this)
