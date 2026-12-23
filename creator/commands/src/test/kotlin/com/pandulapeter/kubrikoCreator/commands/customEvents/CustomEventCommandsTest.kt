/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands.customEvents

import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.ActorValue
import com.pandulapeter.kubrikoCreator.actors.BlockArgument
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.ConditionDefinition
import com.pandulapeter.kubrikoCreator.actors.CustomEventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventReceivers
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.KotlinParent
import com.pandulapeter.kubrikoCreator.actors.KotlinWord
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.NameProblem
import com.pandulapeter.kubrikoCreator.actors.NumberValue
import com.pandulapeter.kubrikoCreator.actors.PlacementProblem
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.LookupProblem
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.actorTypes.AddBlock
import com.pandulapeter.kubrikoCreator.commands.actorTypes.AddEvent
import com.pandulapeter.kubrikoCreator.commands.actorTypes.AddProperty
import com.pandulapeter.kubrikoCreator.commands.actorTypes.CreateActorType
import com.pandulapeter.kubrikoCreator.commands.actorTypes.DeleteActorType
import com.pandulapeter.kubrikoCreator.commands.actorTypes.EditProperty
import com.pandulapeter.kubrikoCreator.commands.actorTypes.SetEventCustomEvent
import com.pandulapeter.kubrikoCreator.commands.assertRoundTrip
import com.pandulapeter.kubrikoCreator.commands.blockTypesController
import com.pandulapeter.kubrikoCreator.commands.commandContext
import com.pandulapeter.kubrikoCreator.commands.usagesOf
import com.pandulapeter.kubrikoCreator.context.RelationSubject
import com.pandulapeter.kubrikoCreator.context.UsagePlace
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import com.pandulapeter.kubrikoCreator.testing.FakeBlockTypeRepository
import com.pandulapeter.kubrikoCreator.testing.putCustomEvent
import com.pandulapeter.kubrikoCreator.testing.putProjectBlock
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

@OptIn(EditorMutation::class)
class CustomEventCommandsTest {
    private val damage = PropertyDefinition.Number("damage", 1f)
    private val hit = CustomEventDefinition("Hit", parameters = listOf(damage), hasSender = true)
    private val receivesHit = EventDefinition(EventType.CUSTOM_EVENT, customEvent = "Hit", blocks = listOf(BlockDefinition.ChangeNumber("health", NumberValue.Property("damage"))))
    private val sendsHit = EventDefinition(
        EventType.COLLISION,
        otherActorType = "Enemy",
        blocks = listOf(BlockDefinition.SendEvent("Hit", EventReceivers.OTHER, arguments = listOf(BlockArgument.Number("damage", NumberValue.Fixed(3f))))),
    )
    private val enemy = ActorTypeDefinition("Enemy", properties = listOf(PropertyDefinition.Number("health")), events = listOf(receivesHit))
    private val player = ActorTypeDefinition("Player", events = listOf(sendsHit))
    private val game = ManagerTypeDefinition("Game", properties = listOf(PropertyDefinition.Number("score")))

    private fun TestScope.context(vararg customEvents: CustomEventDefinition): CommandContext = commandContext(enemy, player, game).also { context ->
        customEvents.forEach { context.blockTypes!!.putCustomEvent(it) }
    }

    private fun CommandContext.customEvents() = blockTypes!!.customEvents.value

    private fun CommandContext.sendOf(typeName: String) = blockTypes!![typeName]!!.events.flatMap { it.blocks }.filterIsInstance<BlockDefinition.SendEvent>().single()

    @Test
    fun aTypeIsCreatedWithTheCustomEventsItReceivesAndSends() = runTest {
        val context = context(hit)
        assertNull(CreateActorType.validate(context, enemy.copy(name = "Guard")))
        assertNull(CreateActorType.validate(context, player.copy(name = "Rival")))
    }

    @Test
    fun aParameterStartsAsNothingOnceWhatItStartsAsIsDeleted() = runTest {
        val context = context(CustomEventDefinition("Spawn", parameters = listOf(PropertyDefinition.ActorType("spawned", "Enemy"))))
        val events = context.assertRoundTrip(Invocation(DeleteActorType, DeleteActorType.Input("Enemy"))) { context.customEvents() }
        assertEquals(listOf<PropertyDefinition>(PropertyDefinition.ActorType("spawned")), events.single().parameters)
    }

