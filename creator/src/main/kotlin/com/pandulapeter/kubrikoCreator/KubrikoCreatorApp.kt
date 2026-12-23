/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.awt.SwingWindow
import androidx.compose.ui.window.LocalWindowExceptionHandlerFactory
import androidx.compose.ui.window.application
import com.pandulapeter.kubrikoCreator.ui.AppAction
import com.pandulapeter.kubrikoCreator.ui.AppActions
import com.pandulapeter.kubrikoCreator.ui.AppContent
import com.pandulapeter.kubrikoCreator.ui.AssistantBusyDialog
import com.pandulapeter.kubrikoCreator.ui.settings.CreatorSettingsOpening
import com.pandulapeter.kubrikoCreator.ui.windowTitle
import com.pandulapeter.kubrikoCreator.window.CreatorWindowContent
import com.pandulapeter.kubrikoCreator.window.CreatorWindowExceptionHandler
import com.pandulapeter.kubrikoCreator.window.ExtendedTitleBar
import com.pandulapeter.kubrikoCreator.window.MINIMUM_WINDOW_HEIGHT
import com.pandulapeter.kubrikoCreator.window.MINIMUM_WINDOW_WIDTH
import com.pandulapeter.kubrikoCreator.window.SystemFileDialogs
import com.pandulapeter.kubrikoCreator.window.WindowKeeper
import com.pandulapeter.kubrikoCreator.window.extendContentIntoTitleBar
import com.pandulapeter.kubrikoCreator.window.handleSystemQuit
import com.pandulapeter.kubrikoCreator.window.handleSystemSettings
import com.pandulapeter.kubrikoCreator.window.usableScreens
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.choose_project_folder
import kubriko.creator.generated.resources.ic_icon
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import java.awt.Dimension
import java.io.File

/**
 * Starts Kubriko Creator. A project folder passed as the first argument is opened right away.
 */
