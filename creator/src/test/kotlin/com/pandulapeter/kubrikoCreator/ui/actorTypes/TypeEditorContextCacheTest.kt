/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.actorTypes

import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.ActorTypeFamily
import com.pandulapeter.kubrikoCreator.actors.AudioFiles
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.CarriedActor
import com.pandulapeter.kubrikoCreator.actors.DefinitionKinds
import com.pandulapeter.kubrikoCreator.actors.DefinitionSets
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.EveryBlockTypes
import com.pandulapeter.kubrikoCreator.actors.Interactor
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.MovingBlock
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.Storylines
import com.pandulapeter.kubrikoCreator.actors.TimeBlock
import com.pandulapeter.kubrikoCreator.actors.customBlocksTakingTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotSame
import kotlin.test.assertSame
import kotlin.test.assertTrue

class TypeEditorContextCacheTest {
    private val enemy = ActorTypeDefinition(
        name = "Enemy",
        properties = listOf(PropertyDefinition.Number("hp")),
        events = listOf(EventDefinition(EventType.EVERY_FRAME), EventDefinition(EventType.ADDED_TO_SCENE)),
    )
    private val bat = ActorTypeDefinition(name = "Bat", parent = "Enemy", events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.Log("a")))))
    private val game = ManagerTypeDefinition(name = "Game", properties = listOf(PropertyDefinition.Number("score")))
    private val types = listOf(enemy, bat, game)
    private val sceneNames = listOf("Level")
    private val audioFiles = AudioFiles(sounds = listOf("files/sounds/hit.wav"))
    private val cache = TypeEditorContextCache()

    @Test
    fun typingIntoABlockKeepsTheScopeAndTheInheritance() {
        val before = cache.contextOf(bat, types, sceneNames, audioFiles)
        val typed = bat.withEvents(listOf(EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.Log("ab")))))
        val after = cache.contextOf(typed, listOf(enemy, typed, game), sceneNames, audioFiles)
        assertSame(before.scope, after.scope)
        assertSame(before.inheritance, after.inheritance)
    }

    @Test
    fun theBeatsOfEveryManagerTypeAreInTheScopeWithoutWhatIsTypedIntoThem() {
        fun beat(name: String, text: String = "a") = EventDefinition(EventType.BEAT, name = name, description = text, blocks = listOf(BlockDefinition.Log(text)))
        val village = ManagerTypeDefinition(name = "Village", events = listOf(beat("Arrival"), beat("Departure")))
        fun scopeWith(village: ManagerTypeDefinition) = cache.contextOf(bat, listOf(enemy, bat, game, village), sceneNames, audioFiles).scope
        fun beatsWith(vararg beats: EventDefinition) = Storylines.beatNamesOf(scopeWith(village.copy(events = beats.toList())).managerTypes)
        val before = scopeWith(village)
        assertEquals(listOf("Arrival", "Departure"), Storylines.beatNamesOf(before.managerTypes))
        assertSame(before, scopeWith(village.copy(events = listOf(beat("Arrival", "ab"), beat("Departure")))), "typing into a beat keeps the scope")
        assertEquals(listOf("Arrival", "Departure", "Return"), beatsWith(beat("Arrival"), beat("Departure"), beat("Return")))
        assertEquals(listOf("Welcome", "Departure"), beatsWith(beat("Welcome"), beat("Departure")))
        assertEquals(listOf("Departure", "Arrival"), beatsWith(beat("Departure"), beat("Arrival")))
        val own = cache.contextOf(village, listOf(enemy, bat, game, village), sceneNames, audioFiles).scope
        assertEquals(listOf("Arrival", "Departure"), Storylines.beatNamesOf(own.managerTypes.single { it.name == "Village" }), "a storyline knows its own beats")
    }

    @Test
    fun editingAManagerTypesBlocksKeepsAScopeHoldingNoBlocks() {
        val withBlocks = game.withEvents(listOf(EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.Log("a")))))
        val before = cache.contextOf(bat, listOf(enemy, bat, withBlocks), sceneNames, audioFiles)
        val edited = game.withEvents(listOf(EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.Log("ab")))))
        val after = cache.contextOf(bat, listOf(enemy, bat, edited), sceneNames, audioFiles)
        assertSame(before.scope, after.scope)
        assertEquals(listOf(ManagerTypeDefinition(name = "Game", properties = game.properties)), after.scope.managerTypes)
    }

    @Test
    fun theContextIsWhatTheScopeAndTheInheritanceWouldBe() {
        types.forEach { definition ->
            assertEquals(
                TypeEditorContext(BlockScope.of(definition, types, sceneNames, audioFiles).copy(customBlockCalls = null, customEventGraph = null, family = null), Inheritance.of(definition, types)),
                cache.contextOf(definition, types, sceneNames, audioFiles).let { it.copy(scope = it.scope.copy(family = null)) },
            )
        }
    }

    @Test
    fun aNewPropertyOrTimerBuildsTheScopeAgain() {
        val before = cache.contextOf(bat, types, sceneNames, audioFiles)
        val withProperty = enemy.withProperties(enemy.properties + PropertyDefinition.Text("cry"))
        val afterProperty = cache.contextOf(bat, listOf(withProperty, bat, game), sceneNames, audioFiles)
        assertNotSame(before.scope, afterProperty.scope)
        assertEquals(listOf("hp", "cry"), afterProperty.scope.properties.map { it.name })
        val withTimer = bat.withEvents(listOf(EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.StartTimer(timer = "spawn")))))
        val afterTimer = cache.contextOf(withTimer, listOf(withProperty, withTimer, game), sceneNames, audioFiles)
        assertEquals(listOf("spawn"), afterTimer.scope.timerNames)
    }

    @Test
    fun beingSolidReachesTheFamilyOfTheScope() {
        fun solidOf(types: List<BlockTypeDefinition>) = checkNotNull(cache.contextOf(bat, types, sceneNames, audioFiles).scope.family).isSolid("Bat")
        assertFalse(solidOf(types))
        assertTrue(solidOf(listOf(enemy.copy(isSolid = true), bat, game)))
        assertFalse(solidOf(types))
    }

    @Test
    fun whatIsAddedToATypeShownReachesItsScope() {
        val child = bat.copy(events = emptyList())
        fun scopeWith(enemy: ActorTypeDefinition, shown: ActorTypeDefinition = child) = cache.contextOf(shown, listOf(enemy, shown, game), sceneNames, audioFiles).scope
        assertEquals(emptyList(), scopeWith(enemy).stateNames)
        assertEquals(listOf("idle"), scopeWith(enemy.copy(states = listOf("idle"))).stateNames, "the parent's state")
        val stately = child.copy(states = listOf("idle", "scared"))
        assertEquals(listOf("idle", "scared"), scopeWith(enemy, stately).stateNames, "a state of its own")
        val scarer = CarriedActor("scared", actorType = "Enemy")
        assertEquals(mapOf("scared" to scarer), scopeWith(enemy, stately.copy(carriedActors = listOf(scarer))).carriedActors)
        assertEquals("Enemy", scopeWith(enemy.copy(interacts = Interactor())).interactorType)
        assertEquals(listOf("patrol"), scopeWith(enemy, child.copy(events = listOf(EventDefinition(EventType.ROUTINE, routine = "patrol")))).routineNames)
        val deciding = enemy.copy(events = listOf(EventDefinition(EventType.DECIDE_STATE, group = "calm", blocks = listOf(BlockDefinition.SwitchState("idle")))))
        assertEquals(listOf<String?>("calm"), checkNotNull(scopeWith(deciding).family).ruleGroupsOf("Bat"))
    }

    @Test
    fun aCustomBlockThatStartsTakingTimeOrCallsOneThatDoesTakesTimeInTheScope() {
        fun enemyWith(vararg blocks: BlockDefinition) = enemy.copy(events = listOf(EventDefinition(EventType.CUSTOM_BLOCK, name = "rest", blocks = blocks.toList()), EventDefinition(EventType.CUSTOM_BLOCK, name = "sleep", blocks = listOf(TimeBlock.Wait()))))
        fun takingTime(enemy: ActorTypeDefinition) = cache.contextOf(bat, listOf(enemy, bat, game), sceneNames, audioFiles).scope.customBlocksTakingTime
        assertEquals(setOf("sleep"), takingTime(enemyWith(BlockDefinition.Stop())))
        assertEquals(setOf("rest", "sleep"), takingTime(enemyWith(BlockDefinition.CallBlock("sleep"))))
        assertEquals(setOf("rest", "sleep"), takingTime(enemyWith(MovingBlock.Wander())))
        assertEquals(setOf("sleep"), takingTime(enemyWith()))
    }

    @Test
    fun aSharedCustomBlockThatStartsTakingTimeTakesTimeInTheScopeOfEveryActorType() {
        fun takingTime(vararg blocks: BlockDefinition): Set<String> {
            val rest = EventDefinition(EventType.CUSTOM_BLOCK, name = "rest", blocks = blocks.toList())
            return cache.contextOf(bat, types, sceneNames, audioFiles, DefinitionSets.EMPTY.with(DefinitionKinds.PROJECT_BLOCKS, listOf(rest))).scope.customBlocksTakingTime
        }
        assertEquals(emptySet(), takingTime(BlockDefinition.Stop()))
        assertEquals(setOf("rest"), takingTime(TimeBlock.Wait()))
        assertEquals(emptySet(), takingTime())
    }

    @Test
    fun theScopeOfEveryTypeKnowsWhatItWouldKnowBuiltFromTheTypesThemselves() {
        val every = EveryBlockTypes.all
        val actorTypes = every.filterIsInstance<ActorTypeDefinition>()
        val family = ActorTypeFamily(actorTypes)
        every.forEach { definition ->
            val fresh = BlockScope.of(definition, every, sceneNames, audioFiles)
            val cached = TypeEditorContextCache().contextOf(definition, every, sceneNames, audioFiles).scope
            fun known(scope: BlockScope) = listOf(scope.stateNames, scope.carriedActors, scope.routineNames, scope.timerNames, scope.interactorType, scope.interacts, scope.customBlocks, scope.customBlocksTakingTime)
            assertEquals(known(fresh), known(cached), definition.name)
            assertEquals(family.ruleGroupsOf(definition.name), checkNotNull(cached.family).ruleGroupsOf(definition.name), definition.name)
        }
    }

    @Test
    fun aManagerTypesPropertyBuildsTheScopeAgain() {
        cache.contextOf(bat, types, sceneNames, audioFiles)
        val renamed = game.withProperties(listOf(PropertyDefinition.Number("points")))
        val after = cache.contextOf(bat, listOf(enemy, bat, renamed), sceneNames, audioFiles)
        assertEquals(listOf("points"), after.scope.propertiesOf("Game")?.map { it.name })
    }

    @Test
    fun scenesAndAudioFilesBuildTheScopeAgain() {
        val before = cache.contextOf(bat, types, sceneNames, audioFiles)
        assertEquals(listOf("Level", "Menu"), cache.contextOf(bat, types, sceneNames + "Menu", audioFiles).scope.sceneNames)
        val afterAudio = cache.contextOf(bat, types, sceneNames + "Menu", AudioFiles())
        assertEquals(AudioFiles(), afterAudio.scope.audioFiles)
        assertSame(before.inheritance, afterAudio.inheritance)
    }

    @Test
    fun theInheritanceFollowsAnAncestorsEventsAndTheTypesOwnTriggers() {
        val before = cache.contextOf(bat, types, sceneNames, audioFiles)
        val parentChanged = enemy.withEvents(enemy.events.map { if (it.type == EventType.ADDED_TO_SCENE) it.copy(blocks = listOf(BlockDefinition.Stop())) else it })
        val afterParent = cache.contextOf(bat, listOf(parentChanged, bat, game), sceneNames, audioFiles)
        assertEquals(Inheritance.of(bat, listOf(parentChanged, bat, game)), afterParent.inheritance)
        assertNotSame(before.inheritance, afterParent.inheritance)
        assertSame(before.scope, afterParent.scope)
        val replacing = bat.withEvents(bat.events + EventDefinition(EventType.ADDED_TO_SCENE))
        val typesNow: List<BlockTypeDefinition> = listOf(parentChanged, replacing, game)
        assertEquals(Inheritance.of(replacing, typesNow), cache.contextOf(replacing, typesNow, sceneNames, audioFiles).inheritance)
    }

    @Test
    fun anotherTypeGetsAContextOfItsOwn() {
        cache.contextOf(bat, types, sceneNames, audioFiles)
        assertEquals("Game", cache.contextOf(game, types, sceneNames, audioFiles).scope.typeName)
        assertEquals(Inheritance(), cache.contextOf(game, types, sceneNames, audioFiles).inheritance)
    }

    @Test
    fun aCustomBlockCanJoinEveryCategoryOfTheProjectsOwnEvenOneOnlyAnUnrelatedTypeUses() {
        val wall = ActorTypeDefinition(name = "Wall", events = listOf(EventDefinition(EventType.CUSTOM_BLOCK, name = "crumble", category = "Combat")))
        assertEquals(listOf("Combat"), cache.contextOf(bat, types + wall, sceneNames, audioFiles).ownCategories)
    }
}