    @Test
    fun creatingOneTakesAFreeNameAndUndoes() = runTest {
        val context = context(hit)
        val created = context.assertRoundTrip(Invocation(CreateCustomEvent, CreateCustomEvent.Input("LevelUp", parameters = listOf(PropertyDefinition.Number("level"))))) { context.customEvents() }
        assertEquals(listOf("Hit", "LevelUp"), created.map { it.name }.sorted())
        assertEquals(Rejection(NameProblem.CUSTOM_EVENT_TAKEN), CreateCustomEvent.validate(context, CreateCustomEvent.Input("Enemy")))
        assertNotNull(CreateCustomEvent.validate(context, CreateCustomEvent.Input("hit")), "A name differing only in case is taken.")
        assertNotNull(CreateCustomEvent.validate(context, CreateCustomEvent.Input("Bad name")))
    }

    @Test
    fun renamingOneReachesItsSendsAndReceivers() = runTest {
        val context = context(hit)
        val renamed = context.assertRoundTrip(Invocation(RenameCustomEvent, RenameCustomEvent.Input("Hit", "Strike"))) {
            Triple(context.customEvents().map { it.name }, context.sendOf("Player").event, context.blockTypes!!["Enemy"]!!.events.single().customEvent)
        }
        assertEquals(Triple(listOf("Strike"), "Strike", "Strike"), renamed)
        assertEquals(Rejection(LookupProblem.CUSTOM_EVENT_UNKNOWN, "Nope"), RenameCustomEvent.validate(context, RenameCustomEvent.Input("Nope", "Other")))
    }

    @Test
    fun renamingOneOrItsParameterReachesTheSendsOfTheProjectsCustomBlocks() = runTest {
        val context = context(hit).also {
            it.blockTypes!!.putProjectBlock(EventDefinition(EventType.CUSTOM_BLOCK, name = "spin", blocks = listOf(BlockDefinition.SendEvent("Hit", arguments = listOf(BlockArgument.Number("damage", NumberValue.Fixed(2f)))))))
        }
        fun projectSend() = context.blockTypes!!.projectBlocks.value.single().blocks.single() as BlockDefinition.SendEvent
        assertEquals("Strike", context.assertRoundTrip(Invocation(RenameCustomEvent, RenameCustomEvent.Input("Hit", "Strike"))) { projectSend().event })
        assertEquals("power", context.assertRoundTrip(Invocation(EditCustomEventParameter, EditCustomEventParameter.Input("Strike", "damage", PropertyDefinition.Number("power", 1f)))) { projectSend().arguments.single().parameter })
    }

    @Test
    fun aParameterRenameReachesTheReceiversBlocksAndTheSendsArguments() = runTest {
        val context = context(hit)
        context.assertRoundTrip(Invocation(EditCustomEventParameter, EditCustomEventParameter.Input("Hit", "damage", PropertyDefinition.Number("power", 1f)))) {
            Triple(context.customEvents().single().parameters, context.sendOf("Player").arguments, context.blockTypes!!["Enemy"]!!.events.single().blocks)
        }
        EditCustomEventParameter.apply(context, EditCustomEventParameter.Input("Hit", "damage", PropertyDefinition.Number("power", 1f)))
        assertEquals("power", context.sendOf("Player").arguments.single().parameter)
        assertEquals(NumberValue.Property("power"), (context.blockTypes!!["Enemy"]!!.events.single().blocks.single() as BlockDefinition.ChangeNumber).by)
        assertEquals(Rejection(CommandProblem.PROPERTY_KIND_CHANGED), EditCustomEventParameter.validate(context, EditCustomEventParameter.Input("Hit", "power", PropertyDefinition.Text("power"))))
    }

    @Test
    fun aParameterCantHideAReceiversProperty() = runTest {
        val context = context(hit)
        assertEquals(
            Rejection(CommandProblem.PARAMETER_IS_PROPERTY, "Enemy", "health"),
            AddCustomEventParameter.validate(context, AddCustomEventParameter.Input("Hit", PropertyDefinition.Number("health"))),
        )
        assertEquals(
            Rejection(CommandProblem.PROPERTY_IS_CUSTOM_EVENT_PARAMETER, "Enemy", "damage"),
            AddProperty.validate(context, AddProperty.Input("Enemy", PropertyDefinition.Number("damage"))),
        )
        val added = context.assertRoundTrip(Invocation(AddCustomEventParameter, AddCustomEventParameter.Input("Hit", PropertyDefinition.Toggle("isCritical"), index = 0))) {
            context.customEvents().single().parameters.map { it.name }
        }
        assertEquals(listOf("isCritical", "damage"), added)
    }

