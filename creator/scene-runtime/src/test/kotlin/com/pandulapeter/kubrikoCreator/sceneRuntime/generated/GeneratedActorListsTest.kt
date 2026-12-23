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
import com.pandulapeter.kubriko.testFixtures.awaitProcessed
import com.pandulapeter.kubriko.testFixtures.measureAllocatedBytesPerRun
import com.pandulapeter.kubriko.testFixtures.newManualKubriko
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotSame
import kotlin.test.assertSame
import kotlin.test.assertTrue

/**
 * Runs the Manager every generated game finds its Actors of a type through, as `codegen/GeneratedActorLists.kt` among
 * core's resources has it.
 */
class GeneratedActorListsTest {
    private open class Animal : Actor

    private class Dog : Animal()

    private class Wall : Actor

    @Test
    fun aClassesActorsAreTheSceneOnesOfItInTheSceneOrder() = newManualKubriko(GeneratedActorLists()).use { game ->
        val dog = Dog()
        val wall = Wall()
        val cat = Animal()
        game.actorManager.add(dog, wall, cat)
        game.actorManager.awaitProcessed()
        val lists = game.kubriko.get<GeneratedActorLists>()
        assertEquals(listOf(dog, cat), lists.of<Animal>("Animal"))
        assertEquals(listOf(dog), lists.of<Dog>("Dog"))
        assertEquals(listOf(wall), lists.of<Wall>("Wall"))
    }

    @Test
    fun aListIsMadeAgainOnlyOnceTheScenesActorsChanged() = newManualKubriko(GeneratedActorLists()).use { game ->
        val first = Wall()
        game.actorManager.add(first)
        game.actorManager.awaitProcessed()
        val lists = game.kubriko.get<GeneratedActorLists>()
        val kept = lists.of<Wall>("Wall")
        assertSame(kept, lists.of<Wall>("Wall"))
        assertTrue(measureAllocatedBytesPerRun { lists.of<Wall>("Wall") } < 1.0, "Asking again for an unchanged list allocates.")
        val second = Wall()
        game.actorManager.add(second)
        game.actorManager.awaitProcessed()
        val changed = lists.of<Wall>("Wall")
        assertNotSame(kept, changed)
        assertEquals(listOf(first, second), changed)
        game.actorManager.remove(first)
        game.actorManager.awaitProcessed()
        assertEquals(listOf(second), lists.of<Wall>("Wall"))
    }

    @Test
    fun aListStaysTheSameWhileOnlyActorsOfOtherClassesComeAndGo() = newManualKubriko(GeneratedActorLists()).use { game ->
        val wall = Wall()
        game.actorManager.add(wall)
        game.actorManager.awaitProcessed()
        val lists = game.kubriko.get<GeneratedActorLists>()
        val kept = lists.of<Wall>("Wall")
        game.actorManager.add(Dog())
        game.actorManager.awaitProcessed()
        assertSame(kept, lists.of<Wall>("Wall"))
    }

    /**
     * Kubriko's own thread may still be looking at the Scene as it was while the game's looks at a newer one, and a list
     * made from the older one mustn't replace one made from the newer one.
     */
    @Test
    fun aListMadeFromASceneThatChangedMeanwhileIsNotKept() = newManualKubriko(GeneratedActorLists()).use { game ->
        val first = Wall()
        game.actorManager.add(first)
        game.actorManager.awaitProcessed()
        val lists = game.kubriko.get<GeneratedActorLists>()
        val second = Wall()
        var hasAdded = false
        val found = lists.find("Wall") { actor ->
            if (!hasAdded) {
                hasAdded = true
                game.actorManager.add(second)
                game.actorManager.awaitProcessed()
                assertEquals(listOf(first, second), lists.of<Wall>("Wall"))
            }
            actor is Wall
        }
        assertEquals(listOf(first), found)
        assertEquals(listOf(first, second), lists.keptOf("Wall"))
    }

    @Test
    fun aGameWhoseManagersWereWiredWithoutItFindsTheSameActors() = newManualKubriko().use { game ->
        val wall = Wall()
        game.actorManager.add(wall, Dog())
        game.actorManager.awaitProcessed()
        assertEquals(listOf(wall), GeneratedActorLists.of(game.kubriko).of<Wall>("Wall"))
    }

    @Test
    fun whatIsKeptByAKeyIsMadeOnceForEachInstance() = newManualKubriko().use { first ->
        newManualKubriko(GeneratedActorLists()).use { second ->
            fun keptIn(kubriko: Kubriko) = GeneratedActorLists.of(kubriko).kept("list") { mutableListOf<Int>() }
            assertSame(keptIn(first.kubriko), keptIn(first.kubriko))
            assertSame(keptIn(second.kubriko), keptIn(second.kubriko))
            assertNotSame(keptIn(first.kubriko), keptIn(second.kubriko))
        }
    }

    @Test
    fun aDisposedInstanceSaysSoRatherThanStandingIn() {
        val game = newManualKubriko()
        game.dispose()
        val error = assertFailsWith<IllegalStateException> { GeneratedActorLists.of(game.kubriko) }
        assertTrue(error.stackTrace.none { "standIn" in it.methodName }, error.stackTraceToString())
    }

    @Test
    fun everyLookupOfAnInstanceWithoutItSharesOneStandIn() = newManualKubriko().use { first ->
        newManualKubriko().use { second ->
            val standIn = GeneratedActorLists.of(first.kubriko)
            assertSame(standIn, GeneratedActorLists.of(first.kubriko))
            assertNotSame(standIn, GeneratedActorLists.of(second.kubriko))
        }
    }

    @Test
    fun eachInstanceKeepsItsOwnLists() {
        newManualKubriko(GeneratedActorLists()).use { first ->
            newManualKubriko(GeneratedActorLists()).use { second ->
                val inFirst = Wall()
                val inSecond = Wall()
                first.actorManager.add(inFirst)
                second.actorManager.add(inSecond)
                first.actorManager.awaitProcessed()
                second.actorManager.awaitProcessed()
                repeat(2) {
                    assertEquals(listOf(inFirst), first.kubriko.get<GeneratedActorLists>().of<Wall>("Wall"))
                    assertEquals(listOf(inSecond), second.kubriko.get<GeneratedActorLists>().of<Wall>("Wall"))
                }
            }
        }
    }

    @Test
    fun threadsAskingForNewClassesAtOnceShareOneListEach() = newManualKubriko(GeneratedActorLists()).use { game ->
        val walls = List(10) { Wall() }
        val animals = List(10) { Animal() }
        game.actorManager.add(walls + animals)
        game.actorManager.awaitProcessed()
        val lists = game.kubriko.get<GeneratedActorLists>()
        val start = CountDownLatch(1)
        val failures = java.util.concurrent.ConcurrentLinkedQueue<Throwable>()
        val threads = List(8) { index ->
            thread {
                start.await(5, TimeUnit.SECONDS)
                try {
                    repeat(1_000) { round ->
                        val key = "Type${(index + round) % 16}"
                        val found = if (round % 2 == 0) lists.of<Wall>(key + "Wall") else lists.of<Animal>(key + "Animal")
                        assertEquals(10, found.size)
                    }
                } catch (throwable: Throwable) {
                    failures += throwable
                }
            }
        }
        start.countDown()
        threads.forEach { it.join() }
        assertTrue(failures.isEmpty(), failures.joinToString())
        val kept = lists.of<Wall>("Type0Wall")
        assertSame(kept, lists.of<Wall>("Type0Wall"))
    }
}
