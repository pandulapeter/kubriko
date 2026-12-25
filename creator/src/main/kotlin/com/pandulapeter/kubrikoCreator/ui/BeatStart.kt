/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui

import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.StoryFacts

/**
 * How the game starts when it is played from a beat, which the beat remembers: the facts that differ from what its storyline's
 * Properties start as, or null for [facts] that just follow from the beats before it, and the [scene], or null for the game's first one.
 */
internal data class BeatStart(
    val facts: List<PropertyDefinition>?,
    val scene: String?,
) {
    constructor(beat: EventDefinition) : this(beat.startingFacts, beat.startingScene)
}

/**
 * What the user changed so far of how the game starts from a beat, laid over what the beat and its storyline say now, so a change
 * made to them meanwhile shows, and one made here isn't lost to it.
 *
 * @param facts The facts changed, by their names.
 * @param scene The Scene chosen, empty for the game's first one, or null while none was.
 * @param isWorkedOutAgain Whether the facts the beat keeps are given up for what follows from the beats before it.
 */
internal data class BeatStartChanges(
    private val facts: Map<String, PropertyDefinition> = emptyMap(),
    private val scene: String? = null,
    private val isWorkedOutAgain: Boolean = false,
) {
    fun withFact(fact: PropertyDefinition) = copy(facts = facts + (fact.name to fact))

    fun withScene(scene: String) = copy(scene = scene)

    fun workedOutAgain() = copy(facts = emptyMap(), isWorkedOutAgain = true)

    /**
     * Every fact of [storyline] as [beat] starts, a change to one that is gone or of another kind by now left out.
     */
    fun factsAt(beat: String, storyline: ManagerTypeDefinition): List<PropertyDefinition> =
        (if (isWorkedOutAgain) StoryFacts.before(beat, storyline) else StoryFacts.at(beat, storyline)).facts.map { fact -> facts[fact.name]?.takeIf { it::class == fact::class } ?: fact }

    /**
     * The Scene the game starts in at [beat], or null for its first one.
     */
    fun sceneAt(beat: String, storyline: ManagerTypeDefinition): String? = (scene ?: storyline.beat(beat)?.startingScene)?.ifEmpty { null }

    /**
     * What [beat] remembers of it all.
     */
    fun startAt(beat: String, storyline: ManagerTypeDefinition): BeatStart {
        val facts = factsAt(beat, storyline)
        return BeatStart(facts = facts.filter { it !in storyline.properties }.takeIf { facts != StoryFacts.before(beat, storyline).facts }, scene = sceneAt(beat, storyline))
    }
}

/**
 * The beat of [this] storyline called [name].
 */
internal fun ManagerTypeDefinition.beat(name: String): EventDefinition? = events.firstOrNull { it.trigger.beat == name }
