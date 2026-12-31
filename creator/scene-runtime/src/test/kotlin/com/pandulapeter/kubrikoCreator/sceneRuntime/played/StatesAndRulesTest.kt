/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.sceneRuntime.played

import com.example.playable.generated.Animal
import com.example.playable.generated.AnimalBase
import com.example.playable.generated.Chaser
import com.example.playable.generated.ChaserBase
import com.example.playable.generated.Deer
import com.example.playable.generated.Fidget
import com.example.playable.generated.Fox
import com.example.playable.generated.Guard
import com.example.playable.generated.KubrikoWiring
import com.example.playable.generated.Pouncer
import com.example.playable.generated.Prey
import com.example.playable.generated.Relay
import com.example.playable.generated.Scout
import com.example.playable.generated.Sentry
import com.example.playable.generated.Stalker
import com.pandulapeter.kubriko.gameTesting.GameTest
import com.pandulapeter.kubriko.helpers.extensions.sceneUnit
import com.pandulapeter.kubriko.logger.Logger
import com.pandulapeter.kubriko.types.SceneOffset
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Plays the types of `StatesAndRulesTypes`: what the rules of a Decide the state Event choose, what a state switched to
 * by a Block holds against, a rule's minimum time, a family's groups of rules, the Actor a state carries, and the time
 * in a state.
 */
class StatesAndRulesTest {

    @Test
    fun theFirstRuleReachedDecides() = playableGameTest {
        val guard = place(Guard.metadata)
        advanceFrames()
        assertEquals(Guard.STATE_IDLE, guard.currentState)
        guard.noise = 1f
        advanceFrames()
        assertEquals(Guard.STATE_ALERT, guard.currentState)
        guard.danger = 10f
        advanceFrames()
        assertEquals(Guard.STATE_FLEEING, guard.currentState, "The rule above decides while both hold.")
        guard.danger = 0f
        advanceFrames()
        assertEquals(Guard.STATE_ALERT, guard.currentState)
        guard.noise = 0f
        advanceFrames()
        assertEquals(Guard.STATE_IDLE, guard.currentState)
        assertNoFrameAllocates()
        assertEquals(Guard.STATE_IDLE, guard.currentState)
    }

    @Test
    fun aRuleDecidingTheStateTheActorIsInDoesNotStartItAgain() = playableGameTest {
        val guard = place(Guard.metadata)
        guard.noise = 1f
        advanceFrames(10)
        assertEquals(1f, guard.alertStarts)
        assertEquals(0f, guard.alertEnds)
        guard.noise = 0f
        advanceFrames()
        assertEquals(1f, guard.alertEnds)
        guard.noise = 1f
        assertNoFrameAllocates()
        assertEquals(2f, guard.alertStarts)
        assertEquals(1f, guard.alertEnds)
    }

    @Test
    fun aStateABlockSwitchedToHoldsUntilARuleAboveItsFirstFires() = playableGameTest {
        val guard = place(Guard.metadata)
        guard.order = ORDER_ALERT
        advanceFrames()
        assertEquals(Guard.STATE_ALERT, guard.currentState)
        assertNoFrameAllocates()
        assertEquals(Guard.STATE_ALERT, guard.currentState, "The rule below, which nothing keeps from being reached, leaves it.")
        assertEquals(1f, guard.alertStarts)
        guard.danger = 10f
        advanceFrames()
        assertEquals(Guard.STATE_FLEEING, guard.currentState)
        guard.danger = 0f
        advanceFrames()
        assertEquals(Guard.STATE_IDLE, guard.currentState, "A rule switched since, so nothing holds any more.")
    }

    @Test
    fun aStateABlockSwitchedToHoldsUntilARuleNamingItIsReached() = playableGameTest {
        val guard = place(Guard.metadata)
        guard.order = ORDER_ALERT
        advanceFrames(10)
        guard.noise = 1f
        advanceFrames()
        assertEquals(Guard.STATE_ALERT, guard.currentState)
        assertEquals(1f, guard.alertStarts)
        guard.noise = 0f
        advanceFrames()
        assertEquals(Guard.STATE_IDLE, guard.currentState)
        assertNoFrameAllocates()
    }

