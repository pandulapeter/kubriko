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

/** Runs its tasks on one thread of its own, one after the other. It starts with the first one and lasts as long as the process. */
internal class DedicatedThread(private val name: String) {

    private var worker: Thread? = null
    private val requestedTasks = ArrayDeque<Task>()

    /** Returns once [action] has run, and throws what it throws. Must not be called from a task. */
    fun runAndWait(action: Runnable) = Task(action).run {
        request()
        await(Long.MAX_VALUE)
        throwFailure()
    }

    private fun runTasks() {
        while (true) {
            val task = synchronized(requestedTasks) { requestedTasks.removeFirstOrNull() }
            if (task == null) LockSupport.park(this) else task.runAction()
        }
    }

    /** Runs [action] whenever requested. Meant to be kept, as neither [request] nor [await] allocates. */
    inner class Task(private val action: Runnable) {

        @Volatile
        private var isPending = false

        @Volatile
        private var waiter: Thread? = null

        @Volatile
        private var failure: Throwable? = null

        /** Has the task run soon, unless it is still to finish an earlier run. Only one thread may do so at a time. */
        fun request() {
            if (isPending) return
            isPending = true
            val worker = synchronized(requestedTasks) {
                requestedTasks.addLast(this)
                worker ?: thread(isDaemon = true, name = name, block = ::runTasks).also { worker = it }
            }
            LockSupport.unpark(worker)
        }

        /** Returns once the requested run has finished, or after [timeoutInNanoseconds]. */
        fun await(timeoutInNanoseconds: Long) {
            val startTime = System.nanoTime()
            var wasInterrupted = false
            waiter = Thread.currentThread()
            while (isPending) {
                val remainingTime = timeoutInNanoseconds - (System.nanoTime() - startTime)
                if (remainingTime <= 0) break
                LockSupport.parkNanos(this, remainingTime)
                // An interrupted thread can't be parked.
                if (Thread.interrupted()) wasInterrupted = true
            }
            waiter = null
            if (wasInterrupted) Thread.currentThread().interrupt()
        }

        /** Throws what the latest run threw, once. */
        fun throwFailure() {
            failure?.let {
                failure = null
                throw it
            }
        }

        internal fun runAction() {
            try {
                action.run()
            } catch (throwable: Throwable) {
                failure = throwable
            }
            isPending = false
            LockSupport.unpark(waiter)
        }
    }
}
