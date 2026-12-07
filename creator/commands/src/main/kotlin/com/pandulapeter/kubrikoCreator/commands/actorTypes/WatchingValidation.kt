/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands.actorTypes

import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.PlacementProblem
import com.pandulapeter.kubrikoCreator.actors.becomesTrueProblem
import com.pandulapeter.kubrikoCreator.actors.scopesOf
import com.pandulapeter.kubrikoCreator.commands.Rejection

/**
 * Why [type] can't become [changed], where its [scope] is its own: it would leave more if Blocks running as their condition
 * becomes true where nothing is watched, since a section a change opens, moves, or ends may hold one it never touched,
 * which checking the Blocks a change places doesn't see. One already there doesn't stop other changes.
 */
internal fun validateWatchingKept(type: BlockTypeDefinition, changed: BlockTypeDefinition, scope: BlockScope): Rejection? =
    Rejection(PlacementProblem.BECOMES_TRUE_WHERE_NOTHING_IS_WATCHED).takeIf { unwatchedIn(changed, scope) > unwatchedIn(type, scope) }

private fun unwatchedIn(type: BlockTypeDefinition, scope: BlockScope) = type.events.sumOf { event ->
    scope.forEvent(event).scopesOf(event.blocks).withIndex().count { (index, blockScope) ->
        (event.blocks[index] as? BlockDefinition.If)?.whenBecomesTrue == true && blockScope.becomesTrueProblem != null
    }
}