    @Test
    fun aStateNoRuleNamesHoldsUntilARuleAboveTheFirstOutsideEverySectionFires() = playableGameTest {
        val guard = place(Guard.metadata)
        guard.order = ORDER_STUNNED
        advanceFrames()
        assertEquals(Guard.STATE_STUNNED, guard.currentState)
        assertNoFrameAllocates()
        assertEquals(Guard.STATE_STUNNED, guard.currentState)
        guard.noise = 1f
        advanceFrames()
        assertEquals(Guard.STATE_ALERT, guard.currentState)
    }

    @Test
    fun aStateABlockSwitchedToHoldsAgainstEveryRuleBelowItsFirst() = playableGameTest {
        val guard = place(Guard.metadata)
        guard.order = ORDER_FLEEING
        advanceFrames()
        guard.noise = 1f
        assertEquals(Guard.STATE_FLEEING, guard.currentState)
        assertNoFrameAllocates()
        assertEquals(Guard.STATE_FLEEING, guard.currentState, "The rule that holds is below the first one naming the state.")
        assertEquals(0f, guard.alertStarts)
        guard.danger = 10f
        advanceFrames()
        guard.danger = 0f
        advanceFrames()
        assertEquals(Guard.STATE_ALERT, guard.currentState, "The rule naming the state was reached, so the ones below decide again.")
    }

    @Test
    fun whatAnActorIsDoingNamesItsStateAndTheRuleThatDecidedIt() = playableGameTest {
        val guard = place(Guard.metadata)
        assertEquals(mapOf("state" to "idle"), KubrikoWiring.describe(guard), "No rule has decided yet.")
        advanceFrames()
        assertEquals(mapOf("state" to "idle", "rule" to "2"), KubrikoWiring.describe(guard))
        guard.noise = 1f
        advanceFrames()
        assertEquals(mapOf("state" to "alert", "rule" to "1"), KubrikoWiring.describe(guard))
        guard.noise = 0f
        guard.order = ORDER_ALERT
        advanceFrames(2)
        assertEquals(mapOf("state" to "alert"), KubrikoWiring.describe(guard), "A Block's switch holds the state.")
        guard.danger = 10f
        advanceFrames()
        assertEquals(mapOf("state" to "fleeing", "rule" to "0"), KubrikoWiring.describe(guard))
    }

    @Test
    fun aRuleIsTheOneItIsAmongItsOwnTypesRules() = playableGameTest {
        val animal = place(Animal.metadata)
        val deer = place(Deer.metadata)
        advanceFrames()
        assertEquals(mapOf("state" to "grazing", "rule" to "2"), KubrikoWiring.describe(animal))
        assertEquals(mapOf("state" to "grazing", "rule" to "3"), KubrikoWiring.describe(deer), "Two rules of its own take the place of its parent's first.")
        deer.fear = 3f
        advanceFrames()
        assertEquals(mapOf("state" to "resting", "rule" to "1"), KubrikoWiring.describe(deer))
        assertNull(KubrikoWiring.describe(place(Prey.metadata)), "It has no states.")
    }

    @Test
    fun aStateASwitchedToStateSwitchesToAsItStartsWasDecidedByNoRule() = playableGameTest {
        val scout = place(Scout.metadata)
        scout.alarms = 2f
        scout.noise = 1f
        advanceFrames()
        assertEquals(Scout.STATE_HIDING, scout.currentState)
        assertEquals(mapOf("state" to "hiding"), KubrikoWiring.describe(scout))
    }

