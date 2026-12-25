/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.actors

import com.pandulapeter.kubrikoCreator.actors.SavedNames.Kind
import kotlin.test.Test
import kotlin.test.assertEquals

class SavedNamesTest {

    @Test
    fun aRenamedThingIsStillSavedAsItWasCalledFirst() {
        val names = SavedNames().renamed(Kind.BEAT, "Start", "Opening").renamed(Kind.BEAT, "Opening", "Prologue").renamed(Kind.SCENE, "Start", "cave")
        assertEquals("Start", names.ofBeat("Prologue"))
        assertEquals("Closing", names.ofBeat("Closing"))
        assertEquals(mapOf("cave" to "Start"), names.scenes)
        assertEquals(SavedNames(), names.renamed(Kind.BEAT, "Prologue", "Start").renamed(Kind.SCENE, "cave", "Start"), "Called as before, nothing is noted.")
    }

    @Test
    fun aPropertyFollowsItsTypeAndIsItsTypesAlone() {
        val names = SavedNames().renamed(Kind.PROPERTY, "coins", "ore", owner = "Story").renamed(Kind.TYPE, "Story", "Saga")
        assertEquals("Story.coins", names.ofProperty("Saga", "ore"))
        assertEquals("Story.gold", names.ofProperty("Saga", "gold"))
        assertEquals("Shop.ore", names.ofProperty("Shop", "ore"))
        assertEquals("coins", names.ofPropertyAlone("Saga", "ore"))
    }

    @Test
    fun whatTakesTheNameOfARenamedThingIsSavedAsAnother() {
        val names = SavedNames().renamed(Kind.PROPERTY, "coins", "ore", owner = "Story")
        assertEquals("Story.coins\t", names.ofProperty("Story", "coins"))
        val again = names.renamed(Kind.PROPERTY, "coins", "silver", owner = "Story")
        assertEquals(listOf("Story.coins", "Story.coins\t", "Story.coins\t\t"), listOf("ore", "silver", "coins").map { again.ofProperty("Story", it) })
    }

    @Test
    fun twoThingsThatSwapNamesKeepWhatWasSaved() {
        val names = SavedNames().renamed(Kind.TYPE, "Ann", "Temporary").renamed(Kind.TYPE, "Bo", "Ann").renamed(Kind.TYPE, "Temporary", "Bo")
        assertEquals("Bo" to "Ann", names.ofType("Ann") to names.ofType("Bo"))
    }

    @Test
    fun whatTakesTheNameOfADeletedThingLeavesItsSavedNameTaken() {
        val names = SavedNames().renamed(Kind.PROPERTY, "coins", "ore", owner = "Story")
        val again = names.renamed(Kind.PROPERTY, "silver", "ore", owner = "Story")
        assertEquals(listOf("Story.silver", "Story.coins\t"), listOf("ore", "coins").map { again.ofProperty("Story", it) }, "The coins added since keep what they were saved as.")
        assertEquals(names, again.renamed(Kind.PROPERTY, "ore", "silver", owner = "Story"), "Undone, all is as before.")
        val types = SavedNames().renamed(Kind.PROPERTY, "coins", "ore", owner = "Story").renamed(Kind.TYPE, "Saga", "Story")
        assertEquals("Saga.ore", types.ofProperty("Story", "ore"), "The other Story's Properties are none of its.")
        assertEquals(SavedNames(properties = mapOf("Story.ore" to "coins")), types.renamed(Kind.TYPE, "Story", "Saga"))
    }

    @Test
    fun aNameSomethingElseIsSavedAsIsSavedAsAnotherToo() {
        val names = SavedNames().renamed(Kind.SCENE, "Level 1", "cave").renamed(Kind.FILE, "files/sounds/a.wav", "files/sounds/b.wav")
        assertEquals(mapOf("cave" to "Level 1", "Level 1" to "Level 1\t"), names.savedScenes)
        assertEquals(mapOf("files/sounds/b.wav" to "files/sounds/a.wav", "files/sounds/a.wav" to "files/sounds/a.wav\t"), names.savedFiles)
    }

    private fun SavedNames.renamed(kind: Kind, from: String, to: String) = renamed(kind, from, to, owner = null)
}
