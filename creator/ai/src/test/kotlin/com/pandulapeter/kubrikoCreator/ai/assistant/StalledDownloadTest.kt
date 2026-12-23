/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ai.assistant

import com.pandulapeter.kubrikoCreator.testing.FakeProcessRunner
import com.pandulapeter.kubrikoCreator.testing.blockingTest
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runInterruptible
import java.io.IOException
import java.net.InetAddress
import java.net.InetSocketAddress
import java.time.Duration
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

/**
 * Downloads from a server that sends half a file and then nothing, without closing the connection.
 */
class StalledDownloadTest {
    private val directory = createTempDirectory().toFile()
    private val released = CountDownLatch(1)
    private val serving = Executors.newCachedThreadPool()
    private val server = HttpServer.create(InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0).apply {
        executor = serving
        createContext("/agent") { exchange ->
            exchange.sendResponseHeaders(200, 2L * HALF)
            exchange.responseBody.write(ByteArray(HALF))
            exchange.responseBody.flush()
            released.await()
            exchange.close()
        }
        start()
    }
    private val url = "http://127.0.0.1:${server.address.port}/agent"
    private val agent = RegistryAgent("fake", "Fake Agent", "1.0.0", AgentDistribution.Binary(url, "./agent"))

    @AfterTest
    fun tearDown() {
        released.countDown()
        server.stop(0)
        serving.shutdown()
        directory.deleteRecursively()
    }

    private fun filesLeft() = directory.walkTopDown().filter { it.isFile }.toList()

    @Test
    fun aDownloadThatStopsArrivingFailsAndLeavesNothing() = blockingTest {
        val installer = BinaryAgentInstaller(directory, download = { url, target, onProgress -> BinaryAgentInstaller.httpDownload(url, target, Duration.ofMillis(300), onProgress) })
        val exception = assertFailsWith<IOException> { runInterruptible { installer.install(agent, agent.distribution as AgentDistribution.Binary) } }
        assertEquals("The download stopped arriving.", exception.message)
        assertEquals(emptyList(), filesLeft())
    }

    @Test
    fun cancellingADownloadThatStoppedArrivingEndsItAtOnceAndLeavesNothing() = blockingTest {
        val commands = AgentCommands(FakeProcessRunner(), BinaryAgentInstaller(directory), home = directory.path, ioDispatcher = Dispatchers.IO)
        val command = async { commands.of(AgentChoice.Registry(agent), npx = null, environment = emptyMap()) }
        commands.download.first { it != null && it.downloadedBytes > 0 }
        command.cancelAndJoin()
        assertNull(commands.download.value)
        assertEquals(emptyList(), filesLeft())
    }

    private companion object {
        const val HALF = 512 * 1024
    }
}