    @Test
    fun theTimeInAStateStartsOverWithEachStateAndWithNothingElse() = playableGameTest {
        val guard = place(Guard.metadata)
        advanceFrames(10)
        assertEquals(0.16f, guard.seconds, TOLERANCE, "The rule deciding the state it is in leaves the time.")
        guard.noise = 1f
        advanceFrames()
        assertEquals(0f, guard.seconds, "The frame a rule switched on.")
        advanceFrames(5)
        assertEquals(0.08f, guard.seconds, TOLERANCE)
        guard.order = ORDER_ALERT
        advanceFrames(5)
        assertEquals(0.16f, guard.seconds, TOLERANCE, "A Block switching to the state it is in leaves the time.")
        guard.order = ORDER_STUNNED
        advanceFrames()
        assertEquals(0f, guard.seconds, "The frame a Block switched on, read after it.")
        guard.noise = 0f
        advanceFrames()
        assertEquals(0.016f, guard.seconds, TOLERANCE)
        assertNoFrameAllocates()
        assertEquals(Guard.STATE_STUNNED, guard.currentState)
        assertEquals(0.016f * 4_001, guard.seconds, 0.01f)
    }

    @Test
    fun theOtherActorsStateAndItsTimeAreReadOnlyAsTheTypeItIs() = playableGameTest {
        val guard = unplaced(Guard.metadata, x = 300f)
        val stalker = unplaced(Stalker.metadata)
        placeTogether(guard, stalker)
        advanceFrames(10)
        assertEquals(0.16f, stalker.guardSeconds, TOLERANCE)
        assertEquals(0f, stalker.alertFrames)
        guard.noise = 1f
        advanceFrames(5)
        assertEquals(0.064f, stalker.guardSeconds, TOLERANCE)
        assertEquals(5f, stalker.alertFrames)
        assertNoFrameAllocates()
        assertEquals(0f, stalker.sentrySeconds, "It is no Sentry, so it has been in none of a Sentry's states.")
        assertEquals(0f, stalker.sentryAlertFrames)
    }

    @Test
    fun aRulesMinimumTimeKeepsItsStateFromTheRulesBelowIt() = playableGameTest {
        val sentry = place(Sentry.metadata)
        sentry.noise = 1f
        advanceFrames()
        assertEquals(Sentry.STATE_ALERT, sentry.currentState)
        sentry.noise = 0f
        advanceFrames(FRAMES_WITHIN_MINIMUM)
        assertEquals(Sentry.STATE_ALERT, sentry.currentState, "After 496 ms of the 500.")
        advanceFrames()
        assertEquals(Sentry.STATE_CALM, sentry.currentState, "After 512 ms.")
        assertNoFrameAllocates()
    }

    @Test
    fun aRuleAboveSwitchesWithinTheMinimumTimeWhichEndsWithItsState() = playableGameTest {
        val sentry = place(Sentry.metadata)
        sentry.noise = 1f
        advanceFrames()
        sentry.noise = 0f
        sentry.danger = 10f
        advanceFrames()
        assertEquals(Sentry.STATE_FLEEING, sentry.currentState)
        sentry.danger = 0f
        advanceFrames()
        assertEquals(Sentry.STATE_CALM, sentry.currentState, "Fleeing is kept by nothing.")
        assertNoFrameAllocates()
    }

    @Test
    fun aBlockSwitchingElsewhereEndsTheMinimumTime() = playableGameTest {
        val sentry = place(Sentry.metadata)
        sentry.noise = 1f
        advanceFrames()
        sentry.noise = 0f
        sentry.order = ORDER_CALM
        advanceFrames()
        assertEquals(Sentry.STATE_CALM, sentry.currentState)
        sentry.noise = 1f
        advanceFrames()
        sentry.noise = 0f
        advanceFrames(FRAMES_WITHIN_MINIMUM)
        assertEquals(Sentry.STATE_ALERT, sentry.currentState, "Switched to by its rule again, the state is kept again.")
        assertNoFrameAllocates()
        assertEquals(Sentry.STATE_CALM, sentry.currentState)
    }

    @Test
    fun aRuleKeepingTheActorWhereItIsDoesNotExtendTheMinimumTime() = playableGameTest {
        val sentry = place(Sentry.metadata)
        sentry.noise = 1f
        assertNoFrameAllocates()
        assertEquals(Sentry.STATE_ALERT, sentry.currentState)
        sentry.noise = 0f
        advanceFrames()
        assertEquals(Sentry.STATE_CALM, sentry.currentState)
    }

