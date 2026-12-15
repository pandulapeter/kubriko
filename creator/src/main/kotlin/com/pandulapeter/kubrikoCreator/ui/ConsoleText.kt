/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui

import androidx.compose.runtime.Composable
import com.pandulapeter.kubrikoCreator.console.ConsoleEntry
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.console_with_prefix
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.stringResource

/**
 * This line as the console shows it, its strings read through [resolve]. Inlined, so that [resolve] can be a Composable
 * for a line on screen, and suspend for one that isn't.
 */
internal inline fun ConsoleEntry.textOf(resolve: (StringResource, List<String>) -> String): String = when (this) {
    is ConsoleEntry.Status -> resolve(text.resource, arguments)
    is ConsoleEntry.Problem -> location?.let { resolve(Res.string.console_with_prefix, listOf(it, message)) } ?: message
    is ConsoleEntry.BuildOutput -> line
    is ConsoleEntry.Log -> source?.let { resolve(Res.string.console_with_prefix, listOf(it, message)) } ?: message
    is ConsoleEntry.SessionFailure -> message
}

@Composable
internal fun ConsoleEntry.text(): String = textOf { resource, arguments -> stringResource(resource, *arguments.toTypedArray()) }

/**
 * What the console shows for [entries], a line each, also for those scrolled out of view.
 */
internal suspend fun consoleText(entries: List<ConsoleEntry>): String = entries
    .map { entry -> entry.textOf { resource, arguments -> getString(resource, *arguments.toTypedArray()) } }
    .joinToString("\n")
