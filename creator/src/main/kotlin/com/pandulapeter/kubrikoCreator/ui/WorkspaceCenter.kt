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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.AudioFiles
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.CastMemberDefinition
import com.pandulapeter.kubrikoCreator.actors.FolderPaths
import com.pandulapeter.kubrikoCreator.actors.KotlinParent
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.SpriteFiles
import com.pandulapeter.kubrikoCreator.actors.StandIn
import com.pandulapeter.kubrikoCreator.commands.ActorsBroughtBack
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.scenes.RenameScene
import com.pandulapeter.kubrikoCreator.project.ProjectResource
import com.pandulapeter.kubrikoCreator.project.ResourceGroup
import com.pandulapeter.kubrikoCreator.sceneRuntime.SceneEditingState
import com.pandulapeter.kubrikoCreator.sceneRuntime.SceneProblem
import com.pandulapeter.kubrikoCreator.scenes.SceneStore
import com.pandulapeter.kubrikoCreator.sprites.sheetOfSprite
import com.pandulapeter.kubrikoCreator.ui.actorTypes.ActorTypeHighlight
import com.pandulapeter.kubrikoCreator.ui.actorTypes.BlockTypeEditor
import com.pandulapeter.kubrikoCreator.ui.actorTypes.SpriteChoices
import com.pandulapeter.kubrikoCreator.ui.actorTypes.TypeEditorContextCache
import com.pandulapeter.kubrikoCreator.ui.components.PanelLayout
import com.pandulapeter.kubrikoCreator.ui.components.ProgressScreen
import com.pandulapeter.kubrikoCreator.ui.components.fadeInOnChange
import com.pandulapeter.kubrikoCreator.ui.scenes.SceneEditorPane
import com.pandulapeter.kubrikoCreator.ui.screenplay.LocalPageReviews
import com.pandulapeter.kubrikoCreator.ui.screenplay.MarkdownIdentity
import com.pandulapeter.kubrikoCreator.ui.screenplay.OpenMarkdown
import com.pandulapeter.kubrikoCreator.ui.screenplay.PageEditor
import com.pandulapeter.kubrikoCreator.ui.screenplay.PageImageSource
import com.pandulapeter.kubrikoCreator.ui.screenplay.PageLinksState
import com.pandulapeter.kubrikoCreator.ui.screenplay.PageSaving
import com.pandulapeter.kubrikoCreator.ui.screenplay.markdownTitleOf
import com.pandulapeter.kubrikoCreator.ui.screenplay.rememberReviewOf
import com.pandulapeter.kubrikoCreator.ui.sprites.SpriteEditing
import com.pandulapeter.kubrikoCreator.ui.sprites.SpriteEditor
import com.pandulapeter.kubrikoCreator.ui.sprites.rememberIdentityOf
import com.pandulapeter.kubrikoCreator.ui.story.StoryOverview
import com.pandulapeter.kubrikoCreator.ui.story.StoryOverviewState
import com.pandulapeter.kubrikoCreator.workspace.Reveal
import com.pandulapeter.kubrikoCreator.workspace.SidebarFolderExpansion
import com.pandulapeter.kubrikoCreator.workspace.WorkspaceSelection
import kotlinx.coroutines.flow.Flow
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.action_close
import kubriko.creator.generated.resources.action_close_scene
import kubriko.creator.generated.resources.action_reload_scene
import kubriko.creator.generated.resources.action_try_again
import kubriko.creator.generated.resources.markdown_not_utf8
import kubriko.creator.generated.resources.scene_preparing
import org.jetbrains.compose.resources.stringResource