    @Test
    fun aStateSwitchedToAsARulesStateStartsHoldsAgainstThatRule() = playableGameTest {
        val scout = place(Scout.metadata)
        repeat(2) {
            scout.noise = 1f
            advanceFrames()
            assertEquals(Scout.STATE_ALARMED, scout.currentState)
            scout.noise = 0f
            advanceFrames()
        }
        scout.noise = 1f
        advanceFrames()
        assertEquals(Scout.STATE_HIDING, scout.currentState, "The third time it is alarmed, the state's started Event switches on.")
        assertEquals(1f, scout.hides)
        assertNoFrameAllocates()
        assertEquals(Scout.STATE_HIDING, scout.currentState)
        assertEquals(3f, scout.alarms, "The rule that alarmed it is below the first one naming the state it is in.")
        scout.noise = 0f
        advanceFrames()
        assertEquals(Scout.STATE_HIDING, scout.currentState, "A Block switched to it, not its rule, so no minimum time keeps it, and it holds.")
        scout.danger = 10f
        advanceFrames()
        scout.danger = 0f
        advanceFrames()
        assertEquals(Scout.STATE_IDLE, scout.currentState, "Its rule was reached without switching to it, so it keeps it for no time.")
    }

    @Test
    fun aBlockOfAnEndedEventPicksTheStateThatStarts() = playableGameTest {
        val scout = place(Scout.metadata)
        scout.nerves = 1f
        scout.noise = 1f
        advanceFrames(5)
        assertEquals(Scout.STATE_ALARMED, scout.currentState)
        assertEquals(0.064f, scout.seconds, TOLERANCE)
        scout.noise = 0f
        advanceFrames()
        assertEquals(Scout.STATE_HIDING, scout.currentState, "The rule switched to idle.")
        assertEquals(1f, scout.hides)
        assertEquals(0f, scout.seconds)
        assertNoFrameAllocates()
        assertEquals(Scout.STATE_HIDING, scout.currentState, "Switched to by a Block, it holds against the rule below.")
        assertEquals(0f, scout.hidingEnds)
    }

    @Test
    fun aBlockOfAnEndedEventSwitchingBackKeepsTheStateWithoutStartingItAgain() = playableGameTest {
        val scout = place(Scout.metadata)
        scout.stubbornness = 1f
        scout.danger = 10f
        advanceFrames()
        scout.danger = 0f
        advanceFrames(FRAMES_WITHIN_MINIMUM)
        assertEquals(0f, scout.hidingEnds, "Its rule keeps it for its minimum time.")
        advanceFrames()
        assertEquals(Scout.STATE_HIDING, scout.currentState)
        assertEquals(1f, scout.hidingEnds, "The rule below switched, and the ended Event ran.")
        assertEquals(1f, scout.hides)
        assertEquals(0.512f, scout.seconds, TOLERANCE, "The state it stayed in goes on.")
        assertNoFrameAllocates()
        assertEquals(1f, scout.hidingEnds, "Switched back to by a Block, it holds against the rule below.")
        assertEquals(1f, scout.hides)
    }

    @Test
    fun theGroupsOfAFamilyAreReadInOrderUntilOneDecides() = playableGameTest {
        family().forEach { animal ->
            val name = animal::class.simpleName
            animal.fear = 10f
            animal.energy = 0f
            advanceFrames()
            assertEquals(AnimalBase.STATE_FLEEING, animal.currentState, name)
            animal.fear = 0f
            advanceFrames()
            assertEquals(AnimalBase.STATE_RESTING, animal.currentState, name)
            animal.energy = 3f
            advanceFrames(FRAMES_WITHIN_MINIMUM + 10)
            assertEquals(AnimalBase.STATE_RESTING, animal.currentState, "$name: no rule decides, so it stays as it is.")
            animal.energy = 10f
            advanceFrames()
            assertEquals(AnimalBase.STATE_GRAZING, animal.currentState, name)
        }
        assertNoFrameAllocates()
    }

