/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands

import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.DefinitionSets
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.FollowedType
import com.pandulapeter.kubrikoCreator.actors.KeyChoice
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.ScreenTextDefinition
import com.pandulapeter.kubrikoCreator.commands.actorTypes.AddBlock
import com.pandulapeter.kubrikoCreator.commands.actorTypes.AddParameter
import com.pandulapeter.kubrikoCreator.commands.actorTypes.AddProperty
import com.pandulapeter.kubrikoCreator.commands.actorTypes.AddState
import com.pandulapeter.kubrikoCreator.commands.actorTypes.InsertEvent
import com.pandulapeter.kubrikoCreator.commands.actorTypes.RemoveBlock
import com.pandulapeter.kubrikoCreator.commands.actorTypes.RenameActorType
import com.pandulapeter.kubrikoCreator.commands.actorTypes.SetLocalValue
import com.pandulapeter.kubrikoCreator.commands.managerTypes.AddText
import com.pandulapeter.kubrikoCreator.commands.managerTypes.RenameManagerType
import com.pandulapeter.kubrikoCreator.commands.project.SetDescription
import com.pandulapeter.kubrikoCreator.testing.creatorSourceRoots
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.descriptors.PolymorphicKind
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.descriptors.SerialKind
import kotlinx.serialization.descriptors.StructureKind
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Holds every command that names a type, or something in one by an index, to following it to where it is by the time the change is
 * made ([WriteCommand.followed]).
 */
@OptIn(ExperimentalSerializationApi::class)
class CommandFollowingTest {

    /**
     * The fields that name something a type's editor can't have shown elsewhere, and why.
     */
    private val notFollowed = mapOf(
        "AddCustomEventParameter.index" to "The project's custom Events are in no type, and their dialog shows the change made before the next is asked for.",
        "MoveActorOrder.index" to "It is a place in a Scene's file, not in a type.",
        "RestoreActor.actorIndex" to "It is a place in a Scene's file, not in a type.",
        "PlaceActor.actorType" to "It says what is added to a Scene, whose editor shows no type.",
        "CreateCastMember.actorType" to "It says what a member of the cast is of, whose editor shows no type.",
        "SetCastMemberDetails.actorType" to "It says what a member of the cast is of, whose editor shows no type.",
        "SetSceneValues.managerType" to "It names a Manager type in a Scene, whose editor shows no type.",
    )

    private val ball = ActorTypeDefinition(
        name = "Ball",
        properties = names { PropertyDefinition.Number("${it}Property") },
        states = names { it },
        events = listOf(
            EventDefinition(EventType.CUSTOM_BLOCK, name = NAME, parameters = names { PropertyDefinition.Number("${it}Parameter") }),
            EventDefinition(EventType.EVERY_FRAME, locals = names { PropertyDefinition.Number("${it}Local") }, blocks = names { BlockDefinition.Log(it) }),
        ),
    )
    private val hud = ManagerTypeDefinition(name = "Hud", texts = names { ScreenTextDefinition(it) })

    private fun <T> names(named: (String) -> T) = listOf(named(NAME), named("other"))

