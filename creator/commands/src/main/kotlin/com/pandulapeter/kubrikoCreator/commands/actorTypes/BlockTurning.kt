/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands.actorTypes

import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.ActorTypeFamily
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockExtraction
import com.pandulapeter.kubrikoCreator.actors.BlockRun
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.CustomBlockSignature
import com.pandulapeter.kubrikoCreator.actors.KotlinIdentifiers
import com.pandulapeter.kubrikoCreator.actors.ProjectCustomBlocks
import com.pandulapeter.kubrikoCreator.actors.ProjectModel
import com.pandulapeter.kubrikoCreator.actors.RoutineNaming
import com.pandulapeter.kubrikoCreator.actors.StateNaming
import com.pandulapeter.kubrikoCreator.actors.TimerNaming
import com.pandulapeter.kubrikoCreator.actors.customBlockCallersOf
import com.pandulapeter.kubrikoCreator.actors.isStandIn
import com.pandulapeter.kubrikoCreator.actors.signaturesOf
import com.pandulapeter.kubrikoCreator.actors.takesTime
import com.pandulapeter.kubrikoCreator.actors.withEventInserted
import com.pandulapeter.kubrikoCreator.actors.withRunsReplaced
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.Rejection

/**
 * What [TurnIntoBlock] would do.
 */
internal sealed interface BlockTurning {

    /**
     * @param changed The types as they become.
     * @param elsewhereCount How many times the same Blocks are found beside those chosen, whether their places are changed or not.
     * @param customBlock The custom Block, as its calls see it.
     * @param call What takes the place of the Blocks chosen.
     */
    class Ready(
        val changed: List<BlockTypeDefinition>,
        val elsewhereCount: Int,
        val customBlock: CustomBlockSignature,
        val call: BlockDefinition.CallBlock,
    ) : BlockTurning

    class Refused(val rejection: Rejection) : BlockTurning
}

/**
 * The types a custom Block made of Blocks of [typeName] can be one of, nearest first: the type itself, those it inherits from,
 * and the stand-in for every Actor type's. None for the Blocks of what isn't a type, such as a conversation.
 */
internal fun ProjectModel.ownersOfBlocksFrom(typeName: String): List<String> = when {
    typeName == ProjectCustomBlocks.TYPE_NAME -> listOf(typeName)
    actorType(typeName) != null -> listOf(typeName) + family.ancestorsOf(typeName).filter { family.definitionOf(it) != null } + ProjectCustomBlocks.TYPE_NAME
    managerType(typeName) != null -> listOf(typeName)
    else -> emptyList()
}

/**
 * What turning the Blocks [input] is about into a custom Block does, whose Event is there ([validateEvent]).
 */
