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

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.AudioFiles
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.commands.ActorsBroughtBack
import com.pandulapeter.kubrikoCreator.commands.Invocation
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
import com.pandulapeter.kubrikoCreator.ui.components.Accent
import com.pandulapeter.kubrikoCreator.ui.components.AccentIcon
import com.pandulapeter.kubrikoCreator.ui.components.DescriptionPreview
import com.pandulapeter.kubrikoCreator.ui.components.IconActionButton
import com.pandulapeter.kubrikoCreator.ui.components.PanelLayout
import com.pandulapeter.kubrikoCreator.ui.components.PanelRow
import com.pandulapeter.kubrikoCreator.ui.components.PanelSplitter
import com.pandulapeter.kubrikoCreator.ui.components.PanelWidths.Panel
import com.pandulapeter.kubrikoCreator.ui.components.ProgressScreen
import com.pandulapeter.kubrikoCreator.ui.components.WithTooltip
import com.pandulapeter.kubrikoCreator.ui.components.openInSystemEditor
import com.pandulapeter.kubrikoCreator.ui.components.rememberPanelWidth
import com.pandulapeter.kubrikoCreator.ui.components.sidePanel
import com.pandulapeter.kubrikoCreator.ui.screenplay.LocalMentionedIn
import com.pandulapeter.kubrikoCreator.ui.screenplay.MentionedInRow
import kotlinx.coroutines.flow.Flow
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.action_close_scene
import kubriko.creator.generated.resources.action_delete_scene
import kubriko.creator.generated.resources.action_hide_scene_actors
import kubriko.creator.generated.resources.action_play_from_scene
import kubriko.creator.generated.resources.action_reload_scene
import kubriko.creator.generated.resources.action_show_scene_actors
import kubriko.creator.generated.resources.action_snap_to_grid
import kubriko.creator.generated.resources.action_stop_snapping_to_grid
import kubriko.creator.generated.resources.action_zoom_in
import kubriko.creator.generated.resources.action_zoom_out
import kubriko.creator.generated.resources.action_zoom_to_fit
import kubriko.creator.generated.resources.assistant_prompt_describe_scene
import kubriko.creator.generated.resources.ic_actor_type
import kubriko.creator.generated.resources.ic_close
import kubriko.creator.generated.resources.ic_delete
import kubriko.creator.generated.resources.ic_fit_screen
import kubriko.creator.generated.resources.ic_grid
import kubriko.creator.generated.resources.ic_play
import kubriko.creator.generated.resources.ic_refresh
import kubriko.creator.generated.resources.ic_scene
import kubriko.creator.generated.resources.ic_zoom_in
import kubriko.creator.generated.resources.ic_zoom_out
import kubriko.creator.generated.resources.scene_outdated
import kubriko.creator.generated.resources.scene_preparing
import kubriko.creator.generated.resources.scene_updating
import org.jetbrains.compose.resources.stringResource

