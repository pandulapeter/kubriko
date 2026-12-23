/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.manager

import com.pandulapeter.kubriko.KubrikoImpl
import com.pandulapeter.kubriko.actor.Actor
import com.pandulapeter.kubriko.actor.traits.Disposable
import com.pandulapeter.kubriko.actor.traits.Dynamic
import com.pandulapeter.kubriko.actor.traits.Group
import com.pandulapeter.kubriko.actor.traits.Identifiable
import com.pandulapeter.kubriko.actor.traits.Overlay
import com.pandulapeter.kubriko.actor.traits.Unique
import com.pandulapeter.kubriko.actor.traits.Visible
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.concurrent.atomics.AtomicBoolean
import kotlin.concurrent.atomics.ExperimentalAtomicApi
import kotlin.reflect.KClass
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

internal class ActorBatchProcessor(
    private val shouldComposeLayers: Boolean,
    private val log: (message: String, details: String?) -> Unit,
) {
    private val _allActors = ActorListFlow<PersistentList<Actor>>(persistentListOf())
    val allActors: StateFlow<ImmutableList<Actor>> = _allActors
    private lateinit var kubrikoImpl: KubrikoImpl
    private lateinit var scope: CoroutineScope
    private val operationChannel = Channel<Operation>(Channel.UNLIMITED)
    private var isProcessingStarted = false
    private var processorJob: Job? = null

    @OptIn(ExperimentalAtomicApi::class)
    private val isDisposing = AtomicBoolean(false)
    /**
     * This and the two lists below are derived by the batch processor itself and published before [allActors] (so
     * before any removal callback), rather than through a main-thread hop that would keep feeding removed actors to
     * the tick loop for a while.
     */
    val dynamicActors = PublishedActors<Dynamic>()
    val visibleActors = PublishedActors<Visible>()
    val overlayActors = PublishedActors<Overlay>()

    private val typedActorLists = TypedActorLists()

    /**
     * Which actors [membershipOf] holds, kept from one batch to the next: building it anew costs an entry for every
     * actor in the scene, on every batch. It is trusted only for the very list it was left describing, so a batch
     * that failed halfway leaves the next one to build it again.
     */
    private val membership = HashSet<Actor>()
    private var membershipOf: List<Actor>? = null

    /**
     * What the actors' hash codes were when [membership] took them, in the order of the scene. An actor that is a data class
     * with mutable properties changes its own while it is in the scene, and could no longer be found.
     */
    private var membershipHash = INITIAL_HASH

    /**
     * Applies every operation queued so far synchronously on the calling thread, round after round until the
     * callbacks enqueue nothing more, then starts the background batch processor. Runs once per instance, when the
     * Kubriko instance is first started, so that `onAdded` always sees every Manager initialized and the first tick
     * sees the initial scene.
     */
    @OptIn(ExperimentalAtomicApi::class)
    fun start(kubrikoImpl: KubrikoImpl, scope: CoroutineScope, dispatcher: CoroutineDispatcher) {
        if (isProcessingStarted) return
        isProcessingStarted = true
        this.kubrikoImpl = kubrikoImpl
        this.scope = scope
        while (true) {
            val firstOperation = operationChannel.tryReceive().getOrNull() ?: break
            processBatchStartingWith(firstOperation)
        }
        processorJob = scope.launch(dispatcher) {
            while (isActive && !isDisposing.load()) {
                processBatchStartingWith(operationChannel.receive())
            }
        }
    }

    /**
     * Releases the resources of the actors still in the scene: [Disposable.dispose] only, since [Actor.onRemoved]
     * carries game logic that must not fire on teardown.
     */
    @OptIn(ExperimentalAtomicApi::class)
    fun dispose() {
        isDisposing.store(true)
        processorJob?.cancel()
        processorJob = null
        for (actor in _allActors.value) {
            if (actor is Disposable) {
                runActorCallback(actor, "dispose", null) { actor.dispose() }
            }
        }
    }

    @OptIn(ExperimentalAtomicApi::class)
    private fun processBatchStartingWith(firstOperation: Operation) {
        if (isDisposing.load()) return
        try {
            val batch = mutableListOf(firstOperation)
            while (true) {
                val operation = operationChannel.tryReceive().getOrNull() ?: break
                batch.add(operation)
            }
            val operations = batch.filter { it !is Operation.Track }
            try {
                if (operations.isNotEmpty()) processBatch(operations)
            } finally {
                // A new type's list may have been started from a scene that is gone, whatever became of the batch.
                for (operation in batch) {
                    if (operation is Operation.Track) typedActorLists.recompute(operation.type, _allActors.value)
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            log(
                "Actor batch processing failed.",
                e.stackTraceToString(),
            )
        }
    }

    private fun flattenActors(initialActors: List<Actor>): List<Actor> {
        val result = ArrayList<Actor>()
        val visited = HashSet<Actor>()
        val queue = ArrayDeque(initialActors)
        while (queue.isNotEmpty()) {
            val current = queue.removeFirst()
            if (!visited.add(current)) continue
            result.add(current)
            if (current is Group) {
                for (child in current.actors) {
                    if (child !in visited) {
                        queue.addLast(child)
                    }
                }
            }
        }
        return result
    }

    /**
     * Flattens every addition before choosing how to apply the batch, and only once: [Group.actors] may build new
     * children on each read, and the ones applied have to be the ones checked.
     */
    private fun processBatch(batch: List<Operation>) {
        val flattenedAdditions = batch.map { if (it is Operation.Add) flattenActors(it.actors) else emptyList() }
        val onlyAppends = batch.all { it is Operation.Add } && flattenedAdditions.none { actors -> actors.any { it is Unique } }
        if (onlyAppends) appendActors(flattenedAdditions) else rebuildActors(batch, flattenedAdditions)
    }

    /**
     * Applies a batch that only adds actors, none of them [Unique], at the cost of what it adds rather than of what the
     * scene holds: the new lists share their existing part with the published ones, and a derived list none of the
     * actors belongs in stays as it is.
     */
    @OptIn(ExperimentalAtomicApi::class)
    private fun appendActors(flattenedAdditions: List<List<Actor>>) {
        val publishedList = _allActors.value
        refreshMembership(publishedList, publishedList)
        val newlyAdded = ArrayList<Actor>()
        for (actors in flattenedAdditions) {
            nameIdentifiables(actors)
            for (actor in actors) {
                val hash = actor.hashCode()
                if (membership.add(actor)) {
                    newlyAdded.add(actor)
                    membershipHash = membershipHash.combinedWith(hash)
                }
            }
        }
        if (newlyAdded.isEmpty()) {
            membershipOf = publishedList
            return
        }
        var firstFailure: Exception? = null
        for (actor in newlyAdded) {
            firstFailure = runActorCallback(actor, "onAdded", firstFailure) { actor.onAdded(kubrikoImpl) }
        }
        dynamicActors.append(newlyAdded.filterIsInstance<Dynamic>())
        visibleActors.append(newlyAdded.filterIsInstance<Visible>())
        if (shouldComposeLayers) overlayActors.append(newlyAdded.filterIsInstance<Overlay>())
        typedActorLists.append(newlyAdded)
        val newPublishedList = publishedList.addingAll(newlyAdded)
        _allActors.publish(newPublishedList)
        membershipOf = newPublishedList
        if (isDisposing.load()) return
        val failure = firstFailure
        if (failure != null) {
            scope.launch { throw failure }
        }
    }

    /** Makes [membership] hold [actors], which are the ones of [publishedList], and distrusts it until the batch is applied. */
    private fun refreshMembership(actors: List<Actor>, publishedList: List<Actor>) {
        val hash = actors.orderedHash()
        if (membershipOf !== publishedList || membershipHash != hash) {
            membership.clear()
            membership.addAll(actors)
            membershipHash = hash
        }
        membershipOf = null
    }

    private fun List<Actor>.orderedHash(): Long {
        var hash = INITIAL_HASH
        for (actor in this) hash = hash.combinedWith(actor.hashCode())
        return hash
    }

    private fun Long.combinedWith(hash: Int) = this * HASH_MULTIPLIER + hash

    @OptIn(ExperimentalUuidApi::class)
    private fun nameIdentifiables(actors: List<Actor>) {
        for (actor in actors) {
            if (actor is Identifiable && actor.name == null) actor.name = Uuid.random().toString()
        }
    }

    @OptIn(ExperimentalAtomicApi::class)
    private fun rebuildActors(batch: List<Operation>, flattenedAdditions: List<List<Actor>>) {
        val publishedList = _allActors.value
        // One mutable working copy plus a membership index for the whole batch, so a batch of individual calls stays
        // linear and bulk removal never scans the whole list per removed actor.
        val workingList = ArrayList<Actor>(publishedList.size)
        workingList.addAll(publishedList)
        val workingSet = membership
        refreshMembership(workingList, publishedList)
        var didChange = false
        val newlyAdded = LinkedHashSet<Actor>()
        // By the actor asked for, which may only be equal to the one in the scene, whose removal it is.
        val newlyRemoved = LinkedHashMap<Actor, Actor>()
        val moved = ArrayList<Actor>()
        // Actors no longer in workingSet that workingList still holds. They leave it together, in one pass, so that a
        // batch of single removals doesn't walk the whole scene for each of them.
        val pendingRemovals = HashSet<Actor>()

        fun compact() {
            if (pendingRemovals.isEmpty()) return
            workingList.removeAll { actor ->
                val isRemoved = actor in pendingRemovals
                if (isRemoved) newlyRemoved[actor] = actor
                isRemoved
            }
            pendingRemovals.clear()
        }
        for ((index, op) in batch.withIndex()) {
            when (op) {
                is Operation.Add -> {
                    val flattened = flattenedAdditions[index]
                    val latestUniqueByClass = LinkedHashMap<KClass<out Actor>, Actor>()
                    val nonUnique = ArrayList<Actor>(flattened.size)
                    for (a in flattened) {
                        if (a is Unique) latestUniqueByClass[a::class] = a
                        else nonUnique.add(a)
                    }
                    val newActors = ArrayList<Actor>(nonUnique.size + latestUniqueByClass.size).apply {
                        addAll(nonUnique)
                        addAll(latestUniqueByClass.values)
                    }
                    nameIdentifiables(newActors)
                    if (latestUniqueByClass.isNotEmpty()) {
                        compact()
                        val uniqueTypesToReplace = latestUniqueByClass.keys
                        val iterator = workingList.iterator()
                        while (iterator.hasNext()) {
                            val actor = iterator.next()
                            if (actor::class in uniqueTypesToReplace && actor !== latestUniqueByClass[actor::class]) {
                                iterator.remove()
                                workingSet.remove(actor)
                                newlyRemoved[actor] = actor
                                didChange = true
                            }
                        }
                    }
                    for (a in newActors) {
                        if (workingSet.add(a)) {
                            // Coming back puts an actor at the end, so its old place has to go first.
                            if (a in pendingRemovals) compact()
                            workingList.add(a)
                            didChange = true
                            if (newlyRemoved.remove(a) != null) {
                                moved.add(a)
                            } else {
                                newlyAdded.add(a)
                            }
                        }
                    }
                }

                is Operation.Remove -> {
                    val flattenedActors = flattenActors(op.actors).asReversed()
                    val validRemovals = flattenedActors.filter { it in workingSet }
                    if (validRemovals.isNotEmpty()) {
                        for (a in validRemovals) {
                            workingSet.remove(a)
                            pendingRemovals.add(a)
                            newlyRemoved[a] = a
                        }
                        didChange = true
                    }
                }

                is Operation.RemoveAll -> {
                    compact()
                    if (workingList.isNotEmpty()) {
                        for (actor in workingList) newlyRemoved[actor] = actor
                        workingList.clear()
                        workingSet.clear()
                        didChange = true
                    }
                }

                is Operation.Track -> Unit
            }
        }
        compact()
        val initialHash = membershipHash
        membershipHash = workingList.orderedHash()
        // Checked after the new hash is taken, as a tick may change an actor's hash code at any moment.
        val isMembershipIntact = publishedList.orderedHash() == initialHash && newlyAdded.all { it in workingSet } && moved.all { it in workingSet }
        var firstFailure: Exception? = null
        for (actor in newlyAdded) {
            firstFailure = runActorCallback(actor, "onAdded", firstFailure) { actor.onAdded(kubrikoImpl) }
        }
        if (didChange) {
            publishDerivedActorLists(workingList)
            typedActorLists.update(added = newlyAdded, removed = newlyRemoved.keys, moved = moved, scene = workingList, members = workingSet)
            val newPublishedList = workingList.toPersistentList()
            _allActors.publish(newPublishedList)
            if (isMembershipIntact) membershipOf = _allActors.value
        } else if (isMembershipIntact) {
            membershipOf = publishedList
        }
        if (isDisposing.load()) return
        val failure = runRemovalCallbacks(newlyRemoved.values, firstFailure)
        if (failure != null) {
            scope.launch { throw failure }
        }
    }

    /** Returns the batch's first failure, as [runActorCallback] does. */
    private fun runRemovalCallbacks(removedActors: Collection<Actor>, firstFailure: Exception?): Exception? {
        var failure = firstFailure
        for (actor in removedActors) {
            if (actor is Disposable) {
                failure = runActorCallback(actor, "dispose", failure) { actor.dispose() }
            }
            failure = runActorCallback(actor, "onRemoved", failure) { actor.onRemoved() }
        }
        return failure
    }

    private fun publishDerivedActorLists(actors: List<Actor>) {
        val dynamics = ArrayList<Dynamic>()
        val visibles = ArrayList<Visible>()
        val overlays = ArrayList<Overlay>()
        for (actor in actors) {
            if (actor is Dynamic) dynamics.add(actor)
            if (actor is Visible) visibles.add(actor)
            if (shouldComposeLayers && actor is Overlay) overlays.add(actor)
        }
        dynamicActors.publish(dynamics)
        visibleActors.publish(visibles)
        overlayActors.publish(overlays)
    }

    /**
     * Runs one actor callback in isolation, so that a throwing actor never keeps the rest of the batch from being
     * applied. Returns the first failure of the batch: [firstFailure] if there already was one, otherwise the
     * exception thrown by [callback] (if any).
     */
    private inline fun runActorCallback(
        actor: Actor,
        callbackName: String,
        firstFailure: Exception?,
        callback: () -> Unit,
    ): Exception? = try {
        callback()
        firstFailure
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        log(
            "Actor callback failed: $callbackName of $actor.",
            e.stackTraceToString(),
        )
        firstFailure ?: e
    }

    /**
     * This and the other enqueuing functions below send on the caller's own thread rather than from a coroutine, which
     * is what makes operations reach the processor in the order they were issued: a coroutine each would leave that
     * order to the dispatcher, and a removal arriving before the addition it undoes would find nothing to remove. The
     * unbounded channel is what allows it - enqueueing never suspends. Only the ordering is the caller's; the
     * processing stays on the processor.
     */
    fun add(actors: List<Actor>) {
        operationChannel.trySend(Operation.Add(actors))
    }

    fun remove(actors: List<Actor>) {
        operationChannel.trySend(Operation.Remove(actors))
    }

    fun removeAll() {
        operationChannel.trySend(Operation.RemoveAll)
    }

    fun <T : Any> actorsOfType(type: KClass<T>): StateFlow<ImmutableList<T>> =
        typedActorLists.ofType(type, allActors) { operationChannel.trySend(Operation.Track(type)) }

    private sealed class Operation {
        class Add(val actors: List<Actor>) : Operation()
        class Remove(val actors: List<Actor>) : Operation()
        data object RemoveAll : Operation()

        /** Changes no actor: rebuilds the list of [type], which was started from a scene a batch may have been replacing. */
        class Track(val type: KClass<*>) : Operation()
    }

    private companion object {
        const val INITIAL_HASH = 1L

        /** Large and odd, so that small hash codes changing together don't cancel out. */
        const val HASH_MULTIPLIER = -7046029254386353131L
    }
}
