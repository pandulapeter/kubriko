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

import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.ActorValue
import com.pandulapeter.kubrikoCreator.actors.BlockArgument
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.ConditionDefinition
import com.pandulapeter.kubrikoCreator.actors.CustomBlockResult
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.KotlinWord
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.NameProblem
import com.pandulapeter.kubrikoCreator.actors.NumberValue
import com.pandulapeter.kubrikoCreator.actors.PlacementProblem
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.TextValue
import com.pandulapeter.kubrikoCreator.actors.TimeBlock
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.LookupProblem
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.assertRoundTrip
import com.pandulapeter.kubrikoCreator.commands.commandContext
import com.pandulapeter.kubrikoCreator.commands.managerTypes.CreateManagerType
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class CustomBlockCommandsTest {
    private val strength = PropertyDefinition.Number("strength", 3f)
    private val explode = EventDefinition(
        EventType.CUSTOM_BLOCK,
        name = "explode",
        parameters = listOf(strength),
        blocks = listOf(BlockDefinition.ChangeNumber("health", NumberValue.Property("strength")), BlockDefinition.Log("Boom {strength}")),
    )
    private val enemy = ActorTypeDefinition(
        name = "Enemy",
        properties = listOf(PropertyDefinition.Number("health")),
        events = listOf(
            explode,
            EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.CallBlock("explode", arguments = listOf(BlockArgument.Number("strength", NumberValue.Fixed(5f)))))),
        ),
    )
    private val bat = ActorTypeDefinition(
        name = "Bat",
        parent = "Enemy",
        events = listOf(
            explode.copy(blocks = listOf(BlockDefinition.RunParentEvent)),
            EventDefinition(EventType.ADDED_TO_SCENE, blocks = listOf(BlockDefinition.CallBlock("explode"), BlockDefinition.Kotlin("explode(1f)"))),
        ),
    )
    private val wall = ActorTypeDefinition(
        name = "Wall",
        events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.CallBlock("reset", manager = "Game")))),
    )
    private val game = ManagerTypeDefinition(
        name = "Game",
        events = listOf(EventDefinition(EventType.CUSTOM_BLOCK, name = "reset")),
    )

    @Test
    fun aNewCustomBlockGetsAFreeNameAndItsUndoRemovesIt() = runTest {
        val context = commandContext(enemy, game)
        context.assertRoundTrip(Invocation(AddEvent, AddEvent.Input("Game", EventType.CUSTOM_BLOCK))) { context.blockTypes!!["Game"]!!.events }
        AddEvent.apply(context, AddEvent.Input("Game", EventType.CUSTOM_BLOCK, parameters = listOf(PropertyDefinition.Text("label"))))
        assertEquals(listOf("reset", "doSomething", "doSomething2"), context.blockTypes!!["Game"]!!.events.map { it.name })
        assertEquals(listOf(PropertyDefinition.Text("label")), context.blockTypes["Game"]!!.events.last().parameters)
    }

    @Test
    fun aCustomBlocksNameAndParametersAreChecked() = runTest {
        val context = commandContext(enemy, bat.copy(events = bat.events.drop(1)), game)
        fun added(type: String, event: EventDefinition) = AddEvent.validate(
            context,
            AddEvent.Input(type, event.type, name = event.name, parameters = event.parameters, blocks = event.blocks),
        )
        assertEquals(Rejection(NameProblem.CUSTOM_BLOCK_TAKEN), added("Enemy", explode))
        assertEquals(Rejection(NameProblem.CUSTOM_BLOCK_RESERVED), added("Enemy", explode.copy(name = "update")))
        assertEquals(Rejection(CommandProblem.PARAMETER_IS_PROPERTY, "Enemy", "health"), added("Enemy", explode.copy(name = "hit", parameters = listOf(PropertyDefinition.Number("health")))))
        assertEquals(Rejection(CommandProblem.PARAMETER_TAKEN), added("Game", explode.copy(name = "hit", parameters = listOf(strength, PropertyDefinition.Text("Strength")), blocks = emptyList())))
        assertEquals(Rejection(CommandProblem.CUSTOM_BLOCK_SIGNATURE_IN_FAMILY, "Enemy", "explode"), added("Bat", explode.copy(parameters = emptyList(), blocks = emptyList())))
        assertNull(added("Bat", explode.copy(blocks = listOf(BlockDefinition.RunParentEvent))))
        assertEquals(Rejection(PlacementProblem.CUSTOM_BLOCK_FIELDS_NOT_ALLOWED), added("Game", EventDefinition(EventType.EVERY_FRAME, name = "explode")))
        assertEquals(
            Rejection(PlacementProblem.CUSTOM_BLOCK_FIELDS_NOT_ALLOWED),
            AddEvent.validate(context, AddEvent.Input("Game", EventType.EVERY_FRAME, result = CustomBlockResult.NUMBER)),
        )
        assertNull(added("Game", explode.copy(name = "hit", blocks = listOf(BlockDefinition.Log("{strength}")))))
    }

    @Test
    fun aCustomBlocksBlocksReadItsParametersButNoOtherEventsDo() = runTest {
        val context = commandContext(enemy)
        val setStrength = BlockDefinition.SetNumber("strength", NumberValue.Fixed(1f))
        assertNull(AddBlock.validate(context, AddBlock.Input("Enemy", 0, setStrength)))
        assertEquals(Rejection(PlacementProblem.NUMBER_PROPERTY_MISSING, "strength", "Enemy"), AddBlock.validate(context, AddBlock.Input("Enemy", 1, setStrength)))
    }

    @Test
    fun aCallIsCheckedAgainstWhatItCalls() = runTest {
        val context = commandContext(enemy, game, wall)
        fun call(block: BlockDefinition.CallBlock, eventIndex: Int = 1) = AddBlock.validate(context, AddBlock.Input("Enemy", eventIndex, block))
        assertNull(call(BlockDefinition.CallBlock()))
        assertNull(call(BlockDefinition.CallBlock("reset", manager = "Game")))
        assertEquals(Rejection(LookupProblem.CUSTOM_BLOCK_UNKNOWN_SIMILAR, "Enemy", "explod", "explode"), call(BlockDefinition.CallBlock("explod")))
        assertEquals(Rejection(LookupProblem.CUSTOM_BLOCK_UNKNOWN, "Game", "explode"), call(BlockDefinition.CallBlock("explode", manager = "Game")))
        assertEquals(Rejection(LookupProblem.MANAGER_TYPE_IS_ACTOR_TYPE, "Wall"), call(BlockDefinition.CallBlock("reset", manager = "Wall")))
        assertEquals(
            Rejection(LookupProblem.PARAMETER_UNKNOWN_SIMILAR, "explode", "strenght", "strength"),
            call(BlockDefinition.CallBlock("explode", arguments = listOf(BlockArgument.Number("strenght")))),
        )
        assertEquals(
            Rejection(CommandProblem.ARGUMENT_OF_OTHER_KIND, "strength", "explode", "number"),
            call(BlockDefinition.CallBlock("explode", arguments = listOf(BlockArgument.Text("strength", TextValue.Fixed("big"))))),
        )
        assertEquals(
            Rejection(CommandProblem.ARGUMENT_REPEATED, "strength"),
            call(BlockDefinition.CallBlock("explode", arguments = listOf(BlockArgument.Number("strength"), BlockArgument.Number("strength")))),
        )
        assertEquals(Rejection(CommandProblem.CUSTOM_BLOCK_RECURSION, "explode"), call(BlockDefinition.CallBlock("explode"), eventIndex = 0))
    }

    @Test
    fun aCallOfAHandWrittenFunctionIsCheckedAgainstTheTypesItFits() {
        val act = KotlinWord("game.act", receiver = null, path = "Words.kt", parameters = emptyList(), sentence = "Act")
        fun problem(type: ActorTypeDefinition, word: KotlinWord) =
            validateCall(BlockDefinition.CallBlock("game.act"), BlockScope.of(type, listOf(enemy, bat, wall), emptyList(), words = listOf(word)))
        assertNull(problem(wall, act))
        assertNull(problem(wall, act.copy(receiver = "Wall")))
        assertNull(problem(bat, act.copy(receiver = "EnemyBase")))
        assertEquals(LookupProblem.CUSTOM_BLOCK_UNKNOWN, problem(wall, act.copy(receiver = "Manager"))?.reason)
        assertEquals(LookupProblem.CUSTOM_BLOCK_UNKNOWN, problem(enemy, act.copy(receiver = "Enemy"))?.reason)
    }

    @Test
    fun anEnumParameterTakesOnlyItsEntries() {
        val gait = KotlinWord.Parameter(PropertyDefinition.Text("gait", "WALK"), "game.Gait", choices = listOf("WALK", "RUN"))
        val scope = BlockScope.of(wall, listOf(wall), emptyList(), words = listOf(KotlinWord("game.go", receiver = null, path = "Words.kt", parameters = listOf(gait), sentence = "Go")))
        fun problem(value: TextValue) = validateCall(BlockDefinition.CallBlock("game.go", arguments = listOf(BlockArgument.Text("gait", value))), scope)
        assertNull(problem(TextValue.Fixed("RUN")))
        assertEquals(Rejection(CommandProblem.CHOICE_UNKNOWN, "gait", "game.go", "WALK, RUN"), problem(TextValue.Fixed("FLY")))
        assertEquals(Rejection(CommandProblem.CHOICE_UNKNOWN, "gait", "game.go", "WALK, RUN"), problem(TextValue.Property("title")))
    }

    @Test
    fun aFunctionTakesOnlyAnActorThatIsThere() {
        val who = KotlinWord.Parameter(PropertyDefinition.Actor("who"), "Positionable")
        val scope = BlockScope.of(wall, listOf(wall), emptyList(), words = listOf(KotlinWord("game.greet", receiver = null, path = "Words.kt", parameters = listOf(who), sentence = "Greet {who}")))
        fun call(value: ActorValue) = BlockDefinition.CallBlock("game.greet", arguments = listOf(BlockArgument.Actor("who", value)))
        assertNull(validateCall(BlockDefinition.CallBlock("game.greet"), scope))
        assertNull(validateCall(call(ActorValue.THIS), scope))
        assertEquals(Rejection(CommandProblem.ACTOR_NOT_HERE, "who", "game.greet", "Positionable"), validateCall(call(ActorValue.OTHER), scope))
        assertEquals(
            Rejection(CommandProblem.ARGUMENT_OF_OTHER_KIND, "who", "game.greet", "actor"),
            validateCall(BlockDefinition.CallBlock("game.greet", arguments = listOf(BlockArgument.Number("who"))), scope),
        )
    }

    @Test
    fun aHandWrittenPropertyIsReadButNeverCalled() {
        val height = KotlinWord("game.height", receiver = null, path = "Words.kt", parameters = emptyList(), sentence = "the height", result = CustomBlockResult.NUMBER, isProperty = true)
        val scope = BlockScope.of(wall, listOf(wall), emptyList(), words = listOf(height))
        assertNull(validateCall(NumberValue.Result("game.height"), scope))
        assertEquals(Rejection(CommandProblem.PROPERTY_CALLED, "game.height"), validateCall(BlockDefinition.CallBlock("game.height"), scope))
    }

    @Test
    fun aCallReachingItsOwnCustomBlockThroughOthersIsRefused() = runTest {
        val ping = EventDefinition(EventType.CUSTOM_BLOCK, name = "ping", blocks = listOf(BlockDefinition.CallBlock("pong")))
        val pong = EventDefinition(EventType.CUSTOM_BLOCK, name = "pong", blocks = listOf(BlockDefinition.CallBlock("tick", manager = "Game")))
        val tick = EventDefinition(EventType.CUSTOM_BLOCK, name = "tick")
        val context = commandContext(ActorTypeDefinition("Ball", events = listOf(ping, pong)), ManagerTypeDefinition("Game", events = listOf(tick)))
        assertEquals(Rejection(CommandProblem.CUSTOM_BLOCK_RECURSION, "ping"), AddBlock.validate(context, AddBlock.Input("Ball", 1, BlockDefinition.CallBlock("ping"))))
        assertNull(AddBlock.validate(context, AddBlock.Input("Ball", 0, BlockDefinition.CallBlock("tick", manager = "Game"))))
    }

    @Test
    fun renamingACustomBlockRenamesItsFamilysDeclarationsCallsAndKotlin() = runTest {
        val context = commandContext(enemy, bat, wall, game)
        context.assertRoundTrip(Invocation(RenameCustomBlock, RenameCustomBlock.Input("Bat", "explode", "blast"))) { context.blockTypes!!.types.value }
        assertEquals("blast", context.blockTypes!!["Enemy"]!!.events[0].name)
        assertEquals("blast", (context.blockTypes["Enemy"]!!.events[1].blocks.single() as BlockDefinition.CallBlock).block)
        assertEquals(listOf(BlockDefinition.CallBlock("blast"), BlockDefinition.Kotlin("blast(1f)")), context.blockTypes["Bat"]!!.events[1].blocks)
        assertEquals(Rejection(NameProblem.CUSTOM_BLOCK_TAKEN), RenameCustomBlock.validate(commandContext(enemy.copy(events = enemy.events + game.events)), RenameCustomBlock.Input("Enemy", "explode", "reset")))
    }

    @Test
    fun renamingAManagersCustomBlockRenamesTheCallsNamingIt() = runTest {
        val context = commandContext(wall, game)
        RenameCustomBlock.apply(context, RenameCustomBlock.Input("Game", "reset", "restart"))
        assertEquals(BlockDefinition.CallBlock("restart", manager = "Game"), context.blockTypes!!["Wall"]!!.events.single().blocks.single())
        assertEquals("restart", context.blockTypes["Game"]!!.events.single().name)
    }

    @Test
    fun aParameterChangesInEveryDeclarationAndItsRenameReachesTheCalls() = runTest {
        val context = commandContext(enemy, bat)
        context.assertRoundTrip(Invocation(AddParameter, AddParameter.Input("Bat", "explode", PropertyDefinition.Text("label")))) { context.blockTypes!!.types.value }
        listOf("Enemy", "Bat").forEach { assertEquals(listOf(strength, PropertyDefinition.Text("label")), context.blockTypes!![it]!!.events[0].parameters) }
        val rename = EditParameter.Input("Enemy", "explode", "strength", PropertyDefinition.Number("power", 7f))
        context.assertRoundTrip(Invocation(EditParameter, rename)) { context.blockTypes!!.types.value }
        val enemyAfter = context.blockTypes!!["Enemy"]!!
        assertEquals(PropertyDefinition.Number("power", 7f), enemyAfter.events[0].parameters[0])
        assertEquals(listOf(BlockDefinition.ChangeNumber("health", NumberValue.Property("power")), BlockDefinition.Log("Boom {power}")), enemyAfter.events[0].blocks)
        assertEquals("power", (enemyAfter.events[1].blocks.single() as BlockDefinition.CallBlock).arguments.single().parameter)
        assertEquals(
            Rejection(CommandProblem.PROPERTY_KIND_CHANGED),
            EditParameter.validate(context, EditParameter.Input("Enemy", "explode", "power", PropertyDefinition.Text("power"))),
        )
    }

    @Test
    fun aRemovedParameterLeavesItsStartingValueAndItsCallsGiveItNothing() = runTest {
        val context = commandContext(enemy, bat)
        context.assertRoundTrip(Invocation(RemoveParameter, RemoveParameter.Input("Enemy", "explode", "strength"))) { context.blockTypes!!.types.value }
        val enemyAfter = context.blockTypes!!["Enemy"]!!
        assertEquals(emptyList(), enemyAfter.events[0].parameters)
        assertEquals(listOf(BlockDefinition.ChangeNumber("health", NumberValue.Fixed(3f)), BlockDefinition.Log("Boom strength")), enemyAfter.events[0].blocks)
        assertEquals(BlockDefinition.CallBlock("explode"), enemyAfter.events[1].blocks.single())
        assertEquals(emptyList(), context.blockTypes["Bat"]!!.events[0].parameters)
    }

    @Test
    fun aParameterAnIfBlockChecksIsNotRemoved() = runTest {
        val checking = enemy.copy(events = listOf(explode.copy(blocks = listOf(BlockDefinition.If(ConditionDefinition.Number("strength")), BlockDefinition.End))))
        assertEquals(
            Rejection(CommandProblem.PARAMETER_STILL_CHECKED, "strength", "Enemy"),
            RemoveParameter.validate(commandContext(checking), RemoveParameter.Input("Enemy", "explode", "strength")),
        )
    }

    @Test
    fun deletingACustomBlockDeletesItsReplacementsAndCallsButLeavesKotlin() = runTest {
        val context = commandContext(enemy, bat, wall, game)
        context.assertRoundTrip(Invocation(DeleteCustomBlock, DeleteCustomBlock.Input("Bat", "explode"))) { context.blockTypes!!.types.value }
        assertEquals(listOf(EventType.EVERY_FRAME), context.blockTypes!!["Enemy"]!!.events.map { it.type })
        assertEquals(emptyList(), context.blockTypes["Enemy"]!!.events.single().blocks)
        assertEquals(listOf(EventDefinition(EventType.ADDED_TO_SCENE, blocks = listOf(BlockDefinition.Kotlin("explode(1f)")))), context.blockTypes["Bat"]!!.events)
        assertEquals(wall, context.blockTypes["Wall"])
    }

    @Test
    fun aPropertyCantTakeTheNameOfAParameterOfItsFamily() = runTest {
        val context = commandContext(enemy, bat)
        assertEquals(Rejection(CommandProblem.PROPERTY_IS_PARAMETER, "Enemy", "strength"), AddProperty.validate(context, AddProperty.Input("Bat", PropertyDefinition.Number("strength"))))
        assertEquals(
            Rejection(CommandProblem.PROPERTY_IS_PARAMETER, "Enemy", "strength"),
            EditProperty.validate(context, EditProperty.Input("Enemy", "health", PropertyDefinition.Number("strength"))),
        )
    }

    @Test
    fun aNewTypeMayHaveCustomBlocksButNotTwoOfOneNameNorOnesItsFamilyTakesOtherwise() = runTest {
        val context = commandContext(enemy, game)
        assertNull(CreateManagerType.validate(context, ManagerTypeDefinition("Score", events = listOf(explode.copy(blocks = emptyList())))))
        assertEquals(
            Rejection(NameProblem.CUSTOM_BLOCK_TAKEN),
            CreateManagerType.validate(context, ManagerTypeDefinition("Score", events = listOf(explode.copy(blocks = emptyList()), explode.copy(blocks = emptyList())))),
        )
        assertEquals(
            Rejection(CommandProblem.CUSTOM_BLOCK_SIGNATURE_IN_FAMILY, "Enemy", "explode"),
            CreateActorType.validate(context, ActorTypeDefinition("Boss", parent = "Enemy", events = listOf(explode.copy(parameters = listOf(PropertyDefinition.Text("label")), blocks = emptyList())))),
        )
    }

    @Test
    fun aCustomBlockCantBeRenamedOrNamedAfterAnotherOfItsFamily() = runTest {
        val hide = EventDefinition(EventType.CUSTOM_BLOCK, name = "hide")
        val context = commandContext(enemy, bat.copy(events = bat.events + hide))
        assertEquals(Rejection(NameProblem.CUSTOM_BLOCK_TAKEN), RenameCustomBlock.validate(context, RenameCustomBlock.Input("Enemy", "explode", "hide")))
        AddEvent.apply(context, AddEvent.Input("Enemy", EventType.CUSTOM_BLOCK))
        AddEvent.apply(context, AddEvent.Input("Bat", EventType.CUSTOM_BLOCK))
        assertEquals(listOf("explode", "doSomething"), context.blockTypes!!["Enemy"]!!.events.mapNotNull { it.name })
        assertEquals(listOf("explode", "hide", "doSomething2"), context.blockTypes["Bat"]!!.events.mapNotNull { it.name })
    }

    @Test
    fun aNewParentThatWouldMakeCustomBlocksRunThemselvesIsRefused() = runTest {
        val foo = EventDefinition(EventType.CUSTOM_BLOCK, name = "foo", blocks = listOf(BlockDefinition.CallBlock("bar")))
        val parent = ActorTypeDefinition("Parent", events = listOf(foo, EventDefinition(EventType.CUSTOM_BLOCK, name = "bar")))
        val other = ActorTypeDefinition("Other", events = listOf(EventDefinition(EventType.CUSTOM_BLOCK, name = "foo")))
        val child = ActorTypeDefinition("Child", parent = "Other", events = listOf(EventDefinition(EventType.CUSTOM_BLOCK, name = "bar", blocks = listOf(BlockDefinition.CallBlock("foo")))))
        val context = commandContext(parent, other, child)
        assertEquals(CommandProblem.CUSTOM_BLOCK_RECURSION_IN_FAMILY, SetParent.validate(context, SetParent.Input("Child", "Parent"))?.reason)
        assertNull(SetParent.validate(context, SetParent.Input("Child", null)))
    }

    @Test
    fun aParameterCantTakeTheNameOfAPropertyOfItsFamily() = runTest {
        val context = commandContext(enemy, bat.copy(properties = listOf(PropertyDefinition.Number("armor"))))
        assertEquals(Rejection(CommandProblem.PARAMETER_IS_PROPERTY, "Bat", "armor"), AddParameter.validate(context, AddParameter.Input("Enemy", "explode", PropertyDefinition.Number("armor"))))
        assertEquals(
            Rejection(CommandProblem.PARAMETER_IS_PROPERTY, "Bat", "armor"),
            EditParameter.validate(context, EditParameter.Input("Enemy", "explode", "strength", PropertyDefinition.Number("armor"))),
        )
    }

    @Test
    fun aParameterStartingAsWhatIsGoneDoesntStopItOrTheOthersFromChanging() = runTest {
        val gone = PropertyDefinition.ActorType("target", "Ghost")
        val context = commandContext(enemy.copy(events = listOf(explode.copy(parameters = listOf(gone, strength)))))
        val changes = listOf(
            Invocation(EditParameter, EditParameter.Input("Enemy", "explode", "target", gone.withName("victim"))),
            Invocation(EditParameter, EditParameter.Input("Enemy", "explode", "strength", PropertyDefinition.Number("strength", 9f))),
            Invocation(AddParameter, AddParameter.Input("Enemy", "explode", PropertyDefinition.Text("label"))),
        )
        changes.forEach { context.assertRoundTrip<Any?>(it) { context.blockTypes!!.types.value } }
        val another = EditParameter.Input("Enemy", "explode", "victim", PropertyDefinition.ActorType("victim", "Phantom"))
        assertEquals(LookupProblem.ACTOR_TYPE_MISSING, EditParameter.validate(context, another)?.reason)
        assertEquals(LookupProblem.ACTOR_TYPE_MISSING, AddParameter.validate(context, AddParameter.Input("Enemy", "explode", gone.withName("another")))?.reason)
    }

    /**
     * As for a Property, what a parameter starts as is only looked at when it changes.
     */
    @Test
    fun aParameterStartingAsNoNumberCanBeRenamedButNotMade() = runTest {
        val broken = PropertyDefinition.Number("strength", Float.NaN)
        val context = commandContext(enemy.copy(events = listOf(explode.copy(parameters = listOf(broken), blocks = emptyList()))))
        assertNull(EditParameter.validate(context, EditParameter.Input("Enemy", "explode", "strength", broken.withName("power"))))
        val invalid = Rejection(CommandProblem.NUMBER_INVALID)
        assertEquals(invalid, EditParameter.validate(context, EditParameter.Input("Enemy", "explode", "strength", PropertyDefinition.Number("strength", Float.POSITIVE_INFINITY))))
        assertEquals(invalid, AddParameter.validate(context, AddParameter.Input("Enemy", "explode", PropertyDefinition.Number("speed", Float.NaN))))
    }

    @Test
    fun aCustomBlockIsGivenAnotherActorInItsWholeFamilyAndIsOnlyCalledWhereItIsOne() = runTest {
        val context = commandContext(enemy, bat.copy(events = bat.events.take(1)), wall, game)
        context.assertRoundTrip(Invocation(SetCustomBlockDetails, SetCustomBlockDetails.Input("Bat", "explode", otherActorType = "Wall"))) { context.blockTypes!!.types.value }
        SetCustomBlockDetails.apply(context, SetCustomBlockDetails.Input("Bat", "explode", otherActorType = "Wall"))
        assertEquals(listOf("Wall", "Wall"), listOf("Enemy", "Bat").map { context.blockTypes!![it]!!.events.first().otherActorType })
        val call = BlockDefinition.CallBlock("explode")
        assertEquals(Rejection(CommandProblem.CUSTOM_BLOCK_WITHOUT_OTHER, "explode", "Wall"), AddBlock.validate(context, AddBlock.Input("Enemy", 1, call)))
        assertNull(AddEvent.validate(context, AddEvent.Input("Enemy", EventType.COLLISION, otherActorType = "Wall", blocks = listOf(call))))
        assertEquals(Rejection(CommandProblem.CUSTOM_BLOCK_WITHOUT_OTHER, "explode", "Wall"), AddEvent.validate(context, AddEvent.Input("Enemy", EventType.COLLISION, otherActorType = "Bat", blocks = listOf(call))))
        assertEquals(Rejection(PlacementProblem.OTHER_ACTOR_TYPE_NOT_ALLOWED), SetEventOtherActorType.validate(context, SetEventOtherActorType.Input("Enemy", 0, "Bat")), "It is the family's.")
        assertEquals(Rejection(PlacementProblem.BLOCK_TAKES_TIME_IN_CUSTOM_BLOCK_WITH_OTHER), AddBlock.validate(context, AddBlock.Input("Enemy", 0, TimeBlock.Wait())))
        SetCustomBlockDetails.apply(context, SetCustomBlockDetails.Input("Enemy", "explode", otherActorType = ""))
        assertNull(context.blockTypes!!["Bat"]!!.events.first().otherActorType)
    }

    @Test
    fun theOtherActorOfACustomBlockKotlinCallsStaysAsItIs() = runTest {
        fun rejectionOf(given: String?, chosen: String): Rejection? {
            val types = listOf(enemy, bat).map { type -> type.copy(events = type.events.map { if (it.name == "explode") it.copy(otherActorType = given) else it }) }
            return SetCustomBlockDetails.validate(commandContext(*types.toTypedArray(), wall, game), SetCustomBlockDetails.Input("Enemy", "explode", otherActorType = chosen))
        }
        val refused = Rejection(CommandProblem.OTHER_ACTOR_CALLED_IN_KOTLIN, "Bat", "explode")
        assertEquals(listOf(refused, refused, refused), listOf(rejectionOf(null, "Wall"), rejectionOf("Wall", "Bat"), rejectionOf("Wall", "")))
        assertEquals(listOf(null, null), listOf(rejectionOf(null, ""), rejectionOf("Wall", "Wall")))
    }

    @Test
    fun oneTakingTimeOrWrittenInKotlinIsGivenNoOtherActor() = runTest {
        val slow = EventDefinition(EventType.CUSTOM_BLOCK, name = "rest", blocks = listOf(TimeBlock.Wait()))
        val kotlin = EventDefinition(EventType.CUSTOM_BLOCK, name = "leap", kotlinBody = true)
        val context = commandContext(wall.copy(events = listOf(slow, kotlin)), game)
        fun given(block: String) = SetCustomBlockDetails.validate(context, SetCustomBlockDetails.Input("Wall", block, otherActorType = "Wall"))
        assertEquals(Rejection(PlacementProblem.BLOCK_TAKES_TIME_IN_CUSTOM_BLOCK_WITH_OTHER), given("rest"))
        assertEquals(Rejection(CommandProblem.KOTLIN_BODY_WITH_OTHER, "leap"), given("leap"))
    }
}
