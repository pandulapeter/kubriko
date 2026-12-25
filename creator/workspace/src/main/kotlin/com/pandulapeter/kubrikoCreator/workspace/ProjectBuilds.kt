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
import com.pandulapeter.kubrikoCreator.gradle.EntryPoint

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
     * Runs one of the init script's tasks in the game's module, or [entryPoint]'s, with Kubriko Creator's [properties], reporting compiler errors
     * (or, when the build reports none, the end of its output) in the console.
     *
     * @return Whether the build succeeded.
     */
    suspend fun runTask(taskName: String, properties: Map<String, String>, entryPoint: EntryPoint? = null): Boolean

    /**
     * Runs the task [taskName] of the module of [entryPoint], which isn't one of the init script's, as [runTask] does.
     */
    suspend fun runOwnTask(taskName: String, entryPoint: EntryPoint): Boolean

    /**
     * The entry point of [kind] the project's build has now, or null once the console says why there is none.
     */
    suspend fun entryPoint(kind: EntryPoint.Kind): EntryPoint?

    /**
     * Says that everything is built, though other builds go on waiting for what is done with it.
     */
    fun onBuilt()

    /**
     * Says so if an agent changed the project's build files since the user last allowed code to run, once a build that read
     * them is over: they ran as they were by then, and nothing can be asked about that any more.
     *
     * @return Whether it said so.
     */
    suspend fun reportBuildChanges(): Boolean
}

/**
 * Builds the project's code and runs it, which is the only way any of it runs. All while no other build runs, [permission] is
 * asked before anything is built, since building runs the build files, and again once [build] is done, with [run] right
 * after, so that what runs is what was compared. Where the user has to be asked, other builds go on meanwhile, and once the
 * run is allowed, it is all done again, since what is built may have changed.
 *
 * @param rehearse Compiles the code where a game that plays reads none of it, for a [build] that changes what the game runs
 *   from: whether that worked, which [permission] is asked after too, or null if [build] changes nothing of the kind.
 * @param build Builds the code, returning what [run] needs of it, or null if it couldn't.
 * @param run Runs what was built, or puts it where nothing changes it any more. It returns once the code is read, not once
 *   it ends, since builds wait for it.
 * @return What [run] returned, or null if nothing was built or it may not run.
 */
internal suspend fun <B : Any, T : Any> ProjectBuilds.buildAndRun(
    permission: RunPermission,
    rehearse: suspend (BuildHold) -> Boolean? = { null },
    build: suspend (BuildHold) -> B?,
    run: suspend (hold: BuildHold, built: B) -> T,
): T? {
    var areBuildChangesSaid = false
    suspend fun reportBuildChangesOnce(hold: BuildHold) {
        if (!areBuildChangesSaid) areBuildChangesSaid = hold.reportBuildChanges()
    }
    return holdingOnceGiven(permission) { hold, isGiven ->
        val mayBuild = rehearse(hold)?.let { isCompiled ->
            reportBuildChangesOnce(hold)
            isCompiled && isGiven()
        } ?: true
        val built = if (mayBuild) build(hold).also { reportBuildChangesOnce(hold) } else null
        if (built != null && isGiven()) run(hold, built) else null
    }
}

/**
 * Builds the project without running any of what [build] makes, which still runs its build files: with [permission] asked
 * before, as [buildAndRun] does.
 *
 * @return What [build] returned, whether it worked, or false if it may not run.
 */
internal suspend fun ProjectBuilds.buildOnly(permission: RunPermission, build: suspend (BuildHold) -> Boolean): Boolean =
    holdingOnceGiven(permission) { hold, _ -> build(hold).also { hold.reportBuildChanges() } } ?: false

/**
 * Runs [block] with one hold of the builds once [permission] is given, handing it what asks for it again. Each time it isn't
 * given, the user is asked with the builds free, and it all starts over once they allowed it.
 */
private suspend fun <T : Any> ProjectBuilds.holdingOnceGiven(
    permission: RunPermission,
    block: suspend (hold: BuildHold, isGiven: suspend () -> Boolean) -> T?,
): T? {
    while (true) {
        var isRefused = false
        val isGiven: suspend () -> Boolean = { permission.isGiven().also { isRefused = !it } }
        val result = holding { hold -> if (isGiven()) block(hold, isGiven) else null }
        if (!isRefused) return result
        if (!permission.ask()) return null
    }
}