    @Test
    fun aChildsGroupOfRulesReplacesItsParents() = playableGameTest {
        val animal = place(Animal.metadata)
        val deer = place(Deer.metadata, x = 200f)
        animal.fear = 1f
        deer.fear = 1f
        advanceFrames()
        assertEquals(AnimalBase.STATE_FLEEING, animal.currentState)
        assertEquals(AnimalBase.STATE_GRAZING, deer.currentState, "Neither of its own rules holds.")
        deer.fear = 6f
        advanceFrames()
        assertEquals(AnimalBase.STATE_FLEEING, deer.currentState)
        deer.fear = 3f
        advanceFrames()
        assertEquals(AnimalBase.STATE_RESTING, deer.currentState, "The second of its own rules.")
        deer.fear = 1f
        advanceFrames()
        assertEquals(AnimalBase.STATE_GRAZING, deer.currentState)
        deer.energy = 0f
        advanceFrames()
        assertEquals(AnimalBase.STATE_RESTING, deer.currentState, "The groups it has none of are its parent's.")
        assertNoFrameAllocates()
    }

    @Test
    fun aChildsRulesGoAroundItsParentsWhereItRunsTheParentsEvent() = playableGameTest {
        val fox = place(Fox.metadata)
        fox.fear = 1f
        fox.hunger = 6f
        advanceFrames()
        assertEquals(AnimalBase.STATE_FLEEING, fox.currentState, "Its parent's rule of the group.")
        fox.boldness = 1f
        advanceFrames()
        assertEquals(AnimalBase.STATE_HUNTING, fox.currentState, "Its own rule, reached first.")
        fox.boldness = 0f
        fox.fear = 0f
        fox.order = ORDER_RESTING
        advanceFrames()
        assertEquals(AnimalBase.STATE_RESTING, fox.currentState)
        advanceFrames()
        assertEquals(AnimalBase.STATE_FLEEING, fox.currentState, "Its own rule after its parent's, which is above every rule of the groups after.")
        assertNoFrameAllocates()
    }

    @Test
    fun aChildsNewGroupIsReadAfterItsParents() = playableGameTest {
        val fox = place(Fox.metadata)
        fox.hunger = 1f
        advanceFrames()
        assertEquals(AnimalBase.STATE_GRAZING, fox.currentState, "Its parent's last group decides before its own is reached.")
        fox.energy = 3f
        advanceFrames()
        assertEquals(AnimalBase.STATE_HUNTING, fox.currentState, "None of its parent's groups decides.")
        fox.energy = 0f
        advanceFrames()
        assertEquals(AnimalBase.STATE_RESTING, fox.currentState)
        assertNoFrameAllocates()
    }

    @Test
    fun aStateABlockSwitchedToHoldsAtItsOwnPlaceAmongTheRulesOfEachTypeOfAFamily() = playableGameTest {
        val family = family()
        family.forEach { it.order = ORDER_RESTING }
        advanceFrames()
        assertNoFrameAllocates()
        family.forEach { animal ->
            val name = animal::class.simpleName
            assertEquals(AnimalBase.STATE_RESTING, animal.currentState, "$name: the rule that holds is below the one naming the state.")
            animal.fear = 10f
            advanceFrames()
            assertEquals(AnimalBase.STATE_FLEEING, animal.currentState, "$name: the rule that holds is above the one naming the state.")
            animal.fear = 0f
            animal.order = ORDER_RESTING
            advanceFrames(2)
            assertEquals(AnimalBase.STATE_RESTING, animal.currentState, name)
            animal.energy = 0f
            advanceFrames()
            animal.energy = 10f
            advanceFrames()
            assertEquals(AnimalBase.STATE_GRAZING, animal.currentState, "$name: the rule naming the state was reached, and didn't switch to it, so it keeps it for no time.")
        }
        val fox = family.filterIsInstance<Fox>().single()
        fox.order = ORDER_RESTING
        advanceFrames(2)
        fox.boldness = 1f
        advanceFrames()
        assertEquals(AnimalBase.STATE_HUNTING, fox.currentState, "The rule it put before its parent's is above the one naming the state.")
    }

