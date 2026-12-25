/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.sceneRuntime.generated

import com.pandulapeter.kubriko.Kubriko
import com.pandulapeter.kubriko.actor.Actor
import com.pandulapeter.kubriko.helpers.extensions.get
import com.pandulapeter.kubriko.logger.Logger
import com.pandulapeter.kubriko.manager.Manager
import com.pandulapeter.kubriko.testFixtures.awaitProcessed
import com.pandulapeter.kubriko.testFixtures.measureAllocatedBytesPerRun
import com.pandulapeter.kubriko.testFixtures.newManualKubriko
import java.util.concurrent.ConcurrentLinkedQueue
import kotlin.concurrent.thread
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotSame
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

/**
 * Runs the Manager a generated game with a cast knows its members through, as `codegen/GeneratedCast.kt` among core's
 * resources has it.
 */
class GeneratedCastTest {
    private open class Person(override val castMember: String = "") : GeneratedCastMember

    private class Sailor(name: String) : Person(name)

    private class Wall : Actor

    @Test
    fun aManagerInitializedBeforeItSaysWhoIsGone() {
        val restoring = object : Manager() {
            override fun onInitialize(kubriko: Kubriko) = GeneratedCast.of(kubriko).setGone("Smith", isGone = true)
        }
        newManualKubriko(restoring, GeneratedCast()).use { game ->
            val cast = game.kubriko.get<GeneratedCast>()
            assertTrue(cast.isGone("Smith") && !cast.isHere("Smith"))
            assertEquals(emptyList(), cast.arrivingWithScene(listOf(Person("Smith"))))
        }
    }

    @Test
    fun aMemberIsTheActorWithItsNameWhileItIsInTheGame() = newManualKubriko(GeneratedCast()).use { game ->
        val cast = game.kubriko.get<GeneratedCast>()
        assertFalse(cast.isHere("Smith"))
        val smith = Person("Smith")
        game.actorManager.add(smith, Person(), Wall(), Sailor("Mate"))
        game.actorManager.awaitProcessed()
        assertEquals(listOf<Actor>(smith), cast.of<Person>("Smith"))
        assertTrue(cast.of<Sailor>("Smith").isEmpty(), "Smith is no Sailor.")
        assertTrue(cast.isHere("Smith") && cast.isHere("Mate") && !cast.isHere(""))
        assertSame(cast.of<Person>("Smith"), cast.of<Person>("Smith"))
        assertTrue(measureAllocatedBytesPerRun { cast.of<Person>("Smith") } < 1.0, "Asking for a member allocates.")
        game.actorManager.remove(smith)
        game.actorManager.awaitProcessed()
        assertTrue(cast.of<Person>("Smith").isEmpty())
        assertFalse(cast.isGone("Smith"))
    }

    @Test
    fun aMemberRemovedByABlockIsGoneAtOnceAndStaysSoOnceKubrikoRemovesIt() = newManualKubriko(GeneratedCast()).use { game ->
        val cast = game.kubriko.get<GeneratedCast>()
        val smith = Person("Smith")
        game.actorManager.add(smith)
        game.actorManager.awaitProcessed()
        cast.onRemovedByBlock(smith)
        assertTrue(cast.isGone("Smith") && !cast.isHere("Smith"))
        assertTrue(cast.isMember(smith, "Smith"), "Its removed Event is still about Smith.")
        game.actorManager.add(Wall(), Person("Baker"))
        game.actorManager.awaitProcessed()
        assertFalse(cast.isHere("Smith"), "Still in Kubriko's list, but removed.")
        game.actorManager.remove(smith)
        game.actorManager.awaitProcessed()
        assertTrue(cast.isGone("Smith"))
    }

    @Test
    fun aMemberIsBroughtOnceUntilItIsAddedAndNotWhileItIsHere() = newManualKubriko(GeneratedCast()).use { game ->
        val cast = game.kubriko.get<GeneratedCast>()
        cast.setGone("Smith", isGone = true)
        val smith = Person("Smith")
        assertSame(smith, cast.bring(smith))
        assertFalse(cast.isGone("Smith"))
        assertNull(cast.bring(Person("Smith")), "One is on its way.")
        game.actorManager.add(smith)
        game.actorManager.awaitProcessed()
        assertNull(cast.bring(Person("Smith")))
        val wall = Wall()
        assertSame(wall, cast.bring(wall))
        val nobody = Person()
        assertSame(nobody, cast.bring(nobody))
        cast.onRemovedByBlock(smith)
        val second = Person("Smith")
        assertSame(second, cast.bring(second), "Smith can come back before Kubriko removed the first one.")
        game.actorManager.add(second)
        game.actorManager.awaitProcessed()
        assertEquals(listOf<Actor>(second), cast.of<Person>("Smith"))
    }

