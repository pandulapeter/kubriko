/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands.actorTypes

import com.pandulapeter.kubrikoCreator.actors.ActorAppearance
import com.pandulapeter.kubrikoCreator.actors.ActorShape
import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.ActorTypeValue
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockTypeKind
import com.pandulapeter.kubrikoCreator.actors.BlockTypeNaming
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.KotlinParent
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.NameProblem
import com.pandulapeter.kubrikoCreator.actors.ProjectCustomBlocks
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.LookupProblem
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.assertRoundTrip
import com.pandulapeter.kubrikoCreator.commands.blockTypesController
import com.pandulapeter.kubrikoCreator.commands.commandContext
import com.pandulapeter.kubrikoCreator.commands.scenes.PlaceActor
import com.pandulapeter.kubrikoCreator.commands.scenes.RestoreActors
import com.pandulapeter.kubrikoCreator.commands.usagesOf
import com.pandulapeter.kubrikoCreator.context.RelationKind
import com.pandulapeter.kubrikoCreator.context.RelationPlace
import com.pandulapeter.kubrikoCreator.context.RelationSubject
import com.pandulapeter.kubrikoCreator.context.Usage
import com.pandulapeter.kubrikoCreator.context.UsageEffect
import com.pandulapeter.kubrikoCreator.context.UsagePlace
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import com.pandulapeter.kubrikoCreator.scenes.SceneActorEntry
import com.pandulapeter.kubrikoCreator.scenes.SceneDocument
import com.pandulapeter.kubrikoCreator.testing.FakeBlockTypeRepository
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals

class ParentCommandsTest {
    private val enemy = ActorTypeDefinition(name = "Enemy", properties = listOf(PropertyDefinition.Number("hp")))
    private val bat = ActorTypeDefinition(name = "Bat", parent = "Enemy")
    private val slime = ActorTypeDefinition(name = "Slime", properties = listOf(PropertyDefinition.Text("hp")))

    @Test
    fun aParentIsSetAndUnsetButNeverMakesACycle() = runTest {
        val context = commandContext(enemy, bat, slime)
        assertEquals(Rejection(CommandProblem.PARENT_CYCLE, "Bat", "Enemy"), SetParent.validate(context, SetParent.Input("Enemy", "Bat")))
        assertEquals(Rejection(CommandProblem.PARENT_CYCLE, "Enemy", "Enemy"), SetParent.validate(context, SetParent.Input("Enemy", "Enemy")))
        assertEquals(Rejection(LookupProblem.ACTOR_TYPE_MISSING, "Ghost"), SetParent.validate(context, SetParent.Input("Bat", "Ghost")))
        assertEquals(Rejection(CommandProblem.PARENT_PROPERTY_KIND, "hp", "Enemy"), SetParent.validate(context, SetParent.Input("Slime", "Enemy")))
        assertEquals(null, context.assertRoundTrip(Invocation(SetParent, SetParent.Input("Bat", null))) { context.blockTypes!!.actorType("Bat")!!.parent })
    }