/**
 * The middle of the workspace: the Scene shown, the editor of the selected type, the page editor showing a page or a
 * document (or why it can't), the code editor, the sprite editor, the custom Events, the cast, the Story overview, the Game map, or the
 * hint when nothing is selected.
 *
 * @param modifier Applied to whichever of them is shown, which the workspace's row places.
 * @param typeEditorIdentity What tells the type shown apart from the one before it, whose editor starts over: a renamed
 *   type keeps it.
 * @param changedByHand The names of the types whose generated code was changed by hand.
 * @param shownAiStep The AI's step the type editor lights up, if any.
 * @param revealed The place the user went to, which lights up in the type or Scene shown instead of the AI's step while
 *   it is the newer of the two ([NewestHighlight]).
 * @param onCommand Applies a command, calling its `onSuccess` unless it is rejected.
 * @param currentBlockType The type of the given name as it is now, not as last composed.
 * @param onCommandIfValid Applies a command unless it is rejected, returning why it was.
 * @param broughtBack The Actors each undo or redo put back, which the Scene editor selects.
 * @param editorAttention Told what the editors show, which the assistant offers.
 * @param markdown What was read of the page or document shown, or null until it is read.
 * @param onSaveMarkdown Saves the page or document shown.
 * @param onPutBackMarkdown Creates the page or document shown again, once its file is gone.
 * @param markdownLinks What the links of the page or document shown point at.
 * @param onAddPageImage Puts an image on the page shown, or null if a document is shown.
 * @param markdownIdentity What tells the page or document shown apart from the one before ([MarkdownIdentity]).
 * @param gameResources The sprites and fonts of the game's own module, which its types can use.
 * @param sprites What the sprite editor needs of the workspace.
 * @param vocabulary What every type's Blocks can use besides the types.
 * @param story Where the user is in the Story overview.
 * @param customEventsExpansion Which folders of the custom Events were left open.
 * @param code The code editor on the file at a path, composed only while one is selected.
 * @param gameMap The Game map, composed, and so worked out, only while it is selected.
 */