internal fun CommandContext.turningIntoBlock(input: TurnIntoBlock.Input): BlockTurning {
    val type = requireType(input.actorType)
    val event = type.events[input.eventIndex]
    val owner = input.owner ?: type.name
    if (owner !in model.ownersOfBlocksFrom(type.name)) return BlockTurning.Refused(Rejection(CommandProblem.CUSTOM_BLOCK_OUT_OF_REACH, owner, type.name))
    val run = when (val outcome = BlockRun.of(event, input.index until input.index + input.count, scopeOf(type))) {
        is BlockRun.Outcome.Refused -> return BlockTurning.Refused(outcome.problem.rejection)
        is BlockRun.Outcome.Found -> outcome.run
    }
    val extraction = BlockExtraction(input.customBlock, run, input.parameters)
    extraction.clashingParameter?.let { return BlockTurning.Refused(Rejection(CommandProblem.PARAMETER_OF_DIFFERENT_VALUES, it)) }
    extraction.hidingParameter?.let { return BlockTurning.Refused(Rejection(CommandProblem.PARAMETER_IS_PROPERTY, type.name, it)) }
    val match = BlockExtraction.Match(run.indexes, checkNotNull(extraction.callFor(run)))

    val changed = LinkedHashMap<String, BlockTypeDefinition>()
    fun current(name: String) = changed[name] ?: requireType(name)
    changed[type.name] = type.withRunsReplaced(input.eventIndex, listOf(match), run.moved)
    changed[owner] = current(owner).let { it.withEventInserted(it.events.size, extraction.customBlock) }
    nameMissingIn(owner, type, run)?.let { return BlockTurning.Refused(Rejection(CommandProblem.BLOCKS_NAME_MISSING_IN_OWNER, it, owner)) }
    validateTurned(type, owner, input, extraction, changed.values.toList())?.let { return BlockTurning.Refused(it) }

    // Found in the types as they were, whose Events all keep their places.
    val project = model.withChanged(changed.values)
    val elsewhere = (customBlockCallersOf(owner, model.types, model.family) + owner).distinct().map(::requireType).flatMap { caller ->
        val scope = scopeOf(caller)
        caller.events.flatMapIndexed { index, other ->
            val isSameEvent = caller.name == type.name && index == input.eventIndex
            extraction.matchesIn(other, scope, skipped = run.indexes.takeIf { isSameEvent })
                .filter { isCallFine(caller, index, it, project) }
                .map { Found(caller.name, index, it) }
        }
    }.let { if (run.takesTimeIn(scopeOf(type).forEvent(event))) it.withoutSharedRuns(Found(type.name, input.eventIndex, match), model.family) else it }
    if (input.replacesElsewhere) {
        elsewhere.groupBy { it.typeName to it.eventIndex }.forEach { (place, found) ->
            val (typeName, eventIndex) = place
            val matches = found.map { it.match }
            changed[typeName] = if (typeName == type.name && eventIndex == input.eventIndex) {
                val withoutChosen = current(typeName)
                val chosenIsAt = matches.map { match -> match.copy(indexes = match.indexes.afterReplacing(run.indexes)) }
                withoutChosen.withRunsReplaced(eventIndex, chosenIsAt, moved = emptyList())
            } else {
                current(typeName).withRunsReplaced(eventIndex, matches, run.moved)
            }
        }
    }
    return BlockTurning.Ready(
        changed = changed.values.filter { it != requireType(it.name) },
        elsewhereCount = elsewhere.size,
        customBlock = signaturesOf(current(owner)).first { it.name == input.customBlock },
        call = match.call,
    )
}

private class Found(val typeName: String, val eventIndex: Int, val match: BlockExtraction.Match)

private fun BlockRun.takesTimeIn(scope: BlockScope): Boolean = blocks.any { it.takesTime(scope) }

/**
 * Those of [this] whose Actor never runs two of them, or [chosen] and one, at once: an Actor has one run of a custom Block that
 * takes time, which a second call starts again. Those of the shared custom Blocks any Actor may run.
 */
private fun List<Found>.withoutSharedRuns(chosen: Found, family: ActorTypeFamily): List<Found> {
    val kept = mutableListOf(chosen)
    forEach { found ->
        val isAlone = kept.all { other ->
            val isSameType = other.typeName == found.typeName
            val isAnyActors = other.typeName == ProjectCustomBlocks.TYPE_NAME || found.typeName == ProjectCustomBlocks.TYPE_NAME
            if (isSameType || isAnyActors) isSameType && other.eventIndex == found.eventIndex else other.typeName !in family.ancestorsOf(found.typeName) && found.typeName !in family.ancestorsOf(other.typeName)
        }
        if (isAlone) kept += found
    }
    return kept.drop(1)
}

/**
 * What the Kotlin of [run] names that [type] has and [owner], which it is to be moved to, doesn't, if anything.
 */
private fun CommandContext.nameMissingIn(owner: String, type: BlockTypeDefinition, run: BlockRun): String? {
    if (owner == type.name) return null
    val scope = scopeOf(type)
    val ownerScope = scopeOf(requireType(owner))
    val missingStates = scope.stateNames - ownerScope.stateNames.toSet()
    val missing = scope.namesInKotlin - ownerScope.namesInKotlin - run.captured.map { it.name }.toSet() - run.moved.map { it.name }.toSet()
    return run.blocks.filterIsInstance<BlockDefinition.Kotlin>().firstNotNullOfOrNull { kotlin ->
        KotlinIdentifiers.find(kotlin.code).firstOrNull { used ->
            KotlinIdentifiers.isReachedThrough(used, receiver = null) && (used.name in missing || missingStates.any { StateNaming.isLimitedFunctionOf(used.name, it) })
        }?.name
    }
}

