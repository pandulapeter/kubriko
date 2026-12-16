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
import com.pandulapeter.kubrikoCreator.actors.ActorTypeFamily
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockTypeKind
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.PropertyKind
import com.pandulapeter.kubrikoCreator.actors.PropertyNaming
import com.pandulapeter.kubrikoCreator.actors.withManagerPropertyRenamed
import com.pandulapeter.kubrikoCreator.actors.withOtherPropertyRenamed
import com.pandulapeter.kubrikoCreator.actors.withPropertyReplaced
import com.pandulapeter.kubrikoCreator.actors.withPropertyUsesRenamed
import com.pandulapeter.kubrikoCreator.commands.Applied
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.CommandTarget
import com.pandulapeter.kubrikoCreator.commands.CompositeCommand
import com.pandulapeter.kubrikoCreator.commands.Descriptions
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.WriteCommand
import com.pandulapeter.kubrikoCreator.commands.customEvents.validatePropertyAgainstCustomEvents
import com.pandulapeter.kubrikoCreator.commands.mergePartOf
import com.pandulapeter.kubrikoCreator.commands.scenes.SetActorsState
import com.pandulapeter.kubrikoCreator.context.typesWithProject
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import com.pandulapeter.kubrikoCreator.scenes.withValueRenamed
import com.pandulapeter.kubrikoCreator.schema.Description
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject

/**
 * Renames a Property or changes its initial value. Its kind stays, since the Scenes keep values of that kind.
 */
@OptIn(EditorMutation::class)
public object EditProperty : WriteCommand<EditProperty.Input> {
    override val name: String = "edit_property"
    override val description: String = "Renames a Property of a block-built Actor type or Manager type, or changes its initial value. Renaming also updates the Blocks " +
        "and texts that use it (in every type that does) and the values Actors keep in Scenes. " +
        "A Property an Actor type inherits is renamed in the type it comes from; its new initial value is this type's own, until remove_property brings the parent's back. Its kind (number, text, or toggle) can't change: remove it and add a new one instead."
    override val inputSerializer: KSerializer<Input> = Input.serializer()

    override fun target(context: CommandContext, input: Input): CommandTarget? = CommandTarget.BlockType(input.actorType)

    override fun validate(context: CommandContext, input: Input): Rejection? = context.validateType(input.actorType)
        ?: (if (context.inheritedProperty(input) == null) context.validateProperty(input.actorType, input.property) else null)
        ?: context.requireType(input.actorType).let { definition ->
            val previous = context.inheritedProperty(input) ?: definition.properties.first { it.name == input.property }
            if (PropertyKind.of(previous) != PropertyKind.of(input.newProperty)) {
                Rejection(CommandProblem.PROPERTY_KIND_CHANGED)
            } else {
                context.validateProperty(input.newProperty, definition.properties, definition.kind, replacedName = input.property)
                    ?: (if (definition is ActorTypeDefinition && input.newProperty.name != input.property) context.validateFamilyRename(definition.name, input.property, input.newProperty.name) else null)
                    ?: (if (input.newProperty.name != input.property) context.validateNotNeeded(definition.name, input.property) ?: context.validateAgainstKotlinParent(definition.name, input.newProperty) else null)
                    ?: if (input.newProperty.name != input.property) context.validatePropertyAgainstParameters(definition.name, input.newProperty.name) ?: context.validatePropertyAgainstCustomEvents(definition.name, input.newProperty.name) else null
            }
        }

    /**
     * Why the Actor type [actorType] can't rename its Property [oldName] to [newName]: it only inherits it, or a type of the
     * family that renaming changes already has a Property called [newName].
     */
    private fun CommandContext.validateFamilyRename(actorType: String, oldName: String, newName: String): Rejection? {
        val family = ActorTypeFamily(requireBlockTypes.actorTypes.value)
        val declarer = family.declarerOf(actorType, oldName)
        if (declarer != null && declarer != actorType) return Rejection(CommandProblem.PROPERTY_INHERITED, oldName, declarer)
        return family.familyOf(actorType).firstNotNullOfOrNull { member ->
            val names = (family.propertiesOf(member) + requireActorType(member).properties).map { it.name }.filter { it != oldName }
            PropertyNaming.validate(newName, names, BlockTypeKind.ACTOR)?.let(::Rejection)
        }
    }

    /**
     * The Property [input] names as the type inherits it, or null if the type declares it itself.
     */
    private fun CommandContext.inheritedProperty(input: Input): PropertyDefinition? {
        val definition = requireType(input.actorType)
        if (definition !is ActorTypeDefinition || definition.properties.any { it.name == input.property }) return null
        return ActorTypeFamily(requireBlockTypes.actorTypes.value).propertiesOf(definition.name).firstOrNull { it.name == input.property }
    }

