/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.WritersRoomRequest
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.DefinitionKinds
import com.pandulapeter.kubrikoCreator.actors.GameStart
import com.pandulapeter.kubrikoCreator.actors.Storylines
import com.pandulapeter.kubrikoCreator.ai.assistant.AssistantController
import com.pandulapeter.kubrikoCreator.commands.AiStep
import com.pandulapeter.kubrikoCreator.commands.screenplay.unusedImagesOf
import com.pandulapeter.kubrikoCreator.mcp.McpController
import com.pandulapeter.kubrikoCreator.mcp.McpServerState
import com.pandulapeter.kubrikoCreator.mcp.clients.AiClientsController
import com.pandulapeter.kubrikoCreator.project.ProjectFormatStatus
import com.pandulapeter.kubrikoCreator.project.ProjectResource
import com.pandulapeter.kubrikoCreator.project.ResourceGroup
import com.pandulapeter.kubrikoCreator.sceneRuntime.SceneEditingState
import com.pandulapeter.kubrikoCreator.template.TemplateUpgrade
import com.pandulapeter.kubrikoCreator.ui.assistant.StartingTheWritersRoom
import com.pandulapeter.kubrikoCreator.ui.code.CodeCenter
import com.pandulapeter.kubrikoCreator.ui.components.AnimatedSidePanel
import com.pandulapeter.kubrikoCreator.ui.components.LocalIsAiEnabled
import com.pandulapeter.kubrikoCreator.ui.components.PanelLayout
import com.pandulapeter.kubrikoCreator.ui.components.PanelRow
import com.pandulapeter.kubrikoCreator.ui.components.PanelSplitter
import com.pandulapeter.kubrikoCreator.ui.components.PanelWidths.Panel
import com.pandulapeter.kubrikoCreator.ui.components.rememberPanelWidth
import com.pandulapeter.kubrikoCreator.ui.components.sidePanel
import com.pandulapeter.kubrikoCreator.ui.gameMap.GameMapCenter
import com.pandulapeter.kubrikoCreator.ui.git.RefreshingGitOnWindowFocus
import com.pandulapeter.kubrikoCreator.ui.screenplay.OpenMarkdown
import com.pandulapeter.kubrikoCreator.ui.screenplay.dispatchTelling
import com.pandulapeter.kubrikoCreator.ui.screenplay.markdownCreationOf
import com.pandulapeter.kubrikoCreator.ui.screenplay.markdownEditOf
import com.pandulapeter.kubrikoCreator.ui.screenplay.rememberMarkdownIdentity
import com.pandulapeter.kubrikoCreator.ui.screenplay.rememberOpenMarkdown
import com.pandulapeter.kubrikoCreator.ui.screenplay.rememberPageImageAdder
import com.pandulapeter.kubrikoCreator.ui.screenplay.rememberPageLinks
import com.pandulapeter.kubrikoCreator.ui.settings.ProjectSettingsPage
import com.pandulapeter.kubrikoCreator.ui.sprites.rememberSpriteEditing
import com.pandulapeter.kubrikoCreator.workspace.SessionState
import com.pandulapeter.kubrikoCreator.workspace.WorkspaceController
import com.pandulapeter.kubrikoCreator.workspace.WorkspaceSelection
import com.pandulapeter.kubrikoCreator.workspace.captureGameScreen
import com.pandulapeter.kubrikoCreator.workspace.toRejection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.File

/**
 * An open project: the toolbar, the sidebar with the project's contents, the editor of what is selected, and the console.
 *
 * @param panelLayout The side panels' widths, which the user drags at their edges.
 * @param writersRoom The idea the project was just created from, which its writers' room starts from.
 */
