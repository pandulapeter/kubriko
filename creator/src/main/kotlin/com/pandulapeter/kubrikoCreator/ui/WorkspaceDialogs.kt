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

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.AudioFiles
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.CastMemberDefinition
import com.pandulapeter.kubrikoCreator.actors.CustomEventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.GameStart
import com.pandulapeter.kubrikoCreator.actors.KotlinWord
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.Storylines
import com.pandulapeter.kubrikoCreator.commands.CommandHistory
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.NoInput
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.actorTypes.CodeConversion
import com.pandulapeter.kubrikoCreator.commands.actorTypes.ConvertToCode
import com.pandulapeter.kubrikoCreator.commands.git.Commit
import com.pandulapeter.kubrikoCreator.commands.project.OptInProject
import com.pandulapeter.kubrikoCreator.commands.project.UpgradeProject
import com.pandulapeter.kubrikoCreator.commands.storylines.SetBeatFacts
import com.pandulapeter.kubrikoCreator.context.Usage
import com.pandulapeter.kubrikoCreator.git.GitState
import com.pandulapeter.kubrikoCreator.project.ProjectResource
import com.pandulapeter.kubrikoCreator.project.ResourceGroup
import com.pandulapeter.kubrikoCreator.scenes.SceneStore
import com.pandulapeter.kubrikoCreator.template.GameTargets
import com.pandulapeter.kubrikoCreator.template.TemplateUpgrade
import com.pandulapeter.kubrikoCreator.ui.actorTypes.ReferenceChoices
import com.pandulapeter.kubrikoCreator.ui.components.LocalSystemOpening
import com.pandulapeter.kubrikoCreator.ui.settings.ProjectSettings
import com.pandulapeter.kubrikoCreator.workspace.EntryPoints
import com.pandulapeter.kubrikoCreator.workspace.IosDeviceType
import com.pandulapeter.kubrikoCreator.workspace.IosRuntime
import com.pandulapeter.kubrikoCreator.workspace.IosSimulatorCreation
import com.pandulapeter.kubrikoCreator.workspace.IosSimulatorOptions
import com.pandulapeter.kubrikoCreator.workspace.OptInOffer
import com.pandulapeter.kubrikoCreator.workspace.SelectionController
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.code_conversion_commit_message
import kubriko.creator.generated.resources.opt_in_commit_message
import kubriko.creator.generated.resources.project_upgrade_commit_message
import org.jetbrains.compose.resources.stringResource
import java.io.File

/**
 * The workspace's dialogs: Project settings, the template upgrade, a new iOS simulator, and quick open, while [uiState]
 * shows them.
 *
 * @param projectUpgrade The template upgrade the project needs, if any.
 * @param optInOffer The offer to let the project have types built from Blocks, if it can't have them yet.
 * @param rootDirectory The project's folder, whose settings Project settings shows.
 * @param blockTypes The project's Block-built types, which Project settings says its libraries are used by, and quick
 *   open offers with their Properties.
 * @param resources The project's files, which quick open offers.
 * @param customEvents The project's custom Events, which quick open offers, and whose parameters Project settings
 *   says the audio library is used by.
 * @param words The project's hand-written functions, some of which the types have Events for.
 * @param pageNames The screenplay's pages, which quick open offers.
 * @param scenes The project's Scenes, which Project settings offers as the first one.
 * @param targets The platforms the game is built for, which Project settings turns on and off, or null if they can't be.
 * @param entryPoints What the project can start, which Project settings shows once its build has named it.
 * @param history The command history, after every change of which Project settings reads the settings again.
 * @param gitState The project's version control, collected only while the upgrade offers to commit first.
 * @param onCommand Dispatches a command.
 * @param usagesOf Reads what a delete would do to each usage of what it deletes.
 * @param unusedImagesOf Reads the images only the page given shows, which deleting it offers to delete too.
 * @param onConfirmed Dispatches a delete, a change to a document, or a conversion to code the user confirmed, with what
 *   runs once it was applied.
 * @param codeConversionOf Reads what converting an Actor type to code changes.
 * @param validate Why a change can't be made, or null, for what a confirmation lets the user still change.
 * @param selection What the center shows, which goes to the place of a usage the delete's confirmation lists.
 * @param iosSimulatorOptions Lists what a new iOS simulator can be made of.
 * @param createIosSimulator Makes a new iOS simulator, which Play then uses.
 * @param onPlayFrom Plays the game from where it says.
 */
