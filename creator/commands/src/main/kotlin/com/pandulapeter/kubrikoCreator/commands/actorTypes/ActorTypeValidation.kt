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
import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.ActorTypeFamily
import com.pandulapeter.kubrikoCreator.actors.AnimatedValue
import com.pandulapeter.kubrikoCreator.actors.AudioFiles
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockTypeKind
import com.pandulapeter.kubrikoCreator.actors.BlockTypeNaming
import com.pandulapeter.kubrikoCreator.actors.CameraBlock
import com.pandulapeter.kubrikoCreator.actors.ConditionBlock
import com.pandulapeter.kubrikoCreator.actors.ConditionDefinition
import com.pandulapeter.kubrikoCreator.actors.ConditionKind
import com.pandulapeter.kubrikoCreator.actors.CustomBlockResult
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.FontFiles
import com.pandulapeter.kubrikoCreator.actors.KeyChoice
import com.pandulapeter.kubrikoCreator.actors.KotlinParent
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.NumberLimits
import com.pandulapeter.kubrikoCreator.actors.NumberValue
import com.pandulapeter.kubrikoCreator.actors.PlaceValue
import com.pandulapeter.kubrikoCreator.actors.PlacementProblem
import com.pandulapeter.kubrikoCreator.actors.ProjectCustomBlocks
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.PropertyKind
import com.pandulapeter.kubrikoCreator.actors.PropertyNaming
import com.pandulapeter.kubrikoCreator.actors.PropertyReference
import com.pandulapeter.kubrikoCreator.actors.ResourceKind
import com.pandulapeter.kubrikoCreator.actors.RuleGroupNaming
import com.pandulapeter.kubrikoCreator.actors.ScreenTextDefinition
import com.pandulapeter.kubrikoCreator.actors.SpriteFiles
import com.pandulapeter.kubrikoCreator.actors.TimerNaming
import com.pandulapeter.kubrikoCreator.actors.WhichActors
import com.pandulapeter.kubrikoCreator.actors.actorTypeReferences
import com.pandulapeter.kubrikoCreator.actors.becomesTrueProblem
import com.pandulapeter.kubrikoCreator.actors.checkedCondition
import com.pandulapeter.kubrikoCreator.actors.customBlockCalls
import com.pandulapeter.kubrikoCreator.actors.fixedArgb
import com.pandulapeter.kubrikoCreator.actors.fixedKey
import com.pandulapeter.kubrikoCreator.actors.fixedKeys
import com.pandulapeter.kubrikoCreator.actors.fixedMusicPaths
import com.pandulapeter.kubrikoCreator.actors.fixedName
import com.pandulapeter.kubrikoCreator.actors.fixedPath
import com.pandulapeter.kubrikoCreator.actors.fixedSceneNames
import com.pandulapeter.kubrikoCreator.actors.fixedSoundPaths
import com.pandulapeter.kubrikoCreator.actors.isFinite
import com.pandulapeter.kubrikoCreator.actors.leaves
import com.pandulapeter.kubrikoCreator.actors.numberValues
import com.pandulapeter.kubrikoCreator.actors.otherStateChecks
import com.pandulapeter.kubrikoCreator.actors.placeValues
import com.pandulapeter.kubrikoCreator.actors.propertyReference
import com.pandulapeter.kubrikoCreator.actors.propertyReferences
import com.pandulapeter.kubrikoCreator.actors.readsEdges
import com.pandulapeter.kubrikoCreator.actors.scopesOf
import com.pandulapeter.kubrikoCreator.actors.stateNames
import com.pandulapeter.kubrikoCreator.actors.store.BlockTypes
import com.pandulapeter.kubrikoCreator.actors.timerName
import com.pandulapeter.kubrikoCreator.actors.valuePropertyReferences
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.LookupProblem
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.SimilarNames
import com.pandulapeter.kubrikoCreator.commands.customEvents.validateCallAgainstLoops
import com.pandulapeter.kubrikoCreator.commands.customEvents.validateReceivingEvent
import com.pandulapeter.kubrikoCreator.commands.customEvents.validateSend
import com.pandulapeter.kubrikoCreator.commands.customEvents.validateSendsOffTheFrame
import com.pandulapeter.kubrikoCreator.commands.resources.gameResourcePaths
import com.pandulapeter.kubrikoCreator.foundation.ColorHex

/**
 * The block-built types of the project, which every type command has validated to exist before it is applied.
 */