/**
 * A Scene, edited inside Kubriko Creator's window: a header naming it, with the camera's zoom, saying when its classes
 * are being built again after a change or couldn't be, offering to play the game from it, to reload it, to delete it, and to close it, above the Scene itself and the inspector of what is selected in it.
 * Every change is a command.
 *
 * @param actorTypes The project's block-built Actor types.
 * @param managerTypes The project's block-built Manager types, whose Properties the Scene can give values to.
 * @param audioFiles The project's sound and music files, by their paths from `composeResources`.
 * @param description What the Scene is for.
 * @param broughtBack The Actors each undo or redo put back: one put back into this Scene is selected once the Scene
 *   shows it, unless it is the Scene settings.
 * @param onViewFailed Called when the project's code threw while the view of the Scene was being created.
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
    managerTypes: List<ManagerTypeDefinition>,
    audioFiles: AudioFiles?,
    description: String?,
    broughtBack: Flow<ActorsBroughtBack>,
    onPlay: () -> Unit,
    onReload: () -> Unit,
    onClose: () -> Unit,
    onViewFailed: (exception: Throwable, isShowingOlderClasses: Boolean) -> Unit,
    modifier: Modifier = Modifier,
    pictureHost: ScenePictureHost? = null,
    highlight: SceneHighlight? = null,
) = Column(
    modifier = modifier,
) {
    val selection = rememberSceneSelection(state, broughtBack, highlight)
    val managerTypeNames = remember(managerTypes) { managerTypes.mapTo(HashSet()) { it.name } }
    val flash = rememberSceneFlash(highlight)
    val view = rememberSceneView(state, onViewFailed) ?: return@Column ProgressScreen(stringResource(Res.string.scene_preparing, state.scene.name))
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
    val selectedIds = remember(selection.selectedIds, loadRevision) { selection.selectedIds.filter { view.entryOf(it) != null } }
    val actions = remember(state.sceneName, view, selection, onCommand) { SceneEditorActions(state.sceneName, view, selection, onCommand) }
    SceneHeader(
        sceneName = state.scene.name,
        isOutdated = state.isOutdated,
        isUpdating = state.isUpdating,
        onZoomIn = { view.viewportManager.multiplyScaleFactor(ZOOM_STEP) },
        onZoomOut = { view.viewportManager.multiplyScaleFactor(1f / ZOOM_STEP) },
        onZoomToFit = view::zoomToFit,
        isActorListShown = isActorListShown,
        onActorListToggled = { isActorListShown = !isActorListShown },
        isSnapping = isSnapping,
        onSnappingToggled = { isSnapping = !isSnapping },
        sceneTools = {
            SceneToolsOf(view, actorTypes, managerTypeNames, layerFilter, onLayerFilterChange = { layerFilter = it }) { actions.placeInView(it, grid.takeIf { isSnapping }) }
        },
        onPlay = onPlay,
        onReload = onReload,
        onDelete = { onCommand(Invocation(DeleteScene, DeleteScene.Input(state.sceneName))) },
        onClose = onClose,
    )
    SceneDetails(state = state, description = description, onCommand = onCommand)
    HorizontalDivider()
    if (isSettingsShown) {
        SceneSettingsDialogOf(view = view, sceneName = state.sceneName, music = audioFiles?.music, onCommand = onCommand, onDismiss = { isSettingsShown = false })
    }
    state.problem?.let { problem -> InvalidSceneNotice(problem = problem, onOpenFile = { openInSystemEditor(state.scene.file) }) }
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
                    flash = flash,
                    managerTypeNames = managerTypeNames,
                    onOpenSceneSettings = { isSettingsShown = true },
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
                pictureHost = pictureHost,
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
                managerTypes = managerTypes,
                audioFiles = audioFiles,
                onOpenSceneSettings = { isSettingsShown = true },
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
    flash: SceneFlash?,
    managerTypeNames: Set<String>,
    onOpenSceneSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    view.loadRevision.collectAsState().value
    SceneActorList(
        modifier = modifier,
        entries = view.entries,
        uncreatedIds = view.uncreatedIds,
        selectedIds = selection.selectedIds,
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
    )
}

/**
 * What the header offers for the Actors of [view]: placing one of any Actor type, and the menu of the layers it draws
 * (while it draws any), following the Scene as it is loaded again.
 */