@Composable
internal fun WorkspaceDialogs(
    uiState: WorkspaceUiState,
    projectUpgrade: TemplateUpgrade.Needed?,
    optInOffer: OptInOffer? = null,
    rootDirectory: File,
    blockTypes: StateFlow<List<BlockTypeDefinition>>?,
    resources: StateFlow<Map<ResourceGroup, List<ProjectResource>>>,
    pageNames: StateFlow<List<String>>,
    scenes: SceneStore,
    customEvents: StateFlow<List<CustomEventDefinition>>? = null,
    cast: StateFlow<List<CastMemberDefinition>>? = null,
    conversations: StateFlow<List<EventDefinition>>? = null,
    words: StateFlow<List<KotlinWord>>? = null,
    targets: GameTargets?,
    entryPoints: StateFlow<EntryPoints?>,
    history: StateFlow<CommandHistory>,
    gitState: StateFlow<GitState>,
    onCommand: (Invocation<*>) -> Unit,
    usagesOf: suspend (Invocation<*>) -> List<Usage>?,
    unusedImagesOf: suspend (page: String) -> List<String>,
    onConfirmed: (Invocation<*>, () -> Unit) -> Unit,
    codeConversionOf: suspend (String) -> CodeConversion,
    validate: (Invocation<*>) -> Rejection?,
    selection: SelectionController,
    iosSimulatorOptions: suspend () -> IosSimulatorOptions,
    createIosSimulator: suspend (name: String, deviceType: IosDeviceType, runtime: IosRuntime) -> IosSimulatorCreation,
    onPlayFrom: (GameStart) -> Unit = {},
) {
    uiState.pendingDocumentChange?.let { pending ->
        DocumentChangeConfirmation(
            pending = pending,
            unusedImagesOf = unusedImagesOf,
            usagesOf = usagesOf,
            validate = validate,
            onConfirm = { confirmed ->
                uiState.finishDocumentChange()
                onConfirmed(confirmed) { pending.onSuccess(confirmed) }
            },
            onDismiss = uiState::finishDocumentChange,
        )
    }
    val scope = rememberCoroutineScope()
    val systemOpening = LocalSystemOpening.current
    uiState.pendingDelete?.let { pending ->
        PendingDeleteConfirmation(
            pending = pending,
            usagesOf = usagesOf,
            onConfirm = {
                uiState.finishDeleting()
                onConfirmed(pending.invocation, pending.onSuccess)
            },
            onUsageSelected = { usage ->
                uiState.finishDeleting()
                scope.launch { selection.goTo(usage, scenes, uiState::showProjectSettings) }
            },
            onDismiss = uiState::finishDeleting,
        )
    }
    if (uiState.isShowingProjectSettings) {
        ProjectSettings(
            rootDirectory = rootDirectory,
            blockTypes = blockTypes,
            customEvents = customEvents,
            words = words,
            scenes = scenes,
            targets = targets,
            history = history,
            onCommand = onCommand,
            onReviewUpgrade = projectUpgrade?.let { uiState::reviewUpgrade },
            onReviewOptIn = optInOffer?.let { uiState::reviewOptIn },
            onDismiss = uiState::hideProjectSettings,
            initialPage = uiState.projectSettingsPage,
            entryPoints = entryPoints.collectAsState().value,
        )
    }
    if (uiState.isMakingIosSimulator) MakingIosSimulator(iosSimulatorOptions, createIosSimulator, onDone = uiState::finishMakingIosSimulator)
    uiState.startingBeat?.let { beat ->
        PlayingFromBeat(
            beat = beat,
            types = blockTypes?.collectAsState()?.value.orEmpty(),
            cast = cast?.collectAsState()?.value.orEmpty(),
            resources = resources.collectAsState().value,
            onConfirmed = onConfirmed,
            onPlay = onPlayFrom,
            onDone = uiState::finishStartingFromBeat,
        )
    }
    if (uiState.isQuickOpenShown) {
        QuickOpenDialog(
            items = rememberQuickOpenItems(blockTypes, resources, pageNames, customEvents, cast, conversations),
            onOpen = { target ->
                uiState.hideQuickOpen()
                selection.open(target, rootDirectory, systemOpening::openFile)
            },
            onDismiss = uiState::hideQuickOpen,
        )
    }
    uiState.pendingConversion?.let { actorType ->
        val commitMessage = stringResource(Res.string.code_conversion_commit_message, actorType)
        CodeConversionDialog(
            actorType = actorType,
            conversionOf = codeConversionOf,
            onConvert = { changeId ->
                uiState.finishConverting()
                onConfirmed(Invocation(ConvertToCode, ConvertToCode.Input(actorType, changeId))) {}
            },
            onCommitFirst = committingFirst(commitMessage, gitState, onCommand),
            onDismiss = uiState::finishConverting,
        )
    }
    if (optInOffer != null && uiState.isReviewingOptIn) {
        ReviewingOptIn(optInOffer, gitState, onCommand, onDone = uiState::finishReviewingOptIn)
    }
    if (projectUpgrade != null && uiState.isReviewingUpgrade) {
        ReviewingUpgrade(projectUpgrade, gitState, onCommand, onDone = uiState::finishReviewingUpgrade)
    }
}

/**
 * Commits the project as it is with [message] through [onCommand], or null if there is nothing to commit.
 */
@Composable
private fun committingFirst(message: String, gitState: StateFlow<GitState>, onCommand: (Invocation<*>) -> Unit): (() -> Unit)? =
    (gitState.collectAsState().value as? GitState.Ready)?.takeIf { it.changes.isNotEmpty() }?.let {
        { onCommand(Invocation(Commit, Commit.Input(message))) }
    }

