/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.foundation

import org.junit.Assume.assumeFalse
import org.junit.Assume.assumeNoException
import java.io.File
import java.io.IOException
import java.net.URI
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SystemOpenerTest {
    private val file = File.createTempFile("opened", ".json").apply { deleteOnExit() }
    private val handedOver = mutableListOf<String>()

    private fun opener(isLinux: Boolean = false, xdgOpenExitCode: Int = 0, desktop: ((Any) -> Unit)? = { handedOver += "desktop $it" }) = SystemOpener(
        browse = desktop,
        openFile = desktop,
        isLinux = isLinux,
        startXdgOpen = {
            handedOver += "xdg-open $it"
            ProcessBuilder("sh", "-c", "exit $xdgOpenExitCode").start()
        },
    )

    @Test
    fun addressesAndFilesAreHandedToTheSystem() {
        opener().browse("https://nodejs.org/en/download")
        opener().open(file)
        assertEquals(listOf("desktop ${URI("https://nodejs.org/en/download")}", "desktop $file"), handedOver)
    }

    @Test
    fun whateverKeepsThemFromOpeningIsAnIoException() {
        listOf(IOException(), IllegalArgumentException(), UnsupportedOperationException(), SecurityException()).forEach { thrown ->
            assertFailsWith<IOException>("$thrown") { opener { throw thrown }.browse("https://kubriko.com") }
            assertFailsWith<IOException>("$thrown") { opener { throw thrown }.open(file) }
        }
        assertFailsWith<IOException> { opener(desktop = null).browse("https://kubriko.com") }
        assertFailsWith<IOException> { opener().open(File(file.path + ".gone")) }
        assertFailsWith<IOException> { opener().browse("https://my games/<Ball>") }
        assertEquals(emptyList(), handedOver)
    }

    @Test
    fun onlyWebAndMailAddressesAreHandedToTheBrowser() {
        listOf("C:\\game\\Ball.kt", "file:///Applications/Calculator.app", "src/Ball.kt").forEach { address ->
            assertFalse(isWebAddress(address))
            assertFailsWith<IOException>(address) { opener().browse(address) }
        }
        assertTrue(isWebAddress("HTTPS://kubriko.com"))
        assertTrue(isWebAddress("mailto:someone@example.com"))
        assertEquals(emptyList(), handedOver)
    }

    @Test
    fun linuxFallsBackToXdgOpen() {
        assumeFalse(System.getProperty("os.name").startsWith("Windows"))
        opener(isLinux = true, desktop = null).browse("https://kubriko.com")
        opener(isLinux = true) { throw UnsupportedOperationException() }.open(file)
        assertEquals(listOf("xdg-open https://kubriko.com", "xdg-open ${file.absolutePath}"), handedOver)
        assertFailsWith<IOException> { opener(isLinux = true, xdgOpenExitCode = 3, desktop = null).browse("https://kubriko.com") }
    }

    @Test
    fun whatBrowsersTakeAndUrisDoNotIsEncoded() {
        opener().browse("https://kubriko.com/a|b{c}^\"d\"?q=café 100%&r=%20#[1]")
        opener().browse("https://kubriko.com/?a[]=1")
        assertEquals(
            listOf("desktop https://kubriko.com/a%7Cb%7Bc%7D%5E%22d%22?q=caf%C3%A9%20100%25&r=%20#%5B1%5D", "desktop https://kubriko.com/?a[]=1"),
            handedOver,
        )
    }

    @Test
    fun aLinkToAFileOfAnotherKindIsNotOpened() {
        val directory = Files.createTempDirectory("links").toFile()
        try {
            val program = File(directory, "program.command").apply { writeText("") }
            val sameKind = File(directory, "same.json")
            val anotherKind = File(directory, "another.json")
            try {
                Files.createSymbolicLink(sameKind.toPath(), file.toPath())
                Files.createSymbolicLink(anotherKind.toPath(), program.toPath())
            } catch (exception: IOException) {
                assumeNoException("Links need a permission on Windows.", exception)
            }
            opener().open(sameKind)
            assertFailsWith<IOException> { opener().open(anotherKind) }
            assertEquals(listOf("desktop $sameKind"), handedOver)
        } finally {
            directory.deleteRecursively()
        }
    }
}
