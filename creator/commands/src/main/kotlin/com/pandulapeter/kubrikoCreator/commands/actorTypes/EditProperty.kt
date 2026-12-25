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
import com.pandulapeter.kubrikoCreator.actors.DefinitionSets
import com.pandulapeter.kubrikoCreator.actors.FollowedType
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.NamedKind
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.PropertyKind
import com.pandulapeter.kubrikoCreator.actors.PropertyNaming
import com.pandulapeter.kubrikoCreator.actors.SavedNames
import com.pandulapeter.kubrikoCreator.actors.renaming
import com.pandulapeter.kubrikoCreator.actors.withManagerPropertyRenamed
import com.pandulapeter.kubrikoCreator.actors.withOtherPropertyRenamed
import com.pandulapeter.kubrikoCreator.actors.withPropertyReplaced
import com.pandulapeter.kubrikoCreator.actors.withPropertyUsesRenamed
import com.pandulapeter.kubrikoCreator.commands.Applied
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.CommandTarget
import com.pandulapeter.kubrikoCreator.commands.FollowedEdit
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.RenameInSavedGames
import com.pandulapeter.kubrikoCreator.commands.WriteCommand
import com.pandulapeter.kubrikoCreator.commands.definitionsChangedBy
import com.pandulapeter.kubrikoCreator.commands.followedBySavedGames
import com.pandulapeter.kubrikoCreator.commands.following
import com.pandulapeter.kubrikoCreator.commands.keepingScenes
import com.pandulapeter.kubrikoCreator.commands.keepingTypes
import com.pandulapeter.kubrikoCreator.commands.mergePartOf
import com.pandulapeter.kubrikoCreator.commands.putDefinitions
import com.pandulapeter.kubrikoCreator.commands.retainedBytesOf
import com.pandulapeter.kubrikoCreator.commands.undoneByFollowing
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import com.pandulapeter.kubrikoCreator.scenes.withValueRenamed
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

/**
 * Renames a Property or changes its initial value. Its kind stays, since the Scenes keep values of that kind.
 */
@OptIn(EditorMutation::class)
public object EditProperty : WriteCommand<EditProperty.Input> {
    override val name: String = "edit_property"
    override val inputSerializer: KSerializer<Input> = Input.serializer()

    override fun target(context: CommandContext, input: Input): CommandTarget? = CommandTarget.BlockType(input.actorType)

    /**
     * The value undo brings back may name a sound, music, or an Actor type deleted since.
     */
    override fun validateRestoring(context: CommandContext, input: Input): Rejection? =
        if (input.newProperty.name == input.property) context.validateReplaced(input) else validate(context, input)

    /**
     * Why the type has no Property [input] can replace, declared or inherited, or one of another kind.
     */
    private fun CommandContext.validateReplaced(input: Input): Rejection? = validateType(input.actorType) ?: run {
        val previous = previousProperty(input)
        when {
            previous == null -> validateProperty(input.actorType, input.property)
            PropertyKind.of(previous) != PropertyKind.of(input.newProperty) -> Rejection(CommandProblem.PROPERTY_KIND_CHANGED)
            else -> null
        }
    }

    override fun validate(context: CommandContext, input: Input): Rejection? = context.validateReplaced(input)
        ?: context.requireType(input.actorType).let { definition ->
            context.validateProperty(input.newProperty, definition.properties, definition.kind, replaced = context.previousProperty(input))
                ?: (if (definition is ActorTypeDefinition && input.newProperty.name != input.property) context.validateFamilyRename(definition.name, input.property, input.newProperty.name) else null)
                ?: (if (input.newProperty.name != input.property) context.validateNotNeeded(definition.name, input.property) ?: context.validateAgainstKotlinParent(definition.name, input.newProperty) else null)
                ?: if (input.newProperty.name != input.property) context.validatePropertyNotHidden(definition.name, input.newProperty.name) else null
        }

    /**
     * Why the Actor type [actorType] can't rename its Property [oldName] to [newName]: it only inherits it, or a type of the
     * family that renaming changes already has a Property called [newName].
     */
    private fun CommandContext.validateFamilyRename(actorType: String, oldName: String, newName: String): Rejection? {
        val family = model.family
        val declarer = family.declarerOf(actorType, oldName)
        if (declarer != null && declarer != actorType) return Rejection(CommandProblem.PROPERTY_INHERITED, oldName, declarer)
        return family.familyOf(actorType).firstNotNullOfOrNull { member ->
            val names = (family.propertiesOf(member) + requireActorType(member).properties).map { it.name }.filter { it != oldName }
            PropertyNaming.validate(newName, names, BlockTypeKind.ACTOR)?.let(::Rejection)
        }
    }