internal val CommandContext.requireBlockTypes: BlockTypes get() = checkNotNull(blockTypes)

/**
 * The Actor type or Manager type called [name], which the command has validated to exist.
 */
internal fun CommandContext.requireType(name: String) = checkNotNull(blockTypes?.get(name))

internal fun CommandContext.requireActorType(name: String) = checkNotNull(blockTypes?.actorType(name))

internal fun CommandContext.requireManagerType(name: String) = checkNotNull(blockTypes?.managerType(name))

/**
 * What the Blocks of [definition] can refer to.
 */
internal fun CommandContext.scopeOf(definition: BlockTypeDefinition, types: List<BlockTypeDefinition> = requireBlockTypes.types.value) = requireBlockTypes.let { blockTypes ->
    BlockScope.of(definition, types, scenes.names(), audioFiles(), projectBlocks = blockTypes.projectBlocks.value, customEvents = blockTypes.customEvents.value, words = blockTypes.words.value)
}

/**
 * Why there is no Actor type or Manager type called [name] to change; the stand-in of the project custom Blocks
 * ([ProjectCustomBlocks.TYPE_NAME]) is one only for a command changing Events and Blocks, which [allowsProject].
 */
internal fun CommandContext.validateType(name: String, allowsProject: Boolean = false): Rejection? = when {
    blockTypes == null -> Rejection(CommandProblem.NO_ACTOR_TYPES)
    name == ProjectCustomBlocks.TYPE_NAME && allowsProject -> null
    name == ProjectCustomBlocks.TYPE_NAME || blockTypes[name] == null -> SimilarNames.rejection(LookupProblem.TYPE_MISSING, LookupProblem.TYPE_MISSING_SIMILAR, name, blockTypes.types.value.map { it.name }, name)
    else -> null
}

/**
 * Why a new Actor type or Manager type can't be called [name].
 */
internal fun CommandContext.validateNewTypeName(name: String, kind: BlockTypeKind): Rejection? {
    val types = blockTypes ?: return Rejection(CommandProblem.NO_ACTOR_TYPES)
    return BlockTypeNaming.validate(name, types.takenNames, kind)?.let(::Rejection)
}

internal fun CommandContext.validateActorType(name: String): Rejection? = when {
    blockTypes == null -> Rejection(CommandProblem.NO_ACTOR_TYPES)
    blockTypes.actorType(name) == null -> missingActorType(name, blockTypes.actorTypes.value.map { it.name }, blockTypes.managerTypes.value.map { it.name })
    else -> null
}

internal fun CommandContext.validateManagerType(name: String): Rejection? = when {
    blockTypes == null -> Rejection(CommandProblem.NO_ACTOR_TYPES)
    blockTypes.managerType(name) == null -> missingManagerType(name, blockTypes.managerTypes.value.map { it.name }, blockTypes.actorTypes.value.map { it.name })
    else -> null
}

/**
 * Why there is no Actor type called [name] among [actorTypeNames]: it is one of [managerTypeNames], or similar to some.
 */
internal fun missingActorType(name: String, actorTypeNames: List<String>, managerTypeNames: List<String>) = if (name in managerTypeNames) {
    Rejection(LookupProblem.ACTOR_TYPE_IS_MANAGER_TYPE, name)
} else {
    SimilarNames.rejection(LookupProblem.ACTOR_TYPE_MISSING, LookupProblem.ACTOR_TYPE_MISSING_SIMILAR, name, actorTypeNames, name)
}

internal fun missingManagerType(name: String, managerTypeNames: List<String>, actorTypeNames: List<String>) = if (name in actorTypeNames) {
    Rejection(LookupProblem.MANAGER_TYPE_IS_ACTOR_TYPE, name)
} else {
    SimilarNames.rejection(LookupProblem.MANAGER_TYPE_MISSING, LookupProblem.MANAGER_TYPE_MISSING_SIMILAR, name, managerTypeNames, name)
}

internal fun CommandContext.validateEvent(typeName: String, eventIndex: Int): Rejection? = validateType(typeName, allowsProject = true) ?: run {
    val events = requireType(typeName).events
    when {
        eventIndex in events.indices -> null
        events.isEmpty() -> Rejection(LookupProblem.EVENT_MISSING_NONE, typeName, eventIndex.toString())
        else -> Rejection(LookupProblem.EVENT_MISSING, typeName, eventIndex.toString(), events.lastIndex.toString())
    }
}