@Composable
internal fun WorkspaceScreen(
    controller: WorkspaceController,
    uiState: WorkspaceUiState,
    mcp: McpController,
    aiClients: AiClientsController,
    assistant: AssistantController,
    panelLayout: PanelLayout,
    onOpenProject: (File) -> Unit,
    onCloseProject: () -> Unit,
    onOpenSettings: () -> Unit,
    writersRoom: WritersRoomRequest? = null,
) {
    StartingTheWritersRoom(writersRoom, uiState::showAssistant, assistant::startWritersRoom)
    KeepingTheOpenPanel(uiState, controller.lastPanel, awaitConversation = { assistant.currentChat.first { it != null } })
    WorkspaceLocals(
        commands = controller.commands,
        selection = controller.selection,
        blockTypes = controller.blockTypes,
        resources = controller.resources,
        layout = controller.layout,
        health = controller.health.findings,
        outsideChanges = controller.outsideChanges,
        creation = controller.creation,
        assistant = assistant,
        uiState = uiState,
    ) {
        WorkspaceContent(
            controller = controller,
            uiState = uiState,
            mcp = mcp,
            aiClients = aiClients,
            assistant = assistant,
            panelLayout = panelLayout,
            onOpenProject = onOpenProject,
            onCloseProject = onCloseProject,
            onOpenSettings = onOpenSettings,
        )
    }
}