    @Test
    fun aRulesMinimumTimeIsKeptFromItsOwnPlaceAmongTheRulesOfEachTypeOfAFamily() = playableGameTest {
        val family = family()
        family.forEach { it.energy = 0f }
        advanceFrames()
        family.forEach { it.energy = 10f }
        advanceFrames(FRAMES_WITHIN_MINIMUM)
        family.forEach { assertEquals(AnimalBase.STATE_RESTING, it.currentState, it::class.simpleName) }
        advanceFrames()
        family.forEach { assertEquals(AnimalBase.STATE_GRAZING, it.currentState, it::class.simpleName) }
        family.forEach { it.energy = 0f }
        advanceFrames()
        family.forEach {
            it.energy = 10f
            it.fear = 10f
        }
        advanceFrames()
        family.forEach { assertEquals(AnimalBase.STATE_FLEEING, it.currentState, "${it::class.simpleName}: a rule above the one keeping the state.") }
        val fox = family.filterIsInstance<Fox>().single()
        fox.fear = 0f
        fox.energy = 0f
        advanceFrames()
        fox.energy = 3f
        fox.hunger = 1f
        advanceFrames(FRAMES_WITHIN_MINIMUM)
        assertEquals(AnimalBase.STATE_RESTING, fox.currentState, "The rule of its own group is below the one keeping the state.")
        advanceFrames()
        assertEquals(AnimalBase.STATE_HUNTING, fox.currentState)
        assertNoFrameAllocates()
    }

    @Test
    fun aCarriedActorIsTheOtherActorOfItsStatesEvents() = playableGameTest {
        val chaser = place(Chaser.metadata)
        val near = place(Prey.metadata, x = 20_000f)
        val far = place(Prey.metadata, x = -50_000f)
        advanceFrames()
        assertEquals(ChaserBase.STATE_WAITING, chaser.currentState)
        chaser.appetite = 1f
        advanceFrames(10)
        assertEquals(ChaserBase.STATE_CHASING, chaser.currentState)
        assertEquals(1f, chaser.chasesStarted)
        assertEquals(10f, near.scares)
        assertEquals(0f, far.scares)
        assertEquals(16f, chaser.body.position.x.raw, TOLERANCE, "Ten frames towards the one it carries, at 100 a second.")
        far.body.position = SceneOffset((-10_000f).sceneUnit, 0f.sceneUnit)
        advanceFrames(5)
        assertEquals(10f, near.scares)
        assertEquals(5f, far.scares, "The rule reached again hands the state the nearest one.")
        assertEquals(1f, chaser.chasesStarted, "Which replaces what it carries without starting it again.")
        assertEquals(0f, chaser.chasesEnded)
        assertEquals(8f, chaser.body.position.x.raw, TOLERANCE)
        assertNoFrameAllocates()
        assertEquals(4_005f, far.scares)
    }

    @Test
    fun aChildsEventLimitedToACarryingStateTakesTheActorCarried() = playableGameTest {
        val pouncer = place(Pouncer.metadata)
        val prey = place(Prey.metadata, x = 20_000f)
        pouncer.appetite = 1f
        advanceFrames(10)
        assertEquals(ChaserBase.STATE_CHASING, pouncer.currentState)
        assertEquals(100f, prey.scares, "Its parent's Blocks and its own each frame.")
        assertEquals(16f, pouncer.body.position.x.raw, TOLERANCE)
        prey.hp = 0f
        advanceFrames(2)
        assertEquals(ChaserBase.STATE_WAITING, pouncer.currentState)
        assertEquals(1f, pouncer.chasesEnded)
        assertNoFrameAllocates()
    }

