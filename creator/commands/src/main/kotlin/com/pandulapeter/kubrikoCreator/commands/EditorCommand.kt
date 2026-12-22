/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands

import kotlinx.serialization.KSerializer

/**
 * One operation of the editor: a [ReadCommand], a [WriteCommand], a [RoutingCommand] to one, or an [ActionCommand]. Every command is registered in [CommandRegistry], which the user interface, undo and
 * redo, and the AI tool list all go through.
 *
 * @param I The command's input, a serializable class. A tool's properties carry a [Description] each, which its input
 *   schema is made with.
 */
public sealed interface EditorCommand<I> {

    /**
     * The stable identifier of the command, and the name of its AI tool: lowercase words joined by underscores.
     */
    public val name: String

    /**
     * What the command does, for a command agents get as a tool: one that does what they can't by editing the project's
     * files. Null for every other.
     */
    public val description: String? get() = null

    public val inputSerializer: KSerializer<I>

    /**
     * What the command with [input] reads or changes, so that the editor can show it while the AI runs it. Asked both
     * before and after the command runs, so it can name what the command created.
     */
    public fun target(context: CommandContext, input: I): CommandTarget? = null
}

/**
 * Whether running it changes the project, itself or through the command it leads to.
 */
internal val EditorCommand<*>.changesProject: Boolean get() = this is WriteCommand || this is RoutingCommand
