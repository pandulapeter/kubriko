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

import com.pandulapeter.kubrikoCreator.actors.ProjectModel
import com.pandulapeter.kubrikoCreator.commands.actorTypes.CodeConversion
import com.pandulapeter.kubrikoCreator.commands.actorTypes.codeConversionOf
import com.pandulapeter.kubrikoCreator.context.RelationSubject
import com.pandulapeter.kubrikoCreator.context.SearchResults
import com.pandulapeter.kubrikoCreator.context.Usage
import com.pandulapeter.kubrikoCreator.context.findUsages
import com.pandulapeter.kubrikoCreator.context.isInProject
import com.pandulapeter.kubrikoCreator.context.mentionPathsOf
import com.pandulapeter.kubrikoCreator.context.pagesMentioning
import com.pandulapeter.kubrikoCreator.context.pagesMentioningDeleted
import com.pandulapeter.kubrikoCreator.context.readSearchedFiles
import com.pandulapeter.kubrikoCreator.context.searchProject
import com.pandulapeter.kubrikoCreator.context.writeSummary
import com.pandulapeter.kubrikoCreator.foundation.FieldEdits
import com.pandulapeter.kubrikoCreator.project.OwnWrites
import com.pandulapeter.kubrikoCreator.scenes.SceneChange
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject

/**
 * Runs commands against the open project and keeps the history of the changes they made, which undo and redo walk.
 * Changes are applied one at a time, in the order they were requested, and no command runs before the block-built types
 * were first read ([com.pandulapeter.kubrikoCreator.actors.store.BlockTypes.awaitLoaded]), which an AI client connecting
 * as the project opens would otherwise judge and change without. Used from the main thread only: the history, the AI
 * steps, and the controllers it changes aren't synchronized; [com.pandulapeter.kubrikoCreator.mcp.McpToolServer] hops
 * there for tool calls.
 *
 * @param onSceneChanges Receives what each command, undo, or redo changed in the Scene files, as the Scenes recorded it,
 *   once it finished (whether it succeeded or not), still holding the change lock. Each change is handed over once, so
 *   it follows every one even when a part of it fails. What it throws never hides what the command threw, nor fails
 *   one that was made: it goes to [scope]'s handler then ([com.pandulapeter.kubrikoCreator.foundation.reportProblem]).
 */