    @Test
    fun aCarryingStatesMinimumTimeEndsWithTheActorItCarries() = playableGameTest {
        val stalker = place(Stalker.metadata)
        val near = place(Prey.metadata, x = 100f)
        val far = place(Prey.metadata, x = -500f)
        stalker.appetite = 1f
        advanceFrames()
        stalker.appetite = 0f
        advanceFrames(FRAMES_WITHIN_MINIMUM)
        assertEquals(Stalker.STATE_STALKING, stalker.currentState)
        assertEquals(32f, near.scares, "It is carried for as long as its state is kept.")
        advanceFrames()
        assertEquals(Stalker.STATE_WAITING, stalker.currentState)
        stalker.appetite = 1f
        advanceFrames(5)
        assertEquals(0.064f, stalker.seconds, TOLERANCE)
        near.hp = 0f
        advanceFrames(2)
        assertEquals(Stalker.STATE_STALKING, stalker.currentState, "The state ended with its Actor within its minimum time, and its rule switched to it again.")
        assertEquals(0f, stalker.seconds)
        assertEquals(1f, far.scares)
        stalker.appetite = 0f
        advanceFrames(FRAMES_WITHIN_MINIMUM)
        assertEquals(Stalker.STATE_STALKING, stalker.currentState, "Which keeps it from then.")
        assertNoFrameAllocates()
        assertEquals(Stalker.STATE_WAITING, stalker.currentState)
    }

    @Test
    fun aStateEndsOnceTheActorItCarriesIsRemoved() = playableGameTest {
        val chaser = place(Chaser.metadata)
        val prey = place(Prey.metadata, x = 20_000f)
        chaser.appetite = 1f
        advanceFrames(3)
        assertEquals(ChaserBase.STATE_CHASING, chaser.currentState)
        prey.hp = 0f
        advanceFrames(2)
        assertTrue(actors<Prey>().isEmpty())
        assertEquals(ChaserBase.STATE_WAITING, chaser.currentState)
        assertEquals(1f, chaser.chasesEnded)
        assertEquals(SceneOffset.Zero, chaser.velocity, "The ended Event ran its Blocks.")
        val scares = prey.scares
        assertNoFrameAllocates()
        assertEquals(scares, prey.scares, "Nothing reaches a removed Actor.")
        assertEquals(1f, chaser.chasesStarted)
    }

    @Test
    fun aCarryingStatesOwnRuleReplacesWhatItCarriesWithinTheMinimumTimeWithoutExtendingIt() = playableGameTest {
        val stalker = place(Stalker.metadata)
        val first = place(Prey.metadata, x = 300f)
        val second = place(Prey.metadata, x = -500f)
        stalker.appetite = 1f
        advanceFrames(10)
        assertEquals(10f, first.scares)
        second.body.position = SceneOffset((-100f).sceneUnit, 0f.sceneUnit)
        advanceFrames()
        assertEquals(10f, first.scares)
        assertEquals(1f, second.scares, "The one its rule names now, from that frame on.")
        assertEquals(0.16f, stalker.seconds, TOLERANCE, "Without starting the state again.")
        stalker.appetite = 0f
        advanceFrames(FRAMES_WITHIN_MINIMUM - 10)
        assertEquals(Stalker.STATE_STALKING, stalker.currentState, "After 496 ms of the 500.")
        assertEquals(22f, second.scares)
        advanceFrames()
        assertEquals(Stalker.STATE_WAITING, stalker.currentState, "The time ends when it would have.")
        assertNoFrameAllocates()
    }

    @Test
    fun aStateEndsOnceTheActorItCarriesIsRemovedByKotlin() = playableGameTest {
        val chaser = place(Chaser.metadata)
        val prey = place(Prey.metadata, x = 20_000f)
        chaser.appetite = 1f
        advanceFrames(3)
        assertEquals(ChaserBase.STATE_CHASING, chaser.currentState)
        remove(prey)
        advanceFrames(2)
        assertTrue(prey.isRemoved)
        assertEquals(ChaserBase.STATE_WAITING, chaser.currentState)
        assertEquals(1f, chaser.chasesEnded)
        add(prey)
        advanceFrames(2)
        assertEquals(ChaserBase.STATE_CHASING, chaser.currentState, "Added again, it is in the game as before.")
        assertNoFrameAllocates()
    }