@Composable
private fun WorkspaceContent(
    controller: WorkspaceController,
    uiState: WorkspaceUiState,
    mcp: McpController,
    aiClients: AiClientsController,
    assistant: AssistantController,
    panelLayout: PanelLayout,
    onOpenProject: (File) -> Unit,
    onCloseProject: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val isAiEnabled = LocalIsAiEnabled.current
    val resources by controller.resources.collectAsState()
    val sessionState by controller.playing.sessionState.collectAsState()
    val blockTypes = controller.blockTypes?.types?.collectAsState()?.value.orEmpty()
    val selection = shownSelectionOf(controller.selection, controller.blockTypes)
    val selectedBlockTypeName = (selection as? WorkspaceSelection.BlockType)?.name
    val selectedBlockType = selectedBlockTypeName?.let { name -> blockTypes.firstOrNull { it.name == name } ?: controller.blockTypes?.get(name) }
    val sceneEditing by controller.sceneEditing.state.collectAsState()
    val mcpState by mcp.state.collectAsState()
    val assistantAttention = rememberAssistantAttention(assistant.isWorking, assistant.chats, controller.commands.context.questions)
    val aiSteps by controller.commands.aiSteps.collectAsState()
    val followedAiStep = rememberFollowedAiStep(aiSteps, LocalAiActivitySettings.current.followDelayInMillis)
    val shownAiStep = shownAiStep(followedAiStep, uiState.revisitedAiStep, aiSteps.newestChange()?.id)?.takeIf { isAiEnabled }
    val projectUpgrade = controller.projectUpgrade.collectAsState().value as? TemplateUpgrade.Needed
    val sidebarDragState = rememberSidebarDragState(controller.commands, controller.creation)
    val sceneNames = remember(resources) { sceneNamesOf(resources) }
    val openSceneName = (selection as? WorkspaceSelection.Scene)?.name
    val markdown = rememberOpenMarkdown(controller.commands.context, controller.selection, selection)
    ReopeningOnceOptedIn(controller.optInOffer) { onOpenProject(controller.project.rootDirectory) }
    WorkspaceDialogsOf(controller = controller, uiState = uiState, projectUpgrade = projectUpgrade)
    FollowingAiSteps(followedAiStep, selection, uiState, isLeaveGuarded = { controller.selection.isLeaveGuarded }, onFollow = controller.selection::follow)
    RefreshingGitOnWindowFocus(controller.git::refresh)
    UserAttentionRequest(isNeeded = assistantAttention == AssistantAttention.NEEDS_ANSWER)
    var columnHeight by remember { mutableStateOf(0.dp) }
    val density = LocalDensity.current
    Box(
        modifier = Modifier.fillMaxSize(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .onSizeChanged { columnHeight = with(density) { it.height.toDp() } }
                .historyShortcutTarget()
                .searchShortcuts(uiState)
                .onKeyEvent(LocalHistoryKeys.current),
        ) {
            WorkspaceToolbarOf(
                controller = controller,
                uiState = uiState,
                sessionState = sessionState,
                isAiConnected = mcpState is McpServerState.Running,
                assistantAttention = assistantAttention,
                onOpenSettings = onOpenSettings,
            )
            HorizontalDivider()
            WorkspaceNoticesOf(controller, uiState, aiSteps, projectUpgrade, onOpenProject, onCloseProject)
            val shownPanel = uiState.openPanel?.takeIf { it != SidePanel.AI || isAiEnabled }
            BoxWithConstraints(
                modifier = Modifier.fillMaxWidth().weight(1f),
            ) {
                val row = PanelRow(maxWidth, panelsInRow = if (shownPanel != null) 2 else 1)
                val sidebarWidth = rememberPanelWidth(Panel.SIDEBAR, panelLayout)
                Row(Modifier.fillMaxSize()) {
                    ProjectSidebar(
                        modifier = Modifier.sidePanel(sidebarWidth.widthIn(row)),
                        resources = resources,
                        folderGroups = rememberFolderTreeGroupsOf(controller.blockTypes, controller.layout, controller.commands.context.screenplay, blockTypes, selectedBlockTypeName, sceneNames, openSceneName, selection),
                        folderActions = rememberFolderTreeActions(controller.creation, controller.commands, controller.selection, uiState),
                        dragState = sidebarDragState,
                        documentActions = rememberDocumentActions(controller.creation, controller.commands, controller.selection, uiState),
                        resourceActions = rememberResourceActions(controller.commands, controller.selection, uiState.spriteEditor),
                        fileActions = rememberFileActions(controller.creation, controller.commands, uiState),
                        selection = selection,
                        layout = controller.layout.collectAsState().value,
                        gameModule = controller.entryPoints.entryPoints.collectAsState().value?.chosenDesktop?.modulePath?.let(::moduleFolderOf),
                        virtualFolders = collectVirtualFoldersOf(controller.commands.context),
                        folderExpansion = controller.sidebarExpansion,
                        flashedName = shownAiStep?.step?.sidebarName(),
                        flashKey = shownAiStep?.flashKey,
                        filter = uiState.sidebarFilter,
                        newItemRequest = uiState.newItemRequest,
                        findable = rememberSidebarFindable(blockTypes, vocabularyOf(controller.blockTypes)),
                    )
                    PanelSplitter(sidebarWidth, row)
                    WorkspaceCenterOf(
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        controller = controller,
                        uiState = uiState,
                        selection = selection,
                        sceneEditing = sceneEditing,
                        blockTypes = blockTypes,
                        resources = resources,
                        sceneNames = sceneNames,
                        shownAiStep = shownAiStep,
                        sidebarDragState = sidebarDragState,
                        panelLayout = panelLayout,
                        markdown = markdown,
                    )
                    WorkspaceSidePanel(
                        panel = shownPanel,
                        controller = controller,
                        uiState = uiState,
                        mcp = mcp,
                        aiClients = aiClients,
                        assistant = assistant,
                        aiSteps = aiSteps,
                        openSceneName = openSceneName,
                        selectedBlockType = selectedBlockType,
                        sessionState = sessionState,
                        panelLayout = panelLayout,
                        row = row,
                    )
                }
            }
            WorkspaceConsoleOf(controller, uiState, assistant, panelLayout, columnHeight)
        }
        SidebarDragPreview(sidebarDragState, blockTypes, resources, controller.commands.context)
    }
}

@Composable
private fun WorkspaceConsoleOf(
    controller: WorkspaceController,
    uiState: WorkspaceUiState,
    assistant: AssistantController,
    panelLayout: PanelLayout,
    availableHeight: Dp,
) = WorkspaceConsole(
    lines = controller.console,
    onClear = {
        controller.clearConsole()
        uiState.assistantDrafts.forgetProblem()
    },
    panelLayout = panelLayout,
    availableHeight = availableHeight,
    expansion = uiState.consoleExpansion,
    isGameWaiting = controller.playing.isGameWaitingForApproval.collectAsState().value or (controller.playing.gameStartWait.collectAsState().value != null),
    onRunWaitingGame = controller.playing::runWaitingCode,
    problemActions = rememberConsoleProblemActions(uiState, controller.selection, controller.blockTypes?.codeLocation, controller.project.rootDirectory, assistant.currentChat, controller::reportUnexpectedProblem),
    story = controller.playing.story,
)

