/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands.cast

import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.CastMemberDefinition
import com.pandulapeter.kubrikoCreator.actors.ConditionDefinition
import com.pandulapeter.kubrikoCreator.actors.DefinitionKinds
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.NameProblem
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.WhichActors
import com.pandulapeter.kubrikoCreator.actors.nameUses
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.LookupProblem
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.actorTypes.CreateActorType
import com.pandulapeter.kubrikoCreator.commands.actorTypes.DeleteActorType
import com.pandulapeter.kubrikoCreator.commands.actorTypes.EditProperty
import com.pandulapeter.kubrikoCreator.commands.actorTypes.RemoveProperty
import com.pandulapeter.kubrikoCreator.commands.actorTypes.RenameActorType
import com.pandulapeter.kubrikoCreator.commands.actorTypes.RenameState
import com.pandulapeter.kubrikoCreator.commands.actorTypes.SetOnlyParent
import com.pandulapeter.kubrikoCreator.commands.assertRoundTrip
import com.pandulapeter.kubrikoCreator.commands.commandContext
import com.pandulapeter.kubrikoCreator.commands.scenes.ActorValueChanges
import com.pandulapeter.kubrikoCreator.commands.scenes.PlaceActor
import com.pandulapeter.kubrikoCreator.commands.scenes.SetActorValues
import com.pandulapeter.kubrikoCreator.context.RelationKind
import com.pandulapeter.kubrikoCreator.context.RelationPlace
import com.pandulapeter.kubrikoCreator.context.RelationSubject
import com.pandulapeter.kubrikoCreator.context.UsagePlace
import com.pandulapeter.kubrikoCreator.context.projectReferences
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import com.pandulapeter.kubrikoCreator.scenes.SceneActorEntry
import com.pandulapeter.kubrikoCreator.scenes.SceneDocument
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

@OptIn(EditorMutation::class)
class CastCommandsTest {
    private val villager = ActorTypeDefinition("Villager", properties = listOf(PropertyDefinition.Number("coins", 1f), PropertyDefinition.Text("trade", "none")), states = listOf("idle", "angry"))
    private val guard = ActorTypeDefinition("Guard", properties = listOf(PropertyDefinition.Number("coins", 5f)))
    private val parent = ActorTypeDefinition("Person", isOnlyParent = true)
    private val smith = CastMemberDefinition("Smith", "Villager", title = "The old smith", values = listOf(PropertyDefinition.Number("coins", 9f), PropertyDefinition.Text("trade", "iron")))
    private val player = ActorTypeDefinition(
        "Player",
        events = listOf(
            EventDefinition(
                EventType.EVERY_FRAME,
                blocks = listOf(
                    BlockDefinition.If(ConditionDefinition.InState("angry", isIn = true, "Smith")),
                    BlockDefinition.End,
                    BlockDefinition.If(ConditionDefinition.CastMember("Smith")),
                    BlockDefinition.End,
                    BlockDefinition.WithActors("Smith", WhichActors.EVERY),
                    BlockDefinition.End,
                ),
            ),
        ),
    )

    private fun TestScope.context(vararg members: CastMemberDefinition = arrayOf(smith)): CommandContext = commandContext(villager, guard, parent, player).also { context ->
        context.blockTypes!!.replaceDefinitions(DefinitionKinds.CAST, put = members.toList())
        context.scenes.write("main", SceneDocument.format(listOf(SceneActorEntry("Villager", SMITH_STATE, "smith"), SceneActorEntry("Villager", PLAIN_STATE, "other"))))
        context.scenes.takeChanges()
    }

    private fun CommandContext.cast() = blockTypes!!.cast.value

    private fun CommandContext.main() = checkNotNull(scenes.read("main")?.let(SceneDocument::parse))

    private fun CommandContext.playerBlocks() = blockTypes!!["Player"]!!.events.single().blocks

    @Test
    fun aMemberIsMadeOfATypeThatHasActorsUnderANameNothingHas() = runTest {
        val context = context()
        val created = context.assertRoundTrip(Invocation(CreateCastMember, CreateCastMember.Input("Baker", "Villager", title = " "))) { context.cast() }
        assertEquals(CastMemberDefinition("Baker", "Villager"), created.first { it.name == "Baker" })
        assertEquals(Rejection(NameProblem.CAST_MEMBER_TAKEN), CreateCastMember.validate(context, CreateCastMember.Input("VILLAGER", "Villager")))
        assertEquals(Rejection(LookupProblem.ACTOR_TYPE_MISSING, "Nobody"), CreateCastMember.validate(context, CreateCastMember.Input("Cook", "Nobody")))
        assertEquals(CommandProblem.ACTOR_TYPE_ONLY_PARENT, CreateCastMember.validate(context, CreateCastMember.Input("Cook", "Person"))?.reason)
        assertEquals(Rejection(NameProblem.TYPE_TAKEN), CreateActorType.validate(context, ActorTypeDefinition("Smith")))
    }