/**
 * Whether [this] Event has what only a custom Block has, which a file edited by hand may give another Event.
 */
private val EventDefinition.hasCustomBlockFields
    get() = name != null || description != null || parameters.isNotEmpty() || sentence != null || category != null || icon != null || result != null || kotlinBody

internal fun CommandContext.validateBlock(typeName: String, eventIndex: Int, blockIndex: Int): Rejection? = validateEvent(typeName, eventIndex) ?: run {
    val blocks = requireType(typeName).events[eventIndex].blocks
    when {
        blockIndex in blocks.indices -> null
        blocks.isEmpty() -> Rejection(LookupProblem.BLOCK_MISSING_NONE, typeName, eventIndex.toString(), blockIndex.toString())
        else -> Rejection(LookupProblem.BLOCK_MISSING, typeName, eventIndex.toString(), blockIndex.toString(), blocks.lastIndex.toString())
    }
}

internal fun CommandContext.validateProperty(typeName: String, propertyName: String): Rejection? = validateType(typeName) ?: run {
    val properties = requireType(typeName).properties
    if (properties.any { it.name == propertyName }) {
        null
    } else {
        SimilarNames.rejection(LookupProblem.PROPERTY_UNKNOWN, LookupProblem.PROPERTY_UNKNOWN_SIMILAR, propertyName, properties.map { it.name }, typeName, propertyName)
    }
}

internal fun validateSize(width: Float, height: Float) = if (width.isFinite() && height.isFinite() && width > 0f && height > 0f) null else Rejection(CommandProblem.SIZE_INVALID)

/**
 * Why [event] can't be part of the type [scope] is about. The Actor type its Event reacts to may only be one of the
 * scope's, and a custom Block may not take one of [otherCustomBlockNames] (by default the type's own, for an Event
 * the type doesn't have yet).
 */
internal fun validateEvent(event: EventDefinition, scope: BlockScope, otherCustomBlockNames: List<String> = scope.customBlocks.filter { it.owner == scope.typeName || it.owner == ProjectCustomBlocks.TYPE_NAME }.map { it.name }): Rejection? {
    val key = event.key
    val timer = event.timer
    val otherActorType = event.otherActorType
    val state = event.state
    event.type.problemIn(scope.kind)?.let { return Rejection(it) }
    validateRoutineName(event)?.let { return it }
    return when {
        key != null && !event.type.takesKey -> Rejection(PlacementProblem.KEY_NOT_ALLOWED)
        key?.isKnown == false -> unknownKey(key)
        otherActorType != null && !event.type.takesActorType -> Rejection(PlacementProblem.OTHER_ACTOR_TYPE_NOT_ALLOWED)
        timer != null && event.type != EventType.TIMER_FINISHED -> Rejection(PlacementProblem.TIMER_NOT_ALLOWED)
        state != null && !event.type.takesState -> Rejection(PlacementProblem.STATE_NOT_ALLOWED)
        state == null && event.type.isAboutState -> Rejection(PlacementProblem.STATE_MISSING)
        state != null && state !in scope.stateNames -> unknownState(state, scope)
        event.group != null && event.type != EventType.DECIDE_STATE -> Rejection(PlacementProblem.RULE_GROUP_NOT_ALLOWED)
        !event.type.isCustomBlock && event.hasCustomBlockFields -> Rejection(PlacementProblem.CUSTOM_BLOCK_FIELDS_NOT_ALLOWED)
        else -> timer?.let(TimerNaming::validate)?.let(::Rejection) ?: event.group?.let(RuleGroupNaming::validate)?.let(::Rejection) ?: validateLocalValues(event, scope) ?: validateReceivingEvent(event, scope) ?: when {
            otherActorType != null && otherActorType !in scope.actorTypeNames -> missingActorType(otherActorType, scope)
            event.type.isCustomBlock -> validateCustomBlock(event, scope, otherCustomBlockNames) ?: validateBlocks(event, event.blocks.indices, scope)
            else -> validateBlocks(event, event.blocks.indices, scope)
        }
    }
}

/**
 * Why those of [event]'s Blocks at [indexes] can't be there in the type [scope] is about. The others aren't looked at, since
 * what they name may have gone missing long ago.
 */
internal fun validateBlocks(event: EventDefinition, indexes: Iterable<Int>, scope: BlockScope): Rejection? =
    scope.forEvent(event).scopesOf(event.blocks).let { scopes -> indexes.firstNotNullOfOrNull { validateBlock(event.blocks[it], event, scopes[it]) } }

