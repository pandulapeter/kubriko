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
import com.pandulapeter.kubrikoCreator.foundation.LatestRequests
import com.pandulapeter.kubrikoCreator.project.ProjectResource
import com.pandulapeter.kubrikoCreator.scenes.SceneStore
import com.pandulapeter.kubrikoCreator.session.ProjectClasspath
import com.pandulapeter.kubrikoCreator.session.SessionInitScript
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Opens Scenes in Kubriko Creator's own window: compiles the project, loads its classes next to Creator's, and hands
 * the project's entry point and the Scene's Actors to the Scene editor. A project on another Kubriko version, or on a newer
 * Compose or Kotlin, can't share Creator's classes, so its Scenes can't be edited ([SceneEditingState.Unsupported]).
 *
 * @param runtime What the project's classes are loaded next to: Creator's Kubriko and library versions, and the loader
 *   ([SceneRuntimeSetup]).
 * @param classes How the project's classes are built for the editor ([SceneClassesBuild]).
 * @param sources What the open Scene is made of, read from the project as it is now ([SceneSources]).
 * @param releaseScope Where classes nobody holds any more are closed ([SceneClasses]): one that outlives [scope], which
 *   closing the workspace cancels first, so that they are closed even then.
 * @param mayLoadChangedCode Whether classes built from the sources as they are now may be loaded, which runs them: not
 *   while code an agent changed waits for the user to allow running it. Until it may, the open Scene keeps its classes
 *   as outdated and waiting, and one opened without any waits for [loadApprovedChanges]. The classes [prepare] loads as
 *   the project opens aren't asked about.
 */