@Composable
internal fun WorkspaceCenter(
    modifier: Modifier,
    selection: WorkspaceSelection,
    typeEditorIdentity: Int,
    sceneEditing: SceneEditingState,
    blockTypes: List<BlockTypeDefinition>,
    resources: Map<ResourceGroup, List<ProjectResource>>,
    gameResources: GameResources,
    vocabulary: ProjectVocabulary = ProjectVocabulary(),
    sceneNames: List<String>,
    sceneDescriptions: Map<String, String>,
    changedByHand: Set<String>,
    shownAiStep: ShownAiStep?,
    actorTypeDragState: SidebarDragState,
    panelLayout: PanelLayout,
    onCommand: (Invocation<*>, onSuccess: () -> Unit) -> Unit,
    currentBlockType: (name: String) -> BlockTypeDefinition?,
    onCommandIfValid: (Invocation<*>) -> Rejection?,
    broughtBack: Flow<ActorsBroughtBack>,
    onTypeSelected: (String) -> Unit,
    onPlayScene: (sceneName: String) -> Unit,
    onReloadScene: () -> Unit,
    onCloseScene: () -> Unit,
    onSceneViewFailed: (revision: Int, exception: Throwable, olderRevision: Int?) -> Unit,
    onSceneViewShown: (revision: Int) -> Unit,
    editorAttention: EditorAttention? = null,
    markdown: OpenMarkdown? = null,
    onSaveMarkdown: PageSaving = { _, onResult -> onResult(false) },
    onPutBackMarkdown: PageSaving = { _, onResult -> onResult(false) },
    markdownLinks: PageLinksState? = null,
    markdownIdentity: Any? = null,
    onAddPageImage: ((PageImageSource, section: String?) -> Unit)? = null,
    sprites: SpriteEditing = SpriteEditing(),
    revealed: Reveal? = null,
    onUserInput: () -> Unit = {},
    story: StoryOverviewState,
    customEventsExpansion: SidebarFolderExpansion? = null,
    gameMap: @Composable (Modifier) -> Unit = {},
    code: @Composable (path: String, Modifier) -> Unit = { _, _ -> },
) {
    val spriteIdentity = (selection as? WorkspaceSelection.Sprite)?.let { sprites.state.rememberIdentityOf(it.path) }
    val contentModifier = modifier.reportingUserInput(onUserInput).fadeInOnChange(shownContentKey(selection, typeEditorIdentity, sceneEditing, spriteIdentity))
    val newestReveal = remember { NewestHighlight() }.revealIfNewer(revealed, shownAiStep?.flashKey)
    val markdownTitle = markdownTitleOf(selection)
    val audioFiles = remember(resources) { AudioFiles.ofScanned(resources) }
    SceneContent(
        modifier = contentModifier,
        sceneEditing = sceneEditing,
        blockTypes = blockTypes,
        kotlinParents = vocabulary.kotlinParents,
        cast = vocabulary.cast,
        audioFiles = audioFiles,
        sceneDescriptions = sceneDescriptions,
        shownAiStep = shownAiStep,
        revealed = newestReveal,
        actorTypeDragState = actorTypeDragState,
        panelLayout = panelLayout,
        onCommand = onCommand,
        onCommandIfValid = onCommandIfValid,
        broughtBack = broughtBack,
        onPlayScene = onPlayScene,
        onReloadScene = onReloadScene,
        onCloseScene = onCloseScene,
        onSceneViewFailed = onSceneViewFailed,
        onSceneViewShown = onSceneViewShown,
        editorAttention = editorAttention,
    )
    if (customEventsExpansion != null) KeepingFolderChoices(customEventsExpansion, ::listedFolderTreesOf)
    val spriteChoices = remember(resources, gameResources, sprites.sheets) { SpriteChoices(gameResources.spritesAmong(SpriteFiles.of(resources)), sprites.sheets) }
    val selectedBlockType = selectedBlockTypeOf(selection, blockTypes, vocabulary)
    // The selection follows the Scene state a dispatch later, so the type editor waits for the Scene to close too.
    if (sceneEditing == SceneEditingState.Closed && (selection == WorkspaceSelection.CustomEvents || selection == WorkspaceSelection.Cast)) {
        ProjectBoundFields {
            SharedDefinitionsEditor(selection == WorkspaceSelection.Cast, vocabulary, blockTypes, spriteChoices, audioFiles, sceneNames, onCommand, onCommandIfValid, panelLayout, onTypeSelected, revealed, actorTypeDragState, customEventsExpansion, contentModifier)
        }
    } else if (sceneEditing == SceneEditingState.Closed && selection == WorkspaceSelection.Story) {
        StoryOverview(state = story, modifier = contentModifier, types = blockTypes, onCommand = onCommand, onCommandIfValid = onCommandIfValid, panelLayout = panelLayout, revealed = revealed)
    } else if (sceneEditing == SceneEditingState.Closed && selectedBlockType != null) {
        TypeEditorOf(
            modifier = contentModifier,
            identity = typeEditorIdentity,
            definition = selectedBlockType,
            blockTypes = blockTypes,
            vocabulary = vocabulary,
            sceneNames = sceneNames,
            audioFiles = audioFiles,
            sprites = spriteChoices,
            fonts = gameResources.fonts,
            isChangedByHand = selectedBlockType.name in changedByHand,
            onCommand = onCommand,
            currentBlockType = currentBlockType,
            onCommandIfValid = onCommandIfValid,
            onTypeSelected = onTypeSelected,
            highlight = newestReveal?.highlightIn(selectedBlockType.name) ?: shownAiStep?.let { it.step.highlightIn(selectedBlockType.name, it.flashKey) },
            editorAttention = editorAttention,
        )
    } else if (markdownTitle != null && sceneEditing == SceneEditingState.Closed) {
        MarkdownContent(
            modifier = contentModifier,
            selection = selection,
            title = markdownTitle,
            markdown = markdown,
            onSave = onSaveMarkdown,
            onPutBack = onPutBackMarkdown,
            links = markdownLinks,
            identity = markdownIdentity ?: markdownTitle,
            sprites = remember(resources) { SpriteFiles.of(resources).paths },
            onAddImage = onAddPageImage,
            onClose = onCloseScene,
        )
    } else if (selection is WorkspaceSelection.Sprite && sceneEditing == SceneEditingState.Closed) {
        SpriteContent(contentModifier, selection.path, spriteIdentity, resources, sprites)
    } else if (selection is WorkspaceSelection.Code && sceneEditing == SceneEditingState.Closed) {
        code(selection.path, contentModifier)
    } else if (selection == WorkspaceSelection.GameMap && sceneEditing == SceneEditingState.Closed) {
        gameMap(contentModifier)
    } else if (selection == WorkspaceSelection.None) {
        WorkspaceHint(contentModifier)
    }
}

private fun selectedBlockTypeOf(selection: WorkspaceSelection, blockTypes: List<BlockTypeDefinition>, vocabulary: ProjectVocabulary) = (selection as? WorkspaceSelection.BlockType)?.let { selected ->
    StandIn.called(selected.name)?.of(vocabulary.definitions) ?: blockTypes.firstOrNull { it.name == selected.name }
}

/**
 * The sprite at [path] in the sprite editor, which starts over for one of another [identity], and reads it again whenever
 * the project's [resources] were scanned.
 */
@Composable
private fun SpriteContent(
    modifier: Modifier,
    path: String,
    identity: Any?,
    resources: Map<ResourceGroup, List<ProjectResource>>,
    sprites: SpriteEditing,
) = key(identity) {
    SpriteEditor(
        modifier = modifier,
        path = path,
        file = sprites.openFile,
        sheet = sprites.sheets.sheetOfSprite(path),
        revision = sprites.imagesRevision to resources,
        state = sprites.state,
        editing = sprites,
    )
}