/**
 * Why [block] can't be in [event], where its [scope] is its own ([scopesOf]). A Block may leave its Property or Actor type
 * unchosen, but not name one that doesn't exist.
 */
private fun validateBlock(block: BlockDefinition, event: EventDefinition, scope: BlockScope): Rejection? = Rejection(CommandProblem.BLOCK_IN_KOTLIN_BODY, event.name.orEmpty()).takeIf { event.kotlinBody }
    // A project custom Block's timer would be each calling type's own, which nothing there could tell.
    ?: Rejection(CommandProblem.PROJECT_BLOCK_TIMER).takeIf { scope.typeName == ProjectCustomBlocks.TYPE_NAME && (block is BlockDefinition.StartTimer || block is BlockDefinition.StopTimer) }
    ?: block.problemIn(event.type, scope.kind, hasOther = scope.otherActor != null)?.let(::Rejection)
    ?: validateTakingTime(block, event, scope)
    ?: scope.becomesTrueProblem?.takeIf { (block as? BlockDefinition.If)?.whenBecomesTrue == true }?.let(::Rejection)
    ?: validateRoutineBlock(block, scope)
    ?: validateBlockValues(block, scope)
    ?: (block as? BlockDefinition.SwitchState)?.let { validateCarriedHandedOn(it, scope) }
    ?: (block as? BlockDefinition.SendEvent)?.let { validateSend(it, event.type, scope) }
    ?: validateCallAgainstLoops(block, scope)
    ?: validateSendsOffTheFrame(block, event.type, scope)

private fun validateBlockValues(block: BlockDefinition, scope: BlockScope): Rejection? = when {
    block is ConditionBlock && block.condition.leaves.any { !ConditionKind.of(it).isAvailableIn(scope.kind) } -> Rejection(PlacementProblem.CONDITION_NOT_ALLOWED)
    block is BlockDefinition.WithActors && block.which == WhichActors.NEAREST && scope.kind == BlockTypeKind.MANAGER -> Rejection(PlacementProblem.WITH_NEAREST_IN_MANAGER_TYPE)
    !block.areNumbersValid -> Rejection(CommandProblem.NUMBER_INVALID)
    !block.areEdgesAlongTheirAxes -> Rejection(CommandProblem.NUMBER_EDGE_ACROSS)
    block.edgelessNumberValues.any { it.readsEdges } -> Rejection(CommandProblem.NUMBER_EDGE_NOT_TAKEN)
    block is BlockDefinition.SetOpacity && block.percent !in NumberLimits.PERCENT -> Rejection(CommandProblem.OPACITY_OUT_OF_RANGE)
    block is BlockDefinition.SetSize && !(block.width in NumberLimits.NON_NEGATIVE && block.height in NumberLimits.NON_NEGATIVE) -> Rejection(CommandProblem.SIZE_NEGATIVE)
    block is BlockDefinition.SetScale && block.scale !in NumberLimits.NON_NEGATIVE -> Rejection(CommandProblem.SCALE_NEGATIVE)
    block is BlockDefinition.PlaySound && block.volume !in NumberLimits.VOLUME -> Rejection(CommandProblem.VOLUME_OUT_OF_RANGE)
    block is BlockDefinition.PlayMusic && block.volume !in NumberLimits.VOLUME -> Rejection(CommandProblem.VOLUME_OUT_OF_RANGE)
    block is CameraBlock.ZoomCamera && block.zoom !in NumberLimits.ZOOM -> Rejection(CommandProblem.ZOOM_OUT_OF_RANGE)
    block is CameraBlock.ShakeCamera && !(block.strength in NumberLimits.NON_NEGATIVE && block.durationInMilliseconds in NumberLimits.NON_NEGATIVE) -> Rejection(CommandProblem.SHAKE_NEGATIVE)
    block is BlockDefinition.SetColor && block.colors.size !in 1..BlockDefinition.SetColor.MAXIMUM_COLORS ->
        Rejection(CommandProblem.COLORS_COUNT, BlockDefinition.SetColor.MAXIMUM_COLORS.toString())
    block is BlockDefinition.SetColor && block.colors.any { it.fixedArgb?.let(ColorHex::isOpaque) == false } -> Rejection(CommandProblem.COLORS_NOT_OPAQUE)
    block is BlockDefinition.Animate && block.value is AnimatedValue.Opacity && !block.value.numberValues.all(NumberLimits.PERCENT::contains) ->
        Rejection(CommandProblem.OPACITY_OUT_OF_RANGE)
    block is BlockDefinition.MoveWithKeys && block.speed.isRandom -> Rejection(CommandProblem.SPEED_RANDOM_EVERY_FRAME)
    block is BlockDefinition.Animate && block.value is AnimatedValue.Scale && !block.value.numberValues.all(NumberLimits.NON_NEGATIVE::contains) ->
        Rejection(CommandProblem.SCALE_NEGATIVE)
    ((block as? BlockDefinition.Animate)?.value as? AnimatedValue.Color)?.let { listOf(it.from, it.to).all { color -> color.fixedArgb?.let(ColorHex::isOpaque) != false } } == false ->
        Rejection(CommandProblem.ANIMATED_COLOR_NOT_OPAQUE)
    block is ConditionBlock && block.condition.unknownKey != null -> unknownKey(checkNotNull(block.condition.unknownKey))
    block.resultGiven?.let { it != scope.customBlockResult } == true -> Rejection(PlacementProblem.BLOCK_RESULT_OUTSIDE_CUSTOM_BLOCK)
    else -> block.timerName?.let(TimerNaming::validate)?.let(::Rejection) ?: validateBlockReferences(block, scope)
}