@Composable
private fun ReviewingOptIn(
    offer: OptInOffer,
    gitState: StateFlow<GitState>,
    onCommand: (Invocation<*>) -> Unit,
    onDone: () -> Unit,
) = ProjectOptInDialog(
    instances = offer.instances.collectAsState().value,
    changeFor = offer::changeFor,
    onApply = { instance, change ->
        onCommand(Invocation(OptInProject, OptInProject.Input(instance.path, instance.line, change.id)))
        onDone()
    },
    onCommitFirst = committingFirst(stringResource(Res.string.opt_in_commit_message), gitState, onCommand),
    onDismiss = onDone,
)

@Composable
private fun ReviewingUpgrade(
    upgrade: TemplateUpgrade.Needed,
    gitState: StateFlow<GitState>,
    onCommand: (Invocation<*>) -> Unit,
    onDone: () -> Unit,
) {
    val commitMessage = stringResource(Res.string.project_upgrade_commit_message)
    ProjectUpgradeDialog(
        upgrade = upgrade,
        onApply = {
            onCommand(Invocation(UpgradeProject, NoInput))
            onDone()
        },
        onCommitFirst = committingFirst(commitMessage, gitState, onCommand),
        onDismiss = onDone,
    )
}

/**
 * Asks how the game starts at [beat] before [onPlay], and gives up where the beat is gone.
 */
@Composable
private fun PlayingFromBeat(
    beat: String,
    types: List<BlockTypeDefinition>,
    cast: List<CastMemberDefinition>,
    resources: Map<ResourceGroup, List<ProjectResource>>,
    onConfirmed: (Invocation<*>, () -> Unit) -> Unit,
    onPlay: (GameStart) -> Unit,
    onDone: () -> Unit,
) {
    val storyline = remember(beat, types) { types.filterIsInstance<ManagerTypeDefinition>().firstOrNull { beat in Storylines.beatNamesOf(it) } }
    if (storyline == null) {
        LaunchedEffect(beat) { onDone() }
        return
    }
    BeatStartDialog(
        beat = beat,
        storyline = storyline,
        choices = remember(types, cast, resources) { ReferenceChoices(types.filterIsInstance<ActorTypeDefinition>().map { it.name } + cast.map { it.name }, AudioFiles.ofScanned(resources), sceneNamesOf(resources)) },
        firstScene = LocalGameSettings.current?.firstScene,
        onPlay = { start ->
            onDone()
            val play = { onPlay(GameStart(scene = start.scene, beat = beat)) }
            if (start == storyline.beat(beat)?.let { BeatStart(it) }) play() else onConfirmed(Invocation(SetBeatFacts, SetBeatFacts.Input(beat, start.facts, start.scene)), play)
        },
        onDismiss = onDone,
    )
}

/**
 * The confirmation of [pending], with its usages once [usagesOf] has read them.
 */
@Composable
private fun PendingDeleteConfirmation(
    pending: PendingDelete,
    usagesOf: suspend (Invocation<*>) -> List<Usage>?,
    onConfirm: () -> Unit,
    onUsageSelected: (Usage) -> Unit,
    onDismiss: () -> Unit,
) {
    val subject = pending.invocation.deletedSubject ?: return
    var readProblem by remember(pending) { mutableStateOf<String?>(null) }
    val usages by produceState<List<Usage>?>(null, pending) {
        value = try {
            usagesOf(pending.invocation).orEmpty()
        } catch (exception: CancellationException) {
            throw exception
        } catch (exception: Exception) {
            readProblem = exception.message ?: exception.toString()
            emptyList()
        }
    }
    DeleteConfirmation(
        subject = subject,
        usages = usages,
        readProblem = readProblem,
        onConfirm = onConfirm,
        onUsageSelected = onUsageSelected,
        onDismiss = onDismiss,
    )
}

/**
 * What quick open offers ([quickOpenItemsOf]), listed again only when the project's types, files, pages, custom
 * Events, cast, or conversations change.
 */
@Composable
private fun rememberQuickOpenItems(
    blockTypes: StateFlow<List<BlockTypeDefinition>>?,
    resources: StateFlow<Map<ResourceGroup, List<ProjectResource>>>,
    pageNames: StateFlow<List<String>>,
    customEvents: StateFlow<List<CustomEventDefinition>>?,
    cast: StateFlow<List<CastMemberDefinition>>?,
    conversations: StateFlow<List<EventDefinition>>?,
): List<QuickOpenItem> {
    val types = blockTypes?.collectAsState()?.value.orEmpty()
    val files by resources.collectAsState()
    val pages by pageNames.collectAsState()
    val events = customEvents?.collectAsState()?.value.orEmpty()
    val members = cast?.collectAsState()?.value.orEmpty()
    val held = conversations?.collectAsState()?.value.orEmpty()
    return remember(types, files, pages, events, members, held) { quickOpenItemsOf(types, files, pages, events, members, held) }
}

@Composable
private fun MakingIosSimulator(
    options: suspend () -> IosSimulatorOptions,
    create: suspend (name: String, deviceType: IosDeviceType, runtime: IosRuntime) -> IosSimulatorCreation,
    onDone: () -> Unit,
) = NewIosSimulatorDialog(
    state = rememberNewIosSimulatorState(options, create, onCreated = onDone),
    onDismiss = onDone,
)