    @Test
    fun anotherActorForAMemberIsNotTheMemberEvenOnceThatIsGone() = newManualKubriko(GeneratedCast()).use { game ->
        val cast = game.kubriko.get<GeneratedCast>()
        val first = Person("Twin")
        val second = Person("Twin")
        game.actorManager.add(first, second)
        game.actorManager.awaitProcessed()
        assertTrue(cast.isMember(first, "Twin") && !cast.isMember(second, "Twin"))
        cast.onRemovedByBlock(second)
        assertTrue(cast.isHere("Twin"))
        cast.onRemovedByBlock(first)
        game.actorManager.remove(first)
        game.actorManager.awaitProcessed()
        assertTrue(cast.isGone("Twin") && !cast.isHere("Twin"))
        assertEquals(1, Logger.logs.value.count { "is Twin while the first one" in it.message })
    }

    @Test
    fun aSceneChangeTakesTheMembersAwayAtOnceAndKeepsWhoIsGone() = newManualKubriko(GeneratedCast()).use { game ->
        val cast = game.kubriko.get<GeneratedCast>()
        val smith = Person("Smith")
        val baker = Person("Baker")
        game.actorManager.add(smith, baker)
        game.actorManager.awaitProcessed()
        cast.onRemovedByBlock(baker)
        cast.onSceneChange(scene = 1, isRestarted = false)
        assertFalse(cast.isHere("Smith"))
        cast.onRemovedByBlock(smith)
        assertFalse(cast.isGone("Smith"), "What a Block of the last Scene still does to its Actors says nothing.")
        val next = listOf(Person("Smith"), Person("Baker"), Person(), Wall())
        assertEquals(next - next[1], cast.arrivingWithScene(next))
        game.actorManager.removeAll()
        game.actorManager.add(next[0])
        game.actorManager.awaitProcessed()
        assertEquals(listOf<Actor>(next[0]), cast.of<Person>("Smith"))
        cast.onSceneSettled(scene = 1)
        cast.onRemovedByBlock(next[0])
        cast.onSceneChange(scene = 2, isRestarted = true)
        assertTrue(!cast.isGone("Smith") && cast.isGone("Baker"), "As they were when the Scene started.")
    }

    /**
     * Kubriko takes an Actor added again right after a Scene change removed it for one that stays.
     */
    @Test
    fun aMemberTheGameKeepsThroughASceneChangeIsHereOnceTheSceneIsSettled() = newManualKubriko(GeneratedCast()).use { game ->
        val cast = game.kubriko.get<GeneratedCast>()
        val smith = Person("Smith")
        game.actorManager.add(smith)
        game.actorManager.awaitProcessed()
        assertTrue(cast.isHere("Smith"))
        cast.onSceneChange(scene = 1, isRestarted = false)
        game.actorManager.add(Wall())
        game.actorManager.awaitProcessed()
        assertFalse(cast.isHere("Smith"))
        cast.onSceneSettled(scene = 1)
        assertTrue(cast.isHere("Smith"))
    }

    @Test
    fun aMemberTheNextSceneHasIsNeitherAwayNorAddedByABlockWhileItIsOnItsWay() = newManualKubriko(GeneratedCast()).use { game ->
        val cast = game.kubriko.get<GeneratedCast>()
        val smith = Person("Smith")
        assertTrue(cast.isAway("Smith"))
        game.actorManager.add(smith)
        game.actorManager.awaitProcessed()
        assertFalse(cast.isAway("Smith"))
        cast.onSceneChange(scene = 1, isRestarted = false)
        assertFalse(cast.isAway("Smith") || cast.isAway("Baker"), "Nobody knows yet whom the next Scene has.")
        assertNull(cast.bring(Person("Baker")), "It would be removed with the last Scene.")
        val next = Person("Smith")
        assertEquals(listOf<Actor>(next), cast.arrivingWithScene(listOf(next)))
        assertTrue(!cast.isAway("Smith") && !cast.isHere("Smith") && cast.isAway("Baker"))
        assertNull(cast.bring(Person("Smith")))
        cast.onSceneSettled(scene = 0)
        assertFalse(cast.isAway("Smith"), "It was the Scene before that settled.")
        game.actorManager.removeAll()
        game.actorManager.add(next)
        game.actorManager.awaitProcessed()
        cast.onSceneSettled(scene = 1)
        assertEquals(listOf<Actor>(next), cast.of<Person>("Smith"))
        game.actorManager.remove(next)
        game.actorManager.awaitProcessed()
        assertTrue(cast.isAway("Smith"))
        val brought = Person("Smith")
        assertSame(brought, cast.bring(brought))
        assertFalse(cast.isAway("Smith"), "A Block is adding it.")
    }