/**
 * What the Kotlin of a type with [this] scope may call its members, as its class is generated.
 */
private val BlockScope.namesInKotlin: Set<String>
    get() = buildSet {
        properties.mapTo(this) { it.name }
        customBlocks.mapTo(this) { it.name }
        timerNames.forEach { addAll(TimerNaming.generatedNamesOf(it)) }
        routineNames.forEach { addAll(RoutineNaming.generatedNamesOf(it)) }
        stateNames.forEach { addAll(StateNaming.generatedNamesOf(it)) }
        if (stateNames.isNotEmpty()) {
            add(StateNaming.CURRENT_STATE_FIELD)
            add(StateNaming.SWITCH_FUNCTION)
        }
    }

/**
 * Where the Blocks at [this] are once those at [replaced] are one Block.
 */
private fun IntRange.afterReplacing(replaced: IntRange) = if (first < replaced.first) this else (replaced.count() - 1).let { first - it..last - it }

private val BlockRun.Problem.rejection: Rejection
    get() = when (this) {
        BlockRun.Problem.PartOfSection -> Rejection(CommandProblem.BLOCKS_PART_OF_SECTION)
        is BlockRun.Problem.ChangesValue -> Rejection(CommandProblem.BLOCKS_CHANGE_OWN_VALUE, name)
        is BlockRun.Problem.KeepsValue -> Rejection(CommandProblem.BLOCKS_CHANGE_KEPT_VALUE, name)
        is BlockRun.Problem.UsesValue -> Rejection(CommandProblem.BLOCKS_USE_OWN_VALUE, name)
        BlockRun.Problem.Returns -> Rejection(CommandProblem.BLOCKS_RETURN)
        BlockRun.Problem.Decides -> Rejection(CommandProblem.BLOCKS_DECIDE_STATE)
        is BlockRun.Problem.NamesEventValue -> Rejection(CommandProblem.BLOCKS_NAME_EVENT_VALUE, name)
        BlockRun.Problem.ChecksNowAndThen -> Rejection(CommandProblem.BLOCKS_CHECKED_NOW_AND_THEN)
        BlockRun.Problem.RunsParentEvent -> Rejection(CommandProblem.BLOCKS_RUN_PARENT_EVENT)
    }

/**
 * Why the custom Block of [extraction] can't be one of [owner], or [type] can't call it where its Blocks were, with [changed] in place.
 */
private fun CommandContext.validateTurned(type: BlockTypeDefinition, owner: String, input: TurnIntoBlock.Input, extraction: BlockExtraction, changed: List<BlockTypeDefinition>): Rejection? {
    val project = model.withChanged(changed)
    val changedType = changed.first { it.name == type.name }
    val scope = scopeOf(changedType, project)
    return validateEvent(extraction.customBlock, scopeOf(changed.first { it.name == owner }, project), familyCustomBlockNames(owner))
        ?: validateLocalValuesIn(requireType(owner), extraction.customBlock)
        ?: extraction.customBlock.parameters.firstNotNullOfOrNull { validateParameterAgainstFamily(owner, it.name) }
        ?: validateBlocks(changedType.events[input.eventIndex], listOf(input.index), scope)
        ?: validateWatchingKept(type, changedType, scope)
        ?: changed.filterIsInstance<ActorTypeDefinition>().filterNot { it.isStandIn }.takeIf { it.isNotEmpty() }?.let { validateFamilyWith(it, type.name) }
}

/**
 * Whether the call of [match] can be where it is found in the Event at [eventIndex] of [caller] in [project], which has the custom Block.
 */
private fun CommandContext.isCallFine(caller: BlockTypeDefinition, eventIndex: Int, match: BlockExtraction.Match, project: ProjectModel): Boolean {
    val replaced = caller.withRunsReplaced(eventIndex, listOf(match), emptyList())
    val scope = scopeOf(checkNotNull(project[caller.name]), project)
    return validateBlocks(replaced.events[eventIndex], listOf(match.indexes.first), scope) == null && validateWatchingKept(caller, replaced, scope) == null
}

internal fun ProjectModel.withChanged(types: Collection<BlockTypeDefinition>): ProjectModel = types.fold(this) { project, type -> project.withType(type) }
