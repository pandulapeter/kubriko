/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.assistant

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.staticCompositionLocalOf
import com.pandulapeter.kubrikoCreator.actors.GeneratedCodeLocation
import com.pandulapeter.kubrikoCreator.foundation.isWebAddress
import com.pandulapeter.kubrikoCreator.screenplay.Mention
import com.pandulapeter.kubrikoCreator.screenplay.PageLinks
import com.pandulapeter.kubrikoCreator.ui.QuickOpenTarget
import com.pandulapeter.kubrikoCreator.ui.components.LocalSystemOpening
import com.pandulapeter.kubrikoCreator.ui.components.MarkdownChip
import com.pandulapeter.kubrikoCreator.ui.components.MarkdownLinks
import com.pandulapeter.kubrikoCreator.ui.components.SystemOpening
import com.pandulapeter.kubrikoCreator.ui.isCode
import com.pandulapeter.kubrikoCreator.ui.open
import com.pandulapeter.kubrikoCreator.ui.screenplay.canOpenOutside
import com.pandulapeter.kubrikoCreator.ui.selectTypeGeneratedInto
import com.pandulapeter.kubrikoCreator.workspace.SelectionController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

/**
 * What follows the links of the assistant's messages, where the workspace provides it.
 */
internal val LocalTranscriptLinks = staticCompositionLocalOf<MarkdownLinks?> { null }

/**
 * The [LocalTranscriptLinks] of the project at [rootDirectory], whose generated code is at [codeLocation].
 */
@Composable
internal fun rememberTranscriptLinks(
    selection: SelectionController,
    codeLocation: GeneratedCodeLocation?,
    rootDirectory: File,
): MarkdownLinks {
    val scope = rememberCoroutineScope()
    val systemOpening = LocalSystemOpening.current
    return remember(selection, codeLocation, rootDirectory, systemOpening) {
        object : MarkdownLinks {
            override fun chipOf(destination: String): MarkdownChip? = null

            override fun onLinkClick(destination: String) = selection.follow(destination, codeLocation, rootDirectory, systemOpening, scope)
        }
    }
}

/**
 * Goes where [destination], a link an agent wrote, points: a web address in the browser, a file of the project in the
 * workspace's center (its type, for generated code) or in the system's app for it, and any other file only there. What is
 * gone, or isn't safe to hand to the system ([canOpenOutside]), is told instead.
 */
private fun SelectionController.follow(
    destination: String,
    codeLocation: GeneratedCodeLocation?,
    rootDirectory: File,
    systemOpening: SystemOpening,
    scope: CoroutineScope,
) {
    if (isWebAddress(destination)) return systemOpening.openAddress(destination)
    val files = agentFilesOf(destination, rootDirectory)
    scope.launch {
        val linked = withContext(Dispatchers.IO) { linkedFileOf(files, rootDirectory) } ?: return@launch systemOpening.tellUnopened(files.lastOrNull()?.path ?: destination)
        val path = linked.path
        val mention = Mention.of(path ?: linked.file.path)
        when {
            path != null && selectTypeGeneratedInto(path, codeLocation) -> Unit
            path != null && (canOpenOutside(mention) || mention.isShownInCenter) -> open(QuickOpenTarget.File(mention), rootDirectory, systemOpening::openFile)
            path == null && (canOpenOutside(mention) || mention is Mention.Document) -> systemOpening.openFile(linked.file)
            else -> systemOpening.tellUnopened(linked.file.path)
        }
    }
}

/**
 * A file a link leads to.
 *
 * @param path Its path from the project's root, or null for a file outside the project.
 */
internal class LinkedFile(
    val file: File,
    val path: String?,
)

/**
 * The first of [files] that is there, or null if none is. A file is of the project in [rootDirectory] however its path gets
 * there: the project may be open through a symbolic link, while an agent names the folder behind it. Reads the disk.
 */
