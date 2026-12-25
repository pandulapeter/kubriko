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

import com.pandulapeter.kubrikoCreator.actors.SpriteFiles
import com.pandulapeter.kubrikoCreator.actors.store.BlockTypesController
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandExecutor
import com.pandulapeter.kubrikoCreator.commands.ProjectBuildFiles
import com.pandulapeter.kubrikoCreator.commands.ProjectConsole
import com.pandulapeter.kubrikoCreator.commands.ScannedFiles
import com.pandulapeter.kubrikoCreator.console.ConsoleEntry
import com.pandulapeter.kubrikoCreator.console.ConsoleLines
import com.pandulapeter.kubrikoCreator.foundation.ConflatedRefresh
import com.pandulapeter.kubrikoCreator.foundation.unexpectedProblemHandler
import com.pandulapeter.kubrikoCreator.git.GitController
import com.pandulapeter.kubrikoCreator.gradle.IncrementalCompilationPolicy
import com.pandulapeter.kubrikoCreator.myBlocks.MyBlocksLibrary
import com.pandulapeter.kubrikoCreator.project.CreatorProject
import com.pandulapeter.kubrikoCreator.project.ExpectDeclarations
import com.pandulapeter.kubrikoCreator.project.ProjectChange
import com.pandulapeter.kubrikoCreator.project.ProjectFormat
import com.pandulapeter.kubrikoCreator.project.ProjectFormatStatus
import com.pandulapeter.kubrikoCreator.project.ProjectResource
import com.pandulapeter.kubrikoCreator.project.ProjectSnapshot
import com.pandulapeter.kubrikoCreator.project.ResourceGroup
import com.pandulapeter.kubrikoCreator.sceneRuntime.ClassLoaderEntryPointLoader
import com.pandulapeter.kubrikoCreator.sceneRuntime.SceneEditingController
import com.pandulapeter.kubrikoCreator.sceneRuntime.SceneRuntimeSetup
import com.pandulapeter.kubrikoCreator.scenes.SceneStore
import com.pandulapeter.kubrikoCreator.session.SessionInitScript
import com.pandulapeter.kubrikoCreator.sprites.SpriteSheet
import com.pandulapeter.kubrikoCreator.template.GameTargets
import com.pandulapeter.kubrikoCreator.template.OptInSteps
import com.pandulapeter.kubrikoCreator.template.ProjectOptIn
import com.pandulapeter.kubrikoCreator.template.ProjectUpgrader
import com.pandulapeter.kubrikoCreator.template.TemplateUpgrade
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Holds the state of an open project: its resources, its console, and the session process that runs or edits it.
 *
 * Its parts are built in dependency order, each reading only those built before it.
 *
 * @param processes The Gradle connection, the game process, and the session channel the project is built and run through.
 * @param workspaceScope The scope everything the workspace starts runs in, which closing it cancels: a child of
 *   [parentScope], made by whoever also starts [processes]' session channel and the watcher in it.
 * @param files How the workspace notices what changed in the project's files.
 * @param blockTypeSetup What the project's block-built types need, null if the project hasn't opted in to block-built types
 *   (it has no `.kubriko/project.json`).
 * @param sceneRuntime What the project's classes are loaded next to in the Scene editor.
 * @param initialFormatStatus Whether the project may be changed, as [projectFormat] found it while opening it, which it
 *   checks again whenever `.kubriko/project.json` changes.
 * @param gitRepositories Opens the project's repository, or makes the project one.
 */
