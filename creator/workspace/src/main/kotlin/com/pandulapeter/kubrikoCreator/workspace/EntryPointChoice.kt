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

import com.pandulapeter.kubrikoCreator.foundation.ConflatedRefresh
import com.pandulapeter.kubrikoCreator.gradle.EntryPoint
import com.pandulapeter.kubrikoCreator.gradle.ProjectInspectionException
import com.pandulapeter.kubrikoCreator.project.EntryPointSettings
import com.pandulapeter.kubrikoCreator.project.LocalProjectStore
import com.pandulapeter.kubrikoCreator.project.OwnWrites
import com.pandulapeter.kubrikoCreator.project.ProjectProblem
import com.pandulapeter.kubrikoCreator.runConfigurations.RunConfigurations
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
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.io.File
import java.util.concurrent.atomic.AtomicReference

/**
 * Which of the project's entry points Kubriko Creator starts: the desktop one's module is what it builds, loads the Scene
 * editor's classes from, and plays, and the web's and Android's are played there. The choice of each kind is this
 * computer's, kept in `.kubriko/local/entry-points.json`; without one, or with one that is gone, it is the project's default
 * ([EntryPointSettings]), or else the game's first in Gradle's order.
 *
 * They are asked from Gradle in the background as soon as the workspace opens, since only builds need them, and asked
 * again, once they are next needed, after a lookup that failed (a build file fixed since, or Gradle's download back online)
 * and after the build files changed ([onBuildFilesChanged]).
 *
 * @param findEntryPoints Asks Gradle for the project's entry points, in its order.
 * @param ownWrites Tells of Kubriko Creator's own changes to the project's settings, which the watcher leaves out.
 * @param onDesktopChosen Called on the main thread once another desktop one is chosen, whose classes are then the project's.
 */
public class EntryPointChoice internal constructor(
    private val rootDirectory: File,
    private val scope: CoroutineScope,
    private val ioDispatcher: CoroutineDispatcher,
    private val findEntryPoints: suspend () -> List<EntryPoint>,
    ownWrites: OwnWrites = OwnWrites(),
    private val onDesktopChosen: () -> Unit,
) {
    private val store = LocalProjectStore(rootDirectory, FILE_NAME, LocalEntryPointSettings.serializer())

    /**
     * What was chosen since the workspace opened, which is written over what was chosen before of the same kinds.
     */
    @Volatile
    private var chosenNow = emptyMap<EntryPoint.Kind, EntryPoint>()
    private val saves = LatestValueSaver<List<String>>(scope, ioDispatcher) { ids ->
        val kinds = ids.map(EntryPointSettings::kindOf)
        store.write(LocalEntryPointSettings(chosen = store.read()?.chosen.orEmpty().filterNot { EntryPointSettings.kindOf(it) in kinds } + ids))
    }
    private val _entryPoints = MutableStateFlow<EntryPoints?>(null)

    /**
     * What the project can start and what of it is used, or null until Gradle has named them.
     */
    public val entryPoints: StateFlow<EntryPoints?> = _entryPoints.asStateFlow()

    /**
     * What the project can start as its build files are now, or null while Gradle has yet to be asked.
     */
    internal val known: EntryPoints? get() = _entryPoints.value?.takeIf { lookup.get().run { isCompleted && !isCancelled } }

    /**
     * Held while Gradle is asked, since a second question asked meanwhile would need a daemon of its own: a lookup that
     * replaces one still running waits for it.
     */
    private val asking = Mutex()

    /**
     * What is kept about the entry points, as last read, one reading at a time, so that an older one never replaces a newer one.
     */
    @Volatile
    private var kept = Kept()
    private val reading = Mutex()
    private val settingsRefresh = ConflatedRefresh(scope) { followSettings() }
    private val lookup = AtomicReference(lookUp())

    init {
        lookup.get().start()
        val settingsFile = File(rootDirectory, EntryPointSettings.FILE).absoluteFile
        ownWrites.addListener { file -> if (file == settingsFile) onSettingsChanged() }
    }

    /**
     * Follows a change to what the project says about its entry points ([EntryPointSettings]) or calls them, whoever made it.
     */
    internal fun onSettingsChanged() = settingsRefresh.request()

    private suspend fun followSettings() {
        withContext(ioDispatcher) { readKept(_entryPoints.value?.suggested.orEmpty()) }
        val previous = _entryPoints.getAndUpdate { shown -> shown?.let { entryPointsOf(it.suggested) } } ?: return
        if (!isSameDesktop(previous, _entryPoints.value)) onDesktopChosen()
    }

    /**
     * Whether [first] and [second] build the same classes for the desktop, whatever they are called.
     */
    private fun isSameDesktop(first: EntryPoints?, second: EntryPoints?) =
        first?.chosenDesktop?.id == second?.chosenDesktop?.id && first?.chosenDesktop?.setup == second?.chosenDesktop?.setup

    private suspend fun readKept(found: List<EntryPoint>) = reading.withLock { kept = Kept(EntryPointSettings.read(rootDirectory), store.read()?.chosen.orEmpty(), RunConfigurations.read(rootDirectory, found)) }

    /**
     * The [found] ones as they are used, keeping to those [inUse] where nothing says otherwise.
     */
    private fun entryPointsOf(found: List<EntryPoint>, inUse: EntryPoints? = null) = EntryPoints.of(
        found = found.map { it.copy(name = kept.configurations.names[it.id]) },
        setups = kept.configurations.setups,
        chosenIds = chosenNow.values.map { it.id } + kept.chosenBefore,
        settings = kept.settings,
        idsInUse = inUse?.chosen?.values.orEmpty().map { it.id },
    )

    private fun lookUp(): Deferred<EntryPoints> = scope.async(ioDispatcher, start = CoroutineStart.LAZY) {
        val available = asking.withLock { findEntryPoints() }
        readKept(available)
        // A lookup replaced while it ran read the build files as they were before, so only the latest one is shown.
        if (lookup.get() === coroutineContext.job) {
            val previous = _entryPoints.getAndUpdate { entryPointsOf(available, inUse = it) }
            if (previous != null && !isSameDesktop(previous, _entryPoints.value)) scope.launch { onDesktopChosen() }
        }
        entryPointsOf(available, inUse = _entryPoints.value)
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
        val shown = _entryPoints.value ?: return
        if (shown.available.none { it.id == entryPoint.id } || shown.chosen[entryPoint.kind]?.id == entryPoint.id) return
        // Before it shows, so that a lookup ending meanwhile keeps it.
        chosenNow = chosenNow + (entryPoint.kind to entryPoint)
        _entryPoints.update { it?.choosing(entryPoint) }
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
     * What the project says about its entry points, what was chosen on this computer before the workspace opened, and what IntelliJ's
     * run configurations tell of them.
     */
    private class Kept(
        val settings: EntryPointSettings = EntryPointSettings(),
        val chosenBefore: List<String> = emptyList(),
        val configurations: RunConfigurations = RunConfigurations(),
    )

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
