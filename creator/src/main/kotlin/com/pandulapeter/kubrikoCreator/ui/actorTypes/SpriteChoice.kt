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
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.ui.LocalNewActorSprites
import com.pandulapeter.kubrikoCreator.ui.NewSpriteDialog
import com.pandulapeter.kubrikoCreator.ui.components.SearchableChoiceButton
import com.pandulapeter.kubrikoCreator.ui.components.WithTooltip
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.actor_type_sprite
import kubriko.creator.generated.resources.actor_type_sprite_add
import kubriko.creator.generated.resources.actor_type_sprite_draw
import kubriko.creator.generated.resources.actor_type_sprite_hint
import kubriko.creator.generated.resources.actor_type_sprite_none
import kubriko.creator.generated.resources.actor_type_sprites_empty
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * A choice of the image an Actor type is drawn as, or none, for its shape, with a hint where images go while the
 * project has none.
 *
 * @param sprite The chosen image's path from `composeResources`, or null for none.
 * @param actorType The Actor type drawn as it, which can get its first sprite here ([LocalNewActorSprites]).
 * @param onSpriteChange Called with the chosen path, or an empty text for none.
 */
@Composable
internal fun SpriteChoice(
    sprite: String?,
    sprites: List<String>,
    actorType: String,
    onSpriteChange: (String) -> Unit,
) = Column(
    verticalArrangement = Arrangement.spacedBy(4.dp),
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        WithTooltip(label = stringResource(Res.string.actor_type_sprite_hint)) {
            Text(
                text = stringResource(Res.string.actor_type_sprite),
                style = MaterialTheme.typography.labelMedium,
            )
        }
        SearchableChoiceButton(
            label = sprite?.let(::spriteLabel) ?: stringResource(Res.string.actor_type_sprite_none),
            options = listOf("") + sprites,
            optionText = { it.ifEmpty { null }?.let(::spriteLabel) ?: stringResource(Res.string.actor_type_sprite_none) },
            onSelected = onSpriteChange,
        )
    }
    if (sprites.isEmpty()) FirstSprite(actorType)
}

/**
 * What a project without sprites shows: how [actorType] gets the first one.
 */
@Composable
private fun FirstSprite(actorType: String) {
    Text(
        text = stringResource(Res.string.actor_type_sprites_empty),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    val newSprites = LocalNewActorSprites.current ?: return
    var isDrawing by remember { mutableStateOf(false) }
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        FirstSpriteButton(Res.string.actor_type_sprite_draw) { isDrawing = true }
        FirstSpriteButton(Res.string.actor_type_sprite_add) { newSprites.onAdd(actorType) }
    }
    if (isDrawing) {
        NewSpriteDialog(
            onCreate = { name, width, height -> newSprites.onDraw(actorType, name, width, height) },
            onDismiss = { isDrawing = false },
        )
    }
}

@Composable
private fun FirstSpriteButton(label: StringResource, onClick: () -> Unit) = TextButton(
    modifier = Modifier.heightIn(min = 28.dp),
    onClick = onClick,
    shape = MaterialTheme.shapes.small,
    contentPadding = PaddingValues(horizontal = 4.dp),
) { Text(stringResource(label)) }

internal fun spriteLabel(path: String) = path.removePrefix("drawable/")
