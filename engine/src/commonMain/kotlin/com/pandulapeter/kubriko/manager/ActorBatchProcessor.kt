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
import com.pandulapeter.kubriko.implementation.identityHashOf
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
import kotlin.concurrent.atomics.AtomicReference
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
     * The scene, for whoever takes it to release its actors, which is only done once: null as soon as [dispose] has. A batch that is
     * being applied meanwhile sees that, and releases what it was about to add itself.
     */
    @OptIn(ExperimentalAtomicApi::class)
    private val ownedActors = AtomicReference<PersistentList<Actor>?>(_allActors.value)

    /** How many of a batch's actors were told of being added. Only used by the processor. */
    private var greetedActorCount = 0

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
     * The actors of [membersOf], kept from one batch to the next: building it anew costs an entry for every actor in the scene, on
     * every batch. It is trusted only for the very list it was left describing, so a batch that failed halfway leaves the next one to
     * build it again.
     */
    private val members = SceneMembers()
    private var membersOf: List<Actor>? = null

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
        ownedActors.exchange(null)?.forEach(::release)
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
        } catch (e: Exception) {
            log(
                "Actor batch processing failed.",
                e.stackTraceToString(),
            )
        }
    }

    /**
     * The [initialActors] and what the groups among them hold, each once: of several equal ones only the first, but for those that
     * [memberOf] finds in the scene, which are all of them, or of [allowsEquals].
     */
    private inline fun flattenActors(initialActors: List<Actor>, allowsEquals: Boolean, memberOf: (Actor) -> SceneMember?): List<Actor> {
        val result = ArrayList<Actor>()
        val visit = members.newVisit()
        val visited = HashSet<VisitedActor>()
        // A list that another thread changes meanwhile can give a null that its type rules out.
        val queue = ArrayDeque<Actor?>(initialActors)
        while (queue.isNotEmpty()) {
            val current = checkNotNull(queue.removeFirst()) { "A list of actors changed while it was read." }
            val member = memberOf(current)
            val isFirstOfEquals = visited.add(VisitedActor(current, allowsEquals))
            val isKnown = if (member == null) !isFirstOfEquals else member.visit == visit
            if (isKnown) continue
            member?.visit = visit
            result.add(current)
            if (current is Group) {
                for (child: Actor? in current.actors) {
                    if (child == null || VisitedActor(child, allowsEquals) !in visited || memberOf(child) != null) {
                        queue.addLast(child)
                    }
                }
            }
        }
        return result
    }

    /**
     * The actors one operation is about, or none if finding them out fails in the game's own code ([Group.actors] throws, or changes
     * while it is read), so that this costs that operation alone and never the rest of the batch. Unlike a failed callback it isn't
     * rethrown, as it can be a race that shows once in many games, and would end the app there.
     */
    private inline fun actorsOfOperation(name: String, find: () -> List<Actor>): List<Actor> = try {
        find()
    } catch (e: Exception) {
        log(
            "$name dropped: its actors could not be read.",
            e.stackTraceToString(),
        )
        emptyList()
    }

    /**
     * Prepares every addition before choosing how to apply the batch, and only once: [Group.actors] may build new
     * children on each read, and the ones applied have to be the ones checked.
     */
    private fun processBatch(batch: List<Operation>) {
        val additions = batch.map { operation ->
            if (operation is Operation.Add) {
                actorsOfOperation("Addition") { newcomersOf(flattenActors(operation.actors, operation.allowsEquals) { null }).also(::nameIdentifiables) }
            } else {
                emptyList()
            }
        }
        val onlyAppends = batch.all { it is Operation.Add } && additions.none { actors -> actors.any { it is Unique } }
        if (onlyAppends) appendActors(batch, additions) else rebuildActors(batch, additions)
    }

    /**
     * Applies a batch that only adds actors, none of them [Unique], at the cost of what it adds rather than of what the
     * scene holds: the new lists share their existing part with the published ones, and a derived list none of the
     * actors belongs in stays as it is.
     */
    @OptIn(ExperimentalAtomicApi::class)
    private fun appendActors(batch: List<Operation>, additions: List<List<Actor>>) {
        val publishedList = ownedActors.load() ?: return
        refreshMembers(publishedList)
        val newlyAdded = ArrayList<Actor>()
        for ((index, operation) in batch.withIndex()) {
            for (actor in additions[index]) {
                if (members.add(actor, allowsEquals = (operation as? Operation.Add)?.allowsEquals == true) != null) newlyAdded.add(actor)
            }
        }
        if (newlyAdded.isEmpty()) {
            membersOf = publishedList
            return
        }
        val firstFailure = runAdditionCallbacks(newlyAdded)
        val newPublishedList = publishedList.addingAll(newlyAdded)
        if (!handOver(publishedList, newPublishedList, newlyAdded)) return
        dynamicActors.append(newlyAdded.filterIsInstance<Dynamic>())
        visibleActors.append(newlyAdded.filterIsInstance<Visible>())
        if (shouldComposeLayers) overlayActors.append(newlyAdded.filterIsInstance<Overlay>())
        typedActorLists.append(newlyAdded)
        _allActors.publish(newPublishedList)
        membersOf = newPublishedList
        if (firstFailure != null) {
            scope.launch { throw firstFailure }
        }
    }

    /** Makes [members] hold the actors of [publishedList] as they are now, and distrusts it until the batch is applied. */
    private fun refreshMembers(publishedList: List<Actor>) {
        if (membersOf === publishedList) members.refresh() else members.reset(publishedList)
        membersOf = null
    }

    @OptIn(ExperimentalUuidApi::class)
    private fun nameIdentifiables(actors: List<Actor>) {
        for (actor in actors) {
            if (actor is Identifiable && actor.name == null) actor.name = Uuid.random().toString()
        }
    }

    @OptIn(ExperimentalAtomicApi::class)
    private fun rebuildActors(batch: List<Operation>, additions: List<List<Actor>>) {
        val publishedList = ownedActors.load() ?: return
        refreshMembers(publishedList)
        // One working copy for the whole batch, so a batch of individual calls stays linear.
        val rebuild = SceneRebuild(members)
        for ((index, operation) in batch.withIndex()) {
            when (operation) {
                is Operation.Add -> rebuild.add(additions[index], operation.allowsEquals)
                is Operation.Remove -> rebuild.remove(actorsOfOperation("Removal") { flattenActors(operation.actors, allowsEquals = false, members::itselfInScene) }.asReversed())
                is Operation.RemoveAll -> rebuild.removeAll()
                is Operation.Track -> Unit
            }
        }
        val scene = rebuild.finish()
        val added = rebuild.added
        val removed = rebuild.removed
        val firstFailure = runAdditionCallbacks(added)
        if (rebuild.hasChanged) {
            val newPublishedList = scene.toPersistentList()
            if (!handOver(publishedList, newPublishedList, added)) return
            publishDerivedActorLists(scene)
            typedActorLists.update(
                added = rebuild.remaining,
                removed = removed,
                moved = rebuild.moved,
                previous = rebuild.previous,
                scene = scene,
            )
            _allActors.publish(newPublishedList)
            membersOf = newPublishedList
        } else {
            membersOf = publishedList
        }
        val failure = runRemovalCallbacks(removed, firstFailure)
        if (failure != null) {
            scope.launch { throw failure }
        }
    }

    /** What is left of [actors] with only the last [Unique] one of each class, after all others. */
    private fun newcomersOf(actors: List<Actor>): List<Actor> {
        if (actors.none { it is Unique }) return actors
        val (uniques, others) = actors.partition { it is Unique }
        return others + uniques.associateBy { it::class }.values
    }

    /**
     * Replaces what [dispose] would release, [current], by [next], unless it already did: then nobody else will ever release the
     * [added] actors, so that is done here, and false is returned.
     */
    @OptIn(ExperimentalAtomicApi::class)
    private fun handOver(current: PersistentList<Actor>, next: PersistentList<Actor>, added: List<Actor>): Boolean {
        if (greetedActorCount == added.size && ownedActors.compareAndSet(current, next)) return true
        for (index in 0 until greetedActorCount) release(added[index])
        return false
    }

    /** Returns the batch's first failure, as [runActorCallback] does. No more actors are told of being added once the instance is disposed. */
    @OptIn(ExperimentalAtomicApi::class)
    private fun runAdditionCallbacks(actors: List<Actor>): Exception? {
        var failure: Exception? = null
        greetedActorCount = 0
        for (actor in actors) {
            if (isDisposing.load()) break
            greetedActorCount++
            failure = runActorCallback(actor, "onAdded", failure) { actor.onAdded(kubrikoImpl) }
        }
        return failure
    }

    private fun release(actor: Actor) {
        if (actor is Disposable) runActorCallback(actor, "dispose", null) { actor.dispose() }
    }

    /** Returns the batch's first failure, as [runActorCallback] does. Once the instance is disposed, actors are only released. */
    @OptIn(ExperimentalAtomicApi::class)
    private fun runRemovalCallbacks(removedActors: Collection<Actor>, firstFailure: Exception?): Exception? {
        var failure = firstFailure
        for (actor in removedActors) {
            if (actor is Disposable) {
                failure = runActorCallback(actor, "dispose", failure) { actor.dispose() }
            }
            if (!isDisposing.load()) failure = runActorCallback(actor, "onRemoved", failure) { actor.onRemoved() }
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
    } catch (e: Exception) {
        log(
            "Actor callback failed: $callbackName of $actor.",
            e.stackTraceToString(),
        )
        // Nothing here suspends, so a cancellation is one of the callback's own, which a coroutine would take for its end if rethrown.
        firstFailure ?: if (e is CancellationException) IllegalStateException("$callbackName of $actor was cancelled.", e) else e
    }

    /**
     * This and the other enqueuing functions below send on the caller's own thread rather than from a coroutine, which
     * is what makes operations reach the processor in the order they were issued: a coroutine each would leave that
     * order to the dispatcher, and a removal arriving before the addition it undoes would find nothing to remove. The
     * unbounded channel is what allows it - enqueueing never suspends. Only the ordering is the caller's; the
     * processing stays on the processor.
     */
    fun add(actors: List<Actor>, allowsEquals: Boolean = false) {
        operationChannel.trySend(Operation.Add(actors, allowsEquals))
    }

    fun remove(actors: List<Actor>) {
        operationChannel.trySend(Operation.Remove(actors))
    }

    fun removeAll() {
        operationChannel.trySend(Operation.RemoveAll)
    }

    fun <T : Any> actorsOfType(type: KClass<T>): StateFlow<ImmutableList<T>> =
        typedActorLists.ofType(type, allActors) { operationChannel.trySend(Operation.Track(type)) }

    /**
     * An actor in a hash set, told apart from others equal to it if [allowsEquals]. It keeps the hash code [actor] had: that may change
     * at any moment, and the sets of the web and iOS throw if they find that out as they grow. It is read even if [allowsEquals], so
     * that an actor that fails to tell it costs its own operation rather than the whole batch.
     */
    private class VisitedActor(private val actor: Actor, private val allowsEquals: Boolean) {
        private val hash = actor.hashCode().let { if (allowsEquals) identityHashOf(actor) else it }

        override fun equals(other: Any?) = other is VisitedActor && other.hash == hash &&
                (other.actor === actor || (!allowsEquals && other.actor == actor))

        override fun hashCode() = hash
    }

    private sealed class Operation {
        class Add(val actors: List<Actor>, val allowsEquals: Boolean) : Operation()
        class Remove(val actors: List<Actor>) : Operation()
        data object RemoveAll : Operation()

        /** Changes no actor: rebuilds the list of [type], which was started from a scene a batch may have been replacing. */
        class Track(val type: KClass<*>) : Operation()
    }
}
