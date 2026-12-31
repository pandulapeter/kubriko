/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.gamepadInput.implementation

import java.util.concurrent.locks.LockSupport
import kotlin.concurrent.thread

/**
 * Runs what it is given on one thread of its own, whichever one asks, which waits until it is done. Allocates nothing, so that
 * it can be asked on every tick. The thread starts with the first task and lasts as long as the process.
 */
internal class DedicatedThread(private val name: String) {

    private var worker: Thread? = null
    private var caller: Thread? = null
    private var failure: Throwable? = null

    /** Written last, by both sides, so that the other one sees the rest. */
    @Volatile
    private var task: Runnable? = null

    /** Throws what [task] throws. Must not be called from a task. */
    @Synchronized
    fun runAndWait(task: Runnable) {
        val worker = worker ?: thread(isDaemon = true, name = name, block = ::runTasks).also { worker = it }
        caller = Thread.currentThread()
        this.task = task
        LockSupport.unpark(worker)
        var wasInterrupted = false
        while (this.task != null) {
            LockSupport.park(this)
            // An interrupted thread can't be parked, and the task can't be left half done.
            if (Thread.interrupted()) wasInterrupted = true
        }
        caller = null
        if (wasInterrupted) Thread.currentThread().interrupt()
        failure?.let {
            failure = null
            throw it
        }
    }

    private fun runTasks() {
        while (true) {
            val task = task
            if (task == null) {
                LockSupport.park(this)
                continue
            }
            try {
                task.run()
            } catch (throwable: Throwable) {
                failure = throwable
            }
            val caller = caller
            this.task = null
            LockSupport.unpark(caller)
        }
    }
}
