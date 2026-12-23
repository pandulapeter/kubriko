/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.workspace

import com.pandulapeter.kubrikoCreator.commands.RunPermission

/**
 * The project's builds, which never overlap each other ([CreatorTaskRunner]).
 */
internal interface ProjectBuilds {
    /**
     * Runs [block], which builds with what it is given, once every change made so far is written and no other build runs,
     * and keeps every other one waiting until it returns. So it may wait neither for the user nor for a build of anything
     * else's.
     */
    suspend fun <T> holding(block: suspend (BuildHold) -> T): T
}

/**
 * Builds the project while every other build waits ([ProjectBuilds.holding]).
 */
internal interface BuildHold {
    /**
     * Runs one of the init script's tasks in the game's module with Kubriko Creator's [properties], reporting compiler errors
     * (or, when the build reports none, the end of its output) in the console.
     *
     * @return Whether the build succeeded.
     */
    suspend fun runTask(taskName: String, properties: Map<String, String>): Boolean

    /**
     * Runs the task at [taskPath] (in any of the project's modules), as [runTask] does.
     */
    suspend fun runTaskAt(taskPath: String): Boolean

    /**
     * The Gradle path of the game's module, asked from Gradle only if it hasn't named it yet.
     */
    suspend fun gameModulePath(): String

    /**
     * Says that everything is built, though other builds go on waiting for what is done with it.
     */
    fun onBuilt()
}

/**
 * Builds the project's code and runs it, which is the only way any of it runs: with [permission] asked once [build] is done,
 * and [run] right after, all while no other build runs, what runs is what was compared. Where the user has to be asked, other
 * builds go on meanwhile, and once the run is allowed, it is all done again, since what is built may have changed.
 *
 * @param build Builds the code, returning what [run] needs of it, or null if it couldn't.
 * @param run Runs what was built, or puts it where nothing changes it any more. It returns once the code is read, not once
 *   it ends, since builds wait for it.
 * @return What [run] returned, or null if nothing was built or it may not run.
 */
internal suspend fun <B : Any, T : Any> ProjectBuilds.buildAndRun(
    permission: RunPermission,
    build: suspend (BuildHold) -> B?,
    run: suspend (hold: BuildHold, built: B) -> T,
): T? {
    while (true) {
        var isRefused = false
        val result = holding { hold ->
            val built = build(hold)
            when {
                built == null -> null
                permission.isGiven() -> run(hold, built)
                else -> null.also { isRefused = true }
            }
        }
        if (!isRefused) return result
        if (!permission.ask()) return null
    }
}
