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
import com.pandulapeter.kubrikoCreator.actors.codegen.KotlinBodies
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.ui.components.FieldErrorText
import com.pandulapeter.kubrikoCreator.ui.components.LabeledSwitch
import com.pandulapeter.kubrikoCreator.ui.toFieldError
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.custom_block_kotlin_body
import kubriko.creator.generated.resources.custom_block_kotlin_body_file
import org.jetbrains.compose.resources.stringResource

/**
 * Whether the custom Block [event] of the type [typeName] is written in Kotlin rather than Blocks, and where its Kotlin
 * is when it is, refused (and saying why) where it can't be.
 */
@Composable
internal fun KotlinBodyChoice(
    event: EventDefinition,
    typeName: String,
    actions: BlockTypeEditorActions,
) = Column(
    verticalArrangement = Arrangement.spacedBy(4.dp),
) {
    val name = event.name ?: return@Column
    var rejection by remember(name, event.kotlinBody) { mutableStateOf<Rejection?>(null) }
    LabeledSwitch(
        modifier = Modifier.fillMaxWidth(),
        label = stringResource(Res.string.custom_block_kotlin_body),
        checked = event.kotlinBody,
        onCheckedChange = { rejection = actions.setCustomBlockKotlinBody(name, it) },
    )
    rejection?.let { FieldErrorText(it.toFieldError()) }
    if (event.kotlinBody) {
        Text(
            text = stringResource(Res.string.custom_block_kotlin_body_file, KotlinBodies.PACKAGE + "/" + typeName + name.replaceFirstChar { it.uppercaseChar() } + ".kt"),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
