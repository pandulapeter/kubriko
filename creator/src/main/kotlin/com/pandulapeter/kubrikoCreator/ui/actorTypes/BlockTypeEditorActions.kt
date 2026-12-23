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

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.CustomBlockIcon
import com.pandulapeter.kubrikoCreator.actors.CustomBlockResult
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.KeyChoice
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.ScreenTextDefinition
import com.pandulapeter.kubrikoCreator.actors.customBlocks
import com.pandulapeter.kubrikoCreator.actors.opensSection
import com.pandulapeter.kubrikoCreator.commands.ExpectedPlaces
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.actorTypes.AddBlock
import com.pandulapeter.kubrikoCreator.commands.actorTypes.AddEvent
import com.pandulapeter.kubrikoCreator.commands.actorTypes.AddParameter
import com.pandulapeter.kubrikoCreator.commands.actorTypes.AddProperty
import com.pandulapeter.kubrikoCreator.commands.actorTypes.AddState
import com.pandulapeter.kubrikoCreator.commands.actorTypes.ConvertToCode
import com.pandulapeter.kubrikoCreator.commands.actorTypes.DeleteActorType
import com.pandulapeter.kubrikoCreator.commands.actorTypes.DeleteCustomBlock
import com.pandulapeter.kubrikoCreator.commands.actorTypes.DeleteState
import com.pandulapeter.kubrikoCreator.commands.actorTypes.DeleteTimer
import com.pandulapeter.kubrikoCreator.commands.actorTypes.DiscardChangesMadeByHand
import com.pandulapeter.kubrikoCreator.commands.actorTypes.EditBlock
import com.pandulapeter.kubrikoCreator.commands.actorTypes.EditParameter
import com.pandulapeter.kubrikoCreator.commands.actorTypes.EditProperty
import com.pandulapeter.kubrikoCreator.commands.actorTypes.InsertEvent
import com.pandulapeter.kubrikoCreator.commands.actorTypes.MoveBlock
import com.pandulapeter.kubrikoCreator.commands.actorTypes.MoveEvent
import com.pandulapeter.kubrikoCreator.commands.actorTypes.MoveRule
import com.pandulapeter.kubrikoCreator.commands.actorTypes.MoveState
import com.pandulapeter.kubrikoCreator.commands.actorTypes.RemoveEvent
import com.pandulapeter.kubrikoCreator.commands.actorTypes.RemoveParameter
import com.pandulapeter.kubrikoCreator.commands.actorTypes.RemoveProperty
import com.pandulapeter.kubrikoCreator.commands.actorTypes.RenameActorType
import com.pandulapeter.kubrikoCreator.commands.actorTypes.RenameCustomBlock
import com.pandulapeter.kubrikoCreator.commands.actorTypes.RenameRoutine
import com.pandulapeter.kubrikoCreator.commands.actorTypes.RenameState
import com.pandulapeter.kubrikoCreator.commands.actorTypes.RenameTimer
import com.pandulapeter.kubrikoCreator.commands.actorTypes.ReplaceBlocks
import com.pandulapeter.kubrikoCreator.commands.actorTypes.SetAppearance
import com.pandulapeter.kubrikoCreator.commands.actorTypes.SetCarriedActor
import com.pandulapeter.kubrikoCreator.commands.actorTypes.SetCustomBlockDetails
import com.pandulapeter.kubrikoCreator.commands.actorTypes.SetCustomBlockKotlinBody
import com.pandulapeter.kubrikoCreator.commands.actorTypes.SetEventCustomEvent
import com.pandulapeter.kubrikoCreator.commands.actorTypes.SetEventKey
import com.pandulapeter.kubrikoCreator.commands.actorTypes.SetEventOtherActorType
import com.pandulapeter.kubrikoCreator.commands.actorTypes.SetEventState
import com.pandulapeter.kubrikoCreator.commands.actorTypes.SetEventTimer
import com.pandulapeter.kubrikoCreator.commands.actorTypes.SetInteracts
import com.pandulapeter.kubrikoCreator.commands.actorTypes.SetLocalValue
import com.pandulapeter.kubrikoCreator.commands.actorTypes.SetMovement
import com.pandulapeter.kubrikoCreator.commands.actorTypes.SetOnlyParent
import com.pandulapeter.kubrikoCreator.commands.actorTypes.SetParent
import com.pandulapeter.kubrikoCreator.commands.actorTypes.SetRuleGroup
import com.pandulapeter.kubrikoCreator.commands.asOneStep
import com.pandulapeter.kubrikoCreator.commands.managerTypes.AddText
import com.pandulapeter.kubrikoCreator.commands.managerTypes.CreateComposable
import com.pandulapeter.kubrikoCreator.commands.managerTypes.DeleteManagerType
import com.pandulapeter.kubrikoCreator.commands.managerTypes.EditText
import com.pandulapeter.kubrikoCreator.commands.managerTypes.RemoveText
import com.pandulapeter.kubrikoCreator.commands.managerTypes.RenameManagerType
import com.pandulapeter.kubrikoCreator.commands.managerTypes.SetComposable
import com.pandulapeter.kubrikoCreator.commands.managerTypes.SetKotlinUi
import com.pandulapeter.kubrikoCreator.commands.project.SetDescription
import com.pandulapeter.kubrikoCreator.commands.resources.SetSpriteSheet
import com.pandulapeter.kubrikoCreator.sprites.SpriteSheet
import com.pandulapeter.kubrikoCreator.ui.components.TypedEdits