private fun validateBlockReferences(block: BlockDefinition, scope: BlockScope): Rejection? = block.actorTypeReferences.firstOrNull { it !in scope.actorTypeNames }?.let { missingActorType(it, scope) }
    ?: block.fixedSceneNames.firstOrNull { scope.sceneNames?.contains(it) == false }?.let {
    SimilarNames.rejection(LookupProblem.SCENE_MISSING, LookupProblem.SCENE_MISSING_SIMILAR, it, scope.sceneNames.orEmpty(), it)
} ?: block.fixedKeys.firstOrNull { !it.isKnown }?.let(::unknownKey)
    ?: block.stateNames.firstOrNull { it.isNotEmpty() && it !in scope.stateNames }?.let { unknownState(it, scope) }
    ?: block.otherStateChecks.firstNotNullOfOrNull { validateOtherStateCheck(it, scope) }
    ?: block.numberValues.firstNotNullOfOrNull { value -> (value as? NumberValue.TimeInState)?.let { validateTimeInState(it, scope) } }
    ?: block.numberValues.firstNotNullOfOrNull { value -> (value as? NumberValue.Sensing)?.let { validateSensing(it, scope) } }
    ?: Rejection(PlacementProblem.PLACE_OTHER_WITHOUT_OTHER).takeIf { scope.otherActor == null && PlaceValue.Other in block.placeValues } ?: when {
    block is BlockDefinition.PlaySound -> block.sound.fixedPath?.let { scope.audioFiles?.missingSound(it) } ?: validateValueReferences(block, scope)
    block is BlockDefinition.PlayMusic -> block.music.fixedPath?.let { scope.audioFiles?.missingMusic(it) } ?: validateValueReferences(block, scope)
    block is BlockDefinition.CallBlock -> validateCall(block, scope) ?: validateValueReferences(block, scope)
    block is BlockDefinition.AddActor -> block.actorType.fixedName?.takeUnless(scope::canAdd)?.let { Rejection(CommandProblem.ACTOR_TYPE_ONLY_PARENT, it) } ?: validateNewActorValues(block, scope) ?: validateValueReferences(block, scope)
    else -> validateValueReferences(block, scope)
}

private fun validateValueReferences(block: BlockDefinition, scope: BlockScope) =
    ((block.checkedCondition?.propertyReferences ?: listOfNotNull(block.propertyReference)) + block.valuePropertyReferences)
        .firstNotNullOfOrNull { reference -> validatePropertyReference(reference, scope) }
        ?: block.fixedSoundPaths.firstNotNullOfOrNull { scope.audioFiles?.missingSound(it) }
        ?: block.fixedMusicPaths.firstNotNullOfOrNull { scope.audioFiles?.missingMusic(it) }
        ?: block.customBlockCalls.firstNotNullOfOrNull { call -> if (call.readsResult == null) null else validateCall(call, scope) }

/**
 * What [this] Block ends its custom Block with, if it is a Result Block.
 */