    @Test
    fun aMemberIsPlacedAsAnActorOfItsTypeOncePerScene() = runTest {
        val context = context(smith, CastMemberDefinition("Baker", "Villager"))
        val actors = context.assertRoundTrip(Invocation(PlaceActor, PlaceActor.Input("main", "Baker", 3f, 4f, "baker"))) { context.main() }
        val placed = actors.last()
        assertEquals("Villager" to "Baker", placed.typeId to SceneDocument.castMemberOf(placed.state))
        assertEquals(3f to 4f, SceneDocument.positionOf(placed.state))
        assertEquals(Rejection(CommandProblem.CAST_MEMBER_PLACED_ALREADY, "Smith"), PlaceActor.validate(context, PlaceActor.Input("main", "Smith", 0f, 0f)))
        assertNull(PlaceActor.validate(context, PlaceActor.Input("main", "Villager", 0f, 0f)))
    }

    @Test
    fun aMembersOwnValueIsChangedInTheCastOnly() = runTest {
        val context = context()
        val coins = ActorValueChanges.PropertyValue("coins", number = 3f)
        assertEquals(Rejection(CommandProblem.CAST_MEMBER_VALUE, "Smith", "coins"), SetActorValues.validate(context, SetActorValues.Input("main", "smith", properties = listOf(coins))))
        assertNull(SetActorValues.validate(context, SetActorValues.Input("main", "other", properties = listOf(coins))))
        assertNull(SetActorValues.validate(context, SetActorValues.Input("main", "smith", x = 5f)))
    }

    @Test
    fun aMemberTakesValuesOfItsTypesPropertiesAndGivesThemBack() = runTest {
        val context = context(smith.copy(values = emptyList()))
        val given = context.assertRoundTrip(Invocation(SetCastMemberValue, SetCastMemberValue.Input("Smith", "coins", PropertyDefinition.Number("coins", 9f)))) { context.cast().single().values }
        assertEquals(listOf<PropertyDefinition>(PropertyDefinition.Number("coins", 9f)), given)
        assertEquals(CommandProblem.PROPERTY_VALUE_INVALID, SetCastMemberValue.validate(context, SetCastMemberValue.Input("Smith", "coins", PropertyDefinition.Text("coins", "9")))?.reason)
        assertEquals(emptyList(), context.assertRoundTrip(Invocation(SetCastMemberValue, SetCastMemberValue.Input("Smith", "coins"))) { context.cast().single().values })
    }

    @Test
    fun aMemberOfAnotherTypeStandsWhereItStoodWithTheValuesThatFit() = runTest {
        val context = context()
        context.blockTypes!!.put(player.copy(events = emptyList()))
        val (cast, actors) = context.assertRoundTrip(Invocation(SetCastMemberDetails, SetCastMemberDetails.Input("Smith", actorType = "Guard"))) { context.cast() to context.main() }
        assertEquals("Guard" to listOf<PropertyDefinition>(PropertyDefinition.Number("coins", 9f)), cast.single().let { it.actorType to it.values })
        val placed = actors.first { it.id == "smith" }
        assertEquals("Guard" to "Smith", placed.typeId to SceneDocument.castMemberOf(placed.state))
        assertEquals(1f to 2f, SceneDocument.positionOf(placed.state))
        assertEquals("Villager", actors.first { it.id == "other" }.typeId)
    }

    @Test
    fun aMemberKeepsATypeWhoseStatesBlocksAskItAbout() = runTest {
        val refused = Rejection(CommandProblem.CAST_MEMBER_TYPE_NOT_FITTING, "Smith", "Guard", "Player")
        assertEquals(refused, SetCastMemberDetails.validate(context(), SetCastMemberDetails.Input("Smith", actorType = "Guard")))
        assertNull(SetCastMemberDetails.validate(context(), SetCastMemberDetails.Input("Smith", actorType = "Villager")))
    }

    @Test
    fun aTypeWithAMemberIsNotOnlyAParent() = runTest {
        val refused = Rejection(CommandProblem.ONLY_PARENT_HAS_ACTORS, "Guard", "Baker of the cast")
        assertEquals(refused, Invocation(SetOnlyParent, SetOnlyParent.Input("Guard", true)).apply(context(CastMemberDefinition("Baker", "Guard"))).failure)
    }