@Composable
private fun WorkspaceToolbarOf(
    controller: WorkspaceController,
    uiState: WorkspaceUiState,
    sessionState: SessionState,
    isAiConnected: Boolean,
    assistantAttention: AssistantAttention,
    onOpenSettings: () -> Unit,
) {
    val isBuilding = controller.runningBuilds.collectAsState().value > 0
    val onHistoryStep = { isUndo: Boolean -> uiState.spriteEditor.step(isUndo, controller.commands) }
    val statesSetting = LocalStatesSetting.current
    LaunchedEffect(controller, statesSetting.isShown) { controller.playing.showStates(statesSetting.isShown) }
    val onPanelToggled = { panel: SidePanel -> if (uiState.togglePanel(panel)) controller.git.refresh() }
    RegisterWorkspaceActions(uiState, sessionState, isBuilding, controller.commands.history, onHistoryStep, onPanelToggled, onPlay = controller.playing::play, onStop = controller.playing::stop)
    WorkspaceToolbar(
        sessionState = sessionState,
        isBuilding = isBuilding,
        history = controller.commands.history,
        onUndo = { onHistoryStep(true) },
        onRedo = { onHistoryStep(false) },
        editorHistory = uiState.spriteEditor,
        gitState = controller.git.state,
        isAiConnected = isAiConnected,
        assistantAttention = assistantAttention,
        openPanel = uiState.openPanel,
        onPanelToggled = onPanelToggled,
        playTargets = controller.playing.playTargets.targets.collectAsState().value,
        onPlayTargetsOpened = controller.playing.playTargets::startRefresh,
        onPlayTargetChosen = controller.playing.playTargets::choose,
        entryPoints = controller.entryPoints.entryPoints.collectAsState().value,
        onEntryPointChosen = controller.entryPoints::choose,
        runningTools = controller.playing.tools.running.collectAsState().value,
        onRunTool = controller.playing.tools::run,
        onStopTool = controller.playing.tools::stop,
        onPlay = controller.playing::play,
        onStop = controller.playing::stop,
        onOpenProjectSettings = { uiState.showProjectSettings() },
        onOpenTargets = { uiState.showProjectSettings(ProjectSettingsPage.TARGETS) },
        statesSetting = statesSetting,
        beats = Storylines.beatNamesByStoryline(controller.blockTypes?.types?.collectAsState()?.value.orEmpty()),
        onSetUpMoreDevices = { kind -> uiState.setUpMoreDevices(kind, controller.playing::openAndroidEmulatorGuide) },
        onOpenSettings = onOpenSettings,
    )
}

/**
 * Hands the bars under the toolbar what they show and do from [controller].
 */
@Composable
private fun WorkspaceNoticesOf(
    controller: WorkspaceController,
    uiState: WorkspaceUiState,
    aiSteps: List<AiStep>,
    projectUpgrade: TemplateUpgrade.Needed?,
    onOpenProject: (File) -> Unit,
    onCloseProject: () -> Unit,
) = WorkspaceNotices(
    uiState = uiState,
    aiSteps = aiSteps,
    gameStartWait = controller.playing.gameStartWait.collectAsState().value,
    isGamePlaying = (controller.playing.sessionState.collectAsState().value as? SessionState.Starting)?.isReplacing == true,
    onPlayNow = controller.playing::runWaitingCode,
    onPlayOnceAssistantIsDone = controller.playing::playOnceAssistantIsDone,
    onStop = controller.playing::stop,
    goneFolder = controller.project.rootDirectory.takeIf { controller.isFolderGone.collectAsState().value },
    onOpenProject = onOpenProject,
    onCloseProject = onCloseProject,
    readOnlyReason = (controller.formatStatus.collectAsState().value as? ProjectFormatStatus.ReadOnly)?.toRejection(),
    isUpgradeNeeded = projectUpgrade != null,
    optInOffer = controller.optInOffer,
    onReopenProject = { onOpenProject(controller.project.rootDirectory) },
    generatedFiles = rememberGeneratedFilesChangedByHand(controller.blockTypes, controller.commands),
)

