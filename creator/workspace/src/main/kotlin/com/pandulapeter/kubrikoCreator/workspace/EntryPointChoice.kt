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

import com.pandulapeter.kubrikoCreator.gradle.EntryPoint
import com.pandulapeter.kubrikoCreator.gradle.ProjectInspectionException
import com.pandulapeter.kubrikoCreator.project.LocalProjectStore
import com.pandulapeter.kubrikoCreator.project.ProjectProblem
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.job
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.io.File
import java.util.concurrent.atomic.AtomicReference

/**
 * Which of the project's entry points Kubriko Creator starts: the desktop one's module is what it builds, loads the Scene
 * editor's classes from, and plays, and the web's and Android's are played there. The choice of each kind is this
 * computer's, kept in `.kubriko/local/entry-points.json`; without one, or with one that is gone, it is the game's first in
 * Gradle's order.
 *
 * They are asked from Gradle in the background as soon as the workspace opens, since only builds need them, and asked
 * again, once they are next needed, after a lookup that failed (a build file fixed since, or Gradle's download back online)
 * and after the build files changed ([onBuildFilesChanged]).
 *
 * @param findEntryPoints Asks Gradle for the project's entry points, in its order.
 * @param onDesktopChosen Called on the main thread once another desktop one is chosen, whose classes are then the project's.
 */
public class EntryPointChoice internal constructor(
    rootDirectory: File,
    private val scope: CoroutineScope,
    private val ioDispatcher: CoroutineDispatcher,
    private val findEntryPoints: suspend () -> List<EntryPoint>,
    private val onDesktopChosen: () -> Unit,
) {
    private val store = LocalProjectStore(rootDirectory, FILE_NAME, LocalEntryPointSettings.serializer())

    /**
     * What was chosen since the workspace opened, which is written over what was chosen before of the same kinds.
     */
    private var chosenNow = emptyMap<EntryPoint.Kind, EntryPoint>()
    private val saves = LatestValueSaver<List<String>>(scope, ioDispatcher) { ids ->
        val kinds = ids.map(::kindOf)
        store.write(LocalEntryPointSettings(chosen = store.read()?.chosen.orEmpty().filterNot { kindOf(it) in kinds } + ids))
    }
    private val _entryPoints = MutableStateFlow<EntryPoints?>(null)

    /**
     * What the project can start and what of it is used, or null until Gradle has named them.
     */
    public val entryPoints: StateFlow<EntryPoints?> = _entryPoints.asStateFlow()

    /**
     * Held while Gradle is asked, since a second question asked meanwhile would need a daemon of its own: a lookup that
     * replaces one still running waits for it.
     */
    private val asking = Mutex()
    private val lookup = AtomicReference(lookUp())

    init {
        lookup.get().start()
    }

    private fun lookUp(): Deferred<EntryPoints> = scope.async(ioDispatcher, start = CoroutineStart.LAZY) {
        val available = asking.withLock { findEntryPoints() }
        val found = EntryPoints.of(available, store.read()?.chosen.orEmpty())
        // A lookup replaced while it ran read the build files as they were before, so only the latest one is shown.
        if (lookup.get() === coroutineContext.job) {
            _entryPoints.update { shown -> if (shown == null) found else EntryPoints.of(available, (shown.chosen.values + found.chosen.values).map { it.id }) }
        }
        found
    }

    /**
     * The desktop entry point, waiting for Gradle to name it if it hasn't yet.
     *
     * @throws ProjectInspectionException If the project has none.
     */
    internal suspend fun awaitDesktop(): EntryPoint = await(EntryPoint.Kind.DESKTOP).chosenDesktop ?: throw ProjectInspectionException(ProjectProblem.NO_DESKTOP_MODULE)

    /**
     * What the project can start, as [await] tells. Without anything of [kind], Gradle is asked again the next time, since what
     * keeps it from having one may be fixed where nothing tells of it (a convention plugin's code).
     */
    internal suspend fun await(kind: EntryPoint.Kind): EntryPoints {
        val current = lookup.get()
        return await().also { if (kind !in it.chosen) replace(current) }
    }

    /**
     * What the project can start as its build files are now, waiting for Gradle to name them if it hasn't yet.
     */
    internal suspend fun await(): EntryPoints {
        val current = lookup.get()
        val found = try {
            current.await()
        } catch (exception: CancellationException) {
            throw exception
        } catch (exception: Exception) {
            // Lazily, so the next lookup reads the files as they are when it is needed, and only once.
            replace(current)
            throw exception
        }
        return _entryPoints.value ?: found
    }

    /**
     * Makes [entryPoint], one of the available ones, the one used among those of its kind, and keeps it.
     */
    public fun choose(entryPoint: EntryPoint) {
        val previous = _entryPoints.getAndUpdate { shown -> shown?.takeIf { entryPoint in it.available }?.choosing(entryPoint) ?: shown }
        if (previous == null || entryPoint !in previous.available || previous.chosen[entryPoint.kind] == entryPoint) return
        chosenNow = chosenNow + (entryPoint.kind to entryPoint)
        saves.save(chosenNow.values.map { it.id })
        if (entryPoint.kind == EntryPoint.Kind.DESKTOP) onDesktopChosen()
    }

    /**
     * Writes the choice not written yet, which closing the workspace does before it stops.
     */
    internal suspend fun flush() {
        saves.closeAndFlush()
    }

    /**
     * Notes that the build files changed, which may have added or removed entry points, so the next build asks Gradle again.
     */
    internal fun onBuildFilesChanged() = replace(lookup.get())

    private fun replace(current: Deferred<EntryPoints>) {
        val next = lookUp()
        when {
            !lookup.compareAndSet(current, next) -> next.cancel()
            // One nothing awaited never started, and would otherwise wait in the workspace's scope until it closes.
            !current.isActive && !current.isCompleted -> current.cancel()
        }
    }

    /**
     * The part of an [EntryPoint.id] that tells its kind.
     */
    private fun kindOf(id: String) = id.substringBefore(':')

    internal companion object {
        const val FILE_NAME = "entry-points.json"
    }
}

/**
 * The entry points chosen on this computer, at most one of each kind, by their IDs.
 */
@Serializable
private data class LocalEntryPointSettings(
    @SerialName("chosen") val chosen: List<String> = emptyList(),
)