    @Test
    fun anAddedEventRunsTheParentsItReplacesOnce() = runTest {
        val stop = BlockDefinition.Stop()
        val parent = enemy.copy(
            states = listOf("calm", "angry"),
            events = listOf(
                EventDefinition(EventType.EVERY_FRAME, blocks = listOf(stop)),
                EventDefinition(EventType.STATE_STARTED, state = "calm"),
                EventDefinition(EventType.STATE_ROUTINE, state = "calm"),
            ),
        )
        suspend fun added(input: AddEvent.Input, child: ActorTypeDefinition = bat): EventDefinition {
            val context = commandContext(parent, child)
            return context.assertRoundTrip(Invocation(AddEvent, input)) { context.blockTypes!!.actorType("Bat")!!.events.lastOrNull() }!!
        }
        val everyFrame = AddEvent.Input("Bat", EventType.EVERY_FRAME, blocks = listOf(stop), runsParentEvent = true)
        assertEquals(listOf(BlockDefinition.RunParentEvent, stop), added(everyFrame).blocks)
        assertEquals(listOf<BlockDefinition>(BlockDefinition.RunParentEvent), added(everyFrame.copy(blocks = listOf(BlockDefinition.RunParentEvent))).blocks)
        assertEquals(listOf<BlockDefinition>(stop), added(everyFrame.copy(runsParentEvent = false)).blocks)
        assertEquals(listOf<BlockDefinition>(stop), added(everyFrame, bat.copy(events = listOf(EventDefinition(EventType.EVERY_FRAME)))).blocks, "The parent's is replaced already.")
        assertEquals(listOf<BlockDefinition>(stop), added(everyFrame.copy(state = "angry")).blocks, "The parent's still runs beside one limited to a state.")
        assertEquals(listOf<BlockDefinition>(BlockDefinition.RunParentEvent), added(AddEvent.Input("Bat", EventType.STATE_STARTED, runsParentEvent = true)).blocks)
        assertEquals(EventDefinition(EventType.STATE_ROUTINE, state = "angry"), added(AddEvent.Input("Bat", EventType.STATE_ROUTINE, runsParentEvent = true)), "Not the state the parent has a routine of.")
        assertEquals(emptyList(), added(AddEvent.Input("Bat", EventType.STATE_ROUTINE, state = "calm", runsParentEvent = true)).blocks, "A routine can't run its parent's.")
    }

    @Test
    fun aHandWrittenParentBringsThePropertiesItNeedsAndKeepsItsNames() = runTest {
        val walker = KotlinParent("game.Walker", "Walker.kt", properties = listOf(PropertyDefinition.Number("hp"), PropertyDefinition.Number("pace")), memberNames = setOf("stride"))
        val snail = ActorTypeDefinition(name = "Snail", properties = listOf(PropertyDefinition.Number("stride")))
        val repository = FakeBlockTypeRepository(listOf(enemy, bat, slime, snail)).apply { kotlinParents = listOf(walker) }
        val context = commandContext(blockTypes = blockTypesController(repository = repository).apply { reload() })
        fun problem(type: String, parent: String = "game.Walker") = SetParent.validate(context, SetParent.Input(type, parent))
        assertEquals(Rejection(CommandProblem.KOTLIN_PARENT_MISSING, "game.Runner"), problem("Enemy", "game.Runner"))
        assertEquals(Rejection(CommandProblem.KOTLIN_PARENT_CLASH, "game.Walker", "hp"), problem("Slime"))
        val properties = context.assertRoundTrip(Invocation(SetParent, SetParent.Input("Enemy", "game.Walker"))) { context.blockTypes!!.actorType("Enemy")!!.let { it.parent to it.properties.map { it.name } } }
        assertEquals("game.Walker" to listOf("hp", "pace"), properties)
        val clash = Rejection(CommandProblem.KOTLIN_PARENT_CLASH, "game.Walker", "stride")
        assertEquals(clash, AddProperty.validate(context, AddProperty.Input("Bat", PropertyDefinition.Number("stride"))))
        val needed = Rejection(CommandProblem.KOTLIN_PARENT_NEEDS, "game.Walker", "pace")
        assertEquals(needed, EditProperty.validate(context, EditProperty.Input("Enemy", "pace", PropertyDefinition.Number("speed"))))
        assertEquals(needed, RemoveProperty.validate(context, RemoveProperty.Input("Enemy", "pace")))
        assertEquals(listOf(true, true), listOf("Bat", ProjectCustomBlocks.TYPE_NAME).map { "stride" in context.familyCustomBlockNames(it) })
        assertEquals(clash, problem("Snail", "Enemy"), "The class is the whole family's.")
    }