/**
 * The commands the type editor of the type [shownDefinition] returns dispatches through [onCommand], one function per
 * thing it changes. [onCommand] calls its `onSuccess` once the command was applied, never when it was rejected. Renames
 * go through [onCommandIfValid] instead, which returns why one was rejected, so the field typed into can say it.
 */
internal class BlockTypeEditorActions(
    private val shownDefinition: () -> BlockTypeDefinition,
    private val onCommand: (Invocation<*>, onSuccess: () -> Unit) -> Unit,
    private val onCommandIfValid: (Invocation<*>) -> Rejection?,
) {
    constructor(
        definition: BlockTypeDefinition,
        onCommand: (Invocation<*>, onSuccess: () -> Unit) -> Unit,
        onCommandIfValid: (Invocation<*>) -> Rejection?,
    ) : this({ definition }, onCommand, onCommandIfValid)

    private val definition get() = shownDefinition()
    private val name get() = definition.name

    private fun dispatch(invocation: Invocation<*>, onSuccess: () -> Unit = {}) = onCommand(invocation, onSuccess)

    /**
     * [this] change, which names the Events at [events] and the Blocks at [blocks] of them by their indices, made only if the
     * type still has there what it is shown with.
     */
    private fun <I> Invocation<I>.of(events: Set<Int>, blocks: Map<Int, Set<Int>> = emptyMap()) = copy(expected = ExpectedPlaces(definition, events, blocks))

    private fun <I> Invocation<I>.of(eventIndex: Int, blocks: Set<Int> = emptySet()) = of(setOf(eventIndex), mapOf(eventIndex to blocks))

    private fun <I> Invocation<I>.ofText(index: Int) = copy(expected = ExpectedPlaces(definition, texts = setOf(index)))

    fun delete() = when (definition) {
        is ActorTypeDefinition -> dispatch(Invocation(DeleteActorType, DeleteActorType.Input(name)))
        is ManagerTypeDefinition -> dispatch(Invocation(DeleteManagerType, DeleteManagerType.Input(name)))
    }

    fun setOnlyParent(isOnlyParent: Boolean) = dispatch(Invocation(SetOnlyParent, SetOnlyParent.Input(name, isOnlyParent)))

    fun setParent(parent: String?) = dispatch(Invocation(SetParent, SetParent.Input(name, parent)))

    fun setDescription(description: String) = dispatch(Invocation(SetDescription, SetDescription.Input(type = name, description = description)))

    fun discardChangesMadeByHand() = dispatch(Invocation(DiscardChangesMadeByHand, DiscardChangesMadeByHand.Input(name)))

    /**
     * Asks to convert the Actor type to code, which shows what that changes before anything is changed.
     */
    fun convertToCode() = dispatch(Invocation(ConvertToCode, ConvertToCode.Input(name)))

    fun setAppearance(input: SetAppearance.Input) = dispatch(Invocation(SetAppearance, input.copy(isTyped = TypedEdits.isTyping)))

    fun setMovement(input: SetMovement.Input) = dispatch(Invocation(SetMovement, input))

    fun setInteracts(input: SetInteracts.Input) = dispatch(Invocation(SetInteracts, input))

    /**
     * Cuts the sprite at [path] into frames, or shows it whole for null, and gives the type the [newSize] of what it is then
     * drawn as, if there is one, as one step.
     */
    fun setSpriteSheet(path: String, sheet: SpriteSheet?, newSize: Pair<Float, Float>?) = dispatch(
        asOneStep(
            listOfNotNull(
                Invocation(SetSpriteSheet, SetSpriteSheet.Input(path, sheet)),
                newSize?.let { (width, height) -> Invocation(SetAppearance, SetAppearance.Input(name, width = width, height = height, isTyped = false)) },
            ),
        ),
    )

    fun addProperty(property: PropertyDefinition) = dispatch(Invocation(AddProperty, AddProperty.Input(name, property)))

    fun rename(newName: String): Rejection? = onCommandIfValid(
        when (definition) {
            is ActorTypeDefinition -> Invocation(RenameActorType, RenameActorType.Input(name, newName))
            is ManagerTypeDefinition -> Invocation(RenameManagerType, RenameManagerType.Input(name, newName))
        },
    )

    fun editProperty(propertyName: String, property: PropertyDefinition) = dispatch(Invocation(EditProperty, EditProperty.Input(name, propertyName, property, isTyped = TypedEdits.isTyping)))

    fun renameProperty(propertyName: String, property: PropertyDefinition): Rejection? = onCommandIfValid(Invocation(EditProperty, EditProperty.Input(name, propertyName, property)))

    fun removeProperty(propertyName: String) = dispatch(Invocation(RemoveProperty, RemoveProperty.Input(name, propertyName)))

    fun addText() = dispatch(Invocation(AddText, AddText.Input(name, ScreenTextDefinition.defaultFor(definition.properties))))

    fun editText(index: Int, text: ScreenTextDefinition) = dispatch(Invocation(EditText, EditText.Input(name, index, text, isTyped = TypedEdits.isTyping)).ofText(index))

    fun removeText(index: Int) = dispatch(Invocation(RemoveText, RemoveText.Input(name, index)).ofText(index))

    fun setKotlinUi(code: String) = dispatch(Invocation(SetKotlinUi, SetKotlinUi.Input(name, code)))

    fun createComposable() = dispatch(Invocation(CreateComposable, CreateComposable.Input(name)))

    fun removeComposable() = dispatch(Invocation(SetComposable, SetComposable.Input(name, "")))

    /**
     * Adds an Event of [type], which first runs the parent's if it takes the place of one.
     */
    fun addEvent(type: EventType, customEvent: String? = null, onAdded: () -> Unit) = dispatch(Invocation(AddEvent, AddEvent.Input(name, type, customEvent = customEvent, runsParentEvent = true)), onAdded)

    /**
     * Adds an Event of [type], a custom Block's giving back [result], with [blocks] in it, as one step. If it takes the place
     * of one of the parent's, it runs that one before them.
     */
    fun addEventWith(type: EventType, result: CustomBlockResult?, blocks: List<BlockDefinition>, onAdded: () -> Unit) =
        dispatch(Invocation(AddEvent, AddEvent.Input(name, type, result = result, blocks = blocks, runsParentEvent = true)), onAdded)

    fun overrideEvent(event: EventDefinition, onAdded: () -> Unit) = dispatch(
        Invocation(
            AddEvent,
            AddEvent.Input(
                actorType = name,
                type = event.type,
                key = event.key,
                otherActorType = event.otherActorType,
                customEvent = event.customEvent,
                timer = event.timer,
                state = event.state,
                group = event.group,
                routine = event.routine,
                name = event.name,
                customBlockDescription = event.description,
                parameters = event.parameters,
                result = event.result,
                blocks = listOf(BlockDefinition.RunParentEvent),
            ),
        ),
        onAdded,
    )

    /**
     * Adds a copy of [event] at [index], returning why it can't be added.
     */
    fun insertEvent(event: EventDefinition, index: Int): Rejection? = onCommandIfValid(Invocation(InsertEvent, InsertEvent.Input(name, index, event)).of(placeBefore(index)))

    fun moveEvent(index: Int, targetIndex: Int) = dispatch(Invocation(MoveEvent, MoveEvent.Input(name, index, targetIndex)).of(placesPassed(index, targetIndex)))

    /**
     * Removes the Event at [index]; a custom Block that is the type's own (not replacing an inherited one, which then
     * comes back) is deleted with its calls instead, after the confirmation every delete waits for.
     */
    fun removeEvent(index: Int, scope: BlockScope) {
        val customBlock = definition.events.getOrNull(index)?.takeIf { it.type.isCustomBlock }?.name
        val signature = customBlock?.let { name -> scope.customBlocks.firstOrNull { it.name == name } }
        if (signature != null && signature.owner == name && !signature.replacesInherited && definition.customBlocks.count { it.name == customBlock } == 1) {
            dispatch(Invocation(DeleteCustomBlock, DeleteCustomBlock.Input(name, customBlock)))
        } else {
            dispatch(Invocation(RemoveEvent, RemoveEvent.Input(name, index)).of(index))
        }
    }

    fun renameCustomBlock(oldName: String, newName: String): Rejection? = onCommandIfValid(Invocation(RenameCustomBlock, RenameCustomBlock.Input(name, oldName, newName)))

    fun setCustomBlockDescription(customBlock: String, description: String) =
        dispatch(Invocation(SetCustomBlockDetails, SetCustomBlockDetails.Input(name, customBlock, description = description)))

    /**
     * Sets what the custom Block's calls read as, unless it names what isn't a parameter, which it says why instead.
     */
    fun setCustomBlockSentence(customBlock: String, sentence: String): Rejection? =
        onCommandIfValid(Invocation(SetCustomBlockDetails, SetCustomBlockDetails.Input(name, customBlock, sentence = sentence)))

    fun setCustomBlockCategory(customBlock: String, category: String): Rejection? =
        onCommandIfValid(Invocation(SetCustomBlockDetails, SetCustomBlockDetails.Input(name, customBlock, category = category)))

    fun setCustomBlockResult(customBlock: String, result: CustomBlockResult?): Rejection? = onCommandIfValid(
        Invocation(SetCustomBlockDetails, SetCustomBlockDetails.Input(name, customBlock, result = SetCustomBlockDetails.ResultChoice.of(result))),
    )

    fun setCustomBlockKotlinBody(customBlock: String, isKotlin: Boolean): Rejection? =
        onCommandIfValid(Invocation(SetCustomBlockKotlinBody, SetCustomBlockKotlinBody.Input(name, customBlock, isKotlin)))

    fun setCustomBlockIcon(customBlock: String, icon: CustomBlockIcon) =
        dispatch(Invocation(SetCustomBlockDetails, SetCustomBlockDetails.Input(name, customBlock, icon = icon)))

    fun addParameter(customBlock: String, parameter: PropertyDefinition) = dispatch(Invocation(AddParameter, AddParameter.Input(name, customBlock, parameter)))

    fun editParameter(customBlock: String, parameter: String, newParameter: PropertyDefinition) =
        dispatch(Invocation(EditParameter, EditParameter.Input(name, customBlock, parameter, newParameter, isTyped = TypedEdits.isTyping)))

    fun renameParameter(customBlock: String, parameter: PropertyDefinition, newName: String): Rejection? =
        onCommandIfValid(Invocation(EditParameter, EditParameter.Input(name, customBlock, parameter.name, parameter.withName(newName))))

    fun addLocalValue(eventIndex: Int, local: PropertyDefinition) = dispatch(Invocation(SetLocalValue, SetLocalValue.Input(name, eventIndex, value = local)).of(eventIndex))

    fun editLocalValue(eventIndex: Int, local: String, newLocal: PropertyDefinition) =
        dispatch(Invocation(SetLocalValue, SetLocalValue.Input(name, eventIndex, local, newLocal, isTyped = TypedEdits.isTyping)).of(eventIndex))

    fun renameLocalValue(eventIndex: Int, local: PropertyDefinition, newName: String): Rejection? =
        onCommandIfValid(Invocation(SetLocalValue, SetLocalValue.Input(name, eventIndex, local.name, local.withName(newName))).of(eventIndex))

    fun removeLocalValue(eventIndex: Int, local: String) = dispatch(Invocation(SetLocalValue, SetLocalValue.Input(name, eventIndex, local)).of(eventIndex))

    fun removeParameter(customBlock: String, parameter: String) = dispatch(Invocation(RemoveParameter, RemoveParameter.Input(name, customBlock, parameter)))

    fun setEventKey(eventIndex: Int, key: KeyChoice) = dispatch(Invocation(SetEventKey, SetEventKey.Input(name, eventIndex, key)).of(eventIndex))

    fun setEventTimer(eventIndex: Int, timer: String) = dispatch(Invocation(SetEventTimer, SetEventTimer.Input(name, eventIndex, timer)).of(eventIndex))

    fun setEventOtherActorType(eventIndex: Int, other: String) = dispatch(
        Invocation(SetEventOtherActorType, SetEventOtherActorType.Input(name, eventIndex, other)).of(eventIndex),
    )

    fun setEventCustomEvent(eventIndex: Int, customEvent: String) = dispatch(Invocation(SetEventCustomEvent, SetEventCustomEvent.Input(name, eventIndex, customEvent)).of(eventIndex))

    fun renameTimer(oldName: String, newName: String) = dispatch(Invocation(RenameTimer, RenameTimer.Input(name, oldName, newName)))

    fun deleteTimer(timer: String) = dispatch(Invocation(DeleteTimer, DeleteTimer.Input(name, timer)))

    fun renameRoutine(oldName: String, newName: String) = dispatch(Invocation(RenameRoutine, RenameRoutine.Input(name, oldName, newName)))

    fun setEventState(eventIndex: Int, state: String?) = dispatch(Invocation(SetEventState, SetEventState.Input(name, eventIndex, state)).of(eventIndex))

    fun setRuleGroup(eventIndex: Int, group: String?): Rejection? = onCommandIfValid(Invocation(SetRuleGroup, SetRuleGroup.Input(name, eventIndex, group)).of(eventIndex))

    fun moveRule(eventIndex: Int, blockIndex: Int, targetEventIndex: Int, targetBlockIndex: Int, isAfter: Boolean) = dispatch(
        Invocation(MoveRule, MoveRule.Input(name, eventIndex, blockIndex, targetEventIndex, targetBlockIndex, isAfter))
            .of(setOf(eventIndex, targetEventIndex), placesIn(eventIndex, setOf(blockIndex), targetEventIndex, setOf(targetBlockIndex))),
    )

    fun addState(state: String) = dispatch(Invocation(AddState, AddState.Input(name, state)))

    fun renameState(oldName: String, newName: String) = dispatch(Invocation(RenameState, RenameState.Input(name, oldName, newName)))

    /**
     * Moves the [state] to [index], past the ones that are shown between.
     */
    fun moveState(state: String, index: Int) {
        val passed = placesPassed((definition as? ActorTypeDefinition)?.states.orEmpty().indexOf(state), index)
        dispatch(Invocation(MoveState, MoveState.Input(name, state, index)).copy(expected = ExpectedPlaces(definition, states = passed)))
    }

    fun deleteState(state: String) = dispatch(Invocation(DeleteState, DeleteState.Input(name, state)))

    fun setCarriedActor(state: String, actorType: String?, carriedName: String) = dispatch(Invocation(SetCarriedActor, SetCarriedActor.Input(name, state, carriedName, actorType)))

    /**
     * Adds [block] at [gap], or last; a Block that opens a section comes with its end Block, as one step, so what is
     * added after it goes inside its section.
     */
    fun addBlock(eventIndex: Int, block: BlockDefinition, gap: Int? = null, onSuccess: () -> Unit = {}) {
        if (definition.events.getOrNull(eventIndex) != null && block.opensSection) {
            addBlocks(eventIndex, block.withItsEnd(), gap, onSuccess)
        } else {
            dispatch(Invocation(AddBlock, AddBlock.Input(name, eventIndex, block, index = gap)).of(eventIndex, gap?.let(::placeBefore).orEmpty()), onSuccess)
        }
    }

    /**
     * Adds [blocks] to the Event at [eventIndex] at [gap], or last, as one step.
     */
    fun addBlocks(eventIndex: Int, blocks: List<BlockDefinition>, gap: Int? = null, onSuccess: () -> Unit = {}) {
        val event = definition.events.getOrNull(eventIndex) ?: return
        val index = gap ?: event.blocks.size
        dispatch(Invocation(ReplaceBlocks, ReplaceBlocks.Input(name, eventIndex, index, blocks = blocks)).of(eventIndex, placeBefore(index)), onSuccess)
    }

    fun moveBlock(eventIndex: Int, index: Int, gap: Int) {
        moveTarget(index, gap)?.let { dispatch(Invocation(MoveBlock, MoveBlock.Input(name, eventIndex, index, it)).of(eventIndex, placesPassed(index, it))) }
    }

    /**
     * Moves the Block at [index], with its section, into the Event at [targetEventIndex], at [gap] or last.
     */
    fun moveBlockToEvent(eventIndex: Int, index: Int, targetEventIndex: Int, gap: Int? = null, onSuccess: () -> Unit = {}) {
        val target = definition.events.getOrNull(targetEventIndex) ?: return
        val targetIndex = gap ?: target.blocks.size
        dispatch(
            Invocation(MoveBlock, MoveBlock.Input(name, eventIndex, index, targetIndex, targetEventIndex))
                .of(setOf(eventIndex, targetEventIndex), placesIn(eventIndex, setOf(index), targetEventIndex, placeBefore(targetIndex))),
            onSuccess,
        )
    }

    fun editBlock(eventIndex: Int, blockIndex: Int, block: BlockDefinition) = dispatch(Invocation(EditBlock, EditBlock.Input(name, eventIndex, blockIndex, block, isTyped = TypedEdits.isTyping)).of(eventIndex, setOf(blockIndex)))

    /**
     * What the keys and menus do to the Blocks of the Event at [eventIndex], as [currentDefinition] has them now.
     */
    fun rangeActions(eventIndex: Int, currentDefinition: () -> BlockTypeDefinition?) = BlockRangeActions(eventIndex, currentDefinition, onCommandIfValid)

    private fun placesPassed(index: Int, targetIndex: Int) = (minOf(index, targetIndex)..maxOf(index, targetIndex)).toSet()

    /**
     * The [blocks] of the Event at [eventIndex] and the [targetBlocks] of the one at [targetEventIndex], which may be the same.
     */
    private fun placesIn(eventIndex: Int, blocks: Set<Int>, targetEventIndex: Int, targetBlocks: Set<Int>) =
        if (eventIndex == targetEventIndex) mapOf(eventIndex to blocks + targetBlocks) else mapOf(eventIndex to blocks, targetEventIndex to targetBlocks)
}

/**
 * The [BlockTypeEditorActions] of the editor showing [definition], one for as long as the editor is shown, acting on the
 * latest [definition] through the latest [onCommand] and [onCommandIfValid], so that an edit doesn't hand every row
 * new callbacks.
 */
@Composable
internal fun rememberBlockTypeEditorActions(
    definition: BlockTypeDefinition,
    onCommand: (Invocation<*>, onSuccess: () -> Unit) -> Unit,
    onCommandIfValid: (Invocation<*>) -> Rejection?,
): BlockTypeEditorActions {
    val currentDefinition by rememberUpdatedState(definition)
    val currentOnCommand by rememberUpdatedState(onCommand)
    val currentOnCommandIfValid by rememberUpdatedState(onCommandIfValid)
    return remember { BlockTypeEditorActions({ currentDefinition }, { invocation, onSuccess -> currentOnCommand(invocation, onSuccess) }, { currentOnCommandIfValid(it) }) }
}
