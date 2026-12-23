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
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.util.ServiceConfigurationError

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
    /**
     * Held from the start of a build until the classpath file it wrote is read and deleted, since every build writes the
     * same one, and a cancelled load may still be reading it when the next build is asked for.
     */
    private val classpathFileLock = Mutex()
    private var lastReportedNewer: List<String> = emptyList()

    /**
     * Builds the project and loads its classes, or says why it couldn't, whatever went wrong: a Scene waiting for a result
     * that never comes couldn't be tried again.
     */
    suspend fun buildAndLoad(): LoadResult = try {
        tryBuildingAndLoading()
    } catch (exception: CancellationException) {
        throw exception
    } catch (throwable: Throwable) {
        val arguments = listOf(throwable.toString())
        report(ConsoleEntry.Status(SceneProblem.NOT_PREPARED, isError = true, arguments = arguments))
        LoadResult.Failed(SceneProblem.NOT_PREPARED, arguments)
    }

    private suspend fun tryBuildingAndLoading(): LoadResult = when (val built = build()) {
        Built.Failed -> LoadResult.Failed(SceneProblem.BUILD_FAILED)
        is Built.Unread -> {
            report(ConsoleEntry.Status(built.reason, isError = true, arguments = built.arguments))
            LoadResult.Failed(built.reason, built.arguments)
        }
        is Built.Read -> load(built.classpath, built.looks)
    }

    /**
     * What a build left: nothing, a classpath that can't be read, or one built from the Actor types' looks at the time.
     */
    private sealed interface Built {
        data object Failed : Built

        class Unread(val reason: SceneProblem, val arguments: List<String>) : Built

        class Read(val classpath: ProjectClasspath, val looks: Map<String, ActorTypeLook>) : Built
    }

    /**
     * Builds the project and reads the classpath the build wrote, before another one can write it again.
     */
    private suspend fun build(): Built = classpathFileLock.withLock {
        classes.awaitWrites()
        val looks = sources.actorTypeLooks()
        val isBuilt = classes.runTask(
            SessionInitScript.CLASSPATH_TASK_NAME,
            mapOf("kubrikoCreatorMode" to "classpath", "kubrikoCreatorClasspathFile" to classes.classpathFile.absolutePath),
        )
        if (isBuilt) withContext(ioDispatcher) { readClasspath(classes.classpathFile, looks) } else Built.Failed
    }

    /**
     * Loads the classes of [classpath] if they can share Creator's, which is said in the console when it isn't certain.
     */
    private suspend fun load(classpath: ProjectClasspath, looks: Map<String, ActorTypeLook>): LoadResult = when {
        classpath.kubrikoVersion != runtime.creatorKubrikoVersion -> LoadResult.Unsupported(SceneProblem.UNSUPPORTED, listOf(runtime.creatorKubrikoVersion, classpath.kubrikoVersion))
        else -> when (val verdict = SharedLibraries.check(classpath.libraries, runtime.creatorLibraries)) {
            is SharedLibraries.Verdict.Refused -> LoadResult.Unsupported(
                SceneProblem.UNSUPPORTED_LIBRARY,
                verdict.library.let { listOf(it.module, it.projectVersion, it.creatorVersion) },
            )
            else -> {
                val newerLibraries = (verdict as? SharedLibraries.Verdict.Newer)?.libraries.orEmpty().map { it.description }
                reportNewer(newerLibraries)
                loadEntryPoint(classpath, looks, newerLibraries)
            }
        }
    }

    private suspend fun loadEntryPoint(classpath: ProjectClasspath, looks: Map<String, ActorTypeLook>, newerLibraries: List<String>) = try {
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
        LoadResult.Loaded(loaded.entryPoint, sceneClasses, newerLibraries, looks)
    } catch (exception: EntryPointLoadingException) {
        if (exception.cause != null) classes.requestCleanBuild()
        val (problem, arguments) = problemOf(exception, newerLibraries)
        report(ConsoleEntry.Status(problem, isError = true, arguments = arguments))
        LoadResult.Failed(problem, arguments)
    }

    /**
     * What [exception] is told as, with what threw it and, if a class didn't link, the [newerLibraries] it may be missing.
     */
    private fun problemOf(exception: EntryPointLoadingException, newerLibraries: List<String>): Pair<SceneProblem, List<String>> {
        // A ServiceConfigurationError says only that the entry point couldn't be created, and its cause why.
        val cause = exception.cause?.let { if (it is ServiceConfigurationError) it.cause ?: it else it } ?: return exception.reason to exception.arguments
        return if (newerLibraries.isNotEmpty() && cause.isLinkFailure()) {
            SceneProblem.ENTRY_POINT_NOT_LOADED_NEWER_LIBRARY to listOf(cause.toString(), newerLibraries.joinToString())
        } else {
            exception.reason to listOf(cause.toString())
        }
    }

    /**
     * Says which shared libraries are newer in the project, once for each set of them, as every change builds again.
     */
    private fun reportNewer(newerLibraries: List<String>) {
        if (newerLibraries == lastReportedNewer) return
        lastReportedNewer = newerLibraries
        if (newerLibraries.isNotEmpty()) report(ConsoleEntry.Status(SceneStatus.NEWER_LIBRARIES, arguments = listOf(newerLibraries.joinToString())))
    }

    /**
     * The classpath the build wrote into [file], which is deleted, as a build that writes none must not pass for the one
     * before it.
     */
    private fun readClasspath(file: File, looks: Map<String, ActorTypeLook>): Built = try {
        if (file.isFile) {
            ProjectClasspath.parse(file.readText())?.let { Built.Read(it, looks) } ?: Built.Unread(SceneProblem.CLASSPATH_INVALID, listOf(file.path))
        } else {
            Built.Unread(SceneProblem.CLASSPATH_MISSING, listOf(file.path))
        }
    } catch (exception: Exception) {
        Built.Unread(SceneProblem.CLASSPATH_NOT_READ, listOf(file.path, exception.toString()))
    } finally {
        file.delete()
    }
}
