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

import com.pandulapeter.kubrikoCreator.project.BuildFiles

/**
 * A command that does something with the project without changing it (building it, or playing the game), so it never
 * enters the undo history, and doesn't wait for or hold up changes.
 */
public interface ActionCommand<I> : EditorCommand<I> {

    /**
     * Whether it leaves everything as it was, starting no process and touching no file, so that an agent's read-only mode
     * lets it run.
     */
    public val leavesEverythingAsItWas: Boolean get() = false

    /**
     * Whether it runs the project's code, which an agent's call does only once the user allows code an agent changed to
     * run ([RunApprovals]).
     */
    public val runsProjectCode: Boolean get() = false

    /**
     * Whether it only builds the project, which runs its build files and the modules they hand to a processor
     * ([BuildFiles]) and nothing else of it, so an agent's call waits for the user only when an agent changed one of those.
     */
    public val runsBuildFiles: Boolean get() = false

    public suspend fun run(context: CommandContext, input: I): CommandOutcome

    /**
     * Runs the command for the AI tool call [origin] names, or for no conversation when it is null.
     */
    public suspend fun run(context: CommandContext, input: I, origin: AiStepOrigin?): CommandOutcome = run(context, input)

    /**
     * Runs the command as the one above does. One that runs the project's code, or only its build files, some time after it
     * began, once other builds are over or the project is built, runs it only with [permission], and gives up with why that
     * was refused: the files may have changed since the user allowed the command.
     */
    public suspend fun run(context: CommandContext, input: I, origin: AiStepOrigin?, permission: CommandRunPermission): CommandOutcome = run(context, input, origin)
}
