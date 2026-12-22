/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.actors.codegen

import com.pandulapeter.kubrikoCreator.actors.codegen.BlockCodeGenerator.ABSOLUTE_VALUE_IMPORT
import com.pandulapeter.kubrikoCreator.actors.codegen.BlockCodeGenerator.SCENE_OFFSET_IMPORT

/**
 * What [ActorClassEmitter] imports and names in the classes it writes.
 */
internal object ActorClassImports {
    const val COLLIDABLE_IMPORT = "com.pandulapeter.kubriko.collision.Collidable"
    const val SCENE_UNIT_IMPORT = "com.pandulapeter.kubriko.types.SceneUnit"
    const val KEY_IMPORT = "androidx.compose.ui.input.key.Key"

    const val SCENE_MEMBER = "${ScenesCodeGenerator.SCENES_NAME}.${SceneLoadingCode.MEMBER_INTERFACE}"
    const val CAMERA_FOLLOWER = "${ScenesCodeGenerator.SCENES_NAME}.${CameraCode.FOLLOWER_INTERFACE}"

    /**
     * Whether `onAdded` runs in the Scene editor, as a local starting with an underscore, which no Property's name can.
     */
    const val IS_IN_SCENE_EDITOR_LOCAL = "_isInSceneEditor"
    val TRAIT_IMPORTS = mapOf(
        "Batched" to "com.pandulapeter.kubriko.actor.traits.Batched",
        "Dynamic" to "com.pandulapeter.kubriko.actor.traits.Dynamic",
        "CollisionDetector" to "com.pandulapeter.kubriko.collision.CollisionDetector",
        "Collidable" to COLLIDABLE_IMPORT,
        "Editable" to "com.pandulapeter.kubriko.sceneEditor.Editable",
        "KeyboardInputAware" to "com.pandulapeter.kubriko.keyboardInput.KeyboardInputAware",
        "GamepadInputAware" to "com.pandulapeter.kubriko.gamepadInput.GamepadInputAware",
    )
    val BOUNCE_OFF_IMPORTS = listOf(
        ABSOLUTE_VALUE_IMPORT,
        SCENE_OFFSET_IMPORT,
        SCENE_UNIT_IMPORT,
        "com.pandulapeter.kubriko.actor.traits.Visible",
    )
    val STEERING_IMPORTS = listOf(
        SCENE_OFFSET_IMPORT,
        "com.pandulapeter.kubriko.helpers.extensions.sceneUnit",
    )
    val DIRECTION_IMPORTS = listOf(
        SCENE_OFFSET_IMPORT,
        "com.pandulapeter.kubriko.helpers.extensions.sceneUnit",
        "kotlin.math.cos",
        "kotlin.math.sin",
    )
}