    @Test
    fun removingAParameterTakesItsArgumentsAndIsRefusedWhileAnIfChecksIt() = runTest {
        val context = context(hit)
        val removed = context.assertRoundTrip(Invocation(RemoveCustomEventParameter, RemoveCustomEventParameter.Input("Hit", "damage"))) {
            context.customEvents().single().parameters to context.sendOf("Player").arguments
        }
        assertEquals(emptyList<Any>() to emptyList(), removed)
        val checking = commandContext(
            enemy.copy(events = listOf(receivesHit.copy(blocks = listOf(BlockDefinition.If(ConditionDefinition.Number("damage", value = NumberValue.Fixed(2f))), BlockDefinition.End)))),
            player,
        ).also { it.blockTypes!!.putCustomEvent(hit) }
        assertEquals(
            Rejection(CommandProblem.CUSTOM_EVENT_PARAMETER_STILL_CHECKED, "damage", "Enemy"),
            RemoveCustomEventParameter.validate(checking, RemoveCustomEventParameter.Input("Hit", "damage")),
        )
    }

    @Test
    fun anEmptyDescriptionClearsItAndNoneKeepsIt() = runTest {
        val context = context(hit.copy(description = "a blow"))
        val kept = context.assertRoundTrip(Invocation(SetCustomEventDetails, SetCustomEventDetails.Input("Hit", hasSender = false))) { context.customEvents().single() }
        assertEquals("a blow", kept.description)
        val cleared = context.assertRoundTrip(Invocation(SetCustomEventDetails, SetCustomEventDetails.Input("Hit", description = " "))) { context.customEvents().single().description }
        assertNull(cleared)
    }

    @Test
    fun anEventOfAHandWrittenParentIsReceivedByItsTypesButNeverSent() = runTest {
        val power = KotlinWord.Parameter(PropertyDefinition.Number("power"), "Int")
        val onHit = KotlinWord("game.Walker.onHit", receiver = null, path = "Words.kt", parameters = listOf(power), sentence = "When hit", owner = "game.Walker", parents = setOf("game.Walker"), isEvent = true)
        val repository = FakeBlockTypeRepository(listOf(ActorTypeDefinition("Dog", parent = "game.Walker"), ActorTypeDefinition("Rock"))).apply {
            words = listOf(onHit)
            kotlinParents = listOf(KotlinParent("game.Walker", "Words.kt"))
        }
        val context = commandContext(blockTypes = blockTypesController(repository = repository).apply { reload() })
        fun add(type: String) = AddEvent.Input(type, EventType.CUSTOM_EVENT, customEvent = "game.Walker.onHit")
        assertEquals(LookupProblem.CUSTOM_EVENT_UNKNOWN, AddEvent.validate(context, add("Rock"))?.reason)
        Invocation(AddEvent, add("Dog")).apply(context)
        assertNull(AddBlock.validate(context, AddBlock.Input("Dog", 0, BlockDefinition.ChangeNumber("power"))))
        assertEquals(LookupProblem.CUSTOM_EVENT_UNKNOWN, AddBlock.validate(context, AddBlock.Input("Dog", 0, BlockDefinition.SendEvent("game.Walker.onHit")))?.reason)
        assertEquals(Rejection(CommandProblem.PROPERTY_IS_CUSTOM_EVENT_PARAMETER, "Dog", "power"), AddProperty.validate(context, AddProperty.Input("Dog", PropertyDefinition.Number("power"))))
    }

