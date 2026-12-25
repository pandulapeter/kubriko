/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.scenes

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.AudioFiles
import com.pandulapeter.kubrikoCreator.actors.CastMemberDefinition
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.commands.ActorsBroughtBack
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.project.SetDescription
import com.pandulapeter.kubrikoCreator.commands.scenes.DeleteScene
import com.pandulapeter.kubrikoCreator.commands.scenes.RemoveActor
import com.pandulapeter.kubrikoCreator.commands.scenes.SetSceneSettings
import com.pandulapeter.kubrikoCreator.sceneRuntime.SceneEditingState
import com.pandulapeter.kubrikoCreator.sceneRuntime.SceneLayerFilter
import com.pandulapeter.kubrikoCreator.sceneRuntime.SceneView
import com.pandulapeter.kubrikoCreator.scenes.SceneSettingsState
import com.pandulapeter.kubrikoCreator.ui.HealthFindingPlace
import com.pandulapeter.kubrikoCreator.ui.HealthHintsList
import com.pandulapeter.kubrikoCreator.ui.SidebarDragState
import com.pandulapeter.kubrikoCreator.ui.WriteDescriptionButton
import com.pandulapeter.kubrikoCreator.ui.components.ContextAction
import com.pandulapeter.kubrikoCreator.ui.components.DescriptionPreview
import com.pandulapeter.kubrikoCreator.ui.components.LocalSystemOpening
import com.pandulapeter.kubrikoCreator.ui.components.PanelLayout
import com.pandulapeter.kubrikoCreator.ui.components.PanelRow
import com.pandulapeter.kubrikoCreator.ui.components.PanelSplitter
import com.pandulapeter.kubrikoCreator.ui.components.PanelWidths.Panel
import com.pandulapeter.kubrikoCreator.ui.components.ProgressScreen
import com.pandulapeter.kubrikoCreator.ui.components.rememberPanelWidth
import com.pandulapeter.kubrikoCreator.ui.components.sidePanel
import com.pandulapeter.kubrikoCreator.ui.screenplay.LocalMentionedIn
import com.pandulapeter.kubrikoCreator.ui.screenplay.MentionedInRow
import kotlinx.coroutines.flow.Flow
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.assistant_prompt_describe_scene
import kubriko.creator.generated.resources.scene_preparing
import org.jetbrains.compose.resources.stringResource

/**
 * A Scene, edited inside Kubriko Creator's window: a header naming it, with what can be done with it, saying when its
 * classes are being built again after a change or couldn't be ([SceneHeader]), above the Scene itself and the inspector
 * of what is selected in it.
 * Every change is a command.
 *
 * @param actorTypes The project's block-built Actor types.
 * @param cast The members of the cast, which can be placed like a type, once.
 * @param managerTypes The project's block-built Manager types, whose Properties the Scene can give values to.
 * @param audioFiles The project's sound and music files, by their paths from `composeResources`.
 * @param description What the Scene is for.
 * @param broughtBack The Actors each undo or redo put back: one put back into this Scene is selected once the Scene
 *   shows it, unless it is the Scene settings.
 * @param onRename Renames the Scene, in the folder it is in, or returns why it can't be.
 * @param onViewFailed Called when the project's code threw while the view of the Scene was being created.
 * @param onViewShown Called once a view of the Scene has been on the screen for a while ([rememberSceneView]).
 * @param pictureHost Offered a picture of the Scene while it is shown.
 * @param highlight Actors to light up on the canvas and in the Actor list, as the AI changed them, or the user went
 *   to them (the first of which is selected).
 */