private val BlockDefinition.resultGiven: CustomBlockResult?
    get() = when (this) {
        is BlockDefinition.ResultNumber -> CustomBlockResult.NUMBER
        is BlockDefinition.ResultText -> CustomBlockResult.TEXT
        is BlockDefinition.ResultToggle -> CustomBlockResult.TOGGLE
        else -> null
    }

/**
 * Why a Block can't play the sound at [path], if this project has none there.
 */
internal fun AudioFiles.missingSound(path: String) = path.takeIf { it !in sounds }?.let {
    SimilarNames.rejection(LookupProblem.SOUND_MISSING, LookupProblem.SOUND_MISSING_SIMILAR, it, sounds, it)
}

/**
 * Why a Block can't play the music at [path], if this project has none there.
 */
internal fun AudioFiles.missingMusic(path: String) = path.takeIf { it !in music }?.let {
    SimilarNames.rejection(LookupProblem.MUSIC_MISSING, LookupProblem.MUSIC_MISSING_SIMILAR, it, music, it)
}

private fun validatePropertyReference(reference: PropertyReference, scope: BlockScope): Rejection? {
    val manager = reference.manager
    return when {
        manager != null && manager in scope.actorTypeNames && !scope.canOtherBe(manager) -> scope.otherActor?.actorType.let { otherType ->
            if (otherType == null) Rejection(PlacementProblem.OTHER_PROPERTY_WITHOUT_OTHER, manager) else Rejection(PlacementProblem.OTHER_PROPERTY_OF_OTHER_TYPE, manager, otherType)
        }
        manager != null && scope.propertiesOf(manager) == null -> missingManagerType(manager, scope.managerTypes.map { it.name }, scope.actorTypeNames)
        reference.name.isNotEmpty() && scope.propertiesOf(manager).orEmpty().any { it.name == reference.name && !reference.fits(it) } ->
            Rejection(reference.otherKindProblem, reference.name, manager ?: scope.typeName)
        reference.name.isNotEmpty() && !scope.hasProperty(reference) -> SimilarNames.rejection(
            reference.kind.missingProblem,
            reference.kind.missingSimilarProblem,
            reference.name,
            scope.propertiesOf(manager).orEmpty().filter { reference.fits(it) }.map { it.name },
            reference.name,
            manager ?: scope.typeName,
        )
        else -> null
    }
}

/**
 * The first key [this] condition, or one it combines, checks that Compose doesn't know.
 */
private val ConditionDefinition.unknownKey get() = leaves.firstNotNullOfOrNull { (it as? ConditionDefinition.KeyHeld)?.key?.fixedKey?.takeUnless { key -> key.isKnown } }

private fun missingActorType(name: String, scope: BlockScope) = missingActorType(name, scope.actorTypeNames, scope.managerTypes.map { it.name })

/**
 * Why [key] can't be one an Event or a condition reacts to, naming the keys called similarly.
 */
internal fun unknownKey(key: KeyChoice) =
    SimilarNames.rejection(LookupProblem.GAME_KEY_UNKNOWN, LookupProblem.GAME_KEY_UNKNOWN_SIMILAR, key.composeKeyName, KeyChoice.all.map { it.composeKeyName }, key.composeKeyName)

/**
 * Why [property] can't be one of [properties] of a type of [kind] (which it replaces, if [replacedName] names one of them)
 * in a project with [actorTypeNames] and [managerTypeNames], which an Actor type reference Property's starting value
 * names one of, if any.
 */
internal fun validateProperty(
    property: PropertyDefinition,
    properties: List<PropertyDefinition>,
    kind: BlockTypeKind,
    actorTypeNames: List<String>,
    managerTypeNames: List<String>,
    replacedName: String? = null,
    audioFiles: AudioFiles? = null,
): Rejection? = PropertyNaming.validate(property.name, properties.map { it.name }.filter { it != replacedName }, kind)?.let(::Rejection)
    ?: when {
        !PropertyKind.of(property).isPropertyKind -> Rejection(CommandProblem.PROPERTY_KIND_NOT_ALLOWED)
        property is PropertyDefinition.Number && !property.initialValue.isFinite() -> Rejection(CommandProblem.NUMBER_INVALID)
        property is PropertyDefinition.NumberList && property.initialValue.any { !it.isFinite() } -> Rejection(CommandProblem.NUMBER_INVALID)
        property is PropertyDefinition.ActorType && property.initialValue.isNotEmpty() && property.initialValue !in actorTypeNames ->
            missingActorType(property.initialValue, actorTypeNames, managerTypeNames)
        property is PropertyDefinition.Sound -> property.initialValue.ifEmpty { null }?.let { audioFiles?.missingSound(it) }
        property is PropertyDefinition.Music -> property.initialValue.ifEmpty { null }?.let { audioFiles?.missingMusic(it) }
        else -> null
    }