    @Test
    fun kotlinOfAHandWrittenParentsEventFollowsARenamedPropertyOfTheActorItWasGiven() = runTest {
        val who = KotlinWord.Parameter(PropertyDefinition.Actor("who"), "Rock")
        val onMet = KotlinWord("game.Walker.onMet", receiver = null, path = "Words.kt", parameters = listOf(who), sentence = "When met", owner = "game.Walker", parents = setOf("game.Walker"), isEvent = true)
        val meets = EventDefinition(EventType.CUSTOM_EVENT, customEvent = "game.Walker.onMet", blocks = listOf(BlockDefinition.Kotlin("other.size = 2f")))
        val rock = ActorTypeDefinition("Rock", properties = listOf(PropertyDefinition.Number("size")))
        val repository = FakeBlockTypeRepository(listOf(ActorTypeDefinition("Dog", parent = "game.Walker", events = listOf(meets)), rock)).apply {
            words = listOf(onMet)
            kotlinParents = listOf(KotlinParent("game.Walker", "Words.kt"))
        }
        val context = commandContext(blockTypes = blockTypesController(repository = repository).apply { reload() })
        assertEquals(listOf("Dog#0.0"), context.usagesOf(RelationSubject.Property("Rock", "size")).map { (it.place as UsagePlace.InModel).place.toString() })
        context.assertRoundTrip(Invocation(EditProperty, EditProperty.Input("Rock", "size", PropertyDefinition.Number("weight")))) { context.blockTypes!!.actorType("Dog") }
        assertEquals(listOf<BlockDefinition>(BlockDefinition.Kotlin("other.weight = 2f")), context.blockTypes!!.actorType("Dog")!!.events.single().blocks)
    }

    @Test
    fun theSenderStaysWhileAHandWrittenFunctionGetsIt() = runTest {
        val greet = KotlinWord("game.greet", receiver = null, path = "Words.kt", parameters = listOf(KotlinWord.Parameter(PropertyDefinition.Actor("who"), "Positionable")), sentence = "Greet {who}")
        suspend fun problem(vararg arguments: BlockArgument): Rejection? {
            val greets = EventDefinition(EventType.CUSTOM_EVENT, customEvent = "Hit", blocks = listOf(BlockDefinition.CallBlock("game.greet", arguments = arguments.toList())))
            val repository = FakeBlockTypeRepository(listOf(enemy.copy(events = listOf(greets)))).apply { words = listOf(greet) }
            val context = commandContext(blockTypes = blockTypesController(repository = repository).apply { reload() }).also { it.blockTypes!!.putCustomEvent(hit) }
            return SetCustomEventDetails.validate(context, SetCustomEventDetails.Input("Hit", hasSender = false))
        }
        assertEquals(Rejection(CommandProblem.CUSTOM_EVENT_SENDER_USED, "Enemy", "Hit"), problem())
        assertNull(problem(BlockArgument.Actor("who", ActorValue.THIS)))
    }

