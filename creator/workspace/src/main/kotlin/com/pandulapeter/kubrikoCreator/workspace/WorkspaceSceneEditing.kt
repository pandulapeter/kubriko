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
import com.pandulapeter.kubrikoCreator.actors.KotlinParent
import com.pandulapeter.kubrikoCreator.actors.SpriteFiles
import com.pandulapeter.kubrikoCreator.actors.store.BlockTypesController
import com.pandulapeter.kubrikoCreator.actors.store.awaitWrites
import com.pandulapeter.kubrikoCreator.commands.RunPermission
import com.pandulapeter.kubrikoCreator.gradle.IncrementalCompilationPolicy
import com.pandulapeter.kubrikoCreator.project.ProjectResource
import com.pandulapeter.kubrikoCreator.project.ResourceGroup
import com.pandulapeter.kubrikoCreator.sceneRuntime.ActorTypeLook
import com.pandulapeter.kubrikoCreator.sceneRuntime.SceneClassesBuild
import com.pandulapeter.kubrikoCreator.sceneRuntime.SceneSources
import com.pandulapeter.kubrikoCreator.scenes.SceneStore
import com.pandulapeter.kubrikoCreator.sprites.SpriteSheet
import kotlinx.coroutines.flow.StateFlow
import java.io.File

/**
 * The Scene editor's builds, run by the workspace's task runner after the type changes are written.
 *
 * @param permission What the classes built are read with, to be loaded.
 */
internal class WorkspaceSceneClasses(
    private val tasks: CreatorTaskRunner,
    private val permission: RunPermission,
    private val incrementalCompilation: IncrementalCompilationPolicy,
    override val classpathFile: File,
    private val blockTypes: BlockTypesController?,
) : SceneClassesBuild {
    override suspend fun <B : Any, T : Any> buildAndRead(build: suspend (runTask: suspend (String, Map<String, String>) -> Boolean) -> B?, read: suspend (B) -> T): T? =
        tasks.buildAndRun(permission, build = { hold -> build(hold::runTask) }) { _, built -> read(built) }

    override fun requestCleanBuild() = incrementalCompilation.requestCleanBuild()

    override suspend fun warmUpCompiler() = tasks.warmUpCompiler()

    override suspend fun awaitWrites() {
        blockTypes?.awaitWrites {
            // The build goes ahead without it, as the console said when it began.
        }
    }
}

/**
 * What the open Scene is made of, read from the workspace's Scene store, resource scan, block types, and [spriteSheets]
 * (how the sprites are cut into frames, by their names).
 */
internal class WorkspaceSceneSources(
    private val scenes: SceneStore,
    private val resources: StateFlow<Map<ResourceGroup, List<ProjectResource>>>,
    private val blockTypes: BlockTypesController?,
    private val spriteSheets: () -> Map<String, SpriteSheet>,
) : SceneSources {
    override fun readScene(scene: ProjectResource) = scenes.actors(SceneStore.nameOf(scene.file)).orEmpty()

    override fun readSceneProblem(scene: ProjectResource) = scenes.problemOf(SceneStore.nameOf(scene.file))

    override fun spriteFiles() = SpriteFiles.of(resources.value).filesByAccessor

    override fun actorTypeLooks() = ActorTypeLook.of(KotlinParent.withSpritesDrawn(blockTypes?.actorTypes?.value.orEmpty(), blockTypes?.kotlinParents?.value.orEmpty()), SpriteFiles.of(resources.value).files, spriteSheets())
}