    @Test
    fun aStateWhoseActorWasRemovedCarriesTheNextOneItsRuleHandsIt() = playableGameTest {
        val chaser = place(Chaser.metadata)
        val near = place(Prey.metadata, x = 20_000f)
        val far = place(Prey.metadata, x = -50_000f)
        chaser.appetite = 1f
        advanceFrames(3)
        near.hp = 0f
        advanceFrames(2)
        assertEquals(ChaserBase.STATE_CHASING, chaser.currentState)
        assertEquals(1f, chaser.chasesEnded, "The state ended with the Actor it carried.")
        assertEquals(2f, chaser.chasesStarted, "And started again with the other one.")
        assertEquals(1f, far.scares)
        assertNoFrameAllocates()
    }

    @Test
    fun aCarryingStateEndedByARuleCarriesNothingOn() = playableGameTest {
        val chaser = place(Chaser.metadata)
        val prey = place(Prey.metadata, x = 20_000f)
        chaser.appetite = 1f
        advanceFrames(3)
        chaser.appetite = 0f
        advanceFrames()
        assertEquals(ChaserBase.STATE_WAITING, chaser.currentState)
        assertEquals(1f, chaser.chasesEnded)
        assertNoFrameAllocates()
        assertEquals(3f, prey.scares)
        chaser.appetite = 1f
        advanceFrames()
        assertEquals(2f, chaser.chasesStarted)
        assertEquals(4f, prey.scares)
    }

    @Test
    fun statesSwitchingToEachOtherAsTheyStartGoOnFrameByFrame() = playableGameTest {
        val fidget = place(Fidget.metadata)
        val startsAsAdded = fidget.starts
        assertTrue(startsAsAdded > 2f)
        advanceFrames()
        val startsAfterAFrame = fidget.starts
        assertTrue(startsAfterAFrame > startsAsAdded)
        assertNoFrameAllocates()
        fidget.calm = 1f
        advanceFrames()
        assertEquals(Fidget.STATE_LEFT, fidget.currentState)
        val starts = fidget.starts
        advanceFrames(10)
        assertEquals(starts, fidget.starts, "It is calm, so nothing starts again.")
    }

    @Test
    fun statesThatKeepSwitchingAsTheyStartAreLoggedOnceNamingThem() = playableGameTest {
        place(Fidget.metadata)
        place(Fidget.metadata, x = 200f)
        advanceFrames(3)
        assertContains(assertNotNull(logsOf("Fidget").singleOrNull()).message, "left, right")
    }

    @Test
    fun aSwitchThroughEveryStateEndsOnTheFrameItBegan() = playableGameTest {
        val relay = place(Relay.metadata)
        relay.order = 1f
        advanceFrames()
        assertEquals(RELAY_STATES - 1, relay.currentState)
        assertEquals(RELAY_STATES - 1f, relay.starts)
        advanceFrames(3)
        assertEquals(RELAY_STATES - 1f, relay.starts)
        assertTrue(logsOf("Relay").isEmpty(), "No state had to wait.")
    }

    private fun logsOf(typeName: String) = Logger.logs.value.filter { it.source == typeName }

    private fun GameTest.family(): List<AnimalBase> = listOf(place(Animal.metadata), place(Deer.metadata, x = 200f), place(Fox.metadata, x = 400f))

    private companion object {
        const val ORDER_ALERT = 1f
        const val ORDER_STUNNED = 2f
        const val ORDER_FLEEING = 3f
        const val ORDER_CALM = 1f
        const val RELAY_STATES = 40
        const val ORDER_RESTING = 1f

        /**
         * The frames, 16 ms each, after which a state hasn't yet been kept for the fixture's minimum of half a second.
         */
        const val FRAMES_WITHIN_MINIMUM = 31
        const val TOLERANCE = 0.001f
    }
}