@Composable
internal fun SceneEditorPane(
    state: SceneEditingState.Open,
    onCommand: (Invocation<*>) -> Unit,
    actorTypeDragState: SidebarDragState,
    panelLayout: PanelLayout,
    actorTypes: List<ActorTypeDefinition>,
    cast: List<CastMemberDefinition>,
    managerTypes: List<ManagerTypeDefinition>,
    audioFiles: AudioFiles?,
    description: String?,
    broughtBack: Flow<ActorsBroughtBack>,
    onPlay: () -> Unit,
    onReload: () -> Unit,
    onClose: () -> Unit,
    onRename: (newName: String) -> Rejection?,
    onViewFailed: (exception: Throwable, olderRevision: Int?) -> Unit,
    modifier: Modifier = Modifier,
    onViewShown: (revision: Int) -> Unit = {},
    pictureHost: ScenePictureHost? = null,
    highlight: SceneHighlight? = null,
) = Column(
    modifier = modifier,
) {
    val selection = rememberSceneSelection(state, broughtBack, highlight)
    val managerTypeNames = remember(managerTypes) { managerTypes.mapTo(HashSet()) { it.name } }
    val flash = rememberSceneFlash(highlight)
    val view = rememberSceneView(state, onViewShown, onViewFailed) ?: return@Column ProgressScreen(stringResource(Res.string.scene_preparing, state.sceneName))
    SelectingRestoredActor(selection, view)
    var isActorListShown by remember { mutableStateOf(false) }
    val grid = LocalSceneGrid.current
    var isSnapping by remember(state.scene.file, grid.isSnappingByDefault) { mutableStateOf(grid.isSnappingByDefault) }
    var isSettingsShown by remember(state.scene.file) { mutableStateOf(false) }
    var layerFilter by remember(state.scene.file) { mutableStateOf(SceneLayerFilter()) }
    LaunchedEffect(view, layerFilter) {
        view.setLayerFilter(layerFilter)
        selection.keepOnly(view::isPickable)
    }
    val loadRevision by view.loadRevision.collectAsState()
    val edges = rememberSceneEdges(view)
    ShowingEmptySceneWhole(state.scene.file, view, edges)
    val selectedIds = remember(selection.selectedIds, loadRevision) { selection.selectedIds.filter { view.entryOf(it) != null } }
    val actions = remember(state.sceneName, view, selection, onCommand) { SceneEditorActions(state.sceneName, view, selection, onCommand) }
    val placeableTypes = remember(view, actorTypes, cast, managerTypeNames, loadRevision) {
        placeableActorTypesOf(view.handWrittenTypeIds, actorTypes, managerTypeNames, view.hasMarkers, placeableMembersOf(cast, actorTypes, view.entries))
    }
    SceneHeader(
        sceneName = state.sceneName,
        onRename = onRename,
        isOutdated = state.isOutdated,
        isWaitingForApproval = state.isWaitingForApproval,
        isUpdating = state.isUpdating,
        onZoom = view.viewportManager::multiplyScaleFactor,
        onZoomToFit = { view.showWhole(edges) },
        isActorListShown = isActorListShown,
        onActorListToggled = { isActorListShown = !isActorListShown },
        isSnapping = isSnapping,
        onSnappingToggled = { isSnapping = !isSnapping },
        sceneTools = {
            SceneToolsOf(view, placeableTypes, layerFilter, onLayerFilterChange = { layerFilter = it }) { actions.placeInView(it, grid.takeIf { isSnapping }) }
        },
        onPlay = onPlay,
        onReload = onReload,
        onOpenSettings = { isSettingsShown = true },
        onDelete = { onCommand(Invocation(DeleteScene, DeleteScene.Input(state.sceneName))) },
        onClose = onClose,
    )
    SceneDetails(state = state, description = description, onCommand = onCommand)
    HorizontalDivider()
    if (isSettingsShown) {
        SceneSettingsDialogOf(view = view, sceneName = state.sceneName, music = audioFiles?.music, onCommand = onCommand, onDismiss = { isSettingsShown = false })
    }
    val systemOpening = LocalSystemOpening.current
    state.problem?.let { problem -> InvalidSceneNotice(problem = problem, onOpenFile = { systemOpening.openFile(state.scene.file) }) }
    SceneEditorBody(
        state = state,
        view = view,
        selection = selection,
        selectedIds = selectedIds,
        actions = actions,
        actorTypes = actorTypes,
        cast = cast,
        managerTypes = managerTypes,
        managerTypeNames = managerTypeNames,
        placeableTypes = placeableTypes,
        audioFiles = audioFiles,
        edges = edges,
        isActorListShown = isActorListShown,
        isSnapping = isSnapping,
        panelLayout = panelLayout,
        actorTypeDragState = actorTypeDragState,
        pictureHost = pictureHost,
        flash = flash,
        onOpenSceneSettings = { isSettingsShown = true },
        onCommand = onCommand,
    )
}

