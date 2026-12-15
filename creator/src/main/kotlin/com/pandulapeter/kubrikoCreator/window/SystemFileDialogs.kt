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

import com.pandulapeter.kubrikoCreator.ui.FileChoosing
import com.pandulapeter.kubrikoCreator.ui.components.OpenDialogs
import java.awt.FileDialog
import java.awt.Frame
import java.io.File
import java.io.FilenameFilter
import javax.swing.JFileChooser
import javax.swing.UIManager

/**
 * Asks for files and folders in the system's own dialogs, over the window ([owner]). Only macOS's can be asked for a
 * folder, so the other systems' folders are picked in Swing's chooser, made to look like the system.
 *
 * @param openDialogs What the dialog counts as open in, since the system's menu bar is reached past it.
 * @param showSystemDialog Shows the system's dialog until it is answered, returning what was picked.
 * @param showFolderChooser Shows Swing's folder chooser until it is answered, returning what was picked.
 * @param folderLookAndFeel The class of the Swing look and feel the folder chooser is made in.
 */
internal class SystemFileDialogs(
    private val openDialogs: OpenDialogs,
    private val osName: String = System.getProperty("os.name").orEmpty(),
    private val showSystemDialog: (owner: Frame?, request: SystemDialogRequest) -> List<File> = ::showFileDialog,
    private val showFolderChooser: (owner: Frame?, title: String, initialDirectory: File?) -> File? = ::showSwingChooser,
    private val folderLookAndFeel: () -> String = UIManager::getSystemLookAndFeelClassName,
) : FileChoosing {

    /**
     * The window the dialogs belong to, once there is one.
     */
    var owner: Frame? = null

    override fun folder(title: String, initialDirectory: File?): File? {
        val directory = generateSequence(initialDirectory?.absoluteFile) { it.parentFile }.firstOrNull { it.isDirectory }
        return openDialogs.whileOpen {
            when (dialogKindOf(osName, isFolder = true)) {
                DialogKind.SYSTEM -> withSystemProperty(FOLDERS_PROPERTY, "true") {
                    showSystemDialog(owner, SystemDialogRequest(title = title, initialDirectory = directory)).firstOrNull()
                }
                DialogKind.SWING -> withLookAndFeel(folderLookAndFeel()) { showFolderChooser(owner, title, directory) }
            }
        }
    }

    override fun files(title: String, extensions: Set<String>, isMultiple: Boolean): List<File> = openDialogs.whileOpen {
        showSystemDialog(
            owner,
            SystemDialogRequest(title = title, extensions = extensions, pattern = filePatternOf(osName, extensions), isMultiple = isMultiple),
        )
    }

    private companion object {
        /**
         * Makes macOS's [FileDialog] ask for folders in place of files, for as long as it is "true".
         */
        const val FOLDERS_PROPERTY = "apple.awt.fileDialogForDirectories"
    }
}

/**
 * What a system's dialog is asked for.
 *
 * @param extensions The extensions of the files offered, empty for folders.
 * @param pattern What goes where the file's name does, on Windows, whose dialog offers the files that match it and
 *   ignores a [FilenameFilter].
 */
internal data class SystemDialogRequest(
    val title: String,
    val initialDirectory: File? = null,
    val extensions: Set<String> = emptySet(),
    val pattern: String? = null,
    val isMultiple: Boolean = false,
)

internal enum class DialogKind { SYSTEM, SWING }

/**
 * Which dialog asks on the system [osName]: its own for files, but for a folder only on macOS, whose is the only one
 * AWT can ask for one.
 */
internal fun dialogKindOf(osName: String, isFolder: Boolean) = if (!isFolder || osName.lowercase().contains("mac")) DialogKind.SYSTEM else DialogKind.SWING

private fun filePatternOf(osName: String, extensions: Set<String>) = if (osName.lowercase().contains("windows")) extensions.joinToString(";") { "*.$it" } else null

private inline fun <T> withSystemProperty(name: String, value: String, block: () -> T): T {
    val previous = System.getProperty(name)
    System.setProperty(name, value)
    try {
        return block()
    } finally {
        if (previous == null) System.clearProperty(name) else System.setProperty(name, previous)
    }
}

/**
 * Runs [block] with the Swing look and feel [className], or the current one where it can't be used. It is put back only
 * once [block] is done, since a chooser makes its popups and its New folder dialog while it is open.
 */
private inline fun <T> withLookAndFeel(className: String, block: () -> T): T {
    val previous = UIManager.getLookAndFeel()
    try {
        runCatching { UIManager.setLookAndFeel(className) }
        return block()
    } finally {
        UIManager.setLookAndFeel(previous)
    }
}

private fun showFileDialog(owner: Frame?, request: SystemDialogRequest): List<File> {
    val dialog = FileDialog(owner, request.title, FileDialog.LOAD)
    try {
        dialog.directory = request.initialDirectory?.path
        dialog.isMultipleMode = request.isMultiple
        if (request.extensions.isNotEmpty()) {
            dialog.filenameFilter = FilenameFilter { directory, name -> File(name).extension.lowercase() in request.extensions || File(directory, name).isDirectory }
        }
        if (request.pattern != null) dialog.file = request.pattern
        dialog.isVisible = true
        return dialog.files.toList()
    } finally {
        dialog.dispose()
    }
}

private fun showSwingChooser(owner: Frame?, title: String, initialDirectory: File?): File? = JFileChooser(initialDirectory).run {
    dialogTitle = title
    fileSelectionMode = JFileChooser.DIRECTORIES_ONLY
    if (showOpenDialog(owner) == JFileChooser.APPROVE_OPTION) selectedFile else null
}
