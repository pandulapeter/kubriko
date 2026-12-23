/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.texts

import com.pandulapeter.kubrikoCreator.sceneRuntime.SceneProblem
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.error_entry_point_missing
import kubriko.creator.generated.resources.error_entry_point_multiple
import kubriko.creator.generated.resources.error_entry_point_not_loaded
import kubriko.creator.generated.resources.error_entry_point_not_loaded_newer_library
import kubriko.creator.generated.resources.error_scene_view_failed
import kubriko.creator.generated.resources.error_scene_view_failed_newer_library
import kubriko.creator.generated.resources.scene_build_failed
import kubriko.creator.generated.resources.scene_classpath_invalid
import kubriko.creator.generated.resources.scene_classpath_missing
import kubriko.creator.generated.resources.scene_classpath_not_read
import kubriko.creator.generated.resources.scene_not_prepared
import kubriko.creator.generated.resources.scene_unsupported
import kubriko.creator.generated.resources.scene_unsupported_library
import kubriko.creator.generated.resources.scene_waiting_for_approval_notice
import org.jetbrains.compose.resources.StringResource

/**
 * The string the user is shown for this [SceneProblem].
 */
internal fun SceneProblem.toResource(): StringResource = when (this) {
    SceneProblem.ENTRY_POINT_MISSING -> Res.string.error_entry_point_missing
    SceneProblem.ENTRY_POINT_MULTIPLE -> Res.string.error_entry_point_multiple
    SceneProblem.ENTRY_POINT_NOT_LOADED -> Res.string.error_entry_point_not_loaded
    SceneProblem.ENTRY_POINT_NOT_LOADED_NEWER_LIBRARY -> Res.string.error_entry_point_not_loaded_newer_library
    SceneProblem.VIEW_FAILED -> Res.string.error_scene_view_failed
    SceneProblem.VIEW_FAILED_NEWER_LIBRARY -> Res.string.error_scene_view_failed_newer_library
    SceneProblem.BUILD_FAILED -> Res.string.scene_build_failed
    SceneProblem.CLASSPATH_MISSING -> Res.string.scene_classpath_missing
    SceneProblem.CLASSPATH_INVALID -> Res.string.scene_classpath_invalid
    SceneProblem.CLASSPATH_NOT_READ -> Res.string.scene_classpath_not_read
    SceneProblem.NOT_PREPARED -> Res.string.scene_not_prepared
    SceneProblem.UNSUPPORTED -> Res.string.scene_unsupported
    SceneProblem.UNSUPPORTED_LIBRARY -> Res.string.scene_unsupported_library
    SceneProblem.WAITING_FOR_APPROVAL -> Res.string.scene_waiting_for_approval_notice
}