    private fun CommandContext.previousProperty(input: Input): PropertyDefinition? =
        inheritedProperty(input) ?: requireType(input.actorType).properties.firstOrNull { it.name == input.property }

    /**
     * The Property [input] names as the type inherits it, or null if the type declares it itself.
     */
    private fun CommandContext.inheritedProperty(input: Input): PropertyDefinition? {
        val definition = requireType(input.actorType)
        if (definition !is ActorTypeDefinition || definition.properties.any { it.name == input.property }) return null
        return model.family.propertiesOf(definition.name).firstOrNull { it.name == input.property }
    }

    override fun followed(input: Input, type: FollowedType): Input = input.copy(actorType = type.now.name)

    override fun edit(input: Input, found: Input, type: FollowedType): FollowedEdit<Input, *>? {
        val shown = type.shownProperty(input.property) ?: return null
        val now = type.now.properties.firstOrNull { it.name == input.property } ?: return null
        return FollowedEdit(PropertyDefinition.serializer(), key = input.property, shown, input.newProperty, now) { found.copy(newProperty = it) }
    }

    override fun retainedBytes(input: Input): Long = retainedBytesOf(input)

    override suspend fun apply(context: CommandContext, input: Input): Applied {
        val definition = context.requireType(input.actorType)
        context.inheritedProperty(input)?.let { inherited ->
            return context.keepingTypes { context.requireBlockTypes.put(definition.withProperties(definition.properties + input.newProperty)) }
                .copy(mergePart = mergePartOf(inherited, input.newProperty))
        }
        val previous = definition.properties.first { it.name == input.property }
        val applied = if (input.newProperty.name == input.property) {
            context.requireBlockTypes.put(definition.withPropertyReplaced(input.property, input.newProperty))
            Applied(inverse = Invocation(EditProperty, Input(input.actorType, input.property, previous)))
        } else {
            context.undoneByFollowing(following(input.property, input.newProperty.name) { from, to -> placesNamingProperty(input.actorType, from, to) }) {
                context.followedBySavedGames(RenameInSavedGames.Input(SavedNames.Kind.PROPERTY, input.property, input.newProperty.name, owner = input.actorType)) {
                    keepingScenes { replaced -> context.keepingTypes { replaced += rename(context, definition, input) } }
                }
            }
        }
        return applied.copy(mergePart = mergePartOf(previous, input.newProperty))
    }

    /**
     * @return What each Scene it changed held before, by the Scene's name.
     */
    private suspend fun rename(context: CommandContext, definition: BlockTypeDefinition, input: Input): Map<String, String> {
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
        val sceneTypes = if (definition is ManagerTypeDefinition) {
            context.model.typesWithStandIns.forEach { type -> change(type) { it.withManagerPropertyRenamed(definition.name, input.property, input.newProperty.name) } }
            setOf(definition.name)
        } else {
            renameInDescendants(context, input, ::change).also { members ->
                val words = context.requireBlockTypes.words.value
                val family = ActorTypeFamily(context.requireBlockTypes.actorTypes.value.map { changedTypes[it.name] as? ActorTypeDefinition ?: it }, context.model.cast)
                context.model.typesWithStandIns.forEach { type -> change(type) { it.withOtherPropertyRenamed(members, input.property, input.newProperty.name, words, family) } }
            }
        }
        val definitions = context.model.definitionsBesideTypes
        val changedDefinitions = if (definition is ManagerTypeDefinition) DefinitionSets.EMPTY else context.definitionsChangedBy(renaming(NamedKind.PROPERTY, input.property, input.newProperty.name) { it.owner in sceneTypes })
        context.requireBlockTypes.putAll(changedTypes.values)
        context.requireBlockTypes.putDefinitions(changedDefinitions)
        return try {
            context.changeSceneStates(sceneTypes) { it.withValueRenamed(input.property, input.newProperty.name) }
        } catch (exception: Exception) {
            context.requireBlockTypes.putAll(previousTypes.values)
            context.requireBlockTypes.putDefinitions(definitions - context.model.definitionsBesideTypes)
            throw exception
        }
    }

    /**
     * Renames the Property the Actor type of [input] declares in the types that inherit it: a redeclaration keeps its
     * initial value, and the Blocks and texts using it follow.
     *
     * @return The names of the whole family, whose Actors' Scene values follow.
     */
    private fun renameInDescendants(context: CommandContext, input: Input, change: (BlockTypeDefinition, (BlockTypeDefinition) -> BlockTypeDefinition) -> Unit): Set<String> {
        val family = context.model.family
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
        @SerialName("actorType") val actorType: String,
        @SerialName("property") val property: String,
        @SerialName("newProperty") val newProperty: PropertyDefinition,
        @Transient val isTyped: Boolean = true,
    )
}