    @Test
    fun aKotlinBlockNamingAMemberIsAmongItsUsages() = runTest {
        val teller = ActorTypeDefinition("Teller", events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.Kotlin("println(\"Smith\")"), BlockDefinition.Kotlin("println(\"Smithy\")")))))
        val context = context().also { it.blockTypes!!.put(teller) }
        val usages = context.projectReferences(RelationSubject.CastMember("Smith")).usagesOf(RelationSubject.CastMember("Smith")).filter { it.kind == RelationKind.NAMES_IN_KOTLIN }
        assertEquals(listOf<UsagePlace>(UsagePlace.InModel(RelationPlace.Type("Teller", 0, 0))), usages.map { it.place })
    }

    @Test
    fun renamingAMemberReachesTheBlocksAndTheScenesAndKeepsItsTitle() = runTest {
        val context = context()
        val (cast, blocks, actors) = context.assertRoundTrip(Invocation(RenameCastMember, RenameCastMember.Input("Smith", "Ironsmith"))) { Triple(context.cast(), context.playerBlocks(), context.main()) }
        assertEquals("Ironsmith" to "The old smith", cast.single().let { it.name to it.title })
        assertEquals(ConditionDefinition.InState("angry", isIn = true, "Ironsmith"), (blocks[0] as BlockDefinition.If).condition)
        assertEquals(ConditionDefinition.CastMember("Ironsmith"), (blocks[2] as BlockDefinition.If).condition)
        assertEquals("Ironsmith", (blocks[4] as BlockDefinition.WithActors).actorType)
        assertEquals(listOf("Ironsmith", null), actors.map { SceneDocument.castMemberOf(it.state) })
    }

    @Test
    fun aRenamedMembersTitleFollowsWhereItIsJustItsName() = runTest {
        val context = context(smith.copy(title = "Smith"))
        assertEquals("Ironsmith", context.assertRoundTrip(Invocation(RenameCastMember, RenameCastMember.Input("Smith", "Ironsmith"))) { context.cast().single().title })
    }

    @Test
    fun aRenamedMembersOwnValuesNamingItFollow() = runTest {
        val context = context(smith.copy(values = listOf(PropertyDefinition.ActorType("idol", "Smith"))))
        context.blockTypes!!.put(villager.copy(properties = villager.properties + PropertyDefinition.ActorType("idol")))
        val values = context.assertRoundTrip(Invocation(RenameCastMember, RenameCastMember.Input("Smith", "Ironsmith"))) { context.cast().single().values }
        assertEquals(listOf<PropertyDefinition>(PropertyDefinition.ActorType("idol", "Ironsmith")), values)
    }

    @Test
    fun deletingAMemberTakesItsActorsOutOfTheScenes() = runTest {
        val context = context()
        val (cast, blocks, actors) = context.assertRoundTrip(Invocation(DeleteCastMember, DeleteCastMember.Input("Smith"))) { Triple(context.cast(), context.playerBlocks(), context.main()) }
        assertEquals(emptyList(), cast)
        assertEquals(emptyList(), blocks.flatMap { it.nameUses }.filter { it.name == "Smith" })
        assertEquals(listOf("other"), actors.map { it.id })
    }

    @Test
    fun deletingATypeLeavesItsMembersWithoutOne() = runTest {
        val context = context()
        val cast = context.assertRoundTrip(Invocation(DeleteActorType, DeleteActorType.Input("Villager"))) { context.cast() }
        assertEquals("Smith" to "", cast.single().let { it.name to it.actorType })
    }

    @Test
    fun aMemberFollowsItsTypeItsPropertiesAndItsStates() = runTest {
        val context = context()
        assertEquals("Citizen", context.assertRoundTrip(Invocation(RenameActorType, RenameActorType.Input("Villager", "Citizen"))) { context.cast().single().actorType })
        val renamed = Invocation(EditProperty, EditProperty.Input("Citizen", "coins", PropertyDefinition.Number("gold", 1f)))
        assertEquals(listOf("gold", "trade"), context.assertRoundTrip(renamed) { context.cast().single().values.map { it.name } })
        assertEquals(listOf("gold"), context.assertRoundTrip(Invocation(RemoveProperty, RemoveProperty.Input("Citizen", "trade"))) { context.cast().single().values.map { it.name } })
        context.assertRoundTrip(Invocation(RenameState, RenameState.Input("Citizen", "angry", "furious"))) { (context.playerBlocks()[0] as BlockDefinition.If).condition }
            .let { assertEquals(ConditionDefinition.InState("furious", isIn = true, "Smith"), it) }
    }

    private companion object {
        const val SMITH_STATE = """{"body":{"position":{"x":1.0,"y":2.0}},"castMember":"Smith"}"""
        const val PLAIN_STATE = """{"body":{"position":{"x":8.0,"y":9.0}}}"""
    }
}