/**
 * Hands the workspace's dialogs what they show and do from [controller].
 */
@Composable
private fun WorkspaceDialogsOf(
    controller: WorkspaceController,
    uiState: WorkspaceUiState,
    projectUpgrade: TemplateUpgrade.Needed?,
) = WorkspaceDialogs(
    uiState = uiState,
    projectUpgrade = projectUpgrade,
    optInOffer = controller.optInOffer,
    rootDirectory = controller.project.rootDirectory,
    blockTypes = controller.blockTypes?.types,
    customEvents = controller.blockTypes?.customEvents,
    cast = controller.blockTypes?.cast,
    conversations = controller.blockTypes?.definitions(DefinitionKinds.CONVERSATIONS),
    words = controller.blockTypes?.words,
    resources = controller.resources,
    pageNames = controller.commands.context.screenplay.current,
    scenes = controller.scenes,
    targets = controller.targets,
    entryPoints = controller.entryPoints.entryPoints,
    history = controller.commands.history,
    gitState = controller.git.state,
    onCommand = controller.commands::dispatch,
    usagesOf = controller.commands::usagesOf,
    unusedImagesOf = { page -> withContext(Dispatchers.IO) { controller.commands.context.unusedImagesOf(page) } },
    onConfirmed = controller.commands::dispatch,
    codeConversionOf = controller.commands::codeConversionOf,
    validate = controller.commands::validate,
    iosSimulatorOptions = controller.playing.iosSimulatorSetup::options,
    createIosSimulator = controller.playing.iosSimulatorSetup::create,
    selection = controller.selection,
    onPlayFrom = controller.playing::play,
)

/**
 * The side panel at the end of the workspace's row, if one is open, sliding in as it opens and fading as another takes
 * its place.
 */
@Composable
private fun WorkspaceSidePanel(
    panel: SidePanel?,
    controller: WorkspaceController,
    uiState: WorkspaceUiState,
    mcp: McpController,
    aiClients: AiClientsController,
    assistant: AssistantController,
    aiSteps: List<AiStep>,
    openSceneName: String?,
    selectedBlockType: BlockTypeDefinition?,
    sessionState: SessionState,
    panelLayout: PanelLayout,
    row: PanelRow,
) = AnimatedSidePanel(panel) { shown ->
    when (shown) {
        SidePanel.AI -> WorkspaceAiSidePanel(
            uiState = uiState,
            mcp = mcp,
            aiClients = aiClients,
            assistant = assistant,
            acceptsImages = assistant.acceptsImages,
            console = controller.console,
            aiSteps = aiSteps,
            openSceneName = openSceneName,
            selectedBlockType = selectedBlockType,
            sessionState = sessionState,
            onTypeSelected = { controller.selection.selectType(it) },
            onSceneSelected = { controller.selection.openScene(it) },
            onPageSelected = controller.selection::openPage,
            onDocumentSelected = controller.selection::openDocument,
            onCustomEventSelected = controller.selection::openCustomEvents,
            onCastMemberSelected = controller.selection::openCast,
            onGameMapSelected = controller.selection::openGameMap,
            captureScreen = controller::captureGameScreen,
            width = rememberPanelWidth(Panel.AI, panelLayout),
            screenplayOffer = controller.screenplayOffer,
            questions = controller.commands.context.questions,
            row = row,
        )
        SidePanel.VERSION_CONTROL -> WorkspaceGitSidePanel(
            gitState = controller.git.state,
            rootDirectory = controller.project.rootDirectory,
            screenplayRevision = controller.commands.context.screenplay.revision,
            onCommand = controller.commands::dispatch,
            onCancelSigning = controller.git::cancelSigning,
            commitDraft = uiState.commitDraft,
            width = rememberPanelWidth(Panel.VERSION_CONTROL, panelLayout),
            row = row,
        )
        SidePanel.SEARCH -> WorkspaceSearchSidePanel(controller.commands, controller.selection, controller.outsideChanges, uiState, rememberPanelWidth(Panel.SEARCH, panelLayout), row)
    }
}

