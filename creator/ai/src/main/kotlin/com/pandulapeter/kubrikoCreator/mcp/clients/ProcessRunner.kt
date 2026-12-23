/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.mcp.clients

/**
 * Runs the command-line programs of AI tools. Every call blocks, and throws a [ProcessTimeoutException] when the program or
 * the user's shell doesn't end in time.
 */
public interface ProcessRunner {

    /**
     * Whether [command] can be found.
     */
    public fun exists(command: String): Boolean

    /**
     * The full path of the program [command] runs, as the user's shell finds it, or null if it isn't found or there
     * is no such shell.
     */
    public fun locate(command: String): String?

    /**
     * Runs [command] with [arguments], returning once it has ended.
     */
    public fun run(command: String, arguments: List<String>): Result

    /**
     * The aliases the user's shell defines, by name, or none where there is no such shell.
     */
    public fun aliases(): Map<String, String>

    /**
     * @param output What the program printed, standard output and errors together.
     */
    public data class Result(
        val exitCode: Int,
        val output: String,
    )
}