@Composable
private fun SceneToolsOf(
    view: SceneView,
    actorTypes: List<ActorTypeDefinition>,
    managerTypeNames: Set<String>,
    layerFilter: SceneLayerFilter,
    onLayerFilterChange: (SceneLayerFilter) -> Unit,
    onPlace: (actorTypeName: String) -> Unit,
) {
    view.loadRevision.collectAsState().value
    val placeable = remember(view, actorTypes, managerTypeNames) { placeableActorTypesOf(view.handWrittenTypeIds, actorTypes, managerTypeNames, view.hasMarkers) }
    SceneAddActorButton(placeable, onPlace)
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

@Composable
private fun SceneHeader(
    sceneName: String,
    isOutdated: Boolean,
    isUpdating: Boolean,
    onZoomIn: () -> Unit,
    onZoomOut: () -> Unit,
    onZoomToFit: () -> Unit,
    isActorListShown: Boolean,
    onActorListToggled: () -> Unit,
    isSnapping: Boolean,
    onSnappingToggled: () -> Unit,
    sceneTools: @Composable () -> Unit,
    onPlay: () -> Unit,
    onReload: () -> Unit,
    onDelete: () -> Unit,
    onClose: () -> Unit,
) = Row(
    modifier = Modifier.fillMaxWidth().height(40.dp).padding(start = 12.dp, end = 4.dp),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    AccentIcon(
        icon = Res.drawable.ic_scene,
        accent = Accent.SCENE,
    )
    SceneStatus(
        modifier = Modifier.weight(1f),
        sceneName = sceneName,
        isOutdated = isOutdated,
        isUpdating = isUpdating,
        onReload = onReload,
    )
    IconActionButton(
        icon = Res.drawable.ic_actor_type,
        label = if (isActorListShown) Res.string.action_hide_scene_actors else Res.string.action_show_scene_actors,
        onClick = onActorListToggled,
        tint = if (isActorListShown) MaterialTheme.colorScheme.primary else LocalContentColor.current,
    )
    sceneTools()
    IconActionButton(
        icon = Res.drawable.ic_grid,
        label = if (isSnapping) Res.string.action_stop_snapping_to_grid else Res.string.action_snap_to_grid,
        onClick = onSnappingToggled,
        tint = if (isSnapping) MaterialTheme.colorScheme.primary else LocalContentColor.current,
    )
    IconActionButton(icon = Res.drawable.ic_play, label = Res.string.action_play_from_scene, onClick = onPlay)
    IconActionButton(icon = Res.drawable.ic_zoom_out, label = Res.string.action_zoom_out, onClick = onZoomOut)
    IconActionButton(icon = Res.drawable.ic_zoom_in, label = Res.string.action_zoom_in, onClick = onZoomIn)
    IconActionButton(icon = Res.drawable.ic_fit_screen, label = Res.string.action_zoom_to_fit, onClick = onZoomToFit)
    IconActionButton(icon = Res.drawable.ic_refresh, label = Res.string.action_reload_scene, onClick = onReload)
    IconActionButton(icon = Res.drawable.ic_delete, label = Res.string.action_delete_scene, onClick = onDelete)
    IconActionButton(icon = Res.drawable.ic_close, label = Res.string.action_close_scene, onClick = onClose)
}

/**
 * The Scene's name, and whether it shows older classes or is being updated, each cut short with an ellipsis rather than
 * pushing the header's buttons away (the note about older classes whole in its tooltip).
 */
@Composable
private fun SceneStatus(
    sceneName: String,
    isOutdated: Boolean,
    isUpdating: Boolean,
    onReload: () -> Unit,
    modifier: Modifier = Modifier,
) = Row(
    modifier = modifier,
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    Text(
        modifier = Modifier.weight(1f, fill = false),
        text = sceneName,
        style = MaterialTheme.typography.titleSmall,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
    if (isOutdated) {
        val outdated = stringResource(Res.string.scene_outdated)
        WithTooltip(label = outdated, modifier = Modifier.weight(1f, fill = false).padding(start = 8.dp)) {
            Text(
                text = outdated,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.tertiary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        TextButton(onClick = onReload) {
            Text(stringResource(Res.string.action_reload_scene), maxLines = 1)
        }
    }
    if (isUpdating) {
        Text(
            modifier = Modifier.padding(start = 8.dp),
            text = stringResource(Res.string.scene_updating),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}

private const val ZOOM_STEP = 1.25f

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