/**
 * Hands the workspace's center what it shows and does from [controller].
 */
@Composable
private fun WorkspaceCenterOf(
    modifier: Modifier,
    controller: WorkspaceController,
    uiState: WorkspaceUiState,
    selection: WorkspaceSelection,
    sceneEditing: SceneEditingState,
    blockTypes: List<BlockTypeDefinition>,
    resources: Map<ResourceGroup, List<ProjectResource>>,
    sceneNames: List<String>,
    shownAiStep: ShownAiStep?,
    sidebarDragState: SidebarDragState,
    panelLayout: PanelLayout,
    markdown: OpenMarkdown?,
) = WorkspaceCenter(
    modifier = modifier,
    selection = selection,
    typeEditorIdentity = controller.blockTypes?.selectionIdentity?.collectAsState()?.value ?: 0,
    sceneEditing = sceneEditing,
    blockTypes = blockTypes,
    vocabulary = vocabularyOf(controller.blockTypes),
    resources = resources,
    sceneNames = sceneNames,
    sceneDescriptions = controller.scenes.descriptions.current.collectAsState().value,
    changedByHand = controller.blockTypes?.changedByHand?.collectAsState()?.value.orEmpty(),
    shownAiStep = shownAiStep,
    actorTypeDragState = sidebarDragState,
    panelLayout = panelLayout,
    onCommand = { invocation, onSuccess -> uiState.dispatch(invocation, onSuccess, controller.commands::dispatch) },
    currentBlockType = { controller.blockTypes?.get(it) },
    onCommandIfValid = controller.commands::dispatchIfValid,
    broughtBack = controller.commands.broughtBack,
    onTypeSelected = { controller.selection.selectType(it) },
    onPlayScene = { controller.playing.play(GameStart(scene = it)) },
    onReloadScene = controller::reloadScene,
    onCloseScene = controller.selection::clear,
    onSceneViewFailed = controller.sceneEditing::onViewFailed,
    onSceneViewShown = controller.sceneEditing::onViewShown,
    editorAttention = uiState.editorAttention,
    markdown = markdown,
    onSaveMarkdown = { text, onResult -> controller.commands.dispatchTelling(markdownEditOf(selection, text), onResult) },
    onPutBackMarkdown = { text, onResult -> controller.commands.dispatchTelling(markdownCreationOf(selection, text), onResult) },
    markdownLinks = rememberPageLinks(controller.commands.context, controller.selection, selection, markdown?.text, blockTypes, resources),
    markdownIdentity = rememberMarkdownIdentity(selection, controller.commands.context.movedFiles),
    onAddPageImage = rememberPageImageAdder(selection) { controller.commands.dispatch(it) },
    sprites = rememberSpriteEditing(controller.commands, controller.selection, uiState.spriteEditor, selection, resources),
    gameResources = remember(resources) { GameResources.of(controller.commands.context) },
    revealed = controller.selection.revealed.collectAsState().value,
    onUserInput = uiState.userActivity::onInput,
    story = uiState.story,
    customEventsExpansion = controller.customEventsExpansion,
    code = { path, codeModifier -> CodeCenter(path, uiState.code, controller.commands, controller.selection, controller.console, codeModifier) },
    gameMap = { GameMapCenter(controller.gameMap.gameMap, controller.selection, uiState.gameMapScroll, modifier = it) },
)
