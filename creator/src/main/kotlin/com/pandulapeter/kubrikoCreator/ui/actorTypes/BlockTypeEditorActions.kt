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
import com.pandulapeter.kubrikoCreator.actors.BlockKind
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
import com.pandulapeter.kubrikoCreator.actors.blockKey
import com.pandulapeter.kubrikoCreator.actors.customBlocks
import com.pandulapeter.kubrikoCreator.actors.eventKey
import com.pandulapeter.kubrikoCreator.actors.opensSection
import com.pandulapeter.kubrikoCreator.actors.textKey
import com.pandulapeter.kubrikoCreator.commands.Asked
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
import com.pandulapeter.kubrikoCreator.commands.actorTypes.InsertWritten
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
import com.pandulapeter.kubrikoCreator.commands.actorTypes.WrittenPage
import com.pandulapeter.kubrikoCreator.commands.asOneStep
import com.pandulapeter.kubrikoCreator.commands.conversations.DeleteConversation
import com.pandulapeter.kubrikoCreator.commands.conversations.RenameConversation
import com.pandulapeter.kubrikoCreator.commands.conversations.SetConversationDescription
import com.pandulapeter.kubrikoCreator.commands.managerTypes.AddText
import com.pandulapeter.kubrikoCreator.commands.managerTypes.CreateComposable
import com.pandulapeter.kubrikoCreator.commands.managerTypes.DeleteManagerType
import com.pandulapeter.kubrikoCreator.commands.managerTypes.EditText
import com.pandulapeter.kubrikoCreator.commands.managerTypes.RemoveText
import com.pandulapeter.kubrikoCreator.commands.managerTypes.RenameManagerType
import com.pandulapeter.kubrikoCreator.commands.managerTypes.SetComposable
import com.pandulapeter.kubrikoCreator.commands.managerTypes.SetKotlinUi
import com.pandulapeter.kubrikoCreator.commands.managerTypes.SetManagerSaved
import com.pandulapeter.kubrikoCreator.commands.myBlocks.CallMyBlock
import com.pandulapeter.kubrikoCreator.commands.project.SetDescription
import com.pandulapeter.kubrikoCreator.commands.resources.SetSpriteSheet
import com.pandulapeter.kubrikoCreator.commands.storylines.DeleteBeat
import com.pandulapeter.kubrikoCreator.commands.storylines.RenameBeat
import com.pandulapeter.kubrikoCreator.commands.storylines.SetBeatPage
import com.pandulapeter.kubrikoCreator.commands.storylines.SetBeatTexts
import com.pandulapeter.kubrikoCreator.sprites.SpriteSheet
import com.pandulapeter.kubrikoCreator.ui.components.TypedEdits

/**
 * The commands the type editor dispatches through [onCommand] while it shows [definition], one function per thing it
 * changes. [onCommand] calls its `onSuccess` once the command was applied, never when it was rejected. Renames go through
 * [onCommandIfValid] instead, which returns why one was rejected, so the field typed into can say it. A change refused
 * only once its turn came is kept in [refusedEdits].
 *
 * Every index is one in [definition], so what hands one out has to keep the actions it was composed with.
 */