public class WorkspaceController(
    public val project: CreatorProject,
    private val processes: ProjectProcesses,
    private val parentScope: CoroutineScope,
    workspaceScope: CoroutineScope = workspaceScopeOf(parentScope),
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val currentTimeMillis: () -> Long = System::currentTimeMillis,
    private val files: WorkspaceFiles = WorkspaceFiles(),
    blockTypeSetup: BlockTypesSetup? = null,
    sceneRuntime: SceneRuntimeSetup = SceneRuntimeSetup(creatorKubrikoVersion = "", entryPointLoader = ClassLoaderEntryPointLoader(project.rootDirectory)),
    initialFormatStatus: ProjectFormatStatus = ProjectFormatStatus.Writable,
    private val projectFormat: ProjectFormat = ProjectFormat(project.rootDirectory, sceneRuntime.creatorKubrikoVersion),
    gitRepositories: GitRepositories = GitRepositories.of(project.rootDirectory),
) {
    /**
     * Everything the workspace starts runs here, and stops when it is closed.
     */
    private val scope = CoroutineScope(workspaceScope.coroutineContext + unexpectedProblemHandler(::reportUnexpectedProblem))

    /** What the project can start, and which of it Creator builds, plays, and edits the Scenes of. */
    public val entryPoints: EntryPointChoice = EntryPointChoice(project.rootDirectory, scope, ioDispatcher, processes.findEntryPoints, files.ownWrites) { sceneEditing.markOutdated() }
    private val _resources = MutableStateFlow(emptyMap<ResourceGroup, List<ProjectResource>>())

    /** The project's resources, by group, as the last scan found them. */
    public val resources: StateFlow<Map<ResourceGroup, List<ProjectResource>>> = _resources.asStateFlow()
    private val _layout = MutableStateFlow(ProjectLayout())

    /** Where the project keeps what Kubriko Creator makes, as the last scan found it. */
    public val layout: StateFlow<ProjectLayout> = _layout.asStateFlow()
    private val generatedPath = blockTypeSetup?.generatedPath
    private val sceneHome = blockTypeSetup?.scenePath?.let { File(project.rootDirectory, it) }
    private val incrementalCompilation = IncrementalCompilationPolicy(
        hasExpectDeclarations = ExpectDeclarations(project.rootDirectory).let { declarations -> { withContext(ioDispatcher) { declarations.any() } } },
    )
    private val consoleLog = ConsoleLog()

    /** The lines of the workspace console, oldest first. */
    public val console: StateFlow<ConsoleLines> = consoleLog.lines
    private val format = ProjectFormatState(initialFormatStatus, projectFormat, scope, ioDispatcher, ::appendToConsole) { status ->
        refreshProjectUpgrade()
        if (status == ProjectFormatStatus.Writable) blockTypes?.regenerate()
    }

    /**
     * Whether this Kubriko Creator may change the project: one saved by a newer Kubriko Creator is only browsed, built,
     * and played, rejecting every change, and generating no code.
     */
    public val formatStatus: StateFlow<ProjectFormatStatus> = format.status

    /**
     * The platforms the game is built for, turned on and off through `set_target`, or null if they can't be changed here.
     */
    public val targets: GameTargets? get() = files.targets

    private val upgrader = ProjectUpgrader(project.rootDirectory)
    private val _projectUpgrade = MutableStateFlow<TemplateUpgrade>(TemplateUpgrade.UpToDate)

    /**
     * What the project's template files (`Game.kt` and its neighbors, which belong to the user) need for this version of
     * Kubriko Creator.
     */
    public val projectUpgrade: StateFlow<TemplateUpgrade> = _projectUpgrade.asStateFlow()

    /**
     * The offer to let the project have types built from Blocks, or null if it can have them already, or may not be changed.
     */
    public val optInOffer: OptInOffer? = if (blockTypeSetup == null && initialFormatStatus == ProjectFormatStatus.Writable) {
        OptInOffer(project.rootDirectory, ProjectOptIn(project.rootDirectory, sceneRuntime.creatorKubrikoVersion), scope, ioDispatcher)
    } else {
        null
    }
    private val upgradeRefresh = ConflatedRefresh(scope) {
        _projectUpgrade.value = withContext(ioDispatcher) {
            if (format.isReadOnly) {
                TemplateUpgrade.UpToDate
            } else {
                upgrader.recordVersionIfUpToDate()
                upgrader.check()
            }
        }
    }

    /**
     * The project's Scene files, by name.
     */
    public val scenes: SceneStore = SceneStore(project.rootDirectory, files.ownWrites, homeDirectory = sceneHome) { _resources.value[ResourceGroup.SCENES].orEmpty() }

    /** The project's version control. */
    public val git: GitController = GitController(
        openRepository = gitRepositories.open,
        createRepository = gitRepositories.create,
        generatedPath = generatedPath,
        scope = scope,
        ioDispatcher = ioDispatcher,
        report = ::appendToConsole,
    )

    private val folder = ProjectFolderPresence(project.rootDirectory) { blockTypes?.retryWritesNow() }

    /** Whether the project's folder is gone (deleted, or moved while open), which leaves every change refused until it is back. */
    public val isFolderGone: StateFlow<Boolean> = folder.isGone

    /**
     * Whether each batch of block type writes changed the types, handed to [changes] once it exists.
     */
    private val savedTypeBatches = Channel<Boolean>(Channel.UNLIMITED)

    /**
     * The project's block-built Actor types, or null if the project hasn't opted in to them (it has no `.kubriko/project.json`).
     */
    public val blockTypes: BlockTypesController? = blockTypeSetup?.let { setup ->
        BlockTypesController(
            repository = setup.repository,
            scope = scope,
            ioDispatcher = ioDispatcher,
            listener = BlockTypesReport(consoleLog, onKubrikoVersionChanged = { scope.launch { refreshProjectUpgrade() } }) { haveTypesChanged -> savedTypeBatches.trySend(haveTypesChanged) },
            syncBuildFiles = setup.syncBuildFiles,
            writeDelayInMilliseconds = setup.writeDelayInMilliseconds,
            isReadOnly = { format.isReadOnly || folder.isGone.value },
        )
    }
    private val runGate: RunGate = RunGate(scope) {
        sceneEditing.loadApprovedChanges()
        playing.applyApprovedChange()
    }
    private val tasks = CreatorTaskRunner(
        rootDirectory = project.rootDirectory,
        build = processes.build,
        entryPoints = entryPoints,
        incrementalCompilation = incrementalCompilation,
        console = consoleLog,
        awaitWrites = {
            selection.openEdits.saveForBuild()
            wordFollower.awaitWritesForBuild()
        },
        currentTimeMillis = currentTimeMillis,
        areBuildFilesChanged = runGate::areBuildFilesChanged,
    )

    /**
     * How many of the project's builds the console reports are running, which Play waits for.
     */
    public val runningBuilds: StateFlow<Int> = tasks.runningBuilds
    /** Playing the game: starting and stopping it, where it plays, and what it waits for. */
    public val playing: WorkspacePlaying = WorkspacePlaying(
        rootDirectory = project.rootDirectory,
        processes = processes,
        tasks = tasks,
        console = consoleLog,
        scope = scope,
        ioDispatcher = ioDispatcher,
        currentTimeMillis = currentTimeMillis,
        runGate = runGate,
        gameTargets = { files.targets },
        entryPoints = entryPoints.entryPoints,
        projectUpgrade = _projectUpgrade::value,
        model = { blockTypes?.model?.value },
    )

    /**
     * The Scene shown in Kubriko Creator's own window.
     */
    public val sceneEditing: SceneEditingController = SceneEditingController(
        runtime = sceneRuntime,
        classes = WorkspaceSceneClasses(tasks, runGate.scenePermission, incrementalCompilation, SessionInitScript.classpathFileOf(project.rootDirectory), blockTypes),
        sources = WorkspaceSceneSources(scenes, resources, blockTypes) { commands.context.spriteFolders.state.value.sheets },
        scope = scope,
        releaseScope = parentScope,
        ioDispatcher = ioDispatcher,
        report = ::appendToConsole,
        mayLoadChangedCode = runGate::mayLoadChangedCode,
    )

    /**
     * What the center shows, which every selection of a type or a Scene goes through.
     */
    public val selection: SelectionController = SelectionController(
        blockTypes = blockTypes,
        sceneEditing = sceneEditing,
        sceneOf = { name -> _resources.value[ResourceGroup.SCENES].orEmpty().firstOrNull { SceneStore.nameOf(it.file) == name } },
        scope = scope,
    )

    /**
     * Where Creator's own writes and the watcher's changes are routed to the parts that follow them.
     */
    private val changes = ProjectChanges(
        scope = scope,
        scanResources = ::scanResourcesNow,
        sceneView = SceneViewFollowers(
            onScenesChanged = sceneEditing::onScenesChanged,
            onSceneRenamed = { oldName, newName ->
                val file = scenes.fileOf(newName)
                sceneEditing.onSceneRenamed(oldName, ProjectResource(ResourceGroup.SCENES, file, file.relativeTo(project.rootDirectory).invariantSeparatorsPath))
            },
            onScenesChangedOnDisk = sceneEditing::onScenesChangedOnDisk,
            markOutdated = sceneEditing::markOutdated,
        ),
        regenerate = { blockTypes?.regenerate() },
        onCodeChanged = playing::onCodeChanged,
        refreshGit = git::refresh,
        outside = OutsideFollowers(
            refreshFormatStatus = {
                format.refresh()
                optInOffer?.refresh()
            },
            reloadTypes = { blockTypes?.reloadFromDisk() },
            refreshProjectUpgrade = ::refreshProjectUpgrade,
            onModulesChanged = entryPoints::onBuildFilesChanged,
            onEntryPointSettingsChanged = entryPoints::onSettingsChanged,
            refreshScreenplay = ::refreshScreenplay,
            onDocumentsChanged = { commands.context.documents.onChangedOutside() },
            reportMissingReferences = { missingReferences.onChangedOutside() },
            countChange = { changedOutside.record() },
        ),
    )

    /**
     * Every change to the project goes through here, so that it can be undone, and the AI can make it too.
     */
    public val commands: CommandExecutor = CommandExecutor(
        context = CommandContext(
            project = project,
            console = ProjectConsole(console, ::appendToConsole),
            blockTypes = blockTypes,
            git = git,
            scenes = scenes,
            runner = WorkspaceRunner(
                sessions = playing.sessions,
                startSession = playing::start,
                playTargets = playing.playTargets::refresh,
                builds = tasks,
                console = consoleLog,
                classpathFile = SessionInitScript.buildClasspathFileOf(project.rootDirectory),
                rootDirectory = project.rootDirectory,
                tools = playing.tools,
                toolsByName = { tasks.awaitEntryPoints()?.tools?.associateBy { it.nameIn(project.rootDirectory) } },
            ),
            ioDispatcher = ioDispatcher,
            scannedFiles = ScannedFiles.of(_resources::value, rescan = changes::rescanResources),
            buildFiles = object : ProjectBuildFiles {
                override fun current() = _projectUpgrade.value

                override fun onUpgraded() {
                    entryPoints.onBuildFilesChanged()
                    refreshProjectUpgrade()
                }

                override val targets = files.targets

                override val optIn = optInOffer?.optIn
            },
            rejectChanges = { folder.rejection() ?: (format.status.value as? ProjectFormatStatus.ReadOnly)?.toRejection() },
            handWrittenActorTypes = sceneEditing.actorTypes,
            myBlocks = blockTypeSetup?.myBlocks ?: MyBlocksLibrary.default(),
        ),
        scope = scope,
        onRejected = { appendToConsole(ConsoleEntry.Status(it.reason, isError = true, arguments = it.arguments)) },
        onSceneChanges = changes::onSceneChanges,
    ).also { runGate.attach(it.runApprovals) }
    private val wordFollower: KotlinWordFollower = KotlinWordFollower(commands, scope)

    /** Creates what the sidebar names in place. */
    public val creation: WorkspaceCreation = WorkspaceCreation(commands, selection)
    private val aiStepNumbering = AiStepNumbering(project.rootDirectory, commands, scope, ioDispatcher)

    /** Emits whenever the watcher finds files changed outside Kubriko Creator, which the health checks and the map read. */
    private val changedOutside = OutsideChanges()

    /** How many times files changed on disk since the project opened, outside Creator's own writes ([OutsideChanges]). */
    public val outsideChanges: StateFlow<Int> get() = changedOutside.count

    /**
     * What about the project is worth a look, for the sidebar, the editors, and the Game map.
     */
    public val health: ProjectHealth = ProjectHealth.of(blockTypes, resources, commands, changedOutside.changes, scope, ioDispatcher, ::reportUnexpectedProblem)

    /** The AI panel's Game map, computed only while it is shown. */
    public val gameMap: GameMapState = GameMapState.of(blockTypes, resources, scenes, commands, changedOutside.changes, health.findings, scope, ::reportUnexpectedProblem)

    /**
     * The assistant's one offer to write the screenplay of a game that has none.
     */
    public val screenplayOffer: ScreenplayOffer = ScreenplayOffer(project.rootDirectory, commands.context.screenplay.current, commands.context.screenplay.revision, scope, ioDispatcher)

    private val isScanned = MutableStateFlow(false)
    private val isProjectRead = combine(isScanned, blockTypes?.isLoaded ?: isScanned, commands.context.screenplay.revision) { isScanned, areTypesLoaded, pagesRevision ->
        isScanned && areTypesLoaded && pagesRevision > 0
    }.stateIn(scope, SharingStarted.Eagerly, false)

    /** Which of the sidebar's folders are open, as the user left them on this computer. */
    public val sidebarExpansion: SidebarFolderExpansion = SidebarFolderExpansion(
        rootDirectory = project.rootDirectory,
        scope = scope,
        ioDispatcher = ioDispatcher,
        folderMoves = commands.context.folderMoves,
        isProjectRead = isProjectRead,
    )

    /** Which folders of the custom Events' own list are open, as the user left them on this computer. */
    public val customEventsExpansion: SidebarFolderExpansion = SidebarFolderExpansion(
        rootDirectory = project.rootDirectory,
        scope = scope,
        ioDispatcher = ioDispatcher,
        folderMoves = commands.context.folderMoves,
        isProjectRead = isProjectRead,
        fileName = SidebarFolderExpansion.CUSTOM_EVENTS_FILE_NAME,
    )
    private val lastPlace = LastPlace(project.rootDirectory, selection, sceneEditing, isProjectRead, ::hasFileOf, scope, ioDispatcher)

    /** The side panel the project was left with on this computer. */
    public val lastPanel: LastPanel = LastPanel(project.rootDirectory, scope, ioDispatcher)
    private val missingReferences = MissingReferencesReport.of(blockTypes, resources, commands, scope, ::appendToConsole, ::reportUnexpectedProblem)

    private val watching = files.startWatching(::onProjectChanged, folder::onRootPresence)

    init {
        scope.launch {
            for (haveTypesChanged in savedTypeBatches) changes.onTypesSaved(haveTypesChanged)
        }
        changes.refreshResources()
        scope.launch { merge(commands.context.documents.structureRevision.drop(1), commands.context.filesRevision.drop(1)).collect { changes.refreshResources() } }
        scope.launch { commands.context.spriteFolders.state.collect { changes.onSpriteSheets(it.sheets) } }
        changes.followSpriteImageWrites(commands.context.spriteImagesRevision)
        refreshScreenplay()
        refreshProjectUpgrade()
        blockTypes?.let { types ->
            scope.launch {
                combine(types.actorTypes, _resources, commands.context.spriteFolders.state.map { it.sheets }.distinctUntilChanged()) { _, _, _ -> }.collect { sceneEditing.onActorTypesChanged() }
            }
        }
    }

    /**
     * Brings Kubriko Creator up to date with files that changed on disk, whoever changed them; the resource tree is
     * built from [snapshot], the files as the watcher found them, if it is given.
     */
    internal fun onProjectChanged(changes: Set<ProjectChange>, snapshot: ProjectSnapshot? = null): Unit = this.changes.onProjectChanged(changes, snapshot)

    private fun hasFileOf(selection: WorkspaceSelection): Boolean = when (selection) {
        is WorkspaceSelection.Page -> selection.name in commands.context.screenplay.current.value
        is WorkspaceSelection.Document -> _resources.value[ResourceGroup.DOCUMENTS].orEmpty().any { it.relativePath == selection.path }
        is WorkspaceSelection.Sprite -> selection.path in SpriteFiles.of(_resources.value).paths
        else -> true
    }

    private fun refreshScreenplay() {
        scope.launch(ioDispatcher) { commands.context.screenplay.refresh() }
    }

    /**
     * Checks the template files again, recording the new template version if they were upgraded by hand, and where the
     * game can be played, which they decide. A project that may not be changed is offered no upgrade, and one without types
     * is looked at for where they could join.
     */
    internal fun refreshProjectUpgrade() {
        optInOffer?.refresh() ?: scope.launch { withContext(ioDispatcher) { OptInSteps(project.rootDirectory).take() }.forEach { (step, path) -> appendToConsole(ConsoleEntry.Status(step, isError = true, arguments = listOf(path))) } }
        playing.playTargets.startRefresh()
        upgradeRefresh.request()
    }

    /**
     * Scans the resource tree from [snapshot], unless one of Creator's own writes came after it was taken, whose change
     * the watcher would then never report, or by walking the project.
     */
    private suspend fun scanResourcesNow(snapshot: ProjectSnapshot?) {
        val scannedAt = files.ownWrites.generation
        val currentSnapshot = snapshot?.takeIf { it.ownWriteGeneration == scannedAt }
        var spriteSheets = emptyMap<String, SpriteSheet>()
        val (resources, layout) = withContext(ioDispatcher) {
            spriteSheets = commands.context.refreshKeptFiles()
            files.scanResources(project.rootDirectory, currentSnapshot).let { resources ->
                resources to ProjectLayout.of(project.rootDirectory, resources, generatedPath, sceneHome, currentSnapshot, commands.context.audioFolders.folders())
            }
        }
        commands.context.documents.refresh(resources[ResourceGroup.DOCUMENTS].orEmpty().map { it.relativePath }, scannedAt)
        _resources.value = resources
        _layout.value = layout
        isScanned.value = true
        changes.onSpriteSheetsScanned(spriteSheets, commands.context.spriteFolders.state.value.sheets)
        // After the new resources are in, so that Scenes outside the Scenes folder are found too.
        withContext(ioDispatcher) { scenes.refresh() }
    }

    /** Opens the Scene again, or loads the changes it waits for the user to allow, approving them. */
    public fun reloadScene(): Unit = runGate.approvingCurrent(sceneEditing::reload)

    /**
     * Says in the console that something failed that nothing expected to, naming the exception.
     */
    public fun reportUnexpectedProblem(exception: Throwable) {
        appendToConsole(ConsoleEntry.Status(WorkspaceStatus.UNEXPECTED_PROBLEM, isError = true, arguments = listOf(exception.toString())))
    }

    /** Notes that Creator is about to close because what it shows keeps throwing ([LastPlace.onGivingUp]). */
    public fun onGivingUp(): Unit = lastPlace.onGivingUp()

    /** Empties the workspace console. */
    public fun clearConsole(): Unit = consoleLog.clear()

    private fun appendToConsole(entry: ConsoleEntry) = consoleLog.append(entry)

    /**
     * Stops everything the workspace runs ([closeWorkspace]), refusing new changes at once, once the changes already
     * requested are made ([CLOSE_COMMANDS_TIMEOUT_IN_MILLISECONDS]), the game is gone ([CLOSE_GAME_TIMEOUT_IN_MILLISECONDS];
     * a game outliving it is killed as Creator exits), and a failed write had [CLOSE_WRITE_TIMEOUT_IN_MILLISECONDS] to
     * succeed on a retry.
     *
     * @return The job that finishes closing it, for an app that is quitting to wait for.
     */
    public fun close(): Job {
        selection.openEdits.commitAll()
        lastPlace.stopFollowing()
        watching.close()
        sceneEditing.dispose()
        return parentScope.launch(start = CoroutineStart.UNDISPATCHED) { closeWorkspace(commands, playing, blockTypes.takeUnless { folder.isGone.value }, listOf(entryPoints::flush, playing.playTargets::flush, sidebarExpansion::flush, customEventsExpansion::flush, lastPlace::flush, lastPanel::flush), scope, processes, ioDispatcher) }
    }
}