    override suspend fun apply(context: CommandContext, input: Input): Applied {
        val definition = context.requireType(input.actorType)
        context.inheritedProperty(input)?.let { inherited ->
            context.requireBlockTypes.put(definition.withProperties(definition.properties + input.newProperty))
            return Applied(
                inverse = Invocation(RemoveProperty, RemoveProperty.Input(input.actorType, input.property, keepsUsages = true)),
                mergePart = mergePartOf(inherited, input.newProperty),
            )
        }
        val previous = definition.properties.first { it.name == input.property }
        val previousTypes = LinkedHashMap<String, BlockTypeDefinition>()
        val changedTypes = LinkedHashMap<String, BlockTypeDefinition>()
        fun change(type: BlockTypeDefinition, edit: (BlockTypeDefinition) -> BlockTypeDefinition) {
            val current = changedTypes[type.name] ?: type
            val edited = edit(current)
            if (edited == current) return
            previousTypes.putIfAbsent(type.name, type)
            changedTypes[type.name] = edited
        }
        change(definition) { it.withPropertyReplaced(input.property, input.newProperty) }
        if (input.newProperty.name == input.property) {
            context.requireBlockTypes.putAll(changedTypes.values)
        } else {
            val sceneTypes = if (definition is ManagerTypeDefinition) {
                context.typesWithProject().forEach { type -> change(type) { it.withManagerPropertyRenamed(definition.name, input.property, input.newProperty.name) } }
                setOf(definition.name)
            } else {
                renameInDescendants(context, input, ::change).also { members ->
                    val words = context.requireBlockTypes.words.value
                    val family = ActorTypeFamily(context.requireBlockTypes.actorTypes.value.map { changedTypes[it.name] as? ActorTypeDefinition ?: it })
                    context.typesWithProject().forEach { type -> change(type) { it.withOtherPropertyRenamed(members, input.property, input.newProperty.name, words, family) } }
                }
            }
            context.requireBlockTypes.putAll(changedTypes.values)
            val replaced = try {
                context.changeSceneStates(sceneTypes) { it.withValueRenamed(input.property, input.newProperty.name) }
            } catch (exception: Exception) {
                context.requireBlockTypes.putAll(previousTypes.values)
                throw exception
            }
            return Applied(inverse = renameBack(input, previous, leftoversIn(replaced, input.newProperty.name)), mergePart = mergePartOf(previous, input.newProperty))
        }
        return Applied(inverse = Invocation(EditProperty, Input(input.actorType, input.newProperty.name, previous)), mergePart = mergePartOf(previous, input.newProperty))
    }

    /**
     * The states among [replaced] that held a value called [newName] before the rename dropped it, by Actor ID, by the
     * name of the Scene: the only ones the rename back can't rebuild.
     */
    private fun leftoversIn(replaced: Map<String, Map<String, String>>, newName: String) = replaced
        .mapValues { (_, states) -> states.filterValues { state -> (Json.parseToJsonElement(state) as? JsonObject)?.containsKey(newName) == true } }
        .filterValues { it.isNotEmpty() }

    /**
     * Undoes the rename of [input]: renaming back, then, when it dropped [leftovers], putting their states back as they
     * were, so the restored values win.
     */
    private fun renameBack(input: Input, previous: PropertyDefinition, leftovers: Map<String, Map<String, String>>): Invocation<*> {
        val back = Invocation(EditProperty, Input(input.actorType, input.newProperty.name, previous))
        if (leftovers.isEmpty()) return back
        val restoredStates = leftovers.map { (scene, states) ->
            Invocation(SetActorsState, SetActorsState.Input(scene, states.map { (id, state) -> SetActorsState.ActorState(id, state) }), isRestoring = true)
        }
        return Invocation(CompositeCommand, CompositeCommand.Input(listOf(back.copy(isRestoring = true)) + restoredStates))
    }

    /**
     * Renames the Property the Actor type of [input] declares in the types that inherit it: a redeclaration keeps its
     * initial value, and the Blocks and texts using it follow.
     *
     * @return The names of the whole family, whose Actors' Scene values follow.
     */
    private fun renameInDescendants(context: CommandContext, input: Input, change: (BlockTypeDefinition, (BlockTypeDefinition) -> BlockTypeDefinition) -> Unit): Set<String> {
        val family = ActorTypeFamily(context.requireBlockTypes.actorTypes.value)
        val kind = PropertyKind.of(input.newProperty)
        family.descendantsOf(input.actorType).forEach { name ->
            change(context.requireActorType(name)) { type ->
                val redeclared = type.properties.firstOrNull { it.name == input.property && PropertyKind.of(it) == kind }
                if (redeclared == null) type.withPropertyUsesRenamed(input.property, input.newProperty.name) else type.withPropertyReplaced(input.property, redeclared.withName(input.newProperty.name))
            }
        }
        return family.familyOf(input.actorType).toSet()
    }

    /**
     * Typing into one Property's initial value. A rename is a step of its own, made once the name is typed.
     */
    override fun mergeKey(input: Input): Any? = if (input.isTyped && input.newProperty.name == input.property) input.actorType to input.property else null

    /**
     * @param isTyped Whether the change is typed, which merges with what was typed into the same field before it, unlike a
     *   choice, each of which is a step; the editor says which, and the AI's edits count as typed.
     */
    @Serializable
    public data class Input(
        @Description(Descriptions.TYPE_NAME)
        @SerialName("actorType") val actorType: String,
        @Description("The current name of the Property.")
        @SerialName("property") val property: String,
        @Description("The Property as it should be: the same kind, with a new name or initial value.")
        @SerialName("newProperty") val newProperty: PropertyDefinition,
        @Transient val isTyped: Boolean = true,
    )
}
