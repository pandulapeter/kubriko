/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.workspace

/**
 * What of the Scene view follows a change ([ProjectChanges]).
 *
 * @param onScenesChanged Told which Scenes changed.
 * @param onSceneRenamed Told that a Scene moved to another name.
 * @param onScenesChangedOnDisk Told that Scenes changed outside Kubriko Creator.
 * @param markOutdated Told that the code the Scene view was loaded from changed.
 */
internal class SceneViewFollowers(
    val onScenesChanged: (names: Collection<String>) -> Unit,
    val onSceneRenamed: (oldName: String, newName: String) -> Unit,
    val onScenesChangedOnDisk: () -> Unit,
    val markOutdated: () -> Unit,
)