@OptIn(ExperimentalComposeUiApi::class)
fun main(args: Array<String>) {
    // A Gradle or IDE run has no app bundle, so macOS would show the Java launcher's name in the menu bar.
    System.setProperty("apple.awt.application.name", "Kubriko Creator")
    // Read once as AWT starts: the menus belong to the system's menu bar, not inside the window under its title bar.
    System.setProperty("apple.laf.useScreenMenuBar", "true")
    val graph = AppGraph.create()
    val leavingGuard = LeavingGuard(isAssistantWorking = { graph.assistant.isWorkingNow }, stopAssistant = graph.assistant::stopAll)
    application {
        val controller = graph.controller
        val settings by graph.creatorSettings.settings.collectAsState()
        val screen by controller.screen.collectAsState()
        val creation by controller.creation.collectAsState()
        val isWaitingForPreviousProject by controller.isWaitingForPreviousProject.collectAsState()
        val openProjectDirectory = (screen as? AppScreen.Workspace)?.controller?.project?.rootDirectory
        LaunchedEffect(openProjectDirectory) { graph.assistant.setProject(openProjectDirectory) }
        val recentProjects by controller.recentProjects.collectAsState()
        val homeFolder = remember { File(System.getProperty("user.home")) }
        val defaultParentDirectory = settings.defaultProjectFolder?.let(::File) ?: homeFolder
        // Not read before: Compose sets Linux's scale as the application starts, which AWT reads only once.
        val windowKeeper = remember { WindowKeeper(settings.window, usableScreens(), graph.creatorSettings::setWindow) }
        LaunchedEffect(windowKeeper) { windowKeeper.saveChanges() }
        var titleBar by remember { mutableStateOf<ExtendedTitleBar?>(null) }
        LaunchedEffect(Unit) {
            args.firstOrNull()?.let { controller.openProject(File(it)) }
        }
        val quit = remember {
            AppQuit(
                scope = graph.scope,
                leaving = { proceed -> leavingGuard.leave(controller.screen.value.projectGuard(), proceed) },
                shutdown = {
                    windowKeeper.saveNow()
                    graph.shutdown()
                },
                exit = { exitApplication() },
            ).also { handleSystemQuit(it::request) }
        }
        val isQuitting by quit.isQuitting.collectAsState()
        val isAskingAboutTheAssistant by leavingGuard.isAsking.collectAsState()
        val settingsOpening = remember { CreatorSettingsOpening() }
        val actions = remember { AppActions().also { actions -> handleSystemSettings { actions[AppAction.SETTINGS]?.invoke() } } }
        val fileChoosing = remember { SystemFileDialogs(actions.openDialogs) }
        val onNewProject = { leavingGuard.leave(controller.screen.value.projectGuard()) { controller.showNewProject() } }
        val onOpenProject = { file: File -> leavingGuard.leave(controller.screen.value.projectGuard()) { controller.openProject(file) } }
        val onCloseProject = { leavingGuard.leave(controller.screen.value.projectGuard()) { controller.closeProject() } }
        val pickerTitle = stringResource(Res.string.choose_project_folder)
        val ofWindow = windowActions(
            screen = screen,
            isQuitting = isQuitting,
            onNewProject = onNewProject,
            onPickProject = { fileChoosing.folder(pickerTitle)?.let(onOpenProject) },
            onCloseProject = onCloseProject,
            onOpenSettings = settingsOpening::open,
        )
        SideEffect { actions.ofWindow = ofWindow }
        var recoveries by remember { mutableIntStateOf(0) }
        val exceptionHandler = remember {
            CreatorWindowExceptionHandler(
                report = controller::reportUnexpectedProblem,
                onRecover = {
                    (controller.screen.value as? AppScreen.Workspace)?.uiState?.closeDialogs()
                    controller.restoreNewProjectForm()
                    settingsOpening.close()
                    actions.reset()
                    recoveries++
                },
                onGiveUp = { (controller.screen.value as? AppScreen.Workspace)?.controller?.onGivingUp() },
            )
        }
        CompositionLocalProvider(LocalWindowExceptionHandlerFactory provides exceptionHandler.factory) {
            SwingWindow(
                title = screen.windowTitle(),
                icon = painterResource(Res.drawable.ic_icon),
                state = windowKeeper.state,
                onCloseRequest = quit::request,
                onPreviewKeyEvent = actions::onKey,
                init = { window ->
                    fileChoosing.owner = window
                    titleBar = window.extendContentIntoTitleBar()
                    window.minimumSize = Dimension(MINIMUM_WINDOW_WIDTH, MINIMUM_WINDOW_HEIGHT)
                },
            ) {
                CreatorWindowContent(
                    actions = actions,
                    fileChoosing = fileChoosing,
                    settings = settings,
                    titleBar = titleBar,
                    windowState = windowKeeper.state,
                    recoveries = recoveries,
                ) {
                    AppContent(
                        screen = screen,
                        creation = creation,
                        isWaitingForPreviousProject = isWaitingForPreviousProject,
                        isQuitting = isQuitting,
                        recentProjects = recentProjects,
                        defaultParentDirectory = defaultParentDirectory,
                        onNewProject = onNewProject,
                        onForgetRecentProject = controller::forgetRecentProject,
                        onNewProjectFormChange = controller::keepNewProjectForm,
                        onCreateProject = controller::createProject,
                        onCancelCreatingProject = controller::cancelCreatingProject,
                        onOpenProject = onOpenProject,
                        onCloseProject = onCloseProject,
                        mcp = graph.mcp,
                        aiClients = graph.aiClients,
                        assistant = graph.assistant,
                        creatorSettings = graph.creatorSettings,
                        settingsOpening = settingsOpening,
                        homeFolder = homeFolder,
                    )
                    if (isAskingAboutTheAssistant && !isQuitting) {
                        AssistantBusyDialog(onStopAndLeave = leavingGuard::confirm, onKeepWorking = leavingGuard::dismiss)
                    }
                }
            }
        }
    }
}

/**
 * What the open project asks before it is left (the sprite editor's unsaved changes), or null when no project is open.
 */
private fun AppScreen.projectGuard(): ((proceed: () -> Unit) -> Unit)? = (this as? AppScreen.Workspace)?.controller?.selection?.let { it::leaving }
