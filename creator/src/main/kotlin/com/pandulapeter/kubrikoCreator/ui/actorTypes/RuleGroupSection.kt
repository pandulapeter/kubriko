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

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.RuleGroupNaming
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.ui.components.FieldErrorText
import com.pandulapeter.kubrikoCreator.ui.toFieldError
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.rule_group_help
import kubriko.creator.generated.resources.rule_group_name
import org.jetbrains.compose.resources.stringResource

/**
 * The group of rules of a Decide the state Event, above its Blocks, set once it is typed: none while the field is empty.
 */
@Composable
internal fun RuleGroupSection(
    event: EventDefinition,
    onGroupChange: (String?) -> Rejection?,
    modifier: Modifier = Modifier,
) = Column(
    modifier = modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, bottom = 8.dp),
    verticalArrangement = Arrangement.spacedBy(6.dp),
) {
    val group = event.group.orEmpty()
    var rejection by remember(group) { mutableStateOf<Rejection?>(null) }
    CommittedNameField(
        modifier = Modifier.fillMaxWidth(),
        name = group,
        label = Res.string.rule_group_name,
        isValid = ::isRuleGroupTyped,
        onRename = { onGroupChange(it.ifEmpty { null }) },
        rejection = rejection,
        onRejectionChange = { rejection = it },
    )
    rejection?.let { FieldErrorText(it.toFieldError()) }
    Text(
        text = stringResource(Res.string.rule_group_help),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/**
 * Whether [text] typed as a group of rules is one: empty, for none, or a name a group can have.
 */
internal fun isRuleGroupTyped(text: String): Boolean = text.isEmpty() || RuleGroupNaming.isValid(text)
