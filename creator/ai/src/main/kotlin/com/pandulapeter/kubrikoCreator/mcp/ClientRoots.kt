/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.mcp

import io.modelcontextprotocol.kotlin.sdk.server.ServerSession
import io.modelcontextprotocol.kotlin.sdk.shared.RequestOptions
import io.modelcontextprotocol.kotlin.sdk.types.McpException
import io.modelcontextprotocol.kotlin.sdk.types.Method
import io.modelcontextprotocol.kotlin.sdk.types.RPCError
import io.modelcontextprotocol.kotlin.sdk.types.RootsListChangedNotification
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.net.URI
import java.net.URISyntaxException
import java.util.concurrent.atomic.AtomicInteger
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/**
 * The folders the client of [session] works in (its MCP roots), asked for once per open project and again when the client
 * says they changed.
 *
 * @param waits How long each try at asking waits for the answer. There are several, since a request sent before the client
 *   opened the stream it hears the server on is lost without an error, as the first tool call's may be.
 */
internal class ClientRoots(
    private val session: ServerSession,
    private val ioDispatcher: CoroutineDispatcher,
    private val waits: List<Duration> = defaultWaits,
) {
    private class Answer(val projectDirectory: File, val change: Int, val foldersElsewhere: List<File>)

    private val asking = Mutex()
    private val changes = AtomicInteger()
    private var answer: Answer? = null

    init {
        session.setNotificationHandler<RootsListChangedNotification>(Method.Defined.NotificationsRootsListChanged) {
            changes.incrementAndGet()
            CompletableDeferred(Unit)
        }
    }

    /**
     * The client's folders when the project in [projectDirectory] has nothing to do with any of them, or none when it does
     * or the client doesn't say where it works.
     */
    suspend fun foldersElsewhere(projectDirectory: File): List<File> {
        if (session.clientCapabilities?.roots == null) return emptyList()
        return asking.withLock {
            val change = changes.get()
            val known = answer?.takeIf { it.projectDirectory == projectDirectory && it.change == change }
            known ?: Answer(projectDirectory, change, withContext(ioDispatcher) { elsewhere(list(), projectDirectory) }).also { answer = it }
        }.foldersElsewhere
    }

    private suspend fun list(): List<String> {
        for (wait in waits) {
            try {
                return session.listRoots(options = RequestOptions(timeout = wait)).roots.map { it.uri }
            } catch (exception: CancellationException) {
                currentCoroutineContext().ensureActive()
                return emptyList()
            } catch (exception: Exception) {
                if ((exception as? McpException)?.code != RPCError.ErrorCode.REQUEST_TIMEOUT) return emptyList()
            }
        }
        return emptyList()
    }

    internal companion object {
        private val defaultWaits = listOf(250.milliseconds, 750.milliseconds, 4.seconds)

        /**
         * The folders [uris] name if the project in [projectDirectory] neither lies in nor holds any of them, or none if it
         * does or one of them can't be told. Blocks.
         */
        internal fun elsewhere(uris: List<String>, projectDirectory: File): List<File> {
            val folders = uris.map { fileOf(it) ?: return emptyList() }
            return try {
                val project = projectDirectory.canonicalFile
                val isHere = folders.map { it.canonicalFile }.any { project.startsWith(it) || it.startsWith(project) }
                if (isHere) emptyList() else folders
            } catch (_: IOException) {
                emptyList()
            }
        }

        /**
         * The file a root's [uri] names, also when the client only put `file://` before a path, as some do, or null if it
         * names none on this computer.
         */
        internal fun fileOf(uri: String): File? {
            val file = try {
                File(URI(uri))
            } catch (_: URISyntaxException) {
                null
            } catch (_: IllegalArgumentException) {
                null
            }
            return file ?: File(uri.removePrefix("file://")).takeIf { it.isAbsolute }
        }
    }
}