internal class BlockTypeEditorActions(
    private val definition: BlockTypeDefinition,
    private val onCommand: (Invocation<*>, onSuccess: () -> Unit) -> Unit,
    private val onCommandIfValid: (Invocation<*>) -> Rejection?,
    val refusedEdits: RefusedEdits = RefusedEdits(),
) {
    val name get() = definition.name

    val events get() = definition.events

    private fun dispatch(invocation: Invocation<*>, onSuccess: () -> Unit = {}) = onCommand(invocation, onSuccess)

    /**
     * What was asked for in [area] of the type shown, whatever it was called then, and refused later.
     */
    fun refusedIn(area: EditorArea) = refusedEdits.of(definition, area)

    /**
     * [this] change, asked for in [area] while [definition] is shown there.
     *
     * @param thing What of the type it changes.
     * @param typed What was typed for it, if it was.
     */
    private fun <I> Invocation<I>.askedIn(
        area: EditorArea,
        thing: EditedThing? = null,
        typed: String? = TypedEdits.current?.text,
        onRefused: () -> Unit = {},
    ): Invocation<I> {
        val field = TypedEdits.current?.field
        return copy(
            asked = Asked(definition, field, onMade = { refusedEdits.onMade(definition, area, EditSubject(command.commandName(input), thing?.key, field)) }) { refused ->
                refusedEdits.add(RefusedEdit(area, definition, refused, thing, field, typed?.ifBlank { null }))
                onRefused()
            },
        )
    }

    private fun eventAt(index: Int) = definition.events.getOrNull(index)?.let { EditedThing.Titled(it.type.title, definition.eventKey(index) ?: index) }

    fun delete() = when (definition) {
        is ActorTypeDefinition -> dispatch(Invocation(DeleteActorType, DeleteActorType.Input(name)))
        is ManagerTypeDefinition -> dispatch(Invocation(DeleteManagerType, DeleteManagerType.Input(name)))
    }

    fun setOnlyParent(isOnlyParent: Boolean) = dispatch(Invocation(SetOnlyParent, SetOnlyParent.Input(name, isOnlyParent)).askedIn(EditorArea.DETAILS))

    fun setParent(parent: String?) = dispatch(Invocation(SetParent, SetParent.Input(name, parent)).askedIn(EditorArea.DETAILS))

    fun setDescription(description: String) = dispatch(Invocation(SetDescription, SetDescription.Input(type = name, description = description)).askedIn(EditorArea.DETAILS, typed = description))

    fun discardChangesMadeByHand() = dispatch(Invocation(DiscardChangesMadeByHand, DiscardChangesMadeByHand.Input(name)))

    /**
     * Asks to convert the Actor type to code, which shows what that changes before anything is changed.
     */
    fun convertToCode() = dispatch(Invocation(ConvertToCode, ConvertToCode.Input(name)))

    fun setAppearance(input: SetAppearance.Input) = dispatch(Invocation(SetAppearance, input.copy(isTyped = TypedEdits.isTyping)).askedIn(EditorArea.DETAILS))

    fun setMovement(input: SetMovement.Input) = dispatch(Invocation(SetMovement, input).askedIn(EditorArea.DETAILS))

    fun setInteracts(input: SetInteracts.Input) = dispatch(Invocation(SetInteracts, input).askedIn(EditorArea.DETAILS))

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
        ).askedIn(EditorArea.DETAILS),
    )

    fun addProperty(property: PropertyDefinition) = dispatch(Invocation(AddProperty, AddProperty.Input(name, property)).askedIn(EditorArea.DETAILS))

    fun rename(newName: String): Rejection? = onCommandIfValid(
        when (definition) {
            is ActorTypeDefinition -> Invocation(RenameActorType, RenameActorType.Input(name, newName)).askedIn(EditorArea.DETAILS, typed = newName)
            is ManagerTypeDefinition -> Invocation(RenameManagerType, RenameManagerType.Input(name, newName)).askedIn(EditorArea.DETAILS, typed = newName)
        },
    )

    fun editProperty(propertyName: String, property: PropertyDefinition) = dispatch(
        Invocation(EditProperty, EditProperty.Input(name, propertyName, property, isTyped = TypedEdits.isTyping))
            .askedIn(EditorArea.DETAILS, EditedThing.Named(propertyName)),
    )

    fun renameProperty(propertyName: String, property: PropertyDefinition): Rejection? = onCommandIfValid(
        Invocation(EditProperty, EditProperty.Input(name, propertyName, property)).askedIn(EditorArea.DETAILS, EditedThing.Named(propertyName), typed = property.name),
    )

    fun removeProperty(propertyName: String) = dispatch(Invocation(RemoveProperty, RemoveProperty.Input(name, propertyName)).askedIn(EditorArea.DETAILS, EditedThing.Named(propertyName)))

    fun addText() = dispatch(Invocation(AddText, AddText.Input(name, ScreenTextDefinition.defaultFor(definition.properties))).askedIn(EditorArea.DETAILS))

    fun editText(index: Int, text: ScreenTextDefinition) = dispatch(
        Invocation(EditText, EditText.Input(name, index, text, isTyped = TypedEdits.isTyping))
            .askedIn(EditorArea.DETAILS, textAt(index)),
    )

    private fun textAt(index: Int) = (definition as? ManagerTypeDefinition)?.let { type -> type.texts.getOrNull(index)?.let { EditedThing.Named(it.text, type.textKey(index) ?: index) } }

    fun removeText(index: Int) = dispatch(Invocation(RemoveText, RemoveText.Input(name, index)).askedIn(EditorArea.DETAILS, textAt(index)))

    fun setKotlinUi(code: String) = dispatch(Invocation(SetKotlinUi, SetKotlinUi.Input(name, code)).askedIn(EditorArea.DETAILS, typed = code))

    fun keepKotlinUi(code: String) = refusedEdits.addCode(definition, EditorArea.DETAILS, SetKotlinUi.name, thing = null, code)

    fun createComposable() = dispatch(Invocation(CreateComposable, CreateComposable.Input(name)).askedIn(EditorArea.DETAILS))

    fun setSaved(isSaved: Boolean) = dispatch(Invocation(SetManagerSaved, SetManagerSaved.Input(name, isSaved)).askedIn(EditorArea.DETAILS))

    fun removeComposable() = dispatch(Invocation(SetComposable, SetComposable.Input(name, "")).askedIn(EditorArea.DETAILS))

    /**
     * Adds an Event of [type], which first runs the parent's if it takes the place of one.
     */
    fun addEvent(type: EventType, customEvent: String? = null, onAdded: () -> Unit) = dispatch(Invocation(AddEvent, AddEvent.Input(name, type, customEvent = customEvent, runsParentEvent = true)).askedIn(EditorArea.EVENTS), onAdded)

    /**
     * Adds an Event of [type], a custom Block's giving back [result], with [blocks] in it, as one step. If it takes the place
     * of one of the parent's, it runs that one before them. One of the user's own Blocks, which only a routine is added for, is
     * copied into the project with it.
     */
    fun addEventWith(type: EventType, result: CustomBlockResult?, blocks: List<BlockDefinition>, onAdded: () -> Unit) {
        val myBlock = (blocks.singleOrNull() as? BlockDefinition.CallBlock)?.takeIf { it.isOfMyBlock }
        val adding = if (myBlock == null) Invocation(AddEvent, AddEvent.Input(name, type, result = result, blocks = blocks, runsParentEvent = true)) else Invocation(CallMyBlock, CallMyBlock.Input(name, eventIndex = null, myBlock.block))
        dispatch(adding.askedIn(EditorArea.EVENTS), onAdded)
    }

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
                description = event.description,
                parameters = event.parameters,
                result = event.result,
                blocks = listOf(BlockDefinition.RunParentEvent),
            ),
        ).askedIn(EditorArea.EVENTS),
        onAdded,
    )

    /**
     * Adds a copy of [event] at [index], returning why it can't be added, or telling [onRefused] that it wasn't once its turn
     * came.
     */
    fun insertEvent(event: EventDefinition, index: Int, onRefused: () -> Unit = {}): Rejection? =
        onCommandIfValid(Invocation(InsertEvent, InsertEvent.Input(name, index, event)).askedIn(EditorArea.EVENTS, EditedThing.Titled(event.type.title, event), onRefused = onRefused))

    fun moveEvent(index: Int, targetIndex: Int) = dispatch(Invocation(MoveEvent, MoveEvent.Input(name, index, targetIndex)).askedIn(EditorArea.EVENTS, eventAt(index)))

    /**
     * Removes the Event at [index]; a custom Block that is the type's own (not replacing an inherited one, which then
     * comes back) a conversation, and a beat are deleted with what calls, starts, or goes on with them instead, after the confirmation every delete waits for.
     */
    fun removeEvent(index: Int, scope: BlockScope) {
        val customBlock = definition.events.getOrNull(index)?.takeIf { it.type.isCustomBlock }?.name
        val conversation = definition.events.getOrNull(index)?.takeIf { it.type == EventType.CONVERSATION }?.name
        val beat = definition.events.getOrNull(index)?.trigger?.beat
        val signature = customBlock?.let { name -> scope.customBlocks.firstOrNull { it.name == name } }
        if (signature != null && signature.owner == name && !signature.replacesInherited && definition.customBlocks.count { it.name == customBlock } == 1) {
            dispatch(Invocation(DeleteCustomBlock, DeleteCustomBlock.Input(name, customBlock)).askedIn(EditorArea.EVENTS, EditedThing.Named(customBlock)))
        } else if (conversation != null) {
            dispatch(Invocation(DeleteConversation, DeleteConversation.Input(conversation)).askedIn(EditorArea.EVENTS, EditedThing.Named(conversation)))
        } else if (beat != null) {
            dispatch(Invocation(DeleteBeat, DeleteBeat.Input(beat)).askedIn(EditorArea.EVENTS, EditedThing.Named(beat)))
        } else {
            dispatch(Invocation(RemoveEvent, RemoveEvent.Input(name, index)).askedIn(EditorArea.EVENTS, eventAt(index)))
        }
    }

    fun renameCustomBlock(oldName: String, newName: String): Rejection? = onCommandIfValid(Invocation(RenameCustomBlock, RenameCustomBlock.Input(name, oldName, newName)).askedIn(EditorArea.BLOCKS, EditedThing.Named(oldName), typed = newName))

    fun renameConversation(oldName: String, newName: String): Rejection? =
        onCommandIfValid(Invocation(RenameConversation, RenameConversation.Input(oldName, newName)).askedIn(EditorArea.BLOCKS, EditedThing.Named(oldName), typed = newName))

    fun renameBeat(oldName: String, newName: String): Rejection? =
        onCommandIfValid(Invocation(RenameBeat, RenameBeat.Input(oldName, newName)).askedIn(EditorArea.BLOCKS, EditedThing.Named(oldName), typed = newName))

    fun setBeatTexts(beat: String, description: String? = null, journal: String? = null) =
        dispatch(Invocation(SetBeatTexts, SetBeatTexts.Input(beat, description, journal)).askedIn(EditorArea.BLOCKS, EditedThing.Named(beat), typed = description ?: journal))

    fun setBeatPage(beat: String, page: String?) =
        dispatch(Invocation(SetBeatPage, SetBeatPage.Input(beat, page)).askedIn(EditorArea.BLOCKS, EditedThing.Named(beat)))

    fun setConversationDescription(conversation: String, description: String) =
        dispatch(Invocation(SetConversationDescription, SetConversationDescription.Input(conversation, description)).askedIn(EditorArea.BLOCKS, EditedThing.Named(conversation), typed = description))

    fun setCustomBlockDescription(customBlock: String, description: String) =
        dispatch(Invocation(SetCustomBlockDetails, SetCustomBlockDetails.Input(name, customBlock, description = description)).askedIn(EditorArea.BLOCKS, EditedThing.Named(customBlock), typed = description))

    /**
     * Sets what the custom Block's calls read as, unless it names what isn't a parameter, which it says why instead.
     */
    fun setCustomBlockSentence(customBlock: String, sentence: String): Rejection? =
        onCommandIfValid(Invocation(SetCustomBlockDetails, SetCustomBlockDetails.Input(name, customBlock, sentence = sentence)).askedIn(EditorArea.BLOCKS, EditedThing.Named(customBlock), typed = sentence))

    fun setCustomBlockCategory(customBlock: String, category: String): Rejection? =
        onCommandIfValid(Invocation(SetCustomBlockDetails, SetCustomBlockDetails.Input(name, customBlock, category = category)).askedIn(EditorArea.BLOCKS, EditedThing.Named(customBlock), typed = category))

    fun setCustomBlockResult(customBlock: String, result: CustomBlockResult?): Rejection? = onCommandIfValid(
        Invocation(SetCustomBlockDetails, SetCustomBlockDetails.Input(name, customBlock, result = SetCustomBlockDetails.ResultChoice.of(result))).askedIn(EditorArea.BLOCKS, EditedThing.Named(customBlock)),
    )

    fun setCustomBlockOtherActor(customBlock: String, actorType: String): Rejection? =
        onCommandIfValid(Invocation(SetCustomBlockDetails, SetCustomBlockDetails.Input(name, customBlock, otherActorType = actorType)).askedIn(EditorArea.BLOCKS, EditedThing.Named(customBlock)))

    fun setCustomBlockKotlinBody(customBlock: String, isKotlin: Boolean): Rejection? =
        onCommandIfValid(Invocation(SetCustomBlockKotlinBody, SetCustomBlockKotlinBody.Input(name, customBlock, isKotlin)).askedIn(EditorArea.BLOCKS, EditedThing.Named(customBlock)))

    fun setCustomBlockIcon(customBlock: String, icon: CustomBlockIcon) =
        dispatch(Invocation(SetCustomBlockDetails, SetCustomBlockDetails.Input(name, customBlock, icon = icon)).askedIn(EditorArea.BLOCKS, EditedThing.Named(customBlock)))

    fun addParameter(customBlock: String, parameter: PropertyDefinition) = dispatch(Invocation(AddParameter, AddParameter.Input(name, customBlock, parameter)).askedIn(EditorArea.BLOCKS))

    fun editParameter(customBlock: String, parameter: String, newParameter: PropertyDefinition) =
        dispatch(
            Invocation(EditParameter, EditParameter.Input(name, customBlock, parameter, newParameter, isTyped = TypedEdits.isTyping))
                .askedIn(EditorArea.BLOCKS, EditedThing.Named(parameter)),
        )

    fun renameParameter(customBlock: String, parameter: PropertyDefinition, newName: String): Rejection? =
        onCommandIfValid(Invocation(EditParameter, EditParameter.Input(name, customBlock, parameter.name, parameter.withName(newName))).askedIn(EditorArea.BLOCKS, EditedThing.Named(parameter.name), typed = newName))

    fun addLocalValue(eventIndex: Int, local: PropertyDefinition) = dispatch(Invocation(SetLocalValue, SetLocalValue.Input(name, eventIndex, value = local)).askedIn(EditorArea.BLOCKS))

    fun editLocalValue(eventIndex: Int, local: String, newLocal: PropertyDefinition) =
        dispatch(
            Invocation(SetLocalValue, SetLocalValue.Input(name, eventIndex, local, newLocal, isTyped = TypedEdits.isTyping)).askedIn(
                area = EditorArea.BLOCKS,
                thing = localAt(eventIndex, local),
            ),
        )

    fun renameLocalValue(eventIndex: Int, local: PropertyDefinition, newName: String): Rejection? =
        onCommandIfValid(Invocation(SetLocalValue, SetLocalValue.Input(name, eventIndex, local.name, local.withName(newName))).askedIn(EditorArea.BLOCKS, localAt(eventIndex, local.name), typed = newName))

    private fun localAt(eventIndex: Int, local: String) = EditedThing.Named(local, (definition.eventKey(eventIndex) ?: eventIndex) to local)

    fun removeLocalValue(eventIndex: Int, local: String) = dispatch(Invocation(SetLocalValue, SetLocalValue.Input(name, eventIndex, local)).askedIn(EditorArea.BLOCKS, localAt(eventIndex, local)))

    fun removeParameter(customBlock: String, parameter: String) = dispatch(Invocation(RemoveParameter, RemoveParameter.Input(name, customBlock, parameter)).askedIn(EditorArea.BLOCKS, EditedThing.Named(parameter)))

    fun setEventKey(eventIndex: Int, key: KeyChoice) = dispatch(Invocation(SetEventKey, SetEventKey.Input(name, eventIndex, key)).askedIn(EditorArea.BLOCKS, eventAt(eventIndex)))

    fun setEventTimer(eventIndex: Int, timer: String) = dispatch(Invocation(SetEventTimer, SetEventTimer.Input(name, eventIndex, timer)).askedIn(EditorArea.BLOCKS, eventAt(eventIndex)))

    fun setEventOtherActorType(eventIndex: Int, other: String?) = dispatch(
        Invocation(SetEventOtherActorType, SetEventOtherActorType.Input(name, eventIndex, other)).askedIn(EditorArea.BLOCKS, eventAt(eventIndex)),
    )

    fun setEventCustomEvent(eventIndex: Int, customEvent: String) = dispatch(Invocation(SetEventCustomEvent, SetEventCustomEvent.Input(name, eventIndex, customEvent)).askedIn(EditorArea.BLOCKS, eventAt(eventIndex)))

    fun renameTimer(oldName: String, newName: String) = dispatch(Invocation(RenameTimer, RenameTimer.Input(name, oldName, newName)).askedIn(EditorArea.BLOCKS, EditedThing.Named(oldName), typed = newName))

    fun deleteTimer(timer: String) = dispatch(Invocation(DeleteTimer, DeleteTimer.Input(name, timer)).askedIn(EditorArea.BLOCKS, EditedThing.Named(timer)))

    fun renameRoutine(oldName: String, newName: String) = dispatch(Invocation(RenameRoutine, RenameRoutine.Input(name, oldName, newName)).askedIn(EditorArea.BLOCKS, EditedThing.Named(oldName), typed = newName))

    fun setEventState(eventIndex: Int, state: String?) = dispatch(Invocation(SetEventState, SetEventState.Input(name, eventIndex, state)).askedIn(EditorArea.BLOCKS, eventAt(eventIndex)))

    fun setRuleGroup(eventIndex: Int, group: String?): Rejection? = onCommandIfValid(Invocation(SetRuleGroup, SetRuleGroup.Input(name, eventIndex, group)).askedIn(EditorArea.BLOCKS, eventAt(eventIndex), typed = group))

    fun moveRule(eventIndex: Int, blockIndex: Int, targetEventIndex: Int, targetBlockIndex: Int, isAfter: Boolean) = dispatch(
        Invocation(MoveRule, MoveRule.Input(name, eventIndex, blockIndex, targetEventIndex, targetBlockIndex, isAfter)).askedIn(EditorArea.DETAILS),
    )

    fun addState(state: String) = dispatch(Invocation(AddState, AddState.Input(name, state)).askedIn(EditorArea.DETAILS, typed = state))

    fun renameState(oldName: String, newName: String) = dispatch(Invocation(RenameState, RenameState.Input(name, oldName, newName)).askedIn(EditorArea.DETAILS, EditedThing.Named(oldName), typed = newName))

    /**
     * Moves the [state] to [index], past the ones that are shown between.
     */
    fun moveState(state: String, index: Int) = dispatch(Invocation(MoveState, MoveState.Input(name, state, index)).askedIn(EditorArea.DETAILS, EditedThing.Named(state)))

    fun deleteState(state: String) = dispatch(Invocation(DeleteState, DeleteState.Input(name, state)).askedIn(EditorArea.DETAILS, EditedThing.Named(state)))

    fun setCarriedActor(state: String, actorType: String?, carriedName: String) = dispatch(Invocation(SetCarriedActor, SetCarriedActor.Input(name, state, carriedName, actorType)).askedIn(EditorArea.DETAILS))

    /**
     * Adds [block] at [gap], or last; a Block that opens a section comes with its end Block, as one step, so what is
     * added after it goes inside its section. One of the user's own Blocks is copied into the project with it.
     */
    fun addBlock(eventIndex: Int, block: BlockDefinition, gap: Int? = null, onSuccess: () -> Unit = {}) {
        if (definition.events.getOrNull(eventIndex) != null && block.opensSection) {
            addBlocks(eventIndex, block.withItsEnd(), gap, onSuccess)
        } else if (block is BlockDefinition.CallBlock && block.isOfMyBlock) {
            dispatch(Invocation(CallMyBlock, CallMyBlock.Input(name, eventIndex, block.block, index = gap)).askedIn(EditorArea.BLOCKS), onSuccess)
        } else {
            dispatch(Invocation(AddBlock, AddBlock.Input(name, eventIndex, block, index = gap)).askedIn(EditorArea.BLOCKS), onSuccess)
        }
    }

    /**
     * Adds [blocks] to the Event at [eventIndex] at [gap], or last, as one step.
     */
    fun addBlocks(eventIndex: Int, blocks: List<BlockDefinition>, gap: Int? = null, onSuccess: () -> Unit = {}) {
        val event = definition.events.getOrNull(eventIndex) ?: return
        val index = gap ?: event.blocks.size
        dispatch(Invocation(ReplaceBlocks, ReplaceBlocks.Input(name, eventIndex, index, blocks = blocks)).askedIn(EditorArea.BLOCKS), onSuccess)
    }

    /**
     * Adds [blocks] at [gap] of the Event at [eventIndex], and [events] after the others, as one step, or returns why they can't be.
     */
    fun insertWritten(eventIndex: Int?, gap: Int, blocks: List<BlockDefinition>, events: List<EventDefinition> = emptyList()): Rejection? =
        onCommandIfValid(Invocation(InsertWritten, InsertWritten.Input(name, eventIndex, gap, blocks, events)).askedIn(EditorArea.BLOCKS))

    /**
     * Adds what [page] was read as, with who joins the cast for it, its lines before the first heading at [place]: an Event's index,
     * and the gap among its Blocks.
     */
    fun insertPage(place: Pair<Int, Int>?, page: WrittenPage): Rejection? = onCommandIfValid(
        Invocation(
            InsertWritten,
            InsertWritten.Input(name, place?.first, place?.second ?: 0, if (place == null) emptyList() else page.blocks, page.events, page.newCast),
        ).askedIn(EditorArea.BLOCKS),
    )

    fun moveBlock(eventIndex: Int, index: Int, gap: Int) {
        moveTarget(index, gap)?.let { dispatch(Invocation(MoveBlock, MoveBlock.Input(name, eventIndex, index, it)).askedIn(EditorArea.BLOCKS, blockAt(eventIndex, index))) }
    }

    /**
     * Moves the Block at [index], with its section, into the Event at [targetEventIndex], at [gap] or last.
     */
    fun moveBlockToEvent(eventIndex: Int, index: Int, targetEventIndex: Int, gap: Int? = null, onSuccess: () -> Unit = {}) {
        val target = definition.events.getOrNull(targetEventIndex) ?: return
        val targetIndex = gap ?: target.blocks.size
        dispatch(Invocation(MoveBlock, MoveBlock.Input(name, eventIndex, index, targetIndex, targetEventIndex)).askedIn(EditorArea.BLOCKS, blockAt(eventIndex, index)), onSuccess)
    }

    fun editBlock(eventIndex: Int, blockIndex: Int, block: BlockDefinition) = dispatch(
        Invocation(EditBlock, EditBlock.Input(name, eventIndex, blockIndex, block, isTyped = TypedEdits.isTyping)).askedIn(
            area = EditorArea.BLOCKS,
            thing = blockAt(eventIndex, blockIndex),
            // Its dialog is closed by the time it is refused.
            typed = (block as? BlockDefinition.Kotlin)?.code ?: TypedEdits.current?.text,
        ),
    )

    fun keepBlockCode(eventIndex: Int, blockIndex: Int, code: String) = refusedEdits.addCode(definition, EditorArea.BLOCKS, EditBlock.name, blockAt(eventIndex, blockIndex), code)

    private fun blockAt(eventIndex: Int, blockIndex: Int) = definition.events.getOrNull(eventIndex)?.blocks?.getOrNull(blockIndex)?.let {
        EditedThing.Titled(BlockKind.of(it).title, definition.blockKey(eventIndex, blockIndex) ?: (eventIndex to blockIndex))
    }

    /**
     * What the keys and menus do to the Blocks of the Event at [eventIndex].
     */
    fun rangeActions(eventIndex: Int) = BlockRangeActions(name, eventIndex) { onCommandIfValid(it.askedIn(EditorArea.BLOCKS)) }
}

/**
 * The [BlockTypeEditorActions] of the editor showing [definition], the same until another one is shown, whose refused changes
 * are kept in [refusedEdits].
 */
@Composable
internal fun rememberBlockTypeEditorActions(
    definition: BlockTypeDefinition,
    onCommand: (Invocation<*>, onSuccess: () -> Unit) -> Unit,
    onCommandIfValid: (Invocation<*>) -> Rejection?,
    refusedEdits: RefusedEdits,
): BlockTypeEditorActions {
    val currentOnCommand by rememberUpdatedState(onCommand)
    val currentOnCommandIfValid by rememberUpdatedState(onCommandIfValid)
    return remember(definition, refusedEdits) {
        BlockTypeEditorActions(definition, { invocation, onSuccess -> currentOnCommand(invocation, onSuccess) }, { currentOnCommandIfValid(it) }, refusedEdits)
    }
}
