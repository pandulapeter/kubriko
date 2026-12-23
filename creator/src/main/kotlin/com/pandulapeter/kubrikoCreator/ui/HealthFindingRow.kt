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

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.focused
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.context.HealthFinding
import com.pandulapeter.kubrikoCreator.ui.components.ContextAction
import com.pandulapeter.kubrikoCreator.ui.components.LocalIsAiEnabled
import com.pandulapeter.kubrikoCreator.ui.components.MenuStyle
import com.pandulapeter.kubrikoCreator.ui.components.RightClickMenuState
import com.pandulapeter.kubrikoCreator.ui.components.RowActionsButton
import com.pandulapeter.kubrikoCreator.ui.components.copyToClipboard
import com.pandulapeter.kubrikoCreator.ui.components.hoverReveal
import com.pandulapeter.kubrikoCreator.ui.components.rememberHoverRevealState
import com.pandulapeter.kubrikoCreator.ui.components.rememberRightClickMenuState
import com.pandulapeter.kubrikoCreator.ui.components.revealedWhen
import com.pandulapeter.kubrikoCreator.ui.components.rightClickMenu
import com.pandulapeter.kubrikoCreator.ui.gameMap.ownerText
import com.pandulapeter.kubrikoCreator.ui.gameMap.placeText
import com.pandulapeter.kubrikoCreator.ui.gameMap.text
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.action_copy
import kubriko.creator.generated.resources.action_more_options
import kubriko.creator.generated.resources.assistant_prompt_health
import kubriko.creator.generated.resources.health_ask_assistant
import kubriko.creator.generated.resources.health_copied
import kubriko.creator.generated.resources.health_copied_with_place
import kubriko.creator.generated.resources.ic_ai
import kubriko.creator.generated.resources.ic_copy
import org.jetbrains.compose.resources.stringResource

/**
 * One finding under the name of what it is about: its sentence, and the Event or Block it is at. Clicked, it goes there,
 * unless there is nowhere to go ([onOpen] is null); its menu asks the assistant about it, or copies it.
 *
 * @param isAtKeys Whether the arrow keys reached it, in a list that has the focus instead of its rows, or null where each
 *   row takes the focus itself.
 * @param menu Where its menu is open, for a list whose keys open it.
 * @param onAsked Called once the assistant is asked, for what covers the conversation to go.
 */
@Composable
internal fun HealthFindingRow(
    finding: HealthFinding,
    onOpen: (() -> Unit)?,
    modifier: Modifier = Modifier,
    isAtKeys: Boolean? = null,
    menu: RightClickMenuState = rememberRightClickMenuState(),
    onAsked: () -> Unit = {},
) {
    val sentence = finding.text()
    val place = finding.placeText()
    val hover = rememberHoverRevealState()
    val isReached = isAtKeys == true
    val focusing = if (isAtKeys == null) Modifier else Modifier.focusProperties { canFocus = false }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {
                if (isAtKeys != null) selected = isAtKeys
                if (isReached) focused = true
            }
            .background(if (isReached) MenuStyle.highlight else Color.Transparent)
            .then(focusing)
            .then(if (onOpen == null) Modifier else Modifier.clickable(onClick = onOpen))
            .rightClickMenu(menu)
            .hoverReveal(hover)
            .heightIn(min = 32.dp)
            .padding(start = 12.dp, end = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        HealthSeverityIcon(finding.isProblem, isRead = true)
        Column(
            modifier = Modifier.weight(1f).padding(vertical = 4.dp),
        ) {
            CuttableText(
                text = sentence,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 3,
            )
            if (place != null) {
                CuttableText(
                    text = place,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        RowActionsButton(
            modifier = focusing.revealedWhen(hover.isActive || menu.isOpen || isReached),
            menu = menu,
            actions = findingActions(finding.ownerText(), sentence, place, onAsked),
            label = Res.string.action_more_options,
        )
    }
}

@Composable
private fun findingActions(owner: String, sentence: String, place: String?, onAsked: () -> Unit): List<ContextAction> {
    val writer = LocalDescriptionWriter.current?.takeIf { LocalIsAiEnabled.current }
    val prompt = stringResource(Res.string.assistant_prompt_health, owner, sentence)
    val copied = if (place == null) stringResource(Res.string.health_copied, owner, sentence) else stringResource(Res.string.health_copied_with_place, owner, sentence, place)
    return listOfNotNull(
        writer?.let {
            ContextAction(
                label = stringResource(Res.string.health_ask_assistant),
                icon = Res.drawable.ic_ai,
                isEnabled = !it.isBusy,
            ) {
                it.write(prompt)
                onAsked()
            }
        },
        ContextAction(stringResource(Res.string.action_copy), Res.drawable.ic_copy) { copyToClipboard(copied) },
    )
}
