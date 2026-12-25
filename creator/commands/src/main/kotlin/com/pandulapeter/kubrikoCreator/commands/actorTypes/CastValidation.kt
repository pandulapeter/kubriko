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

import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.BlockTypeKind
import com.pandulapeter.kubrikoCreator.actors.CastCheck
import com.pandulapeter.kubrikoCreator.actors.ConditionDefinition
import com.pandulapeter.kubrikoCreator.actors.PlacementProblem
import com.pandulapeter.kubrikoCreator.commands.LookupProblem
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.SimilarNames

/**
 * Why [check] can't be made here: what it names is no member of the cast, or it asks about an Actor there is none of.
 */
internal fun validateMemberCheck(check: ConditionDefinition.CastMember, scope: BlockScope): Rejection? = when {
    check.member.isNotEmpty() && check.member !in scope.cast ->
        SimilarNames.rejection(LookupProblem.CAST_MEMBER_UNKNOWN, LookupProblem.CAST_MEMBER_UNKNOWN_SIMILAR, check.member, scope.cast.keys, check.member)
    check.check == CastCheck.THIS_ACTOR && scope.kind == BlockTypeKind.MANAGER -> Rejection(PlacementProblem.CAST_THIS_IN_MANAGER_TYPE)
    check.check == CastCheck.OTHER_ACTOR && scope.otherActor == null -> Rejection(PlacementProblem.CAST_OTHER_WITHOUT_OTHER)
    else -> null
}