internal fun linkedFileOf(files: List<File>, rootDirectory: File): LinkedFile? = try {
    files.firstOrNull { it.isFile }?.let { file ->
        val root = rootDirectory.absoluteFile.normalize()
        val canonicalRoot = root.canonicalFile
        LinkedFile(file, pathIn(root, file) ?: pathIn(canonicalRoot, file) ?: pathIn(canonicalRoot, file.canonicalFile))
    }
} catch (_: IOException) {
    null
}

private fun pathIn(root: File, file: File) = if (file.startsWith(root)) file.toRelativeString(root).replace(File.separatorChar, '/') else null

private val Mention.isShownInCenter
    get() = this is Mention.ActorType || this is Mention.ManagerType || this is Mention.Scene || this is Mention.Page || this is Mention.Document || isCode(path)

/**
 * The files [destination] may name, as agents write them, the likeliest reading first: a path from [rootDirectory] or from
 * the root of the disk, with either system's separators, or a `file:` address, any of them with a line after it (`:12`,
 * `:12:5`, `#L12`). Each path is read as written before it is read as Markdown and addresses encode it, and on Windows with
 * every backslash separating folders before only those that escape nothing. Empty if it names none, or one on another
 * computer, which Windows would send the user's credentials to for only looking.
 */
internal fun agentFilesOf(destination: String, rootDirectory: File, isWindows: Boolean = File.separatorChar == '\\'): List<File> {
    val path = withoutFileScheme(destination.replace(lineSuffix, ""))
    if (path == null || otherComputer.containsMatchIn(path)) return emptyList()
    val projectRoot = rootDirectory.absoluteFile.normalize()
    return listOfNotNull(path.replace('\\', '/').takeIf { isWindows }, path, withSlashes(path)).flatMap { reading ->
        val root = diskRoot.find(reading)?.value
        val written = reading.removePrefix(root.orEmpty())
        val decoded = PageLinks.resolve(pagePath = "", destination = written) ?: return@flatMap emptyList()
        if (root != null) {
            listOf(File(root + written), File(root + decoded)).filterNot { otherComputer.containsMatchIn(it.path) }
        } else {
            listOf(File(projectRoot, written).normalize(), File(projectRoot, decoded)).filter { it.startsWith(projectRoot) }
        }
    }.distinct()
}

/**
 * [address] without the `file:` scheme it may have, whose path has a slash more than a drive letter needs, or null for one
 * on another computer (`file://computer/…`).
 */
private fun withoutFileScheme(address: String): String? {
    if (!address.startsWith(FILE_SCHEME, ignoreCase = true)) return address
    val path = address.substring(FILE_SCHEME.length)
    val computer = computerOfFileAddress.find(path)?.groupValues?.get(1).orEmpty()
    return when {
        drive.containsMatchIn(computer) -> path.removePrefix("//")
        computer.isEmpty() || computer.equals("localhost", ignoreCase = true) -> path.removePrefix("//$computer").replace(slashBeforeDrive, "")
        else -> null
    }
}

/**
 * [path] with slashes for the backslashes separating its folders: all of them after a drive letter, and otherwise those not
 * escaping punctuation, as Markdown lets them.
 */
private fun withSlashes(path: String) = if (drive.containsMatchIn(path)) path.replace('\\', '/') else path.replace(windowsSeparator, "/")

private const val FILE_SCHEME = "file:"
private val computerOfFileAddress = Regex("^//([^/\\\\]*)")
private val otherComputer = Regex("^[/\\\\]{2}")
private val slashBeforeDrive = Regex("^/(?=[A-Za-z]:)")
private val lineSuffix = Regex("(:\\d+(-\\d+)?(:\\d+)?|#L\\d+.*)$")
private val drive = Regex("^[A-Za-z]:")
private val windowsSeparator = Regex("\\\\(?=[\\p{L}\\p{N}])")
private val diskRoot = Regex("^([A-Za-z]:)?/+")
