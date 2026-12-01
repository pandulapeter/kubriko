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
import com.pandulapeter.kubrikoCreator.actors.KeyChoice
import com.pandulapeter.kubrikoCreator.actors.KeyValue
import com.pandulapeter.kubrikoCreator.actors.SceneValue
import com.pandulapeter.kubrikoCreator.actors.propertyReference
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.ic_keyboard
import kubriko.creator.generated.resources.ic_scene
import kubriko.creator.generated.resources.key_value_fixed
import kubriko.creator.generated.resources.key_value_kind
import kubriko.creator.generated.resources.key_value_property
import kubriko.creator.generated.resources.scene_value_fixed
import kubriko.creator.generated.resources.scene_value_kind
import kubriko.creator.generated.resources.scene_value_property

/**
 * A Scene a Block goes to: one chosen by its name, or what a Scene parameter of the custom Block names.
 */
@Composable
internal fun SceneValueField(
    value: SceneValue,
    scope: BlockScope,
    onValueChange: (SceneValue) -> Unit,
) = FixedOrPropertyField(
    property = value.propertyReference,
    scope = scope,
    fixedIcon = Res.drawable.ic_scene,
    kindLabel = Res.string.scene_value_kind,
    fixedLabel = Res.string.scene_value_fixed,
    propertyLabel = Res.string.scene_value_property,
    onKindChange = { toProperty -> onValueChange(if (toProperty) SceneValue.Property() else SceneValue.Fixed("")) },
    onPropertyChange = { onValueChange(SceneValue.Property(property = it.name, manager = it.manager)) },
) {
    SceneChoice((value as SceneValue.Fixed).name, scope.sceneNames) { onValueChange(SceneValue.Fixed(it)) }
}

/**
 * A key a condition checks: one chosen by its name, or what a key parameter of the custom Block names.
 */
@Composable
internal fun KeyValueField(
    value: KeyValue,
    scope: BlockScope,
    onValueChange: (KeyValue) -> Unit,
) = FixedOrPropertyField(
    property = value.propertyReference,
    scope = scope,
    fixedIcon = Res.drawable.ic_keyboard,
    kindLabel = Res.string.key_value_kind,
    fixedLabel = Res.string.key_value_fixed,
    propertyLabel = Res.string.key_value_property,
    onKindChange = { toProperty -> onValueChange(if (toProperty) KeyValue.Property() else KeyValue.Fixed(KeyChoice.SPACE)) },
    onPropertyChange = { onValueChange(KeyValue.Property(property = it.name, manager = it.manager)) },
) {
    KeyChoiceButton(key = (value as KeyValue.Fixed).key, onSelected = { onValueChange(KeyValue.Fixed(it)) })
}
