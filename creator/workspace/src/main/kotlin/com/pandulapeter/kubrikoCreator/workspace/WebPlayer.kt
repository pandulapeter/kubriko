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

import com.pandulapeter.kubrikoCreator.actors.GameStart
import com.pandulapeter.kubrikoCreator.commands.RunPermission
import com.pandulapeter.kubrikoCreator.console.ConsoleEntry
import com.pandulapeter.kubrikoCreator.gradle.EntryPoint
import com.pandulapeter.kubrikoCreator.gradle.EntryPointFinder
import com.pandulapeter.kubrikoCreator.session.WebGameServer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.net.URI
import java.util.concurrent.CopyOnWriteArrayList

/**
 * Plays the game in the browser: builds its web distribution, serves it from this computer, and opens the system's
 * browser on it. A change while it plays (its first build included) builds it again and reloads the page, which is the
 * web's stand-in for hot reload, once no other change followed it for [settlingTimeInMilliseconds], so a burst of edits
 * is one build; a change during that build builds once more after it, and stopping the game stops it. What it serves is a
 * copy ([WebGameCopies]) of a build that may run, or one no page gets yet, so a page loaded again by hand never gets more.
 *
 * @param openBrowser Opens the system's browser on an address, returning whether it could.
 * @param startServer Serves a folder, as [WebGameServer.start] does.
 * @param settlingTimeInMilliseconds How long after the last change the game is built again.
 * @param heldChange Holds a change while code an agent changed waits for the user to allow running it, since building the
 *   game again from the sources as they are now runs them.
 */
internal class WebPlayer(
    private val builds: ProjectBuilds,
    private val openBrowser: (URI) -> Boolean,
    private val console: ConsoleLog,
    private val ioDispatcher: CoroutineDispatcher,
    private val startServer: suspend (File) -> WebGameServer = WebGameServer::start,
    private val settlingTimeInMilliseconds: Long = SETTLING_TIME_IN_MILLISECONDS,
    private val heldChange: HeldGameChange = HeldGameChange(console),
) {
    /**
     * The changes each game playing now hasn't been built with yet: one that is being replaced plays on until the next one
     * may start.
     */
    private val rebuilds = CopyOnWriteArrayList<Channel<Unit>>()

    /**
     * Builds and serves the game, starting at [start], calls [onUp] once the console
     * says where and the browser is on it, and serves it, building it again after each change, until cancelled.
     *
     * @param entryPoint What is built and served, or null for the one that is chosen by then.
     * @param permission What the game is served with once it is built.
     * @param takeOver Ends the game that plays until then, if any, whose copies take the same place.
     * @return False if it couldn't be built or may not start; it never returns otherwise.
     * @throws java.io.IOException If it can't be served.
     */
    suspend fun play(
        start: GameStart,
        entryPoint: EntryPoint? = null,
        permission: RunPermission = RunPermission.Given,
        takeOver: suspend () -> Unit = {},
        onUp: () -> Unit,
    ): Boolean {
        val changes = Channel<Unit>(Channel.CONFLATED).also { rebuilds += it }
        var played: Played? = null
        try {
            val server = builds.buildAndRun(
                permission,
                build = { hold ->
                    // Whatever changed until now is built with the rest, however long the start waited.
                    changes.tryReceive()
                    (entryPoint ?: hold.entryPoint(EntryPoint.Kind.WEB))?.let { if (isBuilt(hold, it)) copiesOf(it.directory)?.let { copies -> Played(it, copies) } else null }
                },
            ) { _, built ->
                takeOver()
                played = built
                // A Kubriko Creator that quit or crashed while the game played left them behind.
                withContext(ioDispatcher) { built.copies.delete() }
                val copy = copyInto(built.copies)
                startServer(copy).also { built.copies.onServed(copy) }
            } ?: return false
            try {
                val address = server.addressOf(start)
                console.append(ConsoleEntry.Status(WorkspaceStatus.WEB_GAME_SERVED, arguments = listOf(address.toString())))
                if (!withContext(ioDispatcher) { openBrowser(address) }) {
                    console.append(ConsoleEntry.Status(WorkspaceStatus.BROWSER_NOT_OPENED, arguments = listOf(address.toString())))
                }
                onUp()
                for (change in changes) {
                    while (withTimeoutOrNull(settlingTimeInMilliseconds) { changes.receive() } != null) Unit
                    if (heldChange.mayApply(WorkspaceStatus.WEB_GAME_WAITING_FOR_APPROVAL, retry = ::onCodeChanged)) played?.let { rebuild(server, it) }
                }
                error("The changes stopped coming in while the game played.")
            } finally {
                withContext(NonCancellable + ioDispatcher) { server.close() }
            }
        } finally {
            rebuilds -= changes
            changes.close()
            played?.let { withContext(NonCancellable + ioDispatcher) { it.copies.delete() } }
        }
    }

    /**
     * The game a browser plays: the [entryPoint] it was started from, whichever is chosen since, and the [copies] served of it.
     */
    private class Played(val entryPoint: EntryPoint, val copies: WebGameCopies)

    private suspend fun isBuilt(hold: BuildHold, entryPoint: EntryPoint) = hold.runOwnTask(EntryPointFinder.WEB_TASK_NAME, entryPoint)

    private suspend fun copyInto(copies: WebGameCopies): File = withContext(ioDispatcher) { copies.copy() }

    /**
     * Where the game just built in [module] is copied to while it plays, or null once the console says that it has no page.
     */
    private suspend fun copiesOf(module: File): WebGameCopies? {
        val directory = File(module, DISTRIBUTION_PATH)
        if (withContext(ioDispatcher) { File(directory, WebGameServer.PAGE).isFile }) return WebGameCopies(directory, File(module, COPIES_PATH))
        console.append(ConsoleEntry.Status(WorkspaceStatus.WEB_GAME_MISSING, isError = true, arguments = listOf(directory.path)))
        return null
    }

    private suspend fun rebuild(server: WebGameServer, played: Played) {
        try {
            builds.buildAndRun(
                heldChange.permissionToApply(WorkspaceStatus.WEB_GAME_WAITING_FOR_APPROVAL, retry = ::onCodeChanged),
                build = { hold -> if (isBuilt(hold, played.entryPoint)) copyInto(played.copies) else null },
            ) { _, copy ->
                server.reload(copy)
                played.copies.onServed(copy)
                console.append(ConsoleEntry.Status(WorkspaceStatus.WEB_GAME_RELOADED))
            }
        } catch (exception: CancellationException) {
            throw exception
        } catch (exception: Exception) {
            console.append(ConsoleEntry.Status(WorkspaceStatus.UNEXPECTED_PROBLEM, isError = true, arguments = listOf(exception.toString())))
        }
    }

    /**
     * Builds the game again and reloads the page, if it plays in the browser, or once it does if it is starting.
     */
    fun onCodeChanged() {
        rebuilds.forEach { it.trySend(Unit) }
    }

    internal companion object {
        const val SETTLING_TIME_IN_MILLISECONDS = 1_000L

        /**
         * Where [EntryPointFinder.WEB_TASK_NAME] puts the game, under its module.
         */
        val DISTRIBUTION_PATH = listOf("build", "dist", "wasmJs", "developmentExecutable").joinToString(File.separator)

        /**
         * Where the copies of it a browser plays are, under its module.
         */
        val COPIES_PATH = listOf("build", "kubrikoCreator", "web").joinToString(File.separator)
    }
}
