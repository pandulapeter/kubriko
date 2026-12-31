/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko

import com.pandulapeter.kubriko.helpers.TickSource
import com.pandulapeter.kubriko.helpers.ViewportFrameTickSource
import com.pandulapeter.kubriko.implementation.AttachedViewports
import com.pandulapeter.kubriko.logger.Logger
import com.pandulapeter.kubriko.manager.ActorManager
import com.pandulapeter.kubriko.manager.ActorManagerImpl
import com.pandulapeter.kubriko.manager.Manager
import com.pandulapeter.kubriko.manager.MetadataManager
import com.pandulapeter.kubriko.manager.MetadataManagerImpl
import com.pandulapeter.kubriko.manager.StateManager
import com.pandulapeter.kubriko.manager.StateManagerImpl
import com.pandulapeter.kubriko.manager.ViewportManager
import com.pandulapeter.kubriko.manager.ViewportManagerImpl
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.filterNot
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.plus
import kotlin.concurrent.Volatile
import kotlin.concurrent.atomics.AtomicBoolean
import kotlin.concurrent.atomics.AtomicReference
import kotlin.concurrent.atomics.ExperimentalAtomicApi
import kotlin.reflect.KClass

@OptIn(ExperimentalAtomicApi::class)
internal class KubrikoImpl(
    vararg manager: Manager,
    internal val tickSource: TickSource,
    override val isLoggingEnabled: Boolean,
    internal val instanceNameForLogging: String?,
    internal val dispatcher: CoroutineDispatcher = Dispatchers.Default,
) : Kubriko, CoroutineScope {

    override val instanceName = instanceNameForLogging ?: toString().substringAfterLast('@')
    override val coroutineContext = SupervisorJob() + dispatcher
    val managers: List<Manager> = buildList {
        // The last Manager of each class wins, keeping its own place in the registration order.
        addAll(manager.asList().asReversed().distinctBy { it::class }.asReversed())
        if (none { it is ActorManager }) add(
            0, ActorManager.newInstance(
                isLoggingEnabled = isLoggingEnabled,
                instanceNameForLogging = instanceNameForLogging,
            )
        )
        if (none { it is MetadataManager }) add(
            0, MetadataManager.newInstance(
                isLoggingEnabled = isLoggingEnabled,
                instanceNameForLogging = instanceNameForLogging,
            )
        )
        if (none { it is StateManager }) add(
            0, StateManager.newInstance(
                isLoggingEnabled = isLoggingEnabled,
                instanceNameForLogging = instanceNameForLogging,
            )
        )
        if (none { it is ViewportManager }) add(
            0, ViewportManager.newInstance(
                isLoggingEnabled = isLoggingEnabled,
                instanceNameForLogging = instanceNameForLogging,
            )
        )
    }
    /** Tick dispatch iterates this array by index: List.forEach would allocate an iterator on every tick. */
    private val managersForTick: Array<Manager> = managers.toTypedArray()
    /**
     * Copy-on-write, so that lookups from several threads (actor callbacks, composition, the tick thread) stay
     * lock-free; the map is only copied on the first lookup of each type.
     */
    private val managerCache = AtomicReference<Map<KClass<out Manager>, Manager>>(emptyMap())
    val actorManager = requireAndVerify<ActorManager, ActorManagerImpl>("ActorManager")
    val metadataManager = requireAndVerify<MetadataManager, MetadataManagerImpl>("MetadataManager")
    val stateManager = requireAndVerify<StateManager, StateManagerImpl>("StateManager")
    val viewportManager = requireAndVerify<ViewportManager, ViewportManagerImpl>("ViewportManager")
    val attachedViewports = AttachedViewports(focus = stateManager.viewportFocus, updateSize = viewportManager::onViewportSizeChanged)

    init {
        // Internal Managers must be initialized first so that custom ones could get a stable state
        actorManager.initializeInternal(this)
        metadataManager.initializeInternal(this)
        stateManager.initializeInternal(this)
        viewportManager.initializeInternal(this)
        tickSource.initializeInternal(this)
        if ((tickSource as? ViewportFrameTickSource)?.shouldPauseOnFocusLoss == true) {
            // The frame loops only see the focus when a display frame arrives, which may not happen before it is back.
            stateManager.isFocused
                .filterNot { it }
                .onEach { attachedViewports.timeline.restart() }
                .launchIn(this + Dispatchers.Main)
        }
        log(
            message = "Kubriko instance created with ${managers.size} Managers.",
            details = managers.joinToString { it::class.simpleName.orEmpty() },
            importance = Logger.Importance.HIGH,
        )
    }

    private val isInitializationClaimed = AtomicBoolean(false)

    @Volatile
    private var isInitialized = false

    @Volatile
    private var isDisposed = false

    /** True from the moment [dispose] is called, while Managers can still be accessed. */
    private val isDisposing = AtomicBoolean(false)
    internal val isDisposingInternal get() = isDisposing.load()

    /**
     * Exactly one caller initializes the instance. A concurrent caller returns without waiting (waiting would deadlock a
     * re-entrant `start()` from inside initialization); ticks are held back by [onTick] until initialization is done.
     */
    internal fun initializeInternal() {
        if (isDisposed) {
            throw IllegalStateException("Cannot initialize a disposed Kubriko instance. Create a new instance instead.")
        }
        if (isInitializationClaimed.compareAndSet(expectedValue = false, newValue = true)) {
            log("Initializing Manager instances...")
            for (manager in managers) {
                if (isDisposing.load()) break
                manager.initializeInternal(this)
            }
            if (isDisposing.load()) {
                // Another thread is disposing the instance, and may have passed the Managers that weren't initialized yet.
                disposeManagers()?.let { throw it }
                return
            }
            if (stateManager.shouldAutoStart) {
                stateManager.updateIsRunning(true)
            }
            actorManager.startProcessingOperations()
            isInitialized = true
            log("Initialized.")
        }
    }

    @Suppress("UNCHECKED_CAST")
    private inline fun <reified T : Manager, TI : T> requireAndVerify(name: String): TI = get(T::class) as? TI
            ?: throw IllegalStateException("Custom implementations of the $name interface are not supported. Use $name.newInstance() to instantiate $name.")

    @Suppress("UNCHECKED_CAST")
    override fun <T : Manager> get(managerType: KClass<T>): T {
        if (isDisposed) {
            throw IllegalStateException("Cannot access Managers on a disposed Kubriko instance.")
        }
        val cached = managerCache.load()[managerType] as? T
        if (cached != null) return cached
        val found = managers.firstOrNull { managerType.isInstance(it) } as? T
            ?: throw IllegalStateException("${managerType.simpleName} has not been registered in Kubriko.newInstance().")
        while (true) {
            val current = managerCache.load()
            if (managerCache.compareAndSet(current, current + (managerType to found))) break
        }
        return found
    }

    override fun dispose() {
        if (!isDisposing.compareAndSet(expectedValue = false, newValue = true)) return
        log("Disposing Manager instances...")
        val tickSourceFailure = failureOf { tickSource.onDisposeInternal() }
        val managerFailure = disposeManagers()
        cancel()
        managerCache.store(emptyMap())
        isInitialized = false
        isDisposed = true
        log(
            message = "Disposed.",
            importance = Logger.Importance.HIGH,
        )
        (tickSourceFailure ?: managerFailure)?.let { throw it }
    }

    /** Disposes every Manager, also those after one that fails, and returns the first failure. */
    private fun disposeManagers(): Exception? {
        var firstFailure: Exception? = null
        managers.forEach { manager ->
            val failure = failureOf { manager.onDisposeInternal() }
            if (firstFailure == null) firstFailure = failure
        }
        return firstFailure
    }

    private inline fun failureOf(disposal: () -> Unit): Exception? = try {
        disposal()
        null
    } catch (exception: Exception) {
        log(message = "A part of the instance failed to be disposed.", details = exception.stackTraceToString(), importance = Logger.Importance.HIGH)
        exception
    }

    private fun log(
        message: String,
        details: String? = null,
        importance: Logger.Importance = Logger.Importance.LOW,
    ) {
        if (isLoggingEnabled) {
            Logger.log(
                message = message,
                details = details,
                source = "Kubriko@$instanceName",
                importance = importance,
            )
        }
    }

    internal fun onTick(deltaTimeInMilliseconds: Int) {
        if (!isInitialized) return
        for (i in managersForTick.indices) {
            if (isDisposing.load()) return
            try {
                managersForTick[i].onUpdateInternal(deltaTimeInMilliseconds)
            } catch (exception: Exception) {
                // What a Manager works with may be gone if the instance is disposed on another thread during the tick.
                if (!isDisposing.load()) throw exception
                log(message = "A tick was cut short by the disposal.", details = exception.stackTraceToString())
            }
        }
    }
}