/**
 * The page or document [selection] shows under [title]: the page editor on its text, a notice in its place when the file
 * isn't UTF-8 text, and nothing until it is read ([markdown]), so that no notice shows while a file that can be read loads.
 */
@Composable
private fun MarkdownContent(
    modifier: Modifier,
    selection: WorkspaceSelection,
    title: String,
    markdown: OpenMarkdown?,
    onSave: PageSaving,
    onPutBack: PageSaving,
    links: PageLinksState?,
    identity: Any,
    sprites: List<String>,
    onAddImage: ((PageImageSource, section: String?) -> Unit)?,
    onClose: () -> Unit,
) = when (markdown) {
    is OpenMarkdown.Text -> PageEditor(
        modifier = modifier,
        name = title,
        text = markdown.text,
        isGone = markdown.isGone,
        onSave = onSave,
        onPutBack = onPutBack,
        onClose = onClose,
        links = links,
        identity = identity,
        sprites = sprites,
        onAddImage = onAddImage,
        isPage = selection is WorkspaceSelection.Page,
        showsWritingHints = selection is WorkspaceSelection.Page,
        review = (selection as? WorkspaceSelection.Page)?.let { LocalPageReviews.current.rememberReviewOf(it.name, markdown.text) },
    )
    OpenMarkdown.NotUtf8 -> CenterNotice(
        modifier = modifier,
        title = title,
        message = stringResource(Res.string.markdown_not_utf8),
        closeLabel = stringResource(Res.string.action_close),
        onClose = onClose,
    )
    null -> Unit
}

/**
 * The Scene [sceneEditing] shows, as far as it got: open in the Scene editor, being prepared, or a notice of why it can't be.
 */
@Composable
private fun SceneContent(
    modifier: Modifier,
    sceneEditing: SceneEditingState,
    blockTypes: List<BlockTypeDefinition>,
    kotlinParents: List<KotlinParent>,
    cast: List<CastMemberDefinition>,
    audioFiles: AudioFiles?,
    sceneDescriptions: Map<String, String>,
    shownAiStep: ShownAiStep?,
    revealed: Reveal?,
    actorTypeDragState: SidebarDragState,
    panelLayout: PanelLayout,
    onCommand: (Invocation<*>, onSuccess: () -> Unit) -> Unit,
    onCommandIfValid: (Invocation<*>) -> Rejection?,
    broughtBack: Flow<ActorsBroughtBack>,
    onPlayScene: (sceneName: String) -> Unit,
    onReloadScene: () -> Unit,
    onCloseScene: () -> Unit,
    onSceneViewFailed: (revision: Int, exception: Throwable, olderRevision: Int?) -> Unit,
    onSceneViewShown: (revision: Int) -> Unit,
    editorAttention: EditorAttention?,
) {
    // Kept here rather than in the Scene's pane, so that a Scene opened again goes on with its flash instead of starting it anew.
    val flashStartedAt = remember(shownAiStep?.flashKey, revealed) { System.currentTimeMillis() }
    when (sceneEditing) {
        is SceneEditingState.Open -> ProjectBoundFields {
            SceneEditorPane(
                modifier = modifier,
                state = sceneEditing,
                onCommand = { onCommand(it) {} },
                actorTypeDragState = actorTypeDragState,
                panelLayout = panelLayout,
                actorTypes = remember(blockTypes, kotlinParents) { KotlinParent.withSpritesDrawn(blockTypes.filterIsInstance<ActorTypeDefinition>(), kotlinParents) },
                cast = cast,
                managerTypes = remember(blockTypes) { blockTypes.filterIsInstance<ManagerTypeDefinition>() },
                audioFiles = audioFiles,
                description = sceneDescriptions[sceneEditing.sceneName],
                broughtBack = broughtBack,
                onPlay = { onPlayScene(sceneEditing.sceneName) },
                onReload = onReloadScene,
                onClose = onCloseScene,
                onRename = { newName ->
                    onCommandIfValid(Invocation(RenameScene, RenameScene.Input(sceneEditing.sceneName, FolderPaths.child(FolderPaths.parentOf(sceneEditing.sceneName), newName))))
                },
                onViewFailed = { exception, olderRevision -> onSceneViewFailed(sceneEditing.revision, exception, olderRevision) },
                onViewShown = onSceneViewShown,
                pictureHost = editorAttention,
                highlight = revealed?.highlightInScene(sceneEditing.sceneName, flashStartedAt)
                    ?: shownAiStep?.let { it.step.highlightInScene(sceneEditing.sceneName, it.flashKey, flashStartedAt) },
            )
        }
        is SceneEditingState.Unsupported -> CenterNotice(
            modifier = modifier,
            title = SceneStore.nameOf(sceneEditing.scene.file),
            message = sceneEditing.reason.text(sceneEditing.arguments),
            closeLabel = stringResource(Res.string.action_close_scene),
            onClose = onCloseScene,
        )
        is SceneEditingState.Failed -> CenterNotice(
            modifier = modifier,
            title = SceneStore.nameOf(sceneEditing.scene.file),
            message = sceneEditing.reason.text(sceneEditing.arguments),
            closeLabel = stringResource(Res.string.action_close_scene),
            onClose = onCloseScene,
            onTryAgain = onReloadScene,
            tryAgainLabel = if (sceneEditing.reason == SceneProblem.WAITING_FOR_APPROVAL) Res.string.action_reload_scene else Res.string.action_try_again,
            actions = sceneProblemActions(sceneEditing.reason),
        )
        is SceneEditingState.Preparing -> Box(modifier) {
            ProgressScreen(stringResource(Res.string.scene_preparing, SceneStore.nameOf(sceneEditing.scene.file)))
        }
        SceneEditingState.Closed -> Unit
    }
}