    /**
     * Gives [check] the shown [ball] in memory, and what that and [hud] became once they were renamed and something was put in front
     * of each thing they hold.
     */
    private fun followed(check: (shown: ActorTypeDefinition, actorType: FollowedType, managerType: FollowedType) -> Unit) = runTest {
        val context = commandContext(ball, hud)
        val executor = CommandExecutor(context, testScope())
        val types = context.blockTypes!!
        val shown = listOf("Ball", "Hud").map { types.get(it)!! }
        listOf(
            Invocation(AddProperty, AddProperty.Input("Ball", PropertyDefinition.Number("newProperty"), index = 0)),
            Invocation(AddState, AddState.Input("Ball", "newState", index = 0)),
            Invocation(AddParameter, AddParameter.Input("Ball", NAME, PropertyDefinition.Number("newParameter"), index = 0)),
            Invocation(SetLocalValue, SetLocalValue.Input("Ball", 1, value = PropertyDefinition.Number("newLocal"), index = 0)),
            Invocation(AddBlock, AddBlock.Input("Ball", 1, BlockDefinition.Stop(), index = 0)),
            Invocation(InsertEvent, InsertEvent.Input("Ball", 0, EventDefinition(EventType.KEY_PRESSED, key = KeyChoice.SPACE))),
            Invocation(AddText, AddText.Input("Hud", ScreenTextDefinition("New"), index = 0)),
            Invocation(RenameActorType, RenameActorType.Input("Ball", "Sphere")),
            Invocation(RenameManagerType, RenameManagerType.Input("Hud", "Screen")),
        ).forEach { assertIs<CommandOutcome.Success>(executor.execute(it), it.commandName) }
        val (actorType, managerType) = shown.map { assertNotNull(FollowedType.of(it, types.types.value, DefinitionSets.EMPTY)) }
        check(shown.first() as ActorTypeDefinition, actorType, managerType)
    }

    /**
     * The fields of [this] input that name a type, or something in one by an index.
     */
    private fun SerialDescriptor.namingFields(): List<String> = (0 until elementsCount).filter { isIndex(this, it) || isTypeName(it) }.map(::getElementName)

    private fun SerialDescriptor.isTypeName(element: Int) = getElementDescriptor(element).kind == PrimitiveKind.STRING && getElementName(element) in setOf("actorType", "managerType", "type")

    @Test
    fun everyCommandFollowsWhatItNames() = followed { _, actorType, managerType ->
        val notFollowing = mutableSetOf<String>()
        CommandRegistry.editor.commands.filterIsInstance<WriteCommand<*>>().forEach { command ->
            val fields = command.inputSerializer.descriptor.namingFields()
            if (fields.isEmpty()) return@forEach
            assertTrue(fields.count { !it.endsWith("index", ignoreCase = true) } <= 1, "${command.name} names two types, and this test can't tell which of them is the one shown: teach it to.")
            val (type, name) = if ("managerType" in fields) managerType to hud.name else actorType to ball.name
            val input = sampleOf(command.inputSerializer.descriptor, fields.toSet(), name).jsonObject
            val left = assertNotNull(command.following(input, type), command.name)
            // One left out names nothing any longer.
            fields.filter { left.getValue(it) != JsonNull && left[it] != if (it.endsWith("index", ignoreCase = true)) JsonPrimitive(2) else JsonPrimitive(type.now.name) }
                .forEach { notFollowing += "${command::class.simpleName}.$it" }
        }
        assertEquals(notFollowed.keys, notFollowing, "A command has to override followed, or say here why it can't be about what a type's editor showed.")
    }

    private fun <I> WriteCommand<I>.following(input: JsonObject, type: FollowedType): JsonObject? {
        val sample = try {
            Json.decodeFromJsonElement(inputSerializer, input)
        } catch (exception: IllegalArgumentException) {
            throw AssertionError("The input of $name doesn't take the least one there can be, $input: have sampleOf make one it takes.", exception)
        }
        return followed(sample, type)?.let { WITH_DEFAULTS.encodeToJsonElement(inputSerializer, it).jsonObject }
    }

