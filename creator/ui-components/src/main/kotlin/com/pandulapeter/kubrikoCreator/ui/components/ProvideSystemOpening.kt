/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.foundation.openInBrowser
import com.pandulapeter.kubrikoCreator.foundation.openInSystemEditor
import com.pandulapeter.kubrikoCreator.uiComponents.generated.resources.Res
import com.pandulapeter.kubrikoCreator.uiComponents.generated.resources.action_close
import com.pandulapeter.kubrikoCreator.uiComponents.generated.resources.action_copy
import com.pandulapeter.kubrikoCreator.uiComponents.generated.resources.unopened_message
import com.pandulapeter.kubrikoCreator.uiComponents.generated.resources.unopened_title
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource
import java.io.File
import java.io.IOException

/**
 * Gives [content] the [LocalSystemOpening] opening things for real, with a dialog showing what couldn't be opened.
 *
 * @param browse Opens an address, throwing an [IOException] when it can't. Called on [ioDispatcher], as is [open].
 */
@Composable
public fun ProvideSystemOpening(
    browse: (String) -> Unit = ::openInBrowser,
    open: (File) -> Unit = ::openInSystemEditor,
    ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    content: @Composable () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val opening = remember(browse, open, ioDispatcher) { ReportingSystemOpening(browse, open, scope, ioDispatcher) }
    CompositionLocalProvider(LocalSystemOpening provides opening, content = content)
    opening.unopened?.let { UnopenedDialog(target = it, onDismiss = opening::dismiss) }
}

private class ReportingSystemOpening(
    private val browse: (String) -> Unit,
    private val open: (File) -> Unit,
    private val scope: CoroutineScope,
    private val ioDispatcher: CoroutineDispatcher,
) : SystemOpening {
    var unopened by mutableStateOf<String?>(null)
        private set

    override fun openAddress(address: String) = attempt(address) { browse(address) }

    override fun openFile(file: File) = attempt(file.path) { open(file) }

    override fun tellUnopened(target: String) {
        unopened = target
    }

    fun dismiss() {
        unopened = null
    }

    private fun attempt(target: String, action: () -> Unit) {
        scope.launch {
            try {
                withContext(ioDispatcher) { action() }
            } catch (_: IOException) {
                tellUnopened(target)
            }
        }
    }
}

@Composable
private fun UnopenedDialog(
    target: String,
    onDismiss: () -> Unit,
) = CreatorDialog(
    title = stringResource(Res.string.unopened_title),
    maxWidth = 520.dp,
    onDismiss = onDismiss,
    confirmButton = {
        Button(
            onClick = {
                copyToClipboard(target)
                onDismiss()
            },
        ) { Text(stringResource(Res.string.action_copy)) }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(Res.string.action_close)) } },
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(text = stringResource(Res.string.unopened_message), style = MaterialTheme.typography.bodyMedium)
        SelectionContainer {
            Text(text = target, style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace))
        }
    }
}
