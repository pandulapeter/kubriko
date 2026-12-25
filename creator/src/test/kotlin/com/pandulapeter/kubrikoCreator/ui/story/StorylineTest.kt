/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.story

import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.context.HealthFinding
import com.pandulapeter.kubrikoCreator.context.RelationPlace
import com.pandulapeter.kubrikoCreator.context.RelationSubject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class StorylineTest {
    private fun beat(name: String) = EventDefinition(EventType.BEAT, name = name)
    private val chronicle = ManagerTypeDefinition("Chronicle", events = listOf(beat("Opening"), EventDefinition(EventType.EVERY_FRAME), beat("Closing")))
    private val bakery = ManagerTypeDefinition("bakery", events = listOf(beat("Baking")))
    private val storylines = storylinesOf(listOf(chronicle, ManagerTypeDefinition("Score"), ActorTypeDefinition("Ball"), bakery))

    @Test
    fun onlyManagerTypesWithBeatsAreStorylinesByName() = assertEquals(listOf("bakery", "Chronicle"), storylines.map { it.name })

    @Test
    fun aBeatMovesPastTheOneBesideItWhateverIsBetween() {
        val storyline = storylines[1]
        assertEquals(2, storyline.targetOfMove(0, by = 1))
        assertEquals(0, storyline.targetOfMove(1, by = -1))
        assertNull(storyline.targetOfMove(0, by = -1))
        assertNull(storyline.targetOfMove(1, by = 1))
    }

    @Test
    fun whatIsGoneLeavesItsStorylineSelectedOrTheFirstOne() {
        assertEquals("Closing", StoryPlace("Chronicle", "Closing").rowAmong(storylines)?.name)
        assertEquals("Chronicle", StoryPlace("Chronicle", "Gone").rowAmong(storylines)?.name)
        assertEquals("bakery", StoryPlace("Gone", "Closing").rowAmong(storylines)?.name)
        assertEquals("bakery", null.rowAmong(storylines)?.name)
        assertNull(StoryPlace("Chronicle").rowAmong(emptyList()))
    }

    @Test
    fun aStorylineWithoutBeatsIsListedWhileItWasListedBefore() {
        val listed = ListedStorylines()
        val emptied = listOf(chronicle.copy(events = emptyList()), ManagerTypeDefinition("Score"))
        assertEquals(listOf("Chronicle"), listed.among(listOf(chronicle, ManagerTypeDefinition("Score"))).map { it.name })
        assertEquals(listOf("Chronicle"), listed.among(emptied).map { it.name })
        assertEquals(emptyList(), ListedStorylines().among(emptied))
        listed.keep("Legend")
        assertEquals(listOf("Legend"), listed.among(listOf(chronicle.copy(name = "Legend", events = emptyList()))).map { it.name })
    }

    @Test
    fun deletingABeatSelectsTheOneAfterItOrBeforeItOrTheStoryline() {
        fun placesOnceDeleted(vararg beats: String) = storyRowsOf(storylinesOf(listOf(ManagerTypeDefinition("Quest", events = beats.map(::beat))))).drop(1).map { it.placeOnceDeleted().beat }
        assertEquals(listOf("Middle", "End", "Middle"), placesOnceDeleted("Start", "Middle", "End"))
        assertEquals(listOf(null), placesOnceDeleted("Start"))
    }

    @Test
    fun beatsOfOneNameHaveRowsOfTheirOwn() {
        val rows = storyRowsOf(storylinesOf(listOf(chronicle.copy(events = listOf(beat("Twin"), beat("Twin"))))))
        assertEquals(3, rows.map { it.key }.distinct().size)
    }

    @Test
    fun aFindingIsEitherABeatsOrTheStorylines() {
        val ofBeat = HealthFinding(HealthFinding.Kind.BEAT_NEVER_REACHED, RelationSubject.Beat("Closing"), place = RelationPlace.Type("Chronicle", 2))
        val inBeat = HealthFinding(HealthFinding.Kind.REFERENCE_MISSING, RelationSubject.Type("Chronicle"), usage = "Ghost", place = RelationPlace.Type("Chronicle", 0, 1))
        val ofStoryline = HealthFinding(HealthFinding.Kind.UNREAD_PROPERTY, RelationSubject.Property("Chronicle", "coins"))
        val findings = listOf(ofBeat, inBeat, ofStoryline)
        val storyline = storylines[1]
        assertEquals(listOf(inBeat), findings.aboutBeat(storyline.beats[0]))
        assertEquals(listOf(ofBeat), findings.aboutBeat(storyline.beats[1]))
        assertEquals(listOf(ofStoryline), findings.aboutNoBeat(storyline))
    }
}