    /**
     * The least a value of [descriptor] can be, but for its fields of the names [filled], which are given too: every index is 1, and
     * every type is [typeName].
     */
    private fun sampleOf(descriptor: SerialDescriptor, filled: Set<String>, typeName: String): JsonElement = when (val kind: SerialKind = descriptor.kind) {
        PrimitiveKind.STRING, PrimitiveKind.CHAR -> JsonPrimitive(NAME)
        PrimitiveKind.BOOLEAN -> JsonPrimitive(false)
        is PrimitiveKind -> JsonPrimitive(1)
        SerialKind.ENUM -> JsonPrimitive(descriptor.getElementName(0))
        StructureKind.LIST -> JsonArray(emptyList())
        is PolymorphicKind -> descriptor.getElementDescriptor(1).let { kinds ->
            // What only a hand-written function takes can't be in an input.
            val kind = (0 until kinds.elementsCount).first { kinds.getElementName(it) !in setOf("actor", "place") }
            JsonObject(mapOf("type" to JsonPrimitive(kinds.getElementName(kind))) + sampleOf(kinds.getElementDescriptor(kind), emptySet(), typeName).jsonObject)
        }
        StructureKind.CLASS -> if (descriptor.isInline) {
            sampleOf(descriptor.getElementDescriptor(0), emptySet(), typeName)
        } else {
            JsonObject(
                (0 until descriptor.elementsCount).filter { !descriptor.isElementOptional(it) || descriptor.getElementName(it) in filled }.associate { element ->
                    val isTypeName = descriptor.getElementName(element) in filled && descriptor.isTypeName(element)
                    descriptor.getElementName(element) to if (isTypeName) JsonPrimitive(typeName) else sampleOf(descriptor.getElementDescriptor(element), emptySet(), typeName)
                },
            )
        }
        StructureKind.OBJECT, StructureKind.MAP -> JsonObject(emptyMap())
        else -> error("No sample of $kind")
    }

    @Test
    fun everyPartOfOneStepFollows() = followed { shown, actorType, _ ->
        val step = asOneStep(listOf(Invocation(RemoveBlock, RemoveBlock.Input("Ball", 1, 1)), Invocation(SetDescription, SetDescription.Input(type = "Ball", description = "Round."))))
        val parts = (assertNotNull(step.followed(actorType)).input as CompositeCommand.Input).parts
        assertEquals(listOf<Any?>(RemoveBlock.Input("Sphere", 2, 2), SetDescription.Input(type = "Sphere", description = "Round.")), parts.map { it.input })
        val removed = FollowedType.of(shown, listOf(shown.copy(events = emptyList())), DefinitionSets.EMPTY)
        assertNull(step.followed(assertNotNull(removed)), "none of it is made once what one part is about is gone")
    }

    @Test
    fun onlyTheFirstPartOfAStepNamesAnIndex() {
        val removal = Invocation(RemoveBlock, RemoveBlock.Input("Ball", 0, 0))
        assertFailsWith<IllegalArgumentException> { asOneStep(listOf(removal, removal)) }
    }

    /**
     * Only the actions of the type editor and the Story overview know what was shown when something was asked for ([Asked]).
     */
    @Test
    fun whatNamesAnIndexInATypeIsAskedForOnlyByActionsThatSayWhatWasShown() {
        val indexed = CommandRegistry.editor.commands.filterIsInstance<WriteCommand<*>>()
            .filter { command -> command.inputSerializer.descriptor.let { input -> (0 until input.elementsCount).any { isIndex(input, it) } } }
            .map { it::class.simpleName!! }
            .filter { name -> notFollowed.keys.none { it.startsWith("$name.") } }
        val asked = Regex("\\b(${indexed.joinToString("|")})\\.Input\\(")
        val elsewhere = creatorSourceRoots().flatMap { root ->
            File(root, "com/pandulapeter/kubrikoCreator/ui").walkTopDown()
                .filter { it.extension == "kt" && it.name !in setOf("BlockTypeEditorActions.kt", "BlockRangeActions.kt", "StoryActions.kt") }
                .flatMap { file -> asked.findAll(file.readText()).map { "${file.name}: ${it.groupValues[1]}" } }
        }
        assertEquals(listOf("SidebarActions.kt: AddEvent"), elsewhere, "A new Event at the end names none.")
    }

    private companion object {
        const val NAME = "one"

        /**
         * Says what an index is even if it is what the command takes when it is left out.
         */
        val WITH_DEFAULTS = Json { encodeDefaults = true }
    }
}
