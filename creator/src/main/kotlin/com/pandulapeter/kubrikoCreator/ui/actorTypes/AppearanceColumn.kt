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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.actors.ActorAppearance
import com.pandulapeter.kubrikoCreator.actors.ActorShape
import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.KotlinParent
import com.pandulapeter.kubrikoCreator.commands.actorTypes.AppearancePart
import com.pandulapeter.kubrikoCreator.commands.actorTypes.SetAppearance
import com.pandulapeter.kubrikoCreator.sprites.SpriteSheet
import com.pandulapeter.kubrikoCreator.ui.components.Accent
import com.pandulapeter.kubrikoCreator.ui.components.ColorField
import com.pandulapeter.kubrikoCreator.ui.components.LabeledSwitch
import com.pandulapeter.kubrikoCreator.ui.components.NumberField
import com.pandulapeter.kubrikoCreator.ui.components.PanelHeader
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.action_use_inherited_color
import kubriko.creator.generated.resources.action_use_inherited_shape
import kubriko.creator.generated.resources.action_use_inherited_size
import kubriko.creator.generated.resources.action_use_inherited_sprite
import kubriko.creator.generated.resources.actor_type_appearance
import kubriko.creator.generated.resources.actor_type_appearance_inherited
import kubriko.creator.generated.resources.actor_type_collision_shape
import kubriko.creator.generated.resources.actor_type_drawn_by_parent
import kubriko.creator.generated.resources.actor_type_height
import kubriko.creator.generated.resources.actor_type_shape_circle
import kubriko.creator.generated.resources.actor_type_shape_rectangle
import kubriko.creator.generated.resources.actor_type_tints_sprite
import kubriko.creator.generated.resources.actor_type_width
import kubriko.creator.generated.resources.ic_palette
import org.jetbrains.compose.resources.stringResource

/**
 * How an Actor type looks: its sprite (with how it is cut into frames, and whether it is tinted with the color), or
 * its shape and color, and the size it is placed with. With a sprite, the shape is only its collision mask's. Each part is
 * its parent's until it has its own, which it can go back from.
 *
 * @param inherited How it looks where it sets nothing.
 * @param sprites The images it can be drawn as.
 * @param kotlinParent The hand-written class it extends, which may draw it and have its collision mask.
 * @param onSheetChange Cuts the sprite at the given path into frames, or shows it whole for null.
 */