    @Test
    fun theSenderStaysWhileAReceiverSendsBackAndGoesWhileAManagerSends() = runTest {
        val sendsBack = EventDefinition(EventType.CUSTOM_EVENT, customEvent = "Hit", blocks = listOf(BlockDefinition.SendEvent("Hit", EventReceivers.OTHER)))
        val context = commandContext(enemy.copy(events = listOf(sendsBack)), player).also { it.blockTypes!!.putCustomEvent(hit) }
        assertEquals(Rejection(CommandProblem.CUSTOM_EVENT_SENDER_USED, "Enemy", "Hit"), SetCustomEventDetails.validate(context, SetCustomEventDetails.Input("Hit", hasSender = false)))
        val namesOther = EventDefinition(EventType.CUSTOM_EVENT, customEvent = "Hit", blocks = listOf(BlockDefinition.Kotlin("other.body.position = body.position")))
        val kotlin = commandContext(enemy.copy(events = listOf(namesOther)), player).also { it.blockTypes!!.putCustomEvent(hit) }
        assertEquals(Rejection(CommandProblem.CUSTOM_EVENT_SENDER_USED, "Enemy", "Hit"), SetCustomEventDetails.validate(kotlin, SetCustomEventDetails.Input("Hit", hasSender = false)))
        val namesItsOwnOther = EventDefinition(EventType.CUSTOM_EVENT, customEvent = "Hit", blocks = listOf(BlockDefinition.Kotlin("body.position = target.other")))
        val unrelated = commandContext(enemy.copy(events = listOf(namesItsOwnOther)), player).also { it.blockTypes!!.putCustomEvent(hit) }
        assertNull(SetCustomEventDetails.validate(unrelated, SetCustomEventDetails.Input("Hit", hasSender = false)), "Another object's other isn't the sender.")
        val levelUp = CustomEventDefinition("LevelUp")
        val managerSends = commandContext(game.copy(events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.SendEvent("LevelUp")))))).also {
            it.blockTypes!!.putCustomEvent(levelUp)
        }
        assertEquals(Rejection(CommandProblem.CUSTOM_EVENT_SENT_BY_MANAGER, "Game", "LevelUp"), SetCustomEventDetails.validate(managerSends, SetCustomEventDetails.Input("LevelUp", hasSender = true)))
        val described = managerSends.assertRoundTrip(Invocation(SetCustomEventDetails, SetCustomEventDetails.Input("LevelUp", description = "The player got stronger."))) { managerSends.customEvents().single() }
        assertEquals("The player got stronger.", described.description)
    }

    @Test
    fun deletingOneTakesItsSendsAndReceiversAndUndoes() = runTest {
        val context = context(hit)
        val deleted = context.assertRoundTrip(Invocation(DeleteCustomEvent, DeleteCustomEvent.Input("Hit"))) {
            Triple(context.customEvents(), context.blockTypes!!["Enemy"]!!.events, context.blockTypes!!["Player"]!!.events.single().blocks)
        }
        assertEquals(Triple(emptyList<CustomEventDefinition>(), emptyList<EventDefinition>(), emptyList<BlockDefinition>()), deleted)
    }

    @Test
    fun aSendIsValidatedWhereItIsAdded() = runTest {
        val context = context(hit, CustomEventDefinition("LevelUp"))
        assertNull(AddBlock.validate(context, AddBlock.Input("Player", 0, BlockDefinition.SendEvent("Hit", EventReceivers.ACTORS_OF_TYPE, actorType = "Enemy"))))
        assertEquals(Rejection(PlacementProblem.SEND_TO_OTHER_NOT_ALLOWED), sendRejectionIn(context, "Enemy", BlockDefinition.SendEvent("LevelUp", EventReceivers.OTHER)))
        assertEquals(Rejection(PlacementProblem.SEND_WITH_SENDER_FROM_MANAGER, "Hit"), sendRejectionIn(context, "Game", BlockDefinition.SendEvent("Hit")))
        assertEquals(Rejection(PlacementProblem.SEND_TO_THIS_FROM_MANAGER), sendRejectionIn(context, "Game", BlockDefinition.SendEvent("LevelUp", EventReceivers.THIS)))
        assertEquals(Rejection(PlacementProblem.SEND_ACTOR_TYPE_NOT_ALLOWED), sendRejectionIn(context, "Game", BlockDefinition.SendEvent("LevelUp", actorType = "Enemy")))
        assertNotNull(sendRejectionIn(context, "Game", BlockDefinition.SendEvent("Nope")))
    }

    @Test
    fun aSendThatWouldRunItsOwnReceiversAgainIsRefused() = runTest {
        val ping = CustomEventDefinition("Ping")
        val pong = CustomEventDefinition("Pong")
        val receiver = ActorTypeDefinition(
            "Echo",
            events = listOf(
                EventDefinition(EventType.CUSTOM_EVENT, customEvent = "Ping", blocks = listOf(BlockDefinition.SendEvent("Pong"))),
                EventDefinition(EventType.CUSTOM_EVENT, customEvent = "Pong"),
                EventDefinition(EventType.ADDED_TO_SCENE),
            ),
        )
        val context = commandContext(receiver).also { context -> listOf(ping, pong).forEach { context.blockTypes!!.putCustomEvent(it) } }
        assertEquals(Rejection(CommandProblem.CUSTOM_EVENT_LOOP, "Ping"), AddBlock.validate(context, AddBlock.Input("Echo", 1, BlockDefinition.SendEvent("Ping"))))
        assertEquals(Rejection(CommandProblem.CUSTOM_EVENT_LOOP, "Ping"), AddBlock.validate(context, AddBlock.Input("Echo", 0, BlockDefinition.SendEvent("Ping"))))
        assertNull(AddBlock.validate(context, AddBlock.Input("Echo", 2, BlockDefinition.SendEvent("Ping"))), "An added Event's Send waits for the next frame.")
    }

    @Test
    fun aCustomBlockAnAddedEventRunsCantSendAtOnceWhileTheEventItselfSendsForTheNextFrame() = runTest {
        val ping = CustomEventDefinition("Ping")
        val spawner = ActorTypeDefinition(
            "Spawner",
            events = listOf(
                EventDefinition(EventType.CUSTOM_BLOCK, name = "announce", blocks = listOf(BlockDefinition.SendEvent("Ping"))),
                EventDefinition(EventType.CUSTOM_BLOCK, name = "greet"),
                EventDefinition(EventType.ADDED_TO_SCENE, blocks = listOf(BlockDefinition.CallBlock("greet"))),
                EventDefinition(EventType.EVERY_FRAME),
            ),
        )
        val context = commandContext(spawner).also { it.blockTypes!!.putCustomEvent(ping) }
        assertEquals(Rejection(CommandProblem.CUSTOM_EVENT_SENT_OFF_THE_FRAME, "Ping"), AddBlock.validate(context, AddBlock.Input("Spawner", 2, BlockDefinition.CallBlock("announce"))))
        assertEquals(Rejection(CommandProblem.CUSTOM_EVENT_SENT_OFF_THE_FRAME, "Ping"), AddBlock.validate(context, AddBlock.Input("Spawner", 1, BlockDefinition.SendEvent("Ping"))))
        assertEquals(Rejection(CommandProblem.CUSTOM_EVENT_SENT_OFF_THE_FRAME, "Ping"), AddBlock.validate(context, AddBlock.Input("Spawner", 1, BlockDefinition.CallBlock("announce"))))
        assertNull(AddBlock.validate(context, AddBlock.Input("Spawner", 2, BlockDefinition.SendEvent("Ping"))), "The added Event's own Send waits for the next frame.")
        assertNull(AddBlock.validate(context, AddBlock.Input("Spawner", 3, BlockDefinition.CallBlock("announce"))), "Every frame runs on the frame.")
    }

    @Test
    fun anEventChangesWhatItReceivesUnlessItsBlocksReadWhatTheNewOneLacks() = runTest {
        val context = context(hit, CustomEventDefinition("LevelUp"), CustomEventDefinition("Heal", parameters = listOf(damage)))
        val changed = context.assertRoundTrip(Invocation(SetEventCustomEvent, SetEventCustomEvent.Input("Enemy", 0, "Heal"))) { context.blockTypes!!["Enemy"]!!.events.single().customEvent }
        assertEquals("Heal", changed)
        assertNotNull(SetEventCustomEvent.validate(context, SetEventCustomEvent.Input("Enemy", 0, "LevelUp")), "Its Blocks read damage, which LevelUp hasn't.")
        assertEquals(Rejection(PlacementProblem.CUSTOM_EVENT_NOT_ALLOWED), SetEventCustomEvent.validate(context, SetEventCustomEvent.Input("Player", 0, "Hit")))
    }

    /**
     * Why a new every frame Event of [typeName] can't take [send].
     */
    private suspend fun sendRejectionIn(context: CommandContext, typeName: String, send: BlockDefinition.SendEvent): Rejection? {
        AddEvent.apply(context, AddEvent.Input(typeName, EventType.EVERY_FRAME))
        return AddBlock.validate(context, AddBlock.Input(typeName, context.blockTypes!![typeName]!!.events.lastIndex, send))
    }

    @Test
    fun aParameterStartingAsWhatIsGoneDoesntStopItOrTheOthersFromChanging() = runTest {
        val gone = PropertyDefinition.ActorType("target", "Ghost")
        val context = context(hit.copy(parameters = listOf(gone, damage)))
        val changes = listOf(
            Invocation(EditCustomEventParameter, EditCustomEventParameter.Input("Hit", "target", gone.withName("victim"))),
            Invocation(EditCustomEventParameter, EditCustomEventParameter.Input("Hit", "damage", PropertyDefinition.Number("damage", 9f))),
            Invocation(AddCustomEventParameter, AddCustomEventParameter.Input("Hit", PropertyDefinition.Text("label"))),
        )
        changes.forEach { context.assertRoundTrip<Any?>(it) { context.customEvents() } }
        val another = EditCustomEventParameter.Input("Hit", "victim", PropertyDefinition.ActorType("victim", "Phantom"))
        assertEquals(LookupProblem.ACTOR_TYPE_MISSING, EditCustomEventParameter.validate(context, another)?.reason)
    }
}