/**
 * Why [name] can't be the Actor type an Actor type reference names in this project, naming those called similarly; an
 * empty one names none, which is fine.
 */
internal fun CommandContext.validateActorTypeName(name: String): Rejection? {
    if (name.isEmpty()) return null
    val actorTypeNames = requireBlockTypes.actorTypes.value.map { it.name }
    return if (name in actorTypeNames) null else missingActorType(name, actorTypeNames, requireBlockTypes.managerTypes.value.map { it.name })
}

/**
 * Why [property] can't be one of [properties] of a type of [kind] in this project.
 */
internal fun CommandContext.validateProperty(property: PropertyDefinition, properties: List<PropertyDefinition>, kind: BlockTypeKind, replacedName: String? = null) =
    validateProperty(property, properties, kind, requireBlockTypes.actorTypes.value.map { it.name }, requireBlockTypes.managerTypes.value.map { it.name }, replacedName, audioFiles())

/**
 * Why the new type [definition] can't be part of the project: its Blocks are checked against the project with it, so
 * an Actor type's Blocks may use what its parent has.
 */
internal fun CommandContext.validateContents(definition: BlockTypeDefinition): Rejection? {
    val types = requireBlockTypes.types.value + definition
    val projectBlocks = requireBlockTypes.projectBlocks.value
    val scope = BlockScope.of(definition, types, scenes.names(), audioFiles(), projectBlocks = projectBlocks, customEvents = requireBlockTypes.customEvents.value, words = requireBlockTypes.words.value)
    val actorType = definition as? ActorTypeDefinition
    // An Actor type calls the shared custom Blocks as its own, so it may not declare one of their names.
    val sharedNames = if (actorType != null) sharedCustomBlockNames() else emptyList()
    // Only the command writing a custom Block in Kotlin makes the file its calls need.
    definition.events.firstOrNull { it.kotlinBody }?.let { return Rejection(CommandProblem.KOTLIN_BODY_NOT_MADE, it.name.orEmpty()) }
    return actorType?.let { validateSize(it.width ?: ActorAppearance().width, it.height ?: ActorAppearance().height) }
        ?: definition.parent?.let { parent -> validateNewParent(definition.name, parent, listOf(definition)) ?: validateKotlinProperties(definition) }
        ?: actorType?.sprite?.ifEmpty { null }?.let { validateSprite(it) }
        ?: definition.properties.indices.firstNotNullOfOrNull { index ->
            validateProperty(definition.properties[index], definition.properties.take(index), definition.kind, scope.actorTypeNames, scope.managerTypes.map { it.name }, audioFiles = scope.audioFiles)
        }
        ?: definition.events.withIndex().firstNotNullOfOrNull { (index, event) ->
            val otherNames = definition.events.filterIndexed { otherIndex, other -> otherIndex != index && other.type.isCustomBlock }.mapNotNull { it.name } + sharedNames
            validateEvent(event, scope, otherNames)
        }
        ?: actorType?.let { validateFamilyCustomBlocks(requireBlockTypes.actorTypes.value + it, it.name) }
        ?: (definition as? ManagerTypeDefinition)?.texts?.firstNotNullOfOrNull { validateText(it, scope) ?: it.fontFile?.let(::validateFont) }
}

/**
 * Why the type [typeName] can't inherit from [parent]: it doesn't exist, it isn't a hand-written class for a Manager type, it would make a cycle, it has one of the Properties
 * of [family] (the type and its descendants) of another kind, or the hand-written class it is or extends clashes with them.
 */