/**
 * The Scene between the list of its Actors (while [isActorListShown]) and the inspector of the Actors [selectedIds].
 *
 * @param placeableTypes The types an Actor can be placed of.
 */
@Composable
private fun SceneEditorBody(
    state: SceneEditingState.Open,
    view: SceneView,
    selection: SceneSelection,
    selectedIds: List<String>,
    actions: SceneEditorActions,
    actorTypes: List<ActorTypeDefinition>,
    cast: List<CastMemberDefinition>,
    managerTypes: List<ManagerTypeDefinition>,
    managerTypeNames: Set<String>,
    placeableTypes: List<String>,
    audioFiles: AudioFiles?,
    edges: SceneEdges,
    isActorListShown: Boolean,
    isSnapping: Boolean,
    panelLayout: PanelLayout,
    actorTypeDragState: SidebarDragState,
    pictureHost: ScenePictureHost?,
    flash: SceneFlash?,
    onOpenSceneSettings: () -> Unit,
    onCommand: (Invocation<*>) -> Unit,
) {
    val grid = LocalSceneGrid.current
    val actorActions: @Composable (List<String>) -> List<ContextAction> = { actorIds -> sceneActorActions(actorIds, view, actions, managerTypeNames, duplicateOffset = grid.size) }
    val actorListWidth = rememberPanelWidth(Panel.SCENE_ACTORS, panelLayout)
    val inspectorWidth = rememberPanelWidth(Panel.SCENE_INSPECTOR, panelLayout)
    BoxWithConstraints(
        modifier = Modifier.fillMaxSize(),
    ) {
        val row = PanelRow(maxWidth, panelsInRow = if (isActorListShown) 2 else 1)
        Row(
            modifier = Modifier.fillMaxSize(),
        ) {
            if (isActorListShown) {
                SceneActorListPanel(
                    modifier = Modifier.sidePanel(actorListWidth.widthIn(row)),
                    view = view,
                    selection = selection,
                    selectedIds = selectedIds,
                    flash = flash,
                    managerTypeNames = managerTypeNames,
                    onOpenSceneSettings = onOpenSceneSettings,
                    rowActions = actorActions,
                )
                PanelSplitter(actorListWidth, row)
            }
            SceneCanvas(
                modifier = Modifier.weight(1f).fillMaxHeight(),
                view = view,
                actors = state.actors,
                previews = state.previews,
                isSceneReadable = state.problem == null,
                selectedIds = selectedIds,
                onSelectionChange = selection::select,
                onMove = actions::move,
                onTransform = actions::transform,
                onRemove = actions::remove,
                onDuplicate = { actorIds -> actions.duplicate(actorIds, offset = grid.size) },
                dragState = actorTypeDragState,
                grid = grid,
                isSnapping = isSnapping,
                menuActions = { target ->
                    if (target.actorIds.isNotEmpty()) {
                        actorActions(target.actorIds)
                    } else {
                        sceneSpaceActions(
                            placeableTypes = placeableTypes,
                            onPlace = { actions.placeAt(it, target.point, grid.takeIf { isSnapping }) },
                            onSelectAll = actions::selectAll,
                            onZoomToFit = { view.showWhole(edges) },
                            onOpenSceneSettings = onOpenSceneSettings,
                        )
                    }
                },
                pictureHost = pictureHost,
                edges = edges.takeIf { LocalSceneEdgesSetting.current.isShown },
                flash = flash,
                canPlace = { name -> actorTypes.none { it.name == name && it.isOnlyParent } },
                onPlace = actions::place,
            )
            PanelSplitter(inspectorWidth, row)
            SceneInspector(
                modifier = Modifier.sidePanel(inspectorWidth.widthIn(row)),
                view = view,
                sceneName = state.sceneName,
                selectedIds = selectedIds,
                actorTypes = actorTypes,
                cast = cast,
                managerTypes = managerTypes,
                audioFiles = audioFiles,
                newerLibraries = state.newerLibraries,
                onOpenSceneSettings = onOpenSceneSettings,
                onCommand = onCommand,
                onRemove = actions::remove,
                onDuplicate = { actorIds -> actions.duplicate(actorIds, offset = grid.size) },
            )
        }
    }
}

