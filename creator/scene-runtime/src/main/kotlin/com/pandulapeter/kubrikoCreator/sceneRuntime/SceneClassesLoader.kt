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

import com.pandulapeter.kubrikoCreator.console.ConsoleEntry
import com.pandulapeter.kubrikoCreator.session.ProjectClasspath
import com.pandulapeter.kubrikoCreator.session.SessionInitScript
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Builds a project for the Scene editor and loads its classes next to Creator's, for [SceneEditingController], which
 * decides when, and what becomes of them.
 *
 * @param actorTypes Told of the classes as they are loaded and closed.
 * @param releaseScope Where the classes are closed once nobody holds them any more ([SceneClasses]).
 */
internal class SceneClassesLoader(
    private val runtime: SceneRuntimeSetup,
    private val classes: SceneClassesBuild,
    private val sources: SceneSources,
    private val actorTypes: LoadedActorTypes,
    private val releaseScope: CoroutineScope,
    private val ioDispatcher: CoroutineDispatcher,
    private val report: (ConsoleEntry) -> Unit,
) {
    private var lastReportedNewer: List<SharedLibraries.NewerLibrary> = emptyList()

    /**
     * Builds the project and loads its classes, or says why it couldn't.
     */
    suspend fun buildAndLoad(): LoadResult {
        classes.awaitWrites()
        val looks = sources.actorTypeLooks()
        val isBuilt = classes.runTask(
            SessionInitScript.CLASSPATH_TASK_NAME,
            mapOf("kubrikoCreatorMode" to "classpath", "kubrikoCreatorClasspathFile" to classes.classpathFile.absolutePath),
        )
        val classpath = if (isBuilt) withContext(ioDispatcher) { readClasspath(classes.classpathFile) } else null
        return when {
            !isBuilt -> LoadResult.Failed(SceneProblem.BUILD_FAILED)
            classpath == null -> LoadResult.Failed(SceneProblem.CLASSPATH_NOT_READ).also { report(ConsoleEntry.Status(SceneProblem.CLASSPATH_NOT_READ, isError = true)) }
            classpath.kubrikoVersion != runtime.creatorKubrikoVersion -> LoadResult.Unsupported(SceneProblem.UNSUPPORTED, listOf(runtime.creatorKubrikoVersion, classpath.kubrikoVersion))
            else -> when (val verdict = SharedLibraries.check(classpath.libraries, runtime.creatorLibraries)) {
                is SharedLibraries.Verdict.Refused -> LoadResult.Unsupported(
                    SceneProblem.UNSUPPORTED_LIBRARY,
                    verdict.library.let { listOf(it.module, it.projectVersion, it.creatorVersion) },
                )
                else -> {
                    reportNewer(verdict)
                    load(classpath, looks)
                }
            }
        }
    }

    private suspend fun load(classpath: ProjectClasspath, looks: Map<String, ActorTypeLook>) = try {
        val loaded = createDisposingIfCancelled(
            ioDispatcher,
            create = { runtime.entryPointLoader.load(classpath).also(actorTypes::update) },
            dispose = { loaded ->
                actorTypes.release(loaded)
                loaded.close()
            },
        )
        val sceneClasses = SceneClasses(releaseScope, ioDispatcher) {
            actorTypes.release(loaded)
            loaded.close()
        }
        LoadResult.Loaded(loaded.entryPoint, sceneClasses, looks)
    } catch (exception: EntryPointLoadingException) {
        if (exception.cause != null) classes.requestCleanBuild()
        report(ConsoleEntry.Status(exception.reason, isError = true))
        LoadResult.Failed(exception.reason)
    }

    /**
     * Says which shared libraries are newer in the project, once for each set of them, as every change builds again.
     */
    private fun reportNewer(verdict: SharedLibraries.Verdict) {
        val newer = (verdict as? SharedLibraries.Verdict.Newer)?.libraries.orEmpty()
        if (newer == lastReportedNewer) return
        lastReportedNewer = newer
        if (newer.isNotEmpty()) {
            val list = newer.joinToString(", ") { "${it.module} ${it.projectVersion} (Creator: ${it.creatorVersion})" }
            report(ConsoleEntry.Status(SceneStatus.NEWER_LIBRARIES, arguments = listOf(list)))
        }
    }

    /**
     * The classpath the build wrote into [file], or null if it can't be read or isn't one.
     */
    private fun readClasspath(file: File) = try {
        ProjectClasspath.parse(file.readText())
    } catch (_: Exception) {
        null
    } finally {
        file.delete()
    }
}
