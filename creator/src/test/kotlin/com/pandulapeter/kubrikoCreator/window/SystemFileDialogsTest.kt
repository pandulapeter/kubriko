/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.window

import com.pandulapeter.kubrikoCreator.testing.testDirectory
import com.pandulapeter.kubrikoCreator.ui.components.OpenDialogs
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SystemFileDialogsTest {
    private val openDialogs = OpenDialogs()
    private val requests = mutableListOf<SystemDialogRequest>()

    private fun dialogs(
        osName: String,
        chooseFolder: (File?) -> File? = { error("The folder chooser isn't expected.") },
        answer: (SystemDialogRequest) -> List<File> = { error("The system's dialog isn't expected.") },
    ) = SystemFileDialogs(
        openDialogs = openDialogs,
        osName = osName,
        showSystemDialog = { _, request -> answer(request.also(requests::add)) },
        showFolderChooser = { _, _, directory -> chooseFolder(directory) },
    )

    @Test
    fun foldersOnMacOsUseTheSystemsDialog() {
        val folder = testDirectory()
        var property: String? = null
        val picked = dialogs("Mac OS X") {
            property = System.getProperty(FOLDERS_PROPERTY)
            listOf(folder)
        }.folder("Choose", folder)
        assertEquals(folder, picked)
        assertEquals("true", property)
        assertNull(System.getProperty(FOLDERS_PROPERTY))
        assertEquals(listOf(SystemDialogRequest(title = "Choose", initialDirectory = folder)), requests)
    }

    @Test
    fun foldersElsewhereUseTheChooser() = listOf("Windows 11", "Linux").forEach { osName ->
        val folder = testDirectory()
        assertEquals(folder, dialogs(osName, chooseFolder = { folder }).folder("Choose"))
        assertEquals(emptyList(), requests)
    }

    @Test
    fun aFolderThatIsGoneStartsInTheClosestOneAboveIt() {
        val folder = testDirectory()
        val asked = mutableListOf<File?>()
        val dialogs = dialogs("Linux", chooseFolder = { null.also { _ -> asked += it } })
        assertNull(dialogs.folder("Choose", File(folder, "moved/game")))
        assertNull(dialogs.folder("Choose"))
        assertEquals(listOf(folder, null), asked)
    }

    @Test
    fun filesUseTheSystemsDialogEverywhere() = listOf("Mac OS X", "Windows 11", "Linux").forEach { osName ->
        requests.clear()
        val file = File("ball.png")
        assertEquals(listOf(file), dialogs(osName) { listOf(file) }.files("Choose", setOf("png", "jpg"), isMultiple = true))
        assertEquals("Choose", requests.single().title)
        assertEquals(setOf("png", "jpg"), requests.single().extensions)
        assertTrue(requests.single().isMultiple)
    }

    @Test
    fun onWindowsTheExtensionsAreThePattern() {
        dialogs("Windows 11") { emptyList() }.files("Choose", setOf("png", "jpg"))
        dialogs("Linux") { emptyList() }.files("Choose", setOf("png", "jpg"))
        assertEquals(listOf("*.png;*.jpg", null), requests.map { it.pattern })
    }

    @Test
    fun theFolderPropertyIsPutBackWhenTheDialogThrows() {
        System.setProperty(FOLDERS_PROPERTY, "false")
        try {
            assertFailsWith<IllegalStateException> { dialogs("Mac OS X") { throw IllegalStateException("Broken.") }.folder("Choose") }
            assertEquals("false", System.getProperty(FOLDERS_PROPERTY))
        } finally {
            System.clearProperty(FOLDERS_PROPERTY)
        }
    }

    @Test
    fun aDialogCountsAsOpenUntilItIsAnswered() {
        val wasOpen = mutableListOf<Boolean>()
        dialogs("Mac OS X") { emptyList<File>().also { wasOpen += openDialogs.isAnyOpen } }.run {
            files("Choose", setOf("png"))
            folder("Choose")
        }
        assertEquals(listOf(true, true), wasOpen)
        assertFalse(openDialogs.isAnyOpen)
        assertFailsWith<IllegalStateException> { dialogs("Linux") { throw IllegalStateException("Broken.") }.files("Choose", setOf("png")) }
        assertFalse(openDialogs.isAnyOpen)
    }

    private companion object {
        const val FOLDERS_PROPERTY = "apple.awt.fileDialogForDirectories"
    }
}
