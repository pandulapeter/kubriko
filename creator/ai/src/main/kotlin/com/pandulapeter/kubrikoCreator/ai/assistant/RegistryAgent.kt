/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ai.assistant

import java.io.File

/**
 * An agent of the [ACP Registry](https://agentclientprotocol.com/registry).
 *
 * @param id The registry's id of the agent.
 * @param isTested Whether the agent was checked in a real session with Kubriko Creator; every other one runs on the
 *   fallbacks alone ([AgentProfile.fallback]).
 */
public data class RegistryAgent(
    val id: String,
    val name: String,
    val version: String,
    val distribution: AgentDistribution,
    val isTested: Boolean = false,
) {

    public companion object {
        private const val PATH = "PATH"
        private val isWindows = System.getProperty("os.name").orEmpty().lowercase().startsWith("windows")

        /**
         * The registry's ID of Codex, through Zed's ACP adapter.
         */
        internal const val CODEX_ID = "codex-acp"

        /**
         * Claude Code, through the ACP adapter of Anthropic, Zed, and JetBrains, which runs Anthropic's own `claude` binary
         * signed in as the user is.
         */
        public val claude: RegistryAgent = RegistryAgent(
            id = "claude-acp",
            name = "Claude Agent",
            version = "0.99.0",
            distribution = AgentDistribution.Npx("@agentclientprotocol/claude-agent-acp@0.99.0"),
            isTested = true,
        )

        /**
         * Runs [distribution] through [npx], with the folder it is in (which holds Node.js) first on the `PATH`, since an
         * app started from the Finder lacks the user's shell's `PATH`.
         *
         * @param environment More variables for the agent, such as the configuration folder it should use.
         */
        internal fun npxCommand(distribution: AgentDistribution.Npx, npx: File, environment: Map<String, String> = emptyMap()) = AgentCommand(
            program = npx.path,
            arguments = listOf("--yes", distribution.packageName) + distribution.arguments,
            environment = withFolderOnPath(npx, distribution.environment + environment),
        )

        /**
         * Runs [distribution] through [uvx], with its folder first on the `PATH`.
         *
         * @param environment More variables for the agent.
         */
        internal fun uvxCommand(distribution: AgentDistribution.Uvx, uvx: File, environment: Map<String, String> = emptyMap()) = AgentCommand(
            program = uvx.path,
            arguments = listOf(distribution.packageName) + distribution.arguments,
            environment = withFolderOnPath(uvx, distribution.environment + environment),
        )

        /**
         * [variables] with [program]'s folder first on the `PATH`, so that what it starts in turn is found next to it: on
         * the `PATH` they set, if they set one, and on Kubriko Creator's own otherwise.
         *
         * @param isNameCaseSensitive Whether `Path` is another variable than `PATH`, which it isn't on Windows.
         */
        internal fun withFolderOnPath(program: File, variables: Map<String, String> = emptyMap(), isNameCaseSensitive: Boolean = !isWindows): Map<String, String> {
            val name = variables.keys.firstOrNull { it.equals(PATH, ignoreCase = !isNameCaseSensitive) } ?: PATH
            return variables + (name to listOfNotNull(program.parent, variables[name] ?: System.getenv(PATH)).joinToString(File.pathSeparator))
        }
    }
}
