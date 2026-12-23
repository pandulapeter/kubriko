/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.sceneRuntime

import com.pandulapeter.kubriko.creator.CreatorEntryPoint

internal sealed interface LoadResult {
    /**
     * @param classes The project's classes [entryPoint] is one of, held for whoever asked for the result.
     * @param newerLibraries The libraries the project's classes were compiled against newer than Creator's, for the user
     *   ([SharedLibraries.NewerLibrary.description]).
     * @param looks The looks of the Actor types when the build started, which the classes draw.
     */
    data class Loaded(
        val entryPoint: CreatorEntryPoint,
        val classes: SceneClasses,
        val newerLibraries: List<String>,
        val looks: Map<String, ActorTypeLook>,
    ) : LoadResult

    data class Failed(val reason: SceneProblem, val arguments: List<String> = emptyList()) : LoadResult

    /**
     * The classes were built but not loaded, since an agent changed something the user hasn't allowed to run
     * ([SceneClassesBuild.buildAndRead]).
     */
    data object NotAllowed : LoadResult

    data class Unsupported(val reason: SceneProblem, val arguments: List<String>) : LoadResult
}