    @Test
    fun theFirstSceneLeavesOutAMemberAddedBeforeIt() = newManualKubriko(GeneratedCast()).use { game ->
        val cast = game.kubriko.get<GeneratedCast>()
        val smith = Person("Smith")
        assertSame(smith, cast.bring(smith))
        val scene = listOf(Person("Smith"), Person("Baker"))
        assertEquals(scene.drop(1), cast.arrivingWithScene(scene))
        game.actorManager.add(smith)
        game.actorManager.awaitProcessed()
        assertEquals(scene.drop(1), cast.arrivingWithScene(scene))
        cast.onSceneSettled(scene = 0)
        assertTrue(cast.isHere("Smith"))
        assertTrue(cast.isAway("Baker"), "Its Actor never came, so it isn't waited for any longer.")
    }

    @Test
    fun aMemberThatStaysWhenTheSceneChangesIsHereAllAlong() = newManualKubriko(GeneratedCast()).use { game ->
        val cast = game.kubriko.get<GeneratedCast>()
        val smith = Person("Smith")
        val baker = Person("Baker")
        game.actorManager.add(smith, baker)
        game.actorManager.awaitProcessed()
        assertTrue(cast.isHere("Smith") && cast.isHere("Baker"))
        cast.onSceneChange(scene = 1, isRestarted = false, staying = listOf(smith))
        assertTrue(cast.isHere("Smith") && !cast.isHere("Baker"))
        game.actorManager.removeAll()
        game.actorManager.awaitProcessed()
        assertTrue(cast.isHere("Smith"), "While Kubriko has taken it out to add it again.")
        game.actorManager.add(smith)
        game.actorManager.awaitProcessed()
        cast.onSceneSettled(scene = 1)
        assertEquals(listOf<Actor>(smith), cast.of<Person>("Smith"))
        game.actorManager.remove(smith)
        game.actorManager.awaitProcessed()
        assertFalse(cast.isHere("Smith"))
    }

    @Test
    fun aMemberThatCameBackAndStaysAsTheSceneRestartsIsntGone() = newManualKubriko(GeneratedCast()).use { game ->
        val cast = game.kubriko.get<GeneratedCast>()
        val gone = Person("Smith")
        game.actorManager.add(gone)
        game.actorManager.awaitProcessed()
        cast.onRemovedByBlock(gone)
        game.actorManager.remove(gone)
        game.actorManager.awaitProcessed()
        cast.onSceneChange(scene = 1, isRestarted = false)
        cast.onSceneSettled(scene = 1)
        assertTrue(cast.isGone("Smith"))
        val smith = Person("Smith")
        game.actorManager.add(smith)
        game.actorManager.awaitProcessed()
        cast.onSceneChange(scene = 2, isRestarted = true, staying = listOf(smith))
        cast.onSceneSettled(scene = 2)
        assertTrue(cast.isHere("Smith"))
        assertFalse(cast.isGone("Smith"))
    }

    @Test
    fun aGameWhoseManagersWereWiredWithoutItSharesOneStandInPerInstance() = newManualKubriko().use { first ->
        newManualKubriko().use { second ->
            val smith = Person("Smith")
            first.actorManager.add(smith)
            first.actorManager.awaitProcessed()
            val cast = GeneratedCast.of(first.kubriko)
            assertEquals(listOf<Actor>(smith), cast.of<Person>("Smith"))
            assertSame(cast, GeneratedCast.of(first.kubriko))
            assertNotSame(cast, GeneratedCast.of(second.kubriko))
            assertFalse(GeneratedCast.of(second.kubriko).isHere("Smith"))
        }
    }

    @Test
    fun threadsAskingAtOnceAllFindTheMember() = newManualKubriko(GeneratedCast()).use { game ->
        val cast = game.kubriko.get<GeneratedCast>()
        val people = List(8) { Person("Member$it") }
        game.actorManager.add(people)
        game.actorManager.awaitProcessed()
        val failures = ConcurrentLinkedQueue<Throwable>()
        List(4) {
            thread {
                try {
                    repeat(2_000) { round -> assertSame<Actor>(people[round % 8], cast.of<Person>("Member${round % 8}").single()) }
                } catch (throwable: Throwable) {
                    failures += throwable
                }
            }
        }.forEach { it.join() }
        assertTrue(failures.isEmpty(), failures.joinToString())
    }
}
