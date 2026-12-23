/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.ui.theme.fieldBorder
import com.pandulapeter.kubrikoCreator.uiComponents.generated.resources.Res
import com.pandulapeter.kubrikoCreator.uiComponents.generated.resources.ic_chevron
import com.pandulapeter.kubrikoCreator.uiComponents.generated.resources.value_kind_hint
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * The button in front of a value that says where the value comes from, a fixed one, a Property, or another of [options],
 * [selected] being the one it does, and opens a menu of them.
 *
 * @param label What the button chooses, for screen readers.
 * @param isInField Whether it is the leading part of a field ([CompactTextField]), whose outline goes around it, rather than
 *   standing before the value with an outline of its own.
 */
@Composable
public fun <T> ValueKindButton(
    selected: T,
    label: StringResource,
    options: List<T>,
    optionText: @Composable (T) -> String,
    optionIcon: (T) -> DrawableResource,
    onSelected: (T) -> Unit,
    isInField: Boolean = false,
): Unit = Box {
    val menu = rememberRightClickMenuState()
    val anchor = rememberMenuAnchor(menu)
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()
    val outline = MaterialTheme.colorScheme.fieldBorder(isHovered = isHovered && !isInField)
    WithTooltip(
        label = stringResource(Res.string.value_kind_hint, optionText(selected)),
        modifier = anchor.modifier,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier
                    .height(FIELD_HEIGHT)
                    .then(if (isInField) Modifier else Modifier.clip(MaterialTheme.shapes.small).border(1.dp, outline, MaterialTheme.shapes.small))
                    .background(if (isHovered || menu.isOpen) MaterialTheme.colorScheme.surfaceContainerHighest else Color.Transparent)
                    .hoverable(interactionSource)
                    .clickable(role = Role.DropdownList, onClick = anchor::open)
                    .padding(start = 7.dp, end = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    modifier = Modifier.size(16.dp),
                    painter = painterResource(optionIcon(selected)),
                    contentDescription = stringResource(label),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Icon(
                    modifier = Modifier.size(10.dp),
                    painter = painterResource(Res.drawable.ic_chevron),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (isInField) VerticalDivider(modifier = Modifier.height(FIELD_HEIGHT), color = outline)
        }
    }
    RightClickMenu(
        state = menu,
        actions = options.map { option -> ContextAction(label = optionText(option), icon = optionIcon(option)) { if (option != selected) onSelected(option) } },
    )
}
