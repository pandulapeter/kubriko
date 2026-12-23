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
import com.pandulapeter.kubrikoCreator.ui.open
import com.pandulapeter.kubrikoCreator.ui.screenplay.canOpenOutside
import com.pandulapeter.kubrikoCreator.ui.selectTypeGeneratedInto
import com.pandulapeter.kubrikoCreator.workspace.SelectionController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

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
    val file = agentFileOf(destination, rootDirectory) ?: return systemOpening.tellUnopened(destination)
    scope.launch {
        if (!withContext(Dispatchers.IO) { file.isFile }) return@launch systemOpening.tellUnopened(file.path)
        val root = rootDirectory.absoluteFile.normalize()
        val path = if (file.startsWith(root)) file.toRelativeString(root).replace(File.separatorChar, '/') else null
        val mention = Mention.of(path ?: file.path)
        when {
            path != null && selectTypeGeneratedInto(path, codeLocation) -> Unit
            path != null && (canOpenOutside(mention) || mention.isShownInCenter) -> open(QuickOpenTarget.File(mention), rootDirectory, systemOpening::openFile)
            path == null && (canOpenOutside(mention) || mention is Mention.Document) -> systemOpening.openFile(file)
            else -> systemOpening.tellUnopened(file.path)
        }
    }
}

private val Mention.isShownInCenter
    get() = this is Mention.ActorType || this is Mention.ManagerType || this is Mention.Scene || this is Mention.Page || this is Mention.Document

/**
 * The file [destination] names, as agents write them: a path from [rootDirectory] or from the root of the disk, with either
 * system's separators, or a `file:` address, any of them with a line after it (`:12`, `:12:5`, `#L12`); or null if it
 * names none.
 */
internal fun agentFileOf(destination: String, rootDirectory: File): File? {
    val path = withSlashes(withoutFileScheme(destination.replace(lineSuffix, "")))
    val root = diskRoot.find(path)?.value
    val fromRoot = PageLinks.resolve(pagePath = "", destination = path.removePrefix(root.orEmpty()))
    return when {
        root != null -> fromRoot?.let { File(root + it) }
        fromRoot != null -> File(rootDirectory.absoluteFile.normalize(), fromRoot)
        else -> null
    }
}

/**
 * [address] without the `file:` scheme it may have, whose path has a slash more than a drive letter needs.
 */
private fun withoutFileScheme(address: String): String {
    if (!address.startsWith(FILE_SCHEME, ignoreCase = true)) return address
    return address.substring(FILE_SCHEME.length).replace(slashesOfFileAddress, "/").replace(slashBeforeDrive, "")
}

/**
 * [path] with slashes for the backslashes separating its folders: all of them after a drive letter, and otherwise those not
 * escaping punctuation, as Markdown lets them.
 */
private fun withSlashes(path: String) = if (drive.containsMatchIn(path)) path.replace('\\', '/') else path.replace(windowsSeparator, "/")

private const val FILE_SCHEME = "file:"
private val slashesOfFileAddress = Regex("^/{2,3}(?=[^/])")
private val slashBeforeDrive = Regex("^/(?=[A-Za-z]:)")
private val lineSuffix = Regex("(:\\d+(-\\d+)?(:\\d+)?|#L\\d+.*)$")
private val drive = Regex("^[A-Za-z]:")
private val windowsSeparator = Regex("\\\\(?=[A-Za-z0-9])")
private val diskRoot = Regex("^([A-Za-z]:)?/+")