    @Test
    fun aManagerTypeOnlyInheritsFromAHandWrittenManager() = runTest {
        val record = KotlinParent("game.Record", "Record.kt", kind = BlockTypeKind.MANAGER, properties = listOf(PropertyDefinition.Number("pages")), memberNames = setOf("state"))
        val score = ManagerTypeDefinition("Score", properties = listOf(PropertyDefinition.Number("points")))
        val repository = FakeBlockTypeRepository(listOf(enemy, score)).apply { kotlinParents = listOf(record, KotlinParent("game.Walker", "Walker.kt")) }
        val context = commandContext(blockTypes = blockTypesController(repository = repository).apply { reload() })
        fun problem(type: String, parent: String) = SetParent.validate(context, SetParent.Input(type, parent))
        assertEquals(Rejection(CommandProblem.KOTLIN_MANAGER_PARENT_MISSING, "game.Walker"), problem("Score", "game.Walker"))
        assertEquals(Rejection(CommandProblem.KOTLIN_MANAGER_PARENT_MISSING, "Enemy"), problem("Score", "Enemy"))
        assertEquals(Rejection(CommandProblem.KOTLIN_PARENT_MISSING, "game.Record"), problem("Enemy", "game.Record"))
        val changed = context.assertRoundTrip(Invocation(SetParent, SetParent.Input("Score", "game.Record"))) { context.blockTypes!!.managerType("Score")!! }
        assertEquals(score.copy(parent = "game.Record", properties = score.properties + record.properties), changed)
        val needed = Rejection(CommandProblem.KOTLIN_PARENT_NEEDS, "game.Record", "pages")
        assertEquals(needed, RemoveProperty.validate(context, RemoveProperty.Input("Score", "pages")))
        assertEquals(needed, EditProperty.validate(context, EditProperty.Input("Score", "pages", PropertyDefinition.Number("leaves"))))
        val clash = Rejection(CommandProblem.KOTLIN_PARENT_CLASH, "game.Record", "write")
        repository.kotlinParents = listOf(record.copy(memberNames = setOf("write")))
        context.blockTypes!!.reload()
        assertEquals(clash, AddProperty.validate(context, AddProperty.Input("Score", PropertyDefinition.Number("write"))))
        assertEquals(clash, EditProperty.validate(context, EditProperty.Input("Score", "points", PropertyDefinition.Number("write"))))
        assertEquals(true, "write" in context.familyCustomBlockNames("Score"))
    }

    @Test
    fun anotherHandWrittenParentTakesOverWhateverTheOneBeforeDeclares() = runTest {
        val parents = listOf(
            KotlinParent("game.Swimmer", "Swimmer.kt", memberNames = setOf("pace")),
            KotlinParent("game.Walker", "Walker.kt", properties = listOf(PropertyDefinition.Number("pace"), PropertyDefinition.Number("stride"))),
        )
        val dog = ActorTypeDefinition("Dog", parent = "game.Swimmer")
        val cat = ActorTypeDefinition("Cat", parent = "game.Walker", properties = listOf(PropertyDefinition.Number("speed"), PropertyDefinition.Number("pace")))
        val repository = FakeBlockTypeRepository(listOf(dog, cat)).apply { kotlinParents = parents }
        val context = commandContext(blockTypes = blockTypesController(repository = repository).apply { reload() })
        val changed = context.assertRoundTrip(Invocation(SetParent, SetParent.Input("Dog", "game.Walker"))) { context.blockTypes!!.actorType("Dog")!! }
        assertEquals(dog.copy(parent = "game.Walker", properties = parents.last().properties), changed)
        assertEquals(null, RemoveProperty.validate(context, RemoveProperty.Input("Cat", "speed")), "The class needs another one.")
    }

    @Test
    fun renamingAParentTakesItsChildrenAlong() = runTest {
        val context = commandContext(enemy, bat)
        context.assertRoundTrip(Invocation(RenameActorType, RenameActorType.Input("Enemy", "Monster"))) { context.blockTypes!!.actorType("Bat")!!.parent }
        assertEquals("Monster", context.blockTypes!!.actorType("Bat")!!.parent)
    }