public class CommandExecutor(
    public val context: CommandContext,
    private val scope: CoroutineScope,
    private val onRejected: (Rejection) -> Unit = {},
    private val registry: CommandRegistry = CommandRegistry.editor,
    onSceneChanges: (List<SceneChange>) -> Unit = {},
) {
    internal val undoHistory = UndoHistory(context)
    public val history: StateFlow<CommandHistory> = undoHistory.state
    private val aiStepLog = AiStepLog()

    /**
     * The newest tool calls of AI clients ([call]), oldest first, each updated when it finishes.
     */
    public val aiSteps: StateFlow<List<AiStep>> = aiStepLog.steps

    /**
     * Numbers the AI's next steps from [next] on, if no step took that number yet, so that a project's steps go on from where
     * its last session left off rather than from 1 every time Kubriko Creator starts. It never numbers two steps alike.
     */
    public fun continueAiStepsFrom(next: Int): Unit = aiStepLog.continueFrom(next)

    private val _broughtBack = MutableSharedFlow<ActorsBroughtBack>(extraBufferCapacity = BROUGHT_BACK_BUFFER, onBufferOverflow = BufferOverflow.DROP_OLDEST)

    /**
     * The Actors each [undo] or [redo] put back into a Scene (an undone removal), once their Scene was written, so that the
     * Scene editor can select them as it selects a placed one. Undoing an AI turn ([AssistantTurns.undo]) isn't the user's step, so
     * it leaves the selection alone.
     */
    public val broughtBack: SharedFlow<ActorsBroughtBack> = _broughtBack.asSharedFlow()
    private val changes = Mutex()
    private val inFlight = ChangesInFlight()
    private val delivery = SceneChangesDelivery(context.scenes, scope, onSceneChanges)

    /**
     * The project's revision and its newest changes, for telling an agent what changed between two of its turns.
     */
    public val changeLog: ChangeLog = ChangeLog()

    /**
     * Whether the project's code may run after an agent changed it, which `start_game` asks the user before.
     */
    public val runApprovals: RunApprovals = RunApprovals(context, changes, scope)

    /**
     * The turns of the assistant's conversations, which can be undone.
     */
    public val turns: AssistantTurns = AssistantTurns(context, changeLog, changes, inFlight, runApprovals, undoHistory::forgetStepsOf)

    /**
     * Why [invocation] can't be applied right now, or null if it can.
     */
    public fun validate(invocation: Invocation<*>): Rejection? = closedRejection() ?: context.rejectChanges() ?: invocation.validate(context)

    private fun closedRejection() = if (inFlight.isClosed) Rejection(CommandProblem.PROJECT_CLOSED) else null

    /**
     * Refuses every new change from now on, and returns once the changes requested before, including those still waiting
     * for their turn, are made. A change that started is always finished, even when its caller is cancelled meanwhile, so
     * a workspace closing calls this before it cancels its scope.
     */
    public suspend fun closeAndAwaitIdle(): Unit = inFlight.closeAndAwaitIdle()

    /**
     * Runs [action] once the change being made and those waiting for their turn are made, and before any other is, so that it
     * finds none half made. Nothing a change waits for may call it.
     */
    public suspend fun <T> betweenChanges(action: suspend () -> T): T = changes.withLock { action() }

    /**
     * Applies [invocation] unless it is rejected, calling [onSuccess] once it was applied.
     *
     * @return Why it was rejected, or null if it is being applied.
     */
    public fun dispatchIfValid(invocation: Invocation<*>, onSuccess: () -> Unit = {}): Rejection? = dispatchIfValidWatching(invocation, onSuccess) {}

    /**
     * Applies [invocation] unless it is rejected, as [dispatchIfValid] does, calling [onSuccess] once it was applied and
     * [onFailure] if applying it fails after all, for a caller that waits for either (a save before closing).
     *
     * @return Why it was rejected, or null if it is being applied.
     */
    public fun dispatchIfValidWatching(invocation: Invocation<*>, onSuccess: () -> Unit, onFailure: () -> Unit): Rejection? {
        validate(invocation)?.let { return it }
        launch(invocation, onSuccess, onFailure)
        return null
    }

    /**
     * Applies [command] in the background, for user interface callbacks, reporting a rejection through [onRejected].
     * A change that needs no disk or git access shows before this returns, unless an AI tool call holds the change lock, so
     * text fields never lag behind what was typed.
     */
    public fun dispatch(invocation: Invocation<*>, onSuccess: () -> Unit = {}): Unit = launch(invocation, onSuccess = onSuccess)

    /**
     * Applies [invocation] as [dispatch] does, calling [onFailure] when it was rejected or failed, after reporting it.
     */
    public fun dispatchWatching(invocation: Invocation<*>, onSuccess: () -> Unit, onFailure: () -> Unit): Unit = launch(invocation, onSuccess, onFailure)

    /**
     * What every dispatch shares: applies [invocation] in the background, starting right away, and reports how it went.
     */
    private fun launch(invocation: Invocation<*>, onSuccess: () -> Unit = {}, onFailure: () -> Unit = {}) {
        closedRejection()?.let { return CommandOutcome.Rejected(it).report(onSuccess, onFailure) }
        val revision = changeLog.revision
        invocation.asked?.let { context.userEdits.noteShown(it.shown) }
        val settleField = FieldEdits.holding()
        inFlight.track {
            scope.launch(start = CoroutineStart.UNDISPATCHED) {
                val outcome = runCatching { execute(invocation) }
                    .also { settleField(it.getOrNull() is CommandOutcome.Success) }
                    .onFailure { onFailure() }
                    .getOrThrow()
                invocation.asked?.let { asked ->
                    when (outcome) {
                        is CommandOutcome.Success -> asked.onMade()
                        is CommandOutcome.Rejected -> asked.onRefused(AskedAndRefused(invocation.commandName, outcome.rejection, changeLog.newestOfOthers(asked.shown.name, since = revision)))
                    }
                }
                outcome.report(onSuccess, onFailure)
            }
        }
    }

    internal suspend fun execute(invocation: Invocation<*>): CommandOutcome = execute(invocation, origin = null, isByAi = false).outcome.also {
        currentCoroutineContext().ensureActive()
    }

    /**
     * Applies [invocation] for an AI client ([isByAi]) or the user. A change that leaves no result of its own returns,
     * for an AI client, the revision it made and what it changed ([writeSummary]). Once it holds the change lock, the
     * change is made whole even if the caller is cancelled meanwhile, since a half-made one would have no undo step;
     * the caller checks for its cancellation once this returns. Only what is left after it ([Applied.completion]) runs
     * without the lock.
     */
    private suspend fun execute(invocation: Invocation<*>, origin: AiStepOrigin?, isByAi: Boolean): AppliedChange =
        invocation.prepared(context).let { prepared -> execute(origin, isByAi) { Route.To(prepared) } }

    /**
     * Applies what [route] leads to, asked for once the change lock is held.
     */
    private suspend fun execute(origin: AiStepOrigin?, isByAi: Boolean, route: suspend () -> Route): AppliedChange {
        context.blockTypes?.awaitLoaded()
        val writer = origin?.conversationId ?: if (isByAi) OwnWrites.OUTSIDE_CLIENT else OwnWrites.USER
        val applied = changes.withLock { delivery.deliveringSceneChanges { wholly { writingAs(writer) { applyRoute(route(), origin, isByAi) } } } }
        return applied.complete?.invoke() ?: applied
    }

    private suspend fun applyRoute(route: Route, origin: AiStepOrigin?, isByAi: Boolean): AppliedChange = when (route) {
        is Route.To -> route.invocation.takeIf { isByAi }?.validateCall(context)?.let { AppliedChange(CommandOutcome.Rejected(it)) } ?: applyChange(route.invocation, origin, isByAi)
        is Route.Refused -> AppliedChange(CommandOutcome.Rejected(context.rejectChanges() ?: route.rejection))
    }

    private suspend fun applyChange(asked: Invocation<*>, origin: AiStepOrigin?, isByAi: Boolean): AppliedChange {
        (context.rejectChanges() ?: asked.validate(context))?.let { return AppliedChange(CommandOutcome.Rejected(it)) }
        val followed = when (val outcome = asked.followed(context)) {
            is Followed.To -> outcome
            is Followed.Refused -> return AppliedChange(CommandOutcome.Rejected(outcome.rejection))
        }
        val invocation = followed.invocation.copy(asked = null)
        // A delete leaves nothing to find the pages that mentioned it by (its mentions become plain text), so they are found before it.
        val deleted = invocation.deletedSubject.takeIf { isByAi }
        val mentionedBefore = if (deleted == null) emptyList() else mentionPathsOrNone { context.pagesMentioningDeleted(deleted) }
        val hashesBefore = if (invocation.command.keepsUndoSteps) context.contentHashesOf(withContext(context.ioDispatcher) { invocation.targets(context) }) else emptyMap()
        val typesBefore = context.model
        val applied = try {
            invocation.apply(context)
        } catch (exception: Exception) {
            return AppliedChange(CommandOutcome.Rejected(failureOf(exception)))
        }
        applied.failure?.let { return AppliedChange(CommandOutcome.Rejected(it)) }
        if (asked.asked != null && followed.edit != null) context.userEdits.add(followed.edit, asked.asked)
        val completion = applied.completion ?: return recorded(invocation, applied, hashesBefore, typesBefore, mentionedBefore, origin, isByAi)
        return AppliedChange(CommandOutcome.Success(applied.result)) {
            val failure = try {
                completion()
            } catch (exception: Exception) {
                failureOf(exception)
            }
            if (failure == null) recorded(invocation, applied, hashesBefore, typesBefore, mentionedBefore, origin, isByAi) else AppliedChange(CommandOutcome.Rejected(failure))
        }
    }

    /**
     * Records [invocation], which was [applied], in the history and the change log.
     *
     * @param hashesBefore What the files it changed held before it, [typesBefore] the types as they were then, and
     *   [mentionedBefore] the pages that mentioned what it deleted.
     */
    private suspend fun recorded(
        invocation: Invocation<*>,
        applied: Applied,
        hashesBefore: Map<CommandTarget, Int?>,
        typesBefore: ProjectModel,
        mentionedBefore: Collection<String>,
        origin: AiStepOrigin?,
        isByAi: Boolean,
    ): AppliedChange {
        if (applied.isRewritingFiles) undoHistory.forgetStepsTouching(applied.rewrittenPaths)
        undoHistory.onContentChanged(hashesBefore)
        val target = applied.target ?: applied.broughtBack?.let { CommandTarget.Scene(it.scene, it.actors.map { actor -> actor.id }) } ?: invocation.target(context)
        val revision = changeLog.record(invocation.commandName, target, origin, isByAi)
        applied.inverse?.let { inverse ->
            val entry = HistoryEntry(inverse.restoring(typesBefore), invocation.restoring(typesBefore), origin?.conversationId, revision, isByAi, mergePart = applied.mergePart)
            undoHistory.record(entry, typesBefore)
        }
        if (!isByAi || applied.result != JsonNull) return AppliedChange(CommandOutcome.Success(applied.result), target)
        val targets = withContext(context.ioDispatcher) { invocation.targets(context) }
        val mentionedIn = mentionedBefore + mentionPathsOrNone { context.pagesMentioning(context.mentionPathsOf(targets)) }
        return AppliedChange(CommandOutcome.Success(JsonObject(context.writeSummary(revision, invocation.commandName, target, mentionedIn.distinct()) + applied.details.orEmpty())), target)
    }

    /**
     * Runs the command called [name] with [arguments] decoded into its input: what an AI tool call does. Changes enter
     * the undo history like the user's own.
     *
     * @param origin Which of the assistant's conversations made the call, if one did.
     */
    public suspend fun call(name: String, arguments: JsonObject, origin: AiStepOrigin? = null, clientName: String? = null): CommandOutcome {
        val command = registry[name] ?: return CommandOutcome.Rejected(registry.missing(name))
        return call(name, command, arguments, origin, clientName)
    }

    /**
     * What applying [invocation] would do to each usage of what it deletes ([deleteWithUsages]), read while no change
     * is being made, or null if it deletes nothing.
     */
    public suspend fun usagesOf(invocation: Invocation<*>): List<Usage>? = invocation.deletedSubject?.let { subject -> changes.withLock { context.usagesOf(subject) } }

    /**
     * What converting the Actor type [actorType] to code would change, read while no change is
     * being made.
     */
    public suspend fun codeConversionOf(actorType: String): CodeConversion = changes.withLock { context.codeConversionOf(actorType) }

    /**
     * Every place that refers to [subject], read while no change is being made, or null when it is no
     * longer in the project (renamed or deleted since it was asked about).
     */
    public suspend fun findUsages(subject: RelationSubject): List<Usage>? = changes.withLock { if (context.isInProject(subject)) context.findUsages(subject) else null }

    /**
     * What [query] finds in the project's texts, at most [limit] hits, read while no change is being made.
     */
    public suspend fun searchTexts(query: String, limit: Int): SearchResults {
        context.readSearchedFiles()
        return changes.withLock { context.searchProject(query, limit) }
    }

    public fun undo(): Unit = stepForUser(isUndo = true)

    public fun redo(): Unit = stepForUser(isUndo = false)

    private fun stepForUser(isUndo: Boolean) {
        closedRejection()?.let { return CommandOutcome.Rejected(it).report() }
        inFlight.track { scope.launch(start = CoroutineStart.UNDISPATCHED) { step(isUndo, isUsers = true)?.report() } }
    }

    /**
     * Reverts the newest change, or makes the newest reverted one again. A step whose type or Scene changed outside Kubriko
     * Creator since is dropped from the history, with the older steps that change what it changes, and so is one that fails
     * unless it surely changed nothing ([UndoHistory.isUntouched]). One that changed nothing, no longer applies, or finds
     * something new where it left nothing is dropped only once it is refused twice for the same reason
     * ([UndoHistory.keepsRefused]).
     *
     * @return What happened, or null if there was nothing to step.
     */
    public suspend fun step(isUndo: Boolean): CommandOutcome? = step(isUndo, isUsers = false)

    /**
     * @param isUsers Whether the user stepped ([undo], [redo]), whose step announces what it brought back ([broughtBack])
     *   once its Scenes were delivered (or failed to be, since the Scene editor selects them only once its Scene shows
     *   them), still holding the change lock, so a later step's announcement can't come first.
     */
    private suspend fun step(isUndo: Boolean, isUsers: Boolean): CommandOutcome? = changes.withLock {
        val stepped = delivery.deliveringSceneChanges { wholly { writingAs(OwnWrites.USER) { stepHistory(isUndo) } } }
        if (isUsers) stepped?.broughtBack?.let(_broughtBack::tryEmit)
        stepped?.outcome
    }.also { currentCoroutineContext().ensureActive() }

    /**
     * Runs [change] to its end even if the caller is cancelled meanwhile, on the types as they are now, throwing what it
     * threw, the very exception rather than the copy a coroutine boundary may make of it.
     */
    private suspend fun <T> wholly(change: suspend () -> T): T = withContext(NonCancellable) { runCatching { context.blockTypes.let { if (it == null) change() else it.holdingReloads(change) } } }.getOrThrow()

    /**
     * Runs [change], which holds the change lock, attributing the files it writes to [writer] ([OwnWrites.writer]).
     */
    private suspend inline fun <T> writingAs(writer: String, change: () -> T): T {
        context.scenes.ownWrites.writer = writer
        try {
            return change()
        } finally {
            context.scenes.ownWrites.writer = null
        }
    }

    private class Stepped(val outcome: CommandOutcome, val broughtBack: ActorsBroughtBack? = null)

    private suspend fun stepHistory(isUndo: Boolean): Stepped? {
        val history = undoHistory.current
        val entry = (if (isUndo) history.undoable else history.redoable).lastOrNull() ?: return null
        val invocation = (if (isUndo) entry.revert else entry.reapply).withWordsFollowed(context.model)
        val remaining = if (isUndo) history.copy(undoable = history.undoable.dropLast(1)) else history.copy(redoable = history.redoable.dropLast(1))
        fun drop(rejection: Rejection): Stepped {
            undoHistory.current = if (isUndo) history.copy(undoable = withoutNewestAndItsTargets(history.undoable)) else history.copy(redoable = withoutNewestAndItsTargets(history.redoable))
            return Stepped(CommandOutcome.Rejected(rejection))
        }
        context.rejectChanges()?.let { return Stepped(CommandOutcome.Rejected(it)) }
        fun refuse(rejection: Rejection) = if (undoHistory.keepsRefused(entry, isUndo, rejection)) Stepped(CommandOutcome.Rejected(rejection)) else drop(rejection)
        suspend fun fail(rejection: Rejection) = if (undoHistory.isUntouched(entry)) refuse(rejection) else drop(rejection)
        undoHistory.changedOutside(entry)?.let { change -> return Rejection(CommandProblem.CHANGED_OUTSIDE, change.name).let { if (change.isInTheWay) refuse(it) else drop(it) } }
        invocation.validate(context)?.let { return refuse(it) }
        val typesBefore = context.model
        val applied = try {
            invocation.apply(context)
        } catch (exception: Exception) {
            return fail(failureOf(exception))
        }
        applied.failure?.let { return if (applied.isUnchanged) refuse(it) else fail(it) }
        changeLog.record(entry.commandName, invocation.target(context), step = if (isUndo) ChangeRecord.Step.UNDO else ChangeRecord.Step.REDO)
        val stepped = if (applied.isUnchanged) {
            entry
        } else {
            applied.inverse?.restoring(typesBefore)?.let { inverse ->
                val (revert, reapply) = if (isUndo) entry.revert to inverse else inverse to entry.reapply
                HistoryEntry(revert, reapply, entry.conversationId, entry.revision, isByAi = entry.isByAi, commandName = entry.commandName)
            }?.let { undoHistory.withContentHashes(it, typesBefore) }
        }
        undoHistory.current = when {
            stepped == null -> remaining
            isUndo -> remaining.copy(redoable = remaining.redoable + stepped)
            else -> remaining.copy(undoable = remaining.undoable + stepped)
        }.withinBudget(undoHistory.bytes)
        undoHistory.onContentChanged(entry.contentHashesBefore)
        return Stepped(CommandOutcome.Success(applied.result), applied.broughtBack)
    }

    private suspend fun <I> call(name: String, command: EditorCommand<I>, arguments: JsonObject, origin: AiStepOrigin?, clientName: String?): CommandOutcome {
        if (!command.changesProject) return callCounted(name, command, arguments, origin, clientName)
        closedRejection()?.let { return CommandOutcome.Rejected(it) }
        return inFlight.counting { callCounted(name, command, arguments, origin, clientName) }
    }

    private suspend fun <I> callCounted(name: String, command: EditorCommand<I>, arguments: JsonObject, origin: AiStepOrigin?, clientName: String?): CommandOutcome {
        context.blockTypes?.awaitLoaded()
        val input = try {
            json.decodeFromJsonElement(command.inputSerializer, arguments)
        } catch (exception: SerializationException) {
            return rejectInput(name, command, arguments, exception, origin, clientName)
        } catch (exception: IllegalArgumentException) {
            return rejectInput(name, command, arguments, exception, origin, clientName)
        }
        val step = AiStep(id = aiStepLog.newId(), toolName = name, target = command.target(context, input), isRunning = true, changesProject = command.changesProject, origin = origin, clientName = clientName)
        aiStepLog.publish(step)
        var rejection: Rejection? = null
        var appliedTarget: CommandTarget? = null
        var isMade = false
        try {
            suspend fun changed(change: suspend () -> AppliedChange) = change().also {
                appliedTarget = it.target
                isMade = it.outcome is CommandOutcome.Success
                currentCoroutineContext().ensureActive()
            }.outcome
            suspend fun run() = when (command) {
                is ReadCommand -> if (command.readsProject) changes.withLock { command.read(context, input) } else command.read(context, input)
                is WriteCommand -> changed { execute(Invocation(command, input), origin, isByAi = true) }
                is RoutingCommand -> changed {
                    execute(origin, isByAi = true) {
                        context.catchUpWithFiles()
                        command.route(context, input)
                    }
                }
                is ActionCommand ->
                    runApprovals.reject(command, origin)?.let { CommandOutcome.Rejected(it) }
                        ?: command.run(context, input, origin, runApprovals.permissionOf(command, origin))
            }
            var outcome = run()
            // An agent uses a file right after making or deleting it, with a tool or on its own, before the watcher has seen it.
            if ((outcome as? CommandOutcome.Rejected)?.rejection?.mayBeOutdated == true) {
                context.rescanFiles()
                outcome = run()
            }
            rejection = (outcome as? CommandOutcome.Rejected)?.rejection
            return outcome
        } catch (exception: CancellationException) {
            // A change made before its turn was stopped is in the history and the turn's undo, so it shows as made.
            if (!isMade) rejection = Rejection(CommandProblem.TURN_CANCELLED)
            throw exception
        } catch (throwable: Throwable) {
            rejection = Rejection(CommandProblem.INTERNAL, throwable.toString())
            throw throwable
        } finally {
            aiStepLog.publish(step.copy(target = appliedTarget ?: runCatching { command.target(context, input) }.getOrNull() ?: step.target, isRunning = false, rejection = rejection))
        }
    }

    /**
     * What [read] reads on the I/O dispatcher, or nothing when it fails: which pages mention a change only helps the agent,
     * and the change is made all the same.
     */
    private suspend fun <T> mentionPathsOrNone(read: () -> Collection<T>): Collection<T> = try {
        withContext(context.ioDispatcher) { read() }
    } catch (exception: CancellationException) {
        throw exception
    } catch (_: Exception) {
        emptyList()
    }

    /**
     * Why a command that threw wasn't applied. A cancellation isn't a rejection, so it is thrown on; an `Error`, which
     * isn't caught, reaches the scope's handler.
     */
    private fun failureOf(exception: Exception): Rejection {
        if (exception is CancellationException) throw exception
        return Rejection(CommandProblem.FAILED, exception.message ?: exception.toString())
    }

    private fun rejectInput(name: String, command: EditorCommand<*>, arguments: JsonObject, exception: Exception, origin: AiStepOrigin?, clientName: String?): CommandOutcome {
        val rejection = Rejection(CommandProblem.INPUT_INVALID, InputProblem.describe(json, command.inputSerializer, arguments, exception))
        aiStepLog.publish(AiStep(id = aiStepLog.newId(), toolName = name, target = null, isRunning = false, rejection = rejection, origin = origin, clientName = clientName))
        return CommandOutcome.Rejected(rejection)
    }

    private fun CommandOutcome.report(onSuccess: () -> Unit = {}, onFailure: () -> Unit = {}) = when (this) {
        is CommandOutcome.Success -> onSuccess()
        is CommandOutcome.Rejected -> {
            onRejected(rejection)
            onFailure()
        }
    }

    private companion object {
        const val BROUGHT_BACK_BUFFER = 16
        val json = Json { ignoreUnknownKeys = false }
    }
}
