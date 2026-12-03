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

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.pandulapeter.kubrikoCreator.ui.components.IconActionButton
import com.pandulapeter.kubrikoCreator.ui.components.hoverReveal
import com.pandulapeter.kubrikoCreator.ui.components.rememberHoverRevealState
import com.pandulapeter.kubrikoCreator.ui.components.revealedWhen
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.ic_undo
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * [content], which changes a part of how an Actor type looks, with a way back to its [parent]'s.
 *
 * @param useInherited Names the way back, given the parent's name.
 * @param onInherited Goes back to the parent's, or null while the type has nothing of its own to go back from.
 */
@Composable
internal fun InheritedPartRow(
    parent: String?,
    useInherited: StringResource,
    onInherited: (() -> Unit)?,
    content: @Composable () -> Unit,
) {
    val hover = rememberHoverRevealState()
    Row(
        modifier = Modifier.fillMaxWidth().hoverReveal(hover),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(modifier = Modifier.weight(1f)) { content() }
        if (parent != null && onInherited != null) {
            IconActionButton(
                modifier = Modifier.revealedWhen(hover.isActive),
                icon = Res.drawable.ic_undo,
                label = stringResource(useInherited, parent),
                onClick = onInherited,
            )
        }
    }
}