    @Test
    fun aChildOnlyGivesAnInheritedPropertyAnotherInitialValue() = runTest {
        val context = commandContext(enemy, bat)
        assertEquals(null, AddProperty.validate(context, AddProperty.Input("Bat", PropertyDefinition.Number("hp", initialValue = 5f))))
        assertEquals(Rejection(CommandProblem.PARENT_PROPERTY_KIND, "hp", "Enemy"), AddProperty.validate(context, AddProperty.Input("Bat", PropertyDefinition.Text("hp"))))
    }

    @Test
    fun aParentClashingWithADescendantIsRefused() = runTest {
        val other = ActorTypeDefinition(name = "Other", properties = listOf(PropertyDefinition.Number("health")))
        val child2 = ActorTypeDefinition(name = "Child2")
        val grandChild = ActorTypeDefinition(name = "GrandChild", parent = "Child2", properties = listOf(PropertyDefinition.Text("health")))
        val context = commandContext(other, child2, grandChild)
        assertEquals(Rejection(CommandProblem.PARENT_PROPERTY_KIND, "health", "Other"), SetParent.validate(context, SetParent.Input("Child2", "Other")))
    }

    @Test
    fun namesEndingLikeABaseClassAreReserved() {
        assertEquals(NameProblem.TYPE_BASE_SUFFIX, BlockTypeNaming.validate("EnemyBase", emptyList()))
        assertEquals(null, BlockTypeNaming.validate("Baseball", emptyList()))
    }

    @OptIn(EditorMutation::class)
    @Test
    fun aTypeThatIsOnlyAParentHasNoActorsOfItsOwn() = runTest {
        val spawner = ActorTypeDefinition("Spawner", events = listOf(EventDefinition(EventType.ADDED_TO_SCENE, blocks = listOf(BlockDefinition.AddActor(ActorTypeValue.Fixed("Bat"))))))
        val context = commandContext(enemy, bat, spawner)
        context.scenes.write("level", SceneDocument.format(listOf(SceneActorEntry("Enemy", "{}", "e"))))
        assertEquals(Rejection(CommandProblem.ONLY_PARENT_HAS_ACTORS, "Bat", "Spawner"), Invocation(SetOnlyParent, SetOnlyParent.Input("Bat", true)).apply(context).failure)
        val change = Invocation(SetOnlyParent, SetOnlyParent.Input("Enemy", true))
        assertEquals(Rejection(CommandProblem.ONLY_PARENT_HAS_ACTORS, "Enemy", "Scene level"), change.apply(context).failure)
        context.scenes.write("level", SceneDocument.format(emptyList()))
        assertEquals(true, context.assertRoundTrip(change) { context.blockTypes!!.actorType("Enemy")!!.isOnlyParent })
        val refused = Rejection(CommandProblem.ACTOR_TYPE_ONLY_PARENT, "Enemy")
        assertEquals(refused, PlaceActor.validate(context, PlaceActor.Input("level", "Enemy", 0f, 0f)))
        assertEquals(refused, RestoreActors.validate(context, RestoreActors.Input("level", listOf(RestoreActors.Restored(0, "Enemy", "{}")))))
        assertEquals(refused, AddBlock.validate(context, AddBlock.Input("Spawner", 0, BlockDefinition.AddActor(ActorTypeValue.Fixed("Enemy")))))
        assertEquals(null, PlaceActor.validate(context, PlaceActor.Input("level", "Bat", 0f, 0f)))
    }

