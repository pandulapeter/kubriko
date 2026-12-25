/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands.storylines

import com.pandulapeter.kubrikoCreator.actors.BeatNaming
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.ConditionBlock
import com.pandulapeter.kubrikoCreator.actors.ConditionDefinition
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.PlacementProblem
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.StoryBlock
import com.pandulapeter.kubrikoCreator.actors.Storylines
import com.pandulapeter.kubrikoCreator.actors.TimeBlock
import com.pandulapeter.kubrikoCreator.actors.leaves
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.LookupProblem
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.SimilarNames
import com.pandulapeter.kubrikoCreator.commands.scenes.validatePropertyName

/**
 * Why there is no beat called [name] to change.
 */
internal fun CommandContext.validateBeat(name: String): Rejection? = when {
    blockTypes == null -> Rejection(CommandProblem.NO_ACTOR_TYPES)
    else -> Storylines.beatNamesOf(model.types).let { names -> if (name in names) null else unknownBeat(name, names) }
}

private fun unknownBeat(name: String, names: Collection<String>) = SimilarNames.rejection(LookupProblem.BEAT_UNKNOWN, LookupProblem.BEAT_UNKNOWN_SIMILAR, name, names, name)

/**
 * Why the beat [event] can't have its name beside [otherNames].
 */
internal fun validateBeatName(event: EventDefinition, otherNames: List<String>): Rejection? = BeatNaming.validate(event.name.orEmpty(), otherNames)?.let(::Rejection)

/**
 * Why what [block] says of storylines can't be so where [scope] is: a beat that isn't there, or going on with one of another
 * storyline, or a custom Event to wait for that isn't there. What isn't chosen yet is allowed, as anywhere.
 */
internal fun validateStoryNames(block: BlockDefinition, scope: BlockScope): Rejection? = when (block) {
    is StoryBlock.GoToBeat -> validateFollowing(block.beat, scope)
    is TimeBlock.WaitForEvent -> block.event.takeIf { it.isNotEmpty() && it !in scope.customEvents }
        ?.let { SimilarNames.rejection(LookupProblem.CUSTOM_EVENT_UNKNOWN, LookupProblem.CUSTOM_EVENT_UNKNOWN_SIMILAR, it, scope.customEvents.keys, it) }
    is ConditionBlock -> Storylines.beatNamesOf(scope.managerTypes).let { beats ->
        block.condition.leaves.firstNotNullOfOrNull { condition -> (condition as? ConditionDefinition.Beat)?.beat?.takeIf { it.isNotEmpty() && it !in beats } }?.let { unknownBeat(it, beats) }
    }
    else -> null
}

private fun validateFollowing(beat: String, scope: BlockScope): Rejection? {
    if (beat.isEmpty()) return null
    val storyline = Storylines.storylineOf(beat, scope.managerTypes)
    return when {
        storyline == null -> unknownBeat(beat, scope.managerTypes.firstOrNull { it.name == scope.typeName }?.let(Storylines::beatNamesOf).orEmpty())
        storyline != scope.typeName -> Rejection(PlacementProblem.BEAT_OF_ANOTHER_STORYLINE, beat, storyline)
        else -> null
    }
}

/**
 * Why the beat [event] can't start with its facts in the storyline [storyline]: one isn't a Property of it, is of another kind, or is
 * there twice, or has a value [validateValue] refuses.
 */
internal fun validateStartingFacts(event: EventDefinition, storyline: BlockTypeDefinition, validateValue: (PropertyDefinition) -> Rejection?): Rejection? {
    val facts = event.startingFacts.orEmpty()
    return facts.withIndex().firstNotNullOfOrNull { (index, fact) ->
        validatePropertyName(fact.name, storyline.properties, storyline.name)
            ?: Rejection(CommandProblem.PROPERTY_VALUE_INVALID, fact.name).takeIf {
                storyline.properties.first { it.name == fact.name }::class != fact::class || facts.take(index).any { it.name == fact.name }
            }
            ?: validateValue(fact)
    }
}
