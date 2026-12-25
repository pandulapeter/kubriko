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
import com.pandulapeter.kubrikoCreator.actors.CastCheck
import com.pandulapeter.kubrikoCreator.actors.ConditionDefinition
import com.pandulapeter.kubrikoCreator.ui.components.MenuButton
import com.pandulapeter.kubrikoCreator.ui.components.SearchableChoiceButton
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.cast_check_gone
import kubriko.creator.generated.resources.cast_check_here
import kubriko.creator.generated.resources.cast_check_not_gone
import kubriko.creator.generated.resources.cast_check_not_here
import kubriko.creator.generated.resources.cast_check_not_other
import kubriko.creator.generated.resources.cast_check_not_this
import kubriko.creator.generated.resources.cast_check_other
import kubriko.creator.generated.resources.cast_check_this
import kubriko.creator.generated.resources.cast_member_choose
import org.jetbrains.compose.resources.stringResource

/**
 * The parts of a condition about a member of the cast: which one, and what is checked of it. What can't be asked here (whether
 * a Manager type is it, or an other Actor there is none of) is offered only while it is what the condition asks already.
 */
@Composable
internal fun CastConditionParameters(
    condition: ConditionDefinition.CastMember,
    scope: BlockScope,
    onConditionChange: (ConditionDefinition) -> Unit,
) {
    val members = scope.cast.keys.sorted()
    SearchableChoiceButton(
        label = when {
            isMissingChoice(condition.member, members) -> missingChoiceLabel(condition.member)
            else -> condition.member.ifEmpty { stringResource(Res.string.cast_member_choose) }
        },
        options = members,
        optionText = { it },
        onSelected = { onConditionChange(condition.copy(member = it)) },
        isMissing = isMissingChoice(condition.member, members),
    )
    MenuButton(
        label = stringResource(condition.check.title(condition.isSo)),
        options = CastCheck.entries.filter { it == condition.check || it.isAskedIn(scope) }.flatMap { listOf(it to true, it to false) },
        optionText = { (check, isSo) -> stringResource(check.title(isSo)) },
        onSelected = { (check, isSo) -> onConditionChange(condition.copy(check = check, isSo = isSo)) },
    )
}

private fun CastCheck.isAskedIn(scope: BlockScope) = when (this) {
    CastCheck.HERE, CastCheck.GONE -> true
    CastCheck.THIS_ACTOR -> scope.kind == BlockTypeKind.ACTOR
    CastCheck.OTHER_ACTOR -> scope.otherActor != null
}

private fun CastCheck.title(isSo: Boolean) = when (this) {
    CastCheck.HERE -> if (isSo) Res.string.cast_check_here else Res.string.cast_check_not_here
    CastCheck.GONE -> if (isSo) Res.string.cast_check_gone else Res.string.cast_check_not_gone
    CastCheck.THIS_ACTOR -> if (isSo) Res.string.cast_check_this else Res.string.cast_check_not_this
    CastCheck.OTHER_ACTOR -> if (isSo) Res.string.cast_check_other else Res.string.cast_check_not_other
}
