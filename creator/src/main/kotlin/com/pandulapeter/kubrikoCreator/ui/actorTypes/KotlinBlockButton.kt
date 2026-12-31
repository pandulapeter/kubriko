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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.codegen.KotlinBlockNames
import com.pandulapeter.kubrikoCreator.ui.code.KotlinCodeDialog
import com.pandulapeter.kubrikoCreator.ui.components.IconActionButton
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.action_edit_kotlin_block
import kubriko.creator.generated.resources.ic_open_in_full
import kubriko.creator.generated.resources.kotlin_block_hint
import kubriko.creator.generated.resources.kotlin_block_title
import org.jetbrains.compose.resources.stringResource

/**
 * Opens the code of [block] in the code editor, with what it can name in [scope]. What can't be saved goes to [onCodeLeft].
 */
@Composable
internal fun KotlinBlockButton(
    block: BlockDefinition.Kotlin,
    scope: BlockScope,
    onBlockChange: (BlockDefinition) -> Unit,
    onCodeLeft: (String) -> Unit,
) {
    var isEditing by remember { mutableStateOf(false) }
    IconActionButton(
        icon = Res.drawable.ic_open_in_full,
        label = Res.string.action_edit_kotlin_block,
        onClick = { isEditing = true },
    )
    if (isEditing) {
        KotlinCodeDialog(
            title = stringResource(Res.string.kotlin_block_title, scope.typeName),
            hint = stringResource(Res.string.kotlin_block_hint),
            code = block.code,
            onCodeChange = { onBlockChange(block.copy(code = it)) },
            onDismiss = { isEditing = false },
            names = remember(scope) { KotlinBlockNames.of(scope) },
            onCodeLeft = onCodeLeft,
        )
    }
}