/**
 * The type editor of [definition], kept while its [identity] is the same, with what it reads worked out once per change of
 * the project ([TypeEditorContextCache]).
 */
@Composable
private fun TypeEditorOf(
    modifier: Modifier,
    identity: Int,
    definition: BlockTypeDefinition,
    blockTypes: List<BlockTypeDefinition>,
    vocabulary: ProjectVocabulary,
    sceneNames: List<String>,
    audioFiles: AudioFiles?,
    sprites: SpriteChoices,
    fonts: List<String>,
    isChangedByHand: Boolean,
    onCommand: (Invocation<*>, onSuccess: () -> Unit) -> Unit,
    currentBlockType: (name: String) -> BlockTypeDefinition?,
    onCommandIfValid: (Invocation<*>) -> Rejection?,
    onTypeSelected: (String) -> Unit,
    highlight: ActorTypeHighlight?,
    editorAttention: EditorAttention?,
) = key(definition.kind, identity) {
    val typeEditorContexts = remember { TypeEditorContextCache() }
    val context = remember(definition, blockTypes, vocabulary, sceneNames, audioFiles) {
        typeEditorContexts.contextOf(definition, blockTypes, sceneNames, audioFiles, vocabulary.definitions, vocabulary.words)
    }
    val kotlinParent = remember(definition, context.scope, vocabulary.kotlinParents) { context.scope.family?.let { KotlinParent.of(definition, it, vocabulary.kotlinParents) } }
    ProjectBoundFields {
        BlockTypeEditor(
            modifier = modifier,
            definition = definition,
            identity = identity,
            scope = context.scope,
            sprites = sprites,
            fonts = fonts,
            inheritance = context.inheritance.withKotlinParents(vocabulary.kotlinParents.filter { it.kind == definition.kind }, kotlinParent),
            ownCategories = context.ownCategories,
            isChangedByHand = isChangedByHand,
            onCommand = onCommand,
            currentDefinition = { currentBlockType(definition.name) },
            onCommandIfValid = onCommandIfValid,
            onTypeSelected = onTypeSelected,
            highlight = highlight,
            onEventShown = { index, type -> editorAttention?.showEvent(definition, index, type) },
        )
    }
}

/**
 * What the center shows, as far as a change of it should fade the new content in: a Scene by its name whatever its state
 * (so its preview fades in after its progress), a type by its [typeIdentity] and a sprite by its [spriteIdentity], so that a
 * rename fades nothing, the code editor whichever of its tabs it shows, or the hint.
 */
internal fun shownContentKey(selection: WorkspaceSelection, typeIdentity: Int, sceneEditing: SceneEditingState, spriteIdentity: Any? = null): Any = when (sceneEditing) {
    is SceneEditingState.Open -> sceneEditing.sceneName
    is SceneEditingState.Unsupported -> sceneEditing.scene.name
    is SceneEditingState.Failed -> sceneEditing.scene.name
    is SceneEditingState.Preparing -> sceneEditing.scene.name
    SceneEditingState.Closed -> when (selection) {
        is WorkspaceSelection.BlockType -> typeIdentity
        is WorkspaceSelection.Sprite -> spriteIdentity ?: selection
        is WorkspaceSelection.Code -> WorkspaceSelection.Code::class
        else -> selection
    }
}