    @Test
    fun aChildLooksLikeItsParentUntilItSetsItsOwn() = runTest {
        val ghost = ActorTypeDefinition("Ghost", sprite = "drawable/ghost.png", color = 0xFF112233, width = 20f, height = 30f)
        val context = commandContext(ghost, ActorTypeDefinition("Boo", parent = "Ghost"))
        fun look() = context.appearanceOf("Boo")
        val inherited = look()
        assertEquals(ActorAppearance(sprite = "drawable/ghost.png", color = 0xFF112233, width = 20f, height = 30f), inherited)
        assertEquals(inherited.copy(width = 50f), context.assertRoundTrip(Invocation(SetAppearance, SetAppearance.Input("Boo", width = 50f))) { look() })
        assertEquals(inherited.copy(width = 50f, tintsSprite = true), context.assertRoundTrip(Invocation(SetAppearance, SetAppearance.Input("Boo", tintsSprite = true))) { look() })
        assertEquals(inherited.copy(sprite = null, width = 50f, tintsSprite = true), context.assertRoundTrip(Invocation(SetAppearance, SetAppearance.Input("Boo", sprite = ""))) { look() })
        Invocation(SetAppearance, SetAppearance.Input("Boo", sprite = "", color = 0xFF445566, shape = ActorShape.RECTANGLE, width = 50f)).apply(context)
        val back = Invocation(SetAppearance, SetAppearance.Input("Boo", inherited = listOf(AppearancePart.SPRITE, AppearancePart.COLOR)))
        assertEquals(inherited.copy(shape = ActorShape.RECTANGLE, width = 50f), context.assertRoundTrip(back) { look() })
    }

    @Test
    fun deletingAParentCopiesWhatItsChildrenInheritIntoThem() = runTest {
        val context = commandContext(enemy.copy(width = 12f), bat)
        val expected = Usage(UsagePlace.InModel(RelationPlace.Type("Bat")), RelationKind.INHERITS_FROM, RelationSubject.Type("Enemy"), UsageEffect.INHERITED_COPIED)
        assertEquals(listOf(expected), context.usagesOf(RelationSubject.Type("Enemy")))
        val delete = Invocation(DeleteActorType, DeleteActorType.Input("Enemy"))
        val after = context.assertRoundTrip(delete) { context.blockTypes!!.types.value }
        assertEquals(listOf<BlockTypeDefinition>(ActorTypeDefinition("Bat", width = 12f, properties = enemy.properties)), after)
        assertEquals(listOf(expected.toString()), commandContext(enemy, bat).let { delete.apply(it) }.details!!.getValue("usages").jsonArray.map { it.jsonPrimitive.content })
    }

    @Test
    fun aParentWhoseEventCantBeCopiedIsNotDeleted() = runTest {
        fun with(type: ActorTypeDefinition, vararg blocks: BlockDefinition) = type.copy(events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = blocks.toList())))
        val context = commandContext(with(enemy, BlockDefinition.Stop()), with(bat, BlockDefinition.WithActors("Slime"), BlockDefinition.RunParentEvent), slime)
        assertEquals(Rejection(CommandProblem.PARENT_EVENT_NOT_COPIED, "Enemy", "Bat"), DeleteActorType.validate(context, DeleteActorType.Input("Enemy")))
        assertEquals(UsageEffect.PREVENTS_DELETING, context.usagesOf(RelationSubject.Type("Enemy")).single().effect)
    }

    @Test
    fun deletingAParentSaysWhatHappensToTheBlocksThatStayAndThoseCopied() = runTest {
        val adds = EventDefinition(EventType.ADDED_TO_SCENE, blocks = listOf(BlockDefinition.AddActor(ActorTypeValue.Fixed("Enemy"))))
        val reads = EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.ChangeNumber(enemy.properties.first().name)))
        val context = commandContext(enemy.copy(events = listOf(adds)), bat.copy(events = listOf(reads)))
        assertEquals(
            listOf("Bat inherits from Enemy: what it inherits is copied into it.", "Enemy#0.0 adds Enemy: the Block is removed."),
            context.usagesOf(RelationSubject.Type("Enemy")).map { it.toString() },
        )
        Invocation(DeleteActorType, DeleteActorType.Input("Enemy")).apply(context)
        assertEquals(listOf(adds.copy(blocks = emptyList()), reads), context.blockTypes!!.actorType("Bat")!!.events)
    }
}