internal fun CommandContext.validateNewParent(typeName: String, parent: String, family: List<BlockTypeDefinition>): Rejection? {
    val actorTypes = requireBlockTypes.actorTypes.value
    if (KotlinParent.isNamedBy(parent) || family.first().kind == BlockTypeKind.MANAGER) return validateKotlinParent(parent, family)
    return validateActorType(parent) ?: when {
        ActorTypeFamily.isAncestor(typeName, parent, actorTypes.associate { it.name to it.parent }) -> Rejection(CommandProblem.PARENT_CYCLE, parent, typeName)
        else -> {
            val inherited = ActorTypeFamily(actorTypes).propertiesOf(parent).associateBy { it.name }
            family.flatMap { it.properties }.firstOrNull { property ->
                inherited[property.name]?.let { PropertyKind.of(it) != PropertyKind.of(property) } == true
            }?.let { Rejection(CommandProblem.PARENT_PROPERTY_KIND, it.name, parent) } ?: kotlinParentOf(parent)?.let { validateKotlinParent(it.qualifiedName, family) }
        }
    }
}

/**
 * Why an Actor type can't be drawn as [sprite]: it isn't an image of the game's own resources, where the generated code
 * looks it up.
 */
internal fun CommandContext.validateSprite(sprite: String): Rejection? {
    val sprites = gameResourcePaths(ResourceKind.SPRITE)?.filter { SpriteFiles.accessorOf(it) != null }
    return if (SpriteFiles.accessorOf(sprite) == null || sprites?.contains(sprite) == false) {
        SimilarNames.rejection(LookupProblem.SPRITE_MISSING, LookupProblem.SPRITE_MISSING_SIMILAR, sprite, sprites.orEmpty(), sprite)
    } else {
        null
    }
}

/**
 * Why a text can't be drawn in [font]: it isn't a font file of the game's own resources, where the generated code looks
 * it up.
 */
internal fun CommandContext.validateFont(font: String): Rejection? {
    val fonts = gameResourcePaths(ResourceKind.FONT)
    return if (FontFiles.accessorOf(font) == null || fonts?.contains(font) == false) {
        SimilarNames.rejection(LookupProblem.FONT_MISSING, LookupProblem.FONT_MISSING_SIMILAR, font, fonts.orEmpty(), font)
    } else {
        null
    }
}

/**
 * Why [text] can't be one of the texts of the Manager type [scope] is about: a size that isn't above 0, or a condition a
 * text can't follow or that names a Property or a Manager type that doesn't exist (one left unchosen is allowed, as in an
 * if Block).
 */
internal fun validateText(text: ScreenTextDefinition, scope: BlockScope) = when {
    !text.size.isFinite() || text.size <= 0f -> Rejection(CommandProblem.TEXT_SIZE_INVALID)
    text.shownWhen?.let { ScreenTextDefinition.isShownWhenAllowed(it) && it.numberValues.all { value -> value.isFinite } } == false -> Rejection(CommandProblem.TEXT_CONDITION_NOT_ALLOWED)
    else -> text.shownWhen?.let { condition ->
        (condition.propertyReferences + condition.valuePropertyReferences).firstNotNullOfOrNull { reference -> validatePropertyReference(reference, scope) }
    }
}

/**
 * Why [text] can't be one of the texts of the Manager type [managerType], which exists.
 *
 * @param previousFont The font file the text is drawn in before the change, which it may keep even after the game lost it,
 *   so the rest of the text can still be changed.
 */
internal fun CommandContext.validateText(managerType: String, text: ScreenTextDefinition, previousFont: String? = null) =
    validateText(text, BlockScope.of(requireManagerType(managerType), requireBlockTypes.types.value, scenes.names(), audioFiles()))
        ?: text.fontFile?.takeIf { it != previousFont }?.let(::validateFont)

/**
 * Why the Actor type [actorType] can't have [property]: one of its ancestors or descendants has a Property of that name
 * of another kind. One of the same kind only gives it another initial value.
 */
internal fun CommandContext.validateInheritedKind(actorType: String, property: PropertyDefinition): Rejection? {
    validateAgainstKotlinParent(actorType, property)?.let { return it }
    val family = ActorTypeFamily(requireBlockTypes.actorTypes.value)
    val kind = PropertyKind.of(property)
    val parent = family.parentOf(actorType)
    val inherited = parent?.let { family.propertiesOf(it).firstOrNull { inherited -> inherited.name == property.name } }
    if (inherited != null && PropertyKind.of(inherited) != kind) return Rejection(CommandProblem.PARENT_PROPERTY_KIND, property.name, parent)
    return family.descendantsOf(actorType)
        .firstOrNull { descendant -> requireActorType(descendant).properties.any { it.name == property.name && PropertyKind.of(it) != kind } }
        ?.let { Rejection(CommandProblem.PROPERTY_KIND_IN_DESCENDANT, property.name, it) }
}
