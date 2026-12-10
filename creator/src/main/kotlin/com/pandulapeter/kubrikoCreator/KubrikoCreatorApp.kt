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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.awt.SwingWindow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.LocalWindowExceptionHandlerFactory
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.pandulapeter.kubrikoCreator.ui.AppContent
import com.pandulapeter.kubrikoCreator.ui.AssistantBusyDialog
import com.pandulapeter.kubrikoCreator.ui.components.LocalIsAiEnabled
import com.pandulapeter.kubrikoCreator.ui.theme.CreatorTheme
import com.pandulapeter.kubrikoCreator.ui.theme.ProvideInterfaceScale
import com.pandulapeter.kubrikoCreator.ui.windowTitle
import com.pandulapeter.kubrikoCreator.window.CreatorWindowExceptionHandler
import com.pandulapeter.kubrikoCreator.window.ExtendedTitleBar
import com.pandulapeter.kubrikoCreator.window.ProvideTrackpadPinches
import com.pandulapeter.kubrikoCreator.window.TitleBarAppearance
import com.pandulapeter.kubrikoCreator.window.TitleBarInsets
import com.pandulapeter.kubrikoCreator.window.extendContentIntoTitleBar
import com.pandulapeter.kubrikoCreator.window.handleSystemQuit
import com.pandulapeter.kubrikoCreator.window.rememberIsFullscreen
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.ic_icon
import org.jetbrains.compose.resources.painterResource
import java.awt.Dimension
import java.io.File

/**
 * Starts Kubriko Creator. A project folder passed as the first argument is opened right away.
 */
@OptIn(ExperimentalComposeUiApi::class)
fun main(args: Array<String>) {
    // A Gradle or IDE run has no app bundle, so macOS would show the Java launcher's name in the menu bar.
    System.setProperty("apple.awt.application.name", "Kubriko Creator")
    val graph = AppGraph.create()
    val leavingGuard = LeavingGuard(isAssistantWorking = { graph.assistant.isWorking.value }, stopAssistant = graph.assistant::stopAll)
    application {
        val controller = graph.controller
        val settings by graph.creatorSettings.settings.collectAsState()
        val screen by controller.screen.collectAsState()
        val openProjectDirectory = (screen as? AppScreen.Workspace)?.controller?.project?.rootDirectory
        LaunchedEffect(openProjectDirectory) { graph.assistant.setProject(openProjectDirectory) }
        val recentProjects by controller.recentProjects.collectAsState()
        val homeFolder = remember { File(System.getProperty("user.home")) }
        val defaultParentDirectory = settings.defaultProjectFolder?.let(::File) ?: homeFolder
        val windowState = rememberWindowState(width = 1280.dp, height = 820.dp)
        var titleBar by remember { mutableStateOf<ExtendedTitleBar?>(null) }
        LaunchedEffect(Unit) {
            args.firstOrNull()?.let { controller.openProject(File(it)) }
        }
        val quit = remember {
            AppQuit(
                scope = graph.scope,
                leaving = { proceed -> leavingGuard.leave(controller.screen.value.projectGuard(), proceed) },
                shutdown = { graph.shutdown() },
                exit = { exitApplication() },
            ).also { handleSystemQuit(it::request) }
        }
        val isQuitting by quit.isQuitting.collectAsState()
        val isAskingAboutTheAssistant by leavingGuard.isAsking.collectAsState()
        var recoveries by remember { mutableIntStateOf(0) }
        val exceptionHandler = remember {
            CreatorWindowExceptionHandler(
                report = controller::reportUnexpectedProblem,
                onRecover = {
                    (controller.screen.value as? AppScreen.Workspace)?.uiState?.closeDialogs()
                    recoveries++
                },
            )
        }
        CompositionLocalProvider(LocalWindowExceptionHandlerFactory provides exceptionHandler.factory) {
            SwingWindow(
                title = screen.windowTitle(),
                icon = painterResource(Res.drawable.ic_icon),
                state = windowState,
                onCloseRequest = quit::request,
                init = { window ->
                    titleBar = window.extendContentIntoTitleBar()
                    window.minimumSize = Dimension(960, 600)
                },
            ) {
                TitleBarInsets(
                    titleBar = titleBar,
                    isFullscreen = rememberIsFullscreen(window = window, windowState = windowState),
                ) {
                    key(recoveries) {
                        ProvideInterfaceScale(settings.interfaceScale) {
                            CreatorTheme(settings.theme) {
                                titleBar?.let { TitleBarAppearance(window = window, titleBar = it) }
                                CompositionLocalProvider(LocalIsAiEnabled provides settings.isAiEnabled) {
                                    ProvideTrackpadPinches(window.rootPane) {
                                        AppContent(
                                            screen = screen,
                                            isQuitting = isQuitting,
                                            recentProjects = recentProjects,
                                            defaultParentDirectory = defaultParentDirectory,
                                            onNewProject = { leavingGuard.leave(screen.projectGuard()) { controller.showNewProject() } },
                                            onForgetRecentProject = controller::forgetRecentProject,
                                            onCreateProject = controller::createProject,
                                            onCancelCreatingProject = controller::cancelCreatingProject,
                                            onOpenProject = { file -> leavingGuard.leave(screen.projectGuard()) { controller.openProject(file) } },
                                            onCloseProject = { leavingGuard.leave(screen.projectGuard()) { controller.closeProject() } },
                                            mcp = graph.mcp,
                                            aiClients = graph.aiClients,
                                            assistant = graph.assistant,
                                            creatorSettings = graph.creatorSettings,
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
                }
            }
        }
    }
}

/**
 * What the open project asks before it is left (the sprite editor's unsaved changes), or null when no project is open.
 */
private fun AppScreen.projectGuard(): ((proceed: () -> Unit) -> Unit)? = (this as? AppScreen.Workspace)?.controller?.selection?.let { it::leaving }