@Composable
internal fun AppearanceColumn(
    definition: ActorTypeDefinition,
    inherited: ActorAppearance,
    sprites: SpriteChoices,
    onChange: (SetAppearance.Input) -> Unit,
    onSheetChange: (path: String, SpriteSheet?) -> Unit,
    modifier: Modifier = Modifier,
    kotlinParent: KotlinParent? = null,
) = Column(
    modifier = modifier,
) {
    val isDrawnByParent = kotlinParent?.isDrawn == true
    val appearance = inherited.with(definition).let { if (isDrawnByParent) it.copy(sprite = null) else it }
    fun inherit(part: AppearancePart, isOwn: Boolean): (() -> Unit)? = if (isOwn) ({ onChange(SetAppearance.Input(definition.name, inherited = listOf(part))) }) else null
    PanelHeader(
        icon = Res.drawable.ic_palette,
        accent = Accent.CAST,
        title = stringResource(Res.string.actor_type_appearance),
    )
    Column(
        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        definition.parentType?.let { parent ->
            Text(
                text = stringResource(Res.string.actor_type_appearance_inherited, parent),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (isDrawnByParent) {
            Text(
                text = stringResource(Res.string.actor_type_drawn_by_parent, kotlinParent.qualifiedName.substringAfterLast('.')),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            InheritedPartRow(
                parent = definition.parentType,
                useInherited = Res.string.action_use_inherited_sprite,
                onInherited = inherit(AppearancePart.SPRITE, definition.sprite != null || definition.tintsSprite != null),
            ) {
                SpriteChoice(
                    sprite = appearance.sprite,
                    sprites = sprites.paths,
                    onSpriteChange = { onChange(SetAppearance.Input(definition.name, sprite = it)) },
                )
            }
        }
        appearance.sprite?.let { sprite ->
            SpriteFramesRow(
                path = sprite,
                sprites = sprites,
                tint = if (appearance.tintsSprite) Color(appearance.color) else null,
                onSheetChange = { sheet, imageSize ->
                    onSheetChange(sprite, sheet)
                    imageSize?.let { sizeForSheet(appearance.width, appearance.height, it, sprites.sheetOf(sprite), sheet) }?.let { (width, height) ->
                        onChange(SetAppearance.Input(definition.name, width = width, height = height))
                    }
                },
            )
            LabeledSwitch(
                label = stringResource(Res.string.actor_type_tints_sprite),
                checked = appearance.tintsSprite,
                onCheckedChange = { onChange(SetAppearance.Input(definition.name, tintsSprite = it)) },
            )
        }
        if (appearance.sprite == null || appearance.tintsSprite) {
            InheritedPartRow(
                parent = definition.parentType,
                useInherited = Res.string.action_use_inherited_color,
                onInherited = inherit(AppearancePart.COLOR, definition.color != null),
            ) {
                ColorField(
                    color = appearance.color,
                    onColorChange = { onChange(SetAppearance.Input(definition.name, color = it)) },
                )
            }
        }
        if (kotlinParent?.hasCollisionMask != true || (!isDrawnByParent && appearance.sprite == null)) {
            if (appearance.sprite != null || isDrawnByParent) {
                Text(
                    text = stringResource(Res.string.actor_type_collision_shape),
                    style = MaterialTheme.typography.labelMedium,
                )
            }
            InheritedPartRow(
                parent = definition.parentType,
                useInherited = Res.string.action_use_inherited_shape,
                onInherited = inherit(AppearancePart.SHAPE, definition.shape != null),
            ) {
                ShapeChoice(
                    shape = appearance.shape,
                    onShapeChange = { onChange(SetAppearance.Input(definition.name, shape = it)) },
                )
            }
        }
        InheritedPartRow(
            parent = definition.parentType,
            useInherited = Res.string.action_use_inherited_size,
            onInherited = inherit(AppearancePart.SIZE, definition.width != null || definition.height != null),
        ) {
            SizeFields(
                appearance = appearance,
                onWidthChange = { onChange(SetAppearance.Input(definition.name, width = it)) },
                onHeightChange = { onChange(SetAppearance.Input(definition.name, height = it)) },
            )
        }
    }
}

@Composable
private fun ShapeChoice(
    shape: ActorShape,
    onShapeChange: (ActorShape) -> Unit,
) = Row(
    horizontalArrangement = Arrangement.spacedBy(8.dp),
) {
    ActorShape.entries.forEach { option ->
        FilterChip(
            selected = option == shape,
            onClick = { onShapeChange(option) },
            label = { Text(stringResource(option.title)) },
        )
    }
}

@Composable
private fun SizeFields(
    appearance: ActorAppearance,
    onWidthChange: (Float) -> Unit,
    onHeightChange: (Float) -> Unit,
) = Column(
    verticalArrangement = Arrangement.spacedBy(10.dp),
) {
    NumberField(
        modifier = Modifier.fillMaxWidth(),
        label = Res.string.actor_type_width,
        value = appearance.width,
        onValueChange = onWidthChange,
        isValid = { it > 0f },
    )
    NumberField(
        modifier = Modifier.fillMaxWidth(),
        label = Res.string.actor_type_height,
        value = appearance.height,
        onValueChange = onHeightChange,
        isValid = { it > 0f },
    )
}

private val ActorShape.title
    get() = when (this) {
        ActorShape.CIRCLE -> Res.string.actor_type_shape_circle
        ActorShape.RECTANGLE -> Res.string.actor_type_shape_rectangle
    }
