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
import com.pandulapeter.kubrikoCreator.actors.CastMemberDefinition
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.SavedNames
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SavingCodeTest {
    private val story = ManagerTypeDefinition("Story", properties = listOf(PropertyDefinition.Number("ore", 2f)), events = listOf(EventDefinition(EventType.BEAT, name = "Opening"), EventDefinition(EventType.BEAT, name = "Closing")))
    private val shop = ManagerTypeDefinition("Shop", properties = listOf(PropertyDefinition.TextList("wares")), isSaved = true)
    private val hud = ManagerTypeDefinition("Hud", properties = listOf(PropertyDefinition.Number("size")))
    private val villager = ActorTypeDefinition("Villager", properties = listOf(PropertyDefinition.Number("hp")))
    private val smith = ActorTypeDefinition("Blacksmith", parent = "Villager", properties = listOf(PropertyDefinition.Toggle("isAngry")))
    private val family = ActorTypeFamily(listOf(villager, smith), cast = listOf(CastMemberDefinition("Smith", "Blacksmith")))

    private fun generate(savesBeats: Boolean = true, names: SavedNames = SavedNames(), family: ActorTypeFamily = this.family, managerTypes: List<ManagerTypeDefinition> = listOf(story, shop, hud), hasStaying: Boolean = false) =
        SavingCode.generate("com.example.game", managerTypes, family, savesBeats, names, hasStaying)

    @Test
    fun aSavedGameKeepsTheStorylinesTheManagersThatSaySoAndTheCast() {
        val code = generate()
        assertContains(code, "        values.putNumber(\"Story.ore\", _ofStory.ore)\n")
        assertContains(code, "        _ofStory.ore = values.number(\"Story.ore\", 2f)\n")
        assertTrue(code.indexOf("_ofStory.ore = ") < code.indexOf("_ofStory.storyline._restore("), "The journal reads the Properties.")
        assertContains(code, "        _ofShop.wares = values.texts(\"Shop.wares\", kotlin.collections.emptyList<String>())\n")
        assertFalse("Hud" in code)
        assertContains(code, "kotlin.collections.mapOf(\"Smith\" to \"Smith\")")
        assertContains(code, "            \"Smith\" -> if (actor is Blacksmith) {\n")
        assertContains(code, "actor.hp = values.number(\"${'$'}name.hp\", actor.hp)")
        assertContains(code, "actor.isAngry = values.toggle(\"${'$'}name.isAngry\", actor.isAngry)")
        assertTrue(GeneratedFile.isUnchanged(code))
    }

    @Test
    fun aBeatIsSavedOnlyInAGameThatLoads() {
        assertContains(generate(savesBeats = true), "_ofStory.storyline._onBeatOver = ::saveBeat")
        assertFalse("saveBeat" in generate(savesBeats = false))
    }

    @Test
    fun whatWasRenamedIsSavedAsBefore() {
        val names = SavedNames(types = mapOf("Story" to "Saga", "Smith" to "Farrier"), properties = mapOf("Story.ore" to "coins", "Villager.hp" to "health"), beats = mapOf("Opening" to "Start"), scenes = mapOf("cave" to "Level 1"))
        val code = generate(names = names)
        assertContains(code, "values.number(\"Saga.coins\", 2f)")
        assertContains(code, "kotlin.collections.listOf(\"Start\", \"Closing\")")
        assertContains(code, "\"Smith\" to \"Farrier\"")
        assertContains(code, "values.number(\"${'$'}name.health\", actor.hp)")
        assertContains(code, "_scenes.currentScene.let { _name -> when (_name) { \"Level 1\" -> \"Level 1\\t\"; \"cave\" -> \"Level 1\"; else -> _name } }")
        assertContains(code, "saved.let { _name -> when (_name) { \"Level 1\\t\" -> \"Level 1\"; \"Level 1\" -> \"cave\"; else -> _name } }")
    }

    @Test
    fun whatNamesSomethingDeletedIsNotReadAsWhatIsCalledThatNow() {
        val spawner = ManagerTypeDefinition("Spawner", isSaved = true, properties = listOf(PropertyDefinition.ActorType("enemy", "Orc")))
        val code = generate(names = SavedNames().deleted(SavedNames.Kind.TYPE, "Orc", owner = null).deleted(SavedNames.Kind.SCENE, "cave", owner = null), managerTypes = listOf(spawner))
        assertContains(code, "override fun sceneNamed(saved: String): String = saved.let { _name -> when (_name) { \"cave\" -> \"\\tcave\"; \"cave\\t\" -> \"cave\"; else -> _name } }")
        assertContains(code, "saved.let { _name -> when (_name) { \"Orc\" -> \"\\tOrc\"; \"Orc\\t\" -> \"Orc\"; else -> _name } }.let { _type ->")
    }

    @Test
    fun aDeletedSoundIsNeverPlayed() {
        val cry = PropertyDefinition.Sound("cry", "files/sounds/new.wav")
        val names = SavedNames().deleted(SavedNames.Kind.FILE, "files/sounds/old.wav", owner = null)
        val code = generate(names = names, managerTypes = listOf(ManagerTypeDefinition("Spawner", isSaved = true, properties = listOf(cry))), family = ActorTypeFamily(listOf(villager.copy(properties = listOf(cry))), cast = listOf(CastMemberDefinition("Smith", "Villager"))))
        assertContains(code, "_ofSpawner.cry = values.text(\"Spawner.cry\", \"?\").let { _name -> when (_name) { \"files/sounds/old.wav\" -> \"files/sounds/new.wav\"; \"files/sounds/old.wav\\t\" -> \"files/sounds/old.wav\"; \"?\" -> \"files/sounds/new.wav\"; else -> _name } }")
        assertContains(code, "actor.cry = values.text(\"${'$'}name.cry\", \"?\").let { _name -> when (_name) { \"files/sounds/old.wav\" -> actor.cry; \"files/sounds/old.wav\\t\" -> \"files/sounds/old.wav\"; \"?\" -> actor.cry; else -> _name } }")
    }

    @Test
    fun whoStaysIsToldApartOnlyWhereSomebodyMay() {
        assertContains(generate(), "override fun stays(actor: Actor): Boolean = false\n")
        assertContains(generate(hasStaying = true), "override fun stays(actor: Actor): Boolean = (actor as? GeneratedScenes.StayingActor)?._stayingAs != null\n")
    }

    @Test
    fun noBeatRunsBeforeTheGameMayStartAndPlayingFromABeatOrASceneIsATrial() {
        val code = generate()
        assertContains(code, "        if (!isOpen) holdStorylines(true)\n")
        assertContains(code, "KubrikoWiring.firstBeatOverride != null")
        assertContains(code, "KubrikoWiring.firstSceneOverride != null")
        val withoutStory = generate(managerTypes = listOf(shop))
        assertFalse("isOpen" in withoutStory)
        assertFalse("firstBeatOverride" in withoutStory)
        assertContains(withoutStory, "KubrikoWiring.firstSceneOverride != null")
    }

    @Test
    fun whatAPropertyNamesFollowsItsRename() {
        val spawner = ManagerTypeDefinition("Spawner", isSaved = true, properties = listOf(PropertyDefinition.ActorType("enemy", "Orc"), PropertyDefinition.Sound("cry", "files/sounds/b.wav")))
        val names = SavedNames(types = mapOf("Orc" to "Goblin"), files = mapOf("files/sounds/b.wav" to "files/sounds/a.wav"))
        val code = generate(names = names, managerTypes = listOf(spawner))
        assertContains(code, "values.putText(\"Spawner.enemy\", _ofSpawner.enemy.let { _name -> when (_name) { \"Goblin\" -> \"Goblin\\t\"; \"Orc\" -> \"Goblin\"; else -> _name } })")
        assertContains(code, "_ofSpawner.enemy = _typeSavedAs(values.text(\"Spawner.enemy\", \"?\"), \"Orc\")")
        assertContains(code, "values.text(\"Spawner.cry\", \"?\").let { _name -> when (_name) { \"files/sounds/a.wav\\t\" -> \"files/sounds/a.wav\"; \"files/sounds/a.wav\" -> \"files/sounds/b.wav\"; \"?\" -> \"files/sounds/b.wav\"; else -> _name } }")
        assertContains(code, "override fun givesSavedValues(actor: Actor): Boolean = actor is GeneratedActorTypes.Spawner\n")
    }

    @Test
    fun whatAMemberAndItsParentSavedUnderOneNameStaysApart() {
        val parent = villager.copy(properties = listOf(PropertyDefinition.Number("strength")))
        val child = smith.copy(properties = listOf(PropertyDefinition.Number("power")))
        val code = generate(names = SavedNames(properties = mapOf("Blacksmith.power" to "strength")), family = ActorTypeFamily(listOf(parent, child), cast = listOf(CastMemberDefinition("Smith", "Blacksmith"))))
        assertContains(code, "actor.power = values.number(\"${'$'}name.strength\", actor.power)")
        assertContains(code, "actor.strength = values.number(\"${'$'}name.strength@Villager\", actor.strength)")
    }

    @Test
    fun aGameWithoutAnythingToKeepStillKeepsItsScene() {
        val code = generate(family = ActorTypeFamily(emptyList()), managerTypes = listOf(hud))
        assertContains(code, "override fun save(values: GeneratedSavedValues) = Unit")
        assertContains(code, "override fun newMember(member: String): Actor? = null")
        assertFalse("SceneOffset" in code)
    }
}