public class SceneEditingController(
    private val runtime: SceneRuntimeSetup,
    private val classes: SceneClassesBuild,
    private val sources: SceneSources,
    private val scope: CoroutineScope,
    private val releaseScope: CoroutineScope = scope,
    private val ioDispatcher: CoroutineDispatcher,
    private val report: (ConsoleEntry) -> Unit,
    private val currentTimeMillis: () -> Long = System::currentTimeMillis,
    private val mayLoadChangedCode: () -> Boolean = { true },
) {
    private val _state = MutableStateFlow<SceneEditingState>(SceneEditingState.Closed)
    /**
     * The Scene being edited, if any, and how far it got.
     */
    public val state: StateFlow<SceneEditingState> = _state.asStateFlow()

    /**
     * The Actor types of the classes loaded last, which placing an Actor of a hand-written type reads.
     */
    public val actorTypes: LoadedActorTypes = LoadedActorTypes()
    private var job: Job? = null
    private var updateJob: Job? = null

    /**
     * The project's classes for its current sources, being built and loaded or loaded already, kept for every Scene
     * opened until something changes ([markOutdated]). It holds the classes it loaded ([SceneClasses]) until it is
     * released ([releaseLoading]).
     */
    private var loading: Deferred<LoadResult>? = null

    /**
     * The classes the open Scene is drawn with, held until it shows others, even once [loading] has newer ones. A view of
     * them holds them for itself, for as long as it is on screen.
     */
    private var shown: SceneClasses? = null

    /**
     * The looks of the Actor types that the classes of [shown] were built from.
     */
    private var shownLooks: Map<String, ActorTypeLook> = emptyMap()
    private var isLoadingOutdated = false

    /**
     * Whether the user allowed the next build to load the sources as they are, whatever [mayLoadChangedCode] says.
     */
    private var isNextLoadApproved = false
    private var revision = 0
    private val sceneReads = LatestRequests()

    /**
     * Whether the Scene being opened changed since it was read, which is while the project builds.
     */
    private var isOpeningReadStale = false
    private var lastReportedNewer: List<SharedLibraries.NewerLibrary> = emptyList()

    /**
     * Builds and loads the project's classes in the background, so that the first Scene opened doesn't wait for a build,
     * and then warms up the compiler, so that the first change doesn't wait for it either.
     */
    public fun prepare() {
        if (loading != null) return
        val prepared = startLoading()
        scope.launch { if (prepared.await() is LoadResult.Loaded) classes.warmUpCompiler() }
    }

    /**
     * Shows [scene], built and loaded with the project's classes, or with the classes loaded for the Scene shown before
     * when nothing changed since ([markOutdated]), so that going back to a Scene doesn't build again.
     */
    public fun open(scene: ProjectResource): Unit = open(scene, isRebuilding = false)

    private fun open(scene: ProjectResource, isRebuilding: Boolean) {
        close()
        val startTime = currentTimeMillis()
        _state.value = SceneEditingState.Preparing(scene)
        isOpeningReadStale = false
        val reusable = loading?.takeUnless { isRebuilding || isLoadingOutdated }
        val loading = when {
            reusable != null -> reusable
            isRebuilding || mayLoad() -> startLoading()
            else -> this.loading ?: return waitForApproval(scene)
        }
        job = scope.launch {
            val firstRead = async(ioDispatcher) { read(scene) }
            _state.value = when (val result = loading.await()) {
                is LoadResult.Loaded -> readOpening(firstRead).let { read ->
                    val isWaiting = isLoadingOutdated && !mayLoad()
                    SceneEditingState.Open(
                        scene = openingScene ?: scene,
                        entryPoint = show(result),
                        classes = result.classes,
                        actors = read.actors,
                        revision = ++revision,
                        previews = currentPreviews(),
                        problem = read.problem,
                        isOutdated = isWaiting,
                        isWaitingForApproval = isWaiting,
                    )
                }.also {
                    report(ConsoleEntry.Status(SceneStatus.OPENED, arguments = listOf(((currentTimeMillis() - startTime) / 100 / 10f).toString())))
                }
                is LoadResult.Failed -> SceneEditingState.Failed(openingScene ?: scene, result.reason).also { forget(loading) }
                is LoadResult.Unsupported -> SceneEditingState.Unsupported(openingScene ?: scene, result.reason, result.arguments).also { forget(loading) }
            }
            if (isLoadingOutdated) followChange()
        }
    }

    /**
     * The Scene being opened, where it is now: a rename moves it while it opens ([onSceneRenamed]).
     */
    private val openingScene get() = (_state.value as? SceneEditingState.Preparing)?.scene

    /**
     * What the Scene being opened is made of: [firstRead], or what it is read as again for as long as it changes or moves.
     */
    private suspend fun readOpening(firstRead: Deferred<SceneRead>): SceneRead {
        var read = firstRead.await()
        while (isOpeningReadStale) {
            isOpeningReadStale = false
            val scene = openingScene ?: break
            read = withContext(ioDispatcher) { read(scene) }
        }
        return read
    }

    /**
     * Starts building and loading the classes of the current sources, releasing the ones loaded before.
     */
    private fun startLoading() = scope.async { buildAndLoad() }.also {
        releaseLoading()
        loading = it
        isLoadingOutdated = false
        isNextLoadApproved = false
    }

    private fun mayLoad() = isNextLoadApproved || mayLoadChangedCode()

    /**
     * Shows [scene] as waiting for the user to allow its changed sources to run, with no classes loaded to show it with.
     */
    private fun waitForApproval(scene: ProjectResource) {
        isLoadingOutdated = true
        _state.value = SceneEditingState.Failed(scene, SceneProblem.WAITING_FOR_APPROVAL)
    }

    /**
     * Builds and loads the changes that waited for the user to allow them to run, which they just did (Reload while
     * waiting), or which may run now ([mayLoadChangedCode] says yes again), without compiling from scratch.
     */
    public fun loadApprovedChanges() {
        if (!isWaitingForApproval()) return
        isNextLoadApproved = true
        followChange()
    }

    private fun isWaitingForApproval() = when (val state = _state.value) {
        is SceneEditingState.Open -> state.isWaitingForApproval
        is SceneEditingState.Failed -> state.reason == SceneProblem.WAITING_FOR_APPROVAL
        else -> false
    }

    /**
     * Notes that the open Scene is drawn with [loaded], the result of [loading], releasing the classes it showed before.
     */
    private fun show(loaded: LoadResult.Loaded): SpriteLoadingEntryPoint {
        loaded.classes.retain()
        shown?.release()
        shown = loaded.classes
        shownLooks = loaded.looks
        return SpriteLoadingEntryPoint(loaded.entryPoint, ProjectSpriteLoader(sources.spriteFiles()))
    }

    /**
     * Builds the open Scene's classes again in the background and swaps them in, keeping the old ones on screen until
     * then, and building again after a build during which something changed. A failed build leaves the old classes and
     * shows that the Scene is outdated.
     */
    private fun update() {
        if (updateJob?.isActive == true) return
        updateJob = scope.launch {
            while (isLoadingOutdated && _state.value is SceneEditingState.Open) {
                if (!mayLoad()) {
                    _state.update { if (it is SceneEditingState.Open) it.copy(isOutdated = true, isUpdating = false, isWaitingForApproval = true) else it }
                    break
                }
                _state.update { if (it is SceneEditingState.Open) it.copy(isUpdating = true, isWaitingForApproval = false) else it }
                val deferred = startLoading()
                val result = deferred.await()
                val open = _state.value as? SceneEditingState.Open ?: break
                if (result is LoadResult.Loaded) {
                    _state.value = open.copy(
                        entryPoint = show(result),
                        classes = result.classes,
                        revision = ++revision,
                        previews = currentPreviews(),
                        isOutdated = false,
                        isUpdating = isLoadingOutdated,
                    )
                } else {
                    forget(deferred)
                    _state.value = open.copy(isOutdated = true, isUpdating = false)
                }
            }
        }
    }

    /**
     * Notes that the project's code threw while the view of [revision]'s classes was being created: the Scene can't be
     * shown with them, or, while a view of older classes [isShowingOlderClasses], stays on those as outdated.
     */
    public fun onViewFailed(revision: Int, exception: Throwable, isShowingOlderClasses: Boolean) {
        val open = _state.value as? SceneEditingState.Open ?: return
        if (open.revision != revision) return
        val problem = exception.toString()
        report(ConsoleEntry.Status(SceneProblem.VIEW_FAILED, isError = true, arguments = listOf(problem)))
        _state.value = if (isShowingOlderClasses) open.copy(isOutdated = true) else SceneEditingState.Failed(open.scene, SceneProblem.VIEW_FAILED, listOf(problem))
    }

    private fun currentPreviews() = ActorTypeLook.previewsOf(sources.actorTypeLooks(), shownLooks)

    /**
     * Notes that the Actor types changed in memory, which the open Scene previews right away, before they are written.
     */
    public fun onActorTypesChanged(): Unit = _state.update { if (it is SceneEditingState.Open) it.copy(previews = currentPreviews()) else it }

    /**
     * Drops a result that isn't a loaded entry point once a Scene showed it, so the next Scene builds again.
     */
    private fun forget(failed: Deferred<LoadResult>) {
        if (loading === failed) loading = null
    }

    /**
     * Builds the project and loads its classes, or says why it couldn't.
     */
    private suspend fun buildAndLoad(): LoadResult {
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
     * Opens the current Scene again, with the project's classes compiled from scratch and loaded anew, or, while it waits
     * for the user to allow changed code to run, loads that change as any other ([loadApprovedChanges]): the user's
     * Reload is that permission.
     */
    public fun reload() {
        if (isWaitingForApproval()) return loadApprovedChanges()
        if (_state.value != SceneEditingState.Closed) classes.requestCleanBuild()
        when (val current = _state.value) {
            is SceneEditingState.Open -> open(current.scene, isRebuilding = true)
            is SceneEditingState.Preparing -> open(current.scene, isRebuilding = true)
            is SceneEditingState.Unsupported -> open(current.scene, isRebuilding = true)
            is SceneEditingState.Failed -> open(current.scene, isRebuilding = true)
            SceneEditingState.Closed -> Unit
        }
    }

    /**
     * Notes that an Actor type or a source changed: the open Scene is built again in the background and swaps its
     * classes when that is done ([update]), one that couldn't be opened is tried again, since the change may be what
     * it needed, and the next Scene opened builds the project again.
     */
    public fun markOutdated() {
        isLoadingOutdated = true
        followChange()
    }

    private fun followChange() {
        when (val state = _state.value) {
            is SceneEditingState.Open -> update()
            is SceneEditingState.Failed -> if (mayLoad()) open(state.scene) else waitForApproval(state.scene)
            is SceneEditingState.Unsupported -> if (mayLoad()) open(state.scene) else waitForApproval(state.scene)
            is SceneEditingState.Preparing, SceneEditingState.Closed -> Unit
        }
    }

    /**
     * Notes that commands changed the Scene files called [names]: the open Scene shows its new Actors if it is one of
     * them, and is closed if it was deleted, as is one still being opened or one that couldn't be opened.
     */
    public fun onScenesChanged(names: Collection<String>) {
        val open = when (val state = _state.value) {
            is SceneEditingState.Open -> state
            is SceneEditingState.Preparing -> return onUnopenedSceneChanged(state.scene, names, isOpening = true)
            is SceneEditingState.Failed -> return onUnopenedSceneChanged(state.scene, names, isOpening = false)
            is SceneEditingState.Unsupported -> return onUnopenedSceneChanged(state.scene, names, isOpening = false)
            SceneEditingState.Closed -> return
        }
        when {
            open.sceneName !in names -> Unit
            open.scene.file.isFile -> {
                val request = sceneReads.start()
                scope.launch {
                    val read = withContext(ioDispatcher) { read(open.scene) }
                    if (sceneReads.isLatest(request)) {
                        _state.update { if (it is SceneEditingState.Open && it.scene == open.scene) it.copy(actors = read.actors, problem = read.problem) else it }
                    }
                }
            }
            else -> close()
        }
    }

    private fun onUnopenedSceneChanged(scene: ProjectResource, names: Collection<String>, isOpening: Boolean) {
        when {
            SceneStore.nameOf(scene.file) !in names -> Unit
            !scene.file.isFile -> close()
            isOpening -> isOpeningReadStale = true
        }
    }

    private fun read(scene: ProjectResource) = SceneRead(sources.readScene(scene), sources.readSceneProblem(scene))

    /**
     * Shows the open Scene again (or closes it, or one that isn't open, if it is gone) after Scene files changed outside Kubriko Creator, which
     * doesn't say which ones.
     */
    public fun onScenesChangedOnDisk() {
        when (val state = _state.value) {
            is SceneEditingState.Open -> onScenesChanged(listOf(state.sceneName))
            is SceneEditingState.Preparing -> onScenesChanged(listOf(SceneStore.nameOf(state.scene.file)))
            is SceneEditingState.Failed -> onScenesChanged(listOf(SceneStore.nameOf(state.scene.file)))
            is SceneEditingState.Unsupported -> onScenesChanged(listOf(SceneStore.nameOf(state.scene.file)))
            SceneEditingState.Closed -> Unit
        }
    }

    /**
     * Notes that a command moved the Scene [oldName] to [scene], which the Scene shown, still being opened, or waiting to
     * be tried again follows if it was that one.
     */
    public fun onSceneRenamed(oldName: String, scene: ProjectResource) {
        val state = _state.value
        when {
            state is SceneEditingState.Open && state.sceneName == oldName -> _state.value = state.copy(scene = scene)
            state is SceneEditingState.Preparing && SceneStore.nameOf(state.scene.file) == oldName -> {
                // What was read of it may be of the file that is gone now.
                isOpeningReadStale = true
                _state.value = state.copy(scene = scene)
            }
            state is SceneEditingState.Failed && SceneStore.nameOf(state.scene.file) == oldName -> _state.value = state.copy(scene = scene)
            state is SceneEditingState.Unsupported && SceneStore.nameOf(state.scene.file) == oldName -> _state.value = state.copy(scene = scene)
        }
    }

    /**
     * Closes the Scene, keeping the project's classes loaded for the next one.
     */
    public fun close() {
        job?.cancel()
        job = null
        updateJob?.cancel()
        updateJob = null
        shown?.release()
        shown = null
        _state.value = SceneEditingState.Closed
    }

    /**
     * Closes the Scene and releases the project's classes, when the workspace closes.
     */
    public fun dispose() {
        close()
        releaseLoading()
    }

    /**
     * Cancels [loading] if it isn't done, and gives back its hold on the classes it loaded.
     */
    private fun releaseLoading() {
        val released = loading ?: return
        loading = null
        released.cancel()
        releaseScope.launch {
            val result = try {
                released.await()
            } catch (_: CancellationException) {
                return@launch
            }
            if (result is LoadResult.Loaded) result.classes.release()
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