/**
 * The list of [view]'s Actors beside the Scene, following the Scene as it is loaded again: choosing one selects it and
 * centers the camera on it, and choosing the Scene settings opens them.
 */
@Composable
private fun SceneActorListPanel(
    view: SceneView,
    selection: SceneSelection,
    selectedIds: List<String>,
    flash: SceneFlash?,
    managerTypeNames: Set<String>,
    onOpenSceneSettings: () -> Unit,
    rowActions: @Composable (actorIds: List<String>) -> List<ContextAction>,
    modifier: Modifier = Modifier,
) {
    view.loadRevision.collectAsState().value
    SceneActorList(
        modifier = modifier,
        entries = view.entries,
        uncreatedIds = view.uncreatedIds,
        selectedIds = selectedIds,
        flash = flash,
        managerTypeNames = managerTypeNames,
        onSelect = { actorId ->
            when {
                view.isBackground(actorId) -> onOpenSceneSettings()
                view.entryOf(actorId)?.typeId in managerTypeNames -> selection.select(actorId)
                else -> {
                    selection.select(actorId)
                    view.centerOn(actorId)
                }
            }
        },
        onSelectionChange = selection::select,
        rowActions = rowActions,
    )
}

/**
 * What the header offers for the Actors of [view]: placing one of any Actor type, and the menu of the layers it draws
 * (while it draws any), following the Scene as it is loaded again.
 */
@Composable
private fun SceneToolsOf(
    view: SceneView,
    placeableTypes: List<String>,
    layerFilter: SceneLayerFilter,
    onLayerFilterChange: (SceneLayerFilter) -> Unit,
    onPlace: (actorTypeName: String) -> Unit,
) {
    view.loadRevision.collectAsState().value
    SceneAddActorButton(placeableTypes, onPlace)
    if (view.layerIndices.isNotEmpty()) SceneLayersButton(view.layerIndices, layerFilter, onLayerFilterChange)
}

/**
 * The Scene settings of [view]'s Scene in a dialog, following the Scene as it is loaded again.
 */
@Composable
private fun SceneSettingsDialogOf(
    view: SceneView,
    sceneName: String,
    music: List<String>?,
    onCommand: (Invocation<*>) -> Unit,
    onDismiss: () -> Unit,
) {
    view.loadRevision.collectAsState().value
    SceneSettingsDialog(
        settings = view.entries.getOrNull(SceneSettingsState.indexIn(view.entries)),
        music = music,
        onChange = { change -> onCommand(Invocation(SetSceneSettings, SetSceneSettings.Input(sceneName).change())) },
        onRestoreDefaults = { settings -> onCommand(Invocation(RemoveActor, RemoveActor.Input(sceneName, settings.id))) },
        onDismiss = onDismiss,
    )
}

/**
 * What the Scene is for, the pages mentioning it, and what about it is worth a look, under its header.
 */
@Composable
private fun SceneDetails(
    state: SceneEditingState.Open,
    description: String?,
    onCommand: (Invocation<*>) -> Unit,
) {
    DescriptionPreview(
        modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, bottom = 8.dp),
        name = state.sceneName,
        description = description,
        maximumLength = SetDescription.MAXIMUM_LENGTH,
        onDescriptionChange = { onCommand(Invocation(SetDescription, SetDescription.Input(scene = state.sceneName, description = it))) },
        action = { WriteDescriptionButton(prompt = stringResource(Res.string.assistant_prompt_describe_scene, state.sceneName)) },
    )
    MentionedInRow(
        modifier = Modifier.padding(start = 8.dp, end = 12.dp, bottom = 6.dp),
        path = LocalMentionedIn.current?.pathOf(state.scene.file),
    )
    HealthHintsList(
        modifier = Modifier.padding(start = 12.dp, end = 12.dp, bottom = 8.dp),
        place = HealthFindingPlace.Scene(state.sceneName),
    )
}
