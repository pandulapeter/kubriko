/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.actors.codegen

import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.ActorTypeFamily
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.KeyChoice
import com.pandulapeter.kubrikoCreator.actors.KotlinParent
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class SceneStayingCodeTest {
    private val hero = ActorTypeDefinition(name = "Hero", staysBetweenScenes = true)
    private val scenes = ScenesCodeGenerator.generate("com.example.game", hasStaying = true)

    private fun generate(definition: ActorTypeDefinition, vararg others: ActorTypeDefinition): String {
        val types = listOf(definition) + others
        return ActorTypeCodeGenerator.generateActorType(definition, "com.example.game", types.map { it.name }, actorTypes = types, families = GeneratedFamilies(types, emptyList(), emptySet(), ActorTypeFamily(types)))
    }

    @Test
    fun oneThatStaysTakesNoNoticeOfBeingAddedAgain() {
        val code = generate(hero)
        assertContains(code, "GeneratedScenes.StayingActor")
        assertContains(code, "    override val _stayingAs: String? get() = if (isRemoved) null else \"Hero\"\n")
        assertContains(code, "    override fun onAdded(kubriko: Kubriko) {\n        if (_isStaying) return\n")
        assertContains(code, "    override fun onRemoved() {\n        if (_hasLeft || (_isStaying && !isRemoved)) return\n")
        assertFalse("taying" in generate(hero.copy(staysBetweenScenes = null)))
    }

    @Test
    fun onlyTheMembersOfAFamilyThatStayDo() {
        val walker = ActorTypeDefinition(name = "Walker")
        val local = ActorTypeDefinition(name = "Local", parent = "Hero", staysBetweenScenes = false)
        val child = hero.copy(parent = "Walker")
        val types = listOf(walker, child, local)
        val codes = types.map { type -> generate(type, *(types - type).toTypedArray()) }
        assertContains(codes[0], "    override val _stayingAs: String? get() = null\n")
        assertEquals(listOf(false, true, false), codes.map { "    override val _stayingAs: String? get() = if (isRemoved) null else " in it })
    }

    @Test
    fun aSceneChangeTakesThemAlongBeforeAnythingElseIsAdded() {
        assertContains(scenes, "                    _holdScene()\n                    _heldBefore = metadataManager.totalRuntimeInMilliseconds\n                    val staying = _startStaying(canStay = true)\n                    startScene()\n")
        assertContains(scenes, "                    actorManager.add(managerActors)\n                    actorManager.add(staying)\n")
        assertContains(scenes, "                actorManager.add(_withoutStaying(actors) + _SceneEnd(sceneChanges))\n")
        assertFalse("taying" in ScenesCodeGenerator.generate("com.example.game"))
    }

    @Test
    fun oneThatStaysButCollidesStandsStillAndHearsNoPressWhileTheNextSceneIsRead() {
        fun standing(actorTypes: List<ActorTypeDefinition>) = ScenesCodeGenerator.generate("com.example.game", hasStaying = true, hasCollidingStaying = PluginManagers.of(actorTypes).hasCollidingStaying)
        val wall = ActorTypeDefinition(name = "Wall")
        val pressing = hero.copy(events = listOf(EventDefinition(EventType.KEY_PRESSED, key = KeyChoice.SPACE, blocks = listOf(BlockDefinition.RemoveSelf))))
        val touching = pressing.copy(events = pressing.events + EventDefinition(EventType.COLLISION, otherActorType = "Wall", blocks = listOf(BlockDefinition.RemoveSelf)))
        val touched = wall.copy(events = listOf(EventDefinition(EventType.COLLISION, otherActorType = "Hero", blocks = listOf(BlockDefinition.RemoveSelf))))
        assertContains(standing(listOf(pressing, wall)), "?._stayingAs != null) return false\n")
        listOf(listOf(touching, wall), listOf(pressing, touched), listOf(pressing.copy(isSolid = true))).forEach {
            assertContains(standing(it), "?._stayingAs != null) return actor is com.pandulapeter.kubriko.collision.Collidable\n")
        }
        val guard = "        if (_sceneHold?.isHeld(this) == true) return\n        if (!stateManager.isRunning.value) return\n"
        assertContains(generate(touching, wall), guard)
        assertFalse(guard in generate(pressing, wall))
        assertFalse(guard in generate(touching.copy(staysBetweenScenes = null), wall))
    }

    @Test
    fun whoeverStaysWaitsForItsWholeFamilysSakeAndForAHandWrittenMask() {
        fun isWaiting(vararg types: ActorTypeDefinition, parent: KotlinParent? = null) = PluginManagers.of(types.toList(), kotlinParents = listOfNotNull(parent)).hasCollidingStaying
        val statue = ActorTypeDefinition(name = "Statue", parent = "Hero", staysBetweenScenes = false, isSolid = true)
        assertEquals(listOf(true, false, false), listOf(isWaiting(hero, statue), isWaiting(hero, statue.copy(isSolid = null)), isWaiting(hero, statue.copy(parent = null))))
        val walking = hero.copy(parent = "game.Walker")
        val walker = KotlinParent("game.Walker", "Walker.kt")
        assertEquals(listOf(true, false), listOf(isWaiting(walking, parent = walker.copy(hasCollisionMask = true)), isWaiting(walking, parent = walker)))
    }

    @Test
    fun aSavedGamesSceneKeepsNobody() {
        val code = ScenesCodeGenerator.generate("com.example.game", hasCast = true, isSaving = true, hasStaying = true)
        assertContains(code, "_startStaying(canStay = onLeft == null)")
        assertContains(code, "_cast.onSceneChange(sceneChanges, isRestart, staying)")
        assertContains(code, "_cast.arrivingWithScene(_withoutStaying(actors)).let {")
    }
}
