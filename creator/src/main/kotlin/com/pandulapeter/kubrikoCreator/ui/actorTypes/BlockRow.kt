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

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.actors.ActingBlock
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockKind
import com.pandulapeter.kubrikoCreator.actors.BlockNesting
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.BlockTypeKind
import com.pandulapeter.kubrikoCreator.actors.CameraBlock
import com.pandulapeter.kubrikoCreator.actors.ListBlock
import com.pandulapeter.kubrikoCreator.actors.MovingBlock
import com.pandulapeter.kubrikoCreator.actors.NoteBlock
import com.pandulapeter.kubrikoCreator.actors.NumberRole
import com.pandulapeter.kubrikoCreator.actors.NumberValue
import com.pandulapeter.kubrikoCreator.actors.OfferInteraction
import com.pandulapeter.kubrikoCreator.actors.PauseAction
import com.pandulapeter.kubrikoCreator.actors.RoutineBlock
import com.pandulapeter.kubrikoCreator.actors.TimeBlock
import com.pandulapeter.kubrikoCreator.actors.needsOther
import com.pandulapeter.kubrikoCreator.ui.components.BufferedTextField
import com.pandulapeter.kubrikoCreator.ui.components.ContextAction
import com.pandulapeter.kubrikoCreator.ui.components.IconActionButton
import com.pandulapeter.kubrikoCreator.ui.components.LabeledSwitch
import com.pandulapeter.kubrikoCreator.ui.components.MenuButton
import com.pandulapeter.kubrikoCreator.ui.components.RowActionsButton
import com.pandulapeter.kubrikoCreator.ui.components.accentEdge
import com.pandulapeter.kubrikoCreator.ui.components.flashBackground
import com.pandulapeter.kubrikoCreator.ui.components.hoverReveal
import com.pandulapeter.kubrikoCreator.ui.components.rememberHoverRevealState
import com.pandulapeter.kubrikoCreator.ui.components.revealedWhen
import com.pandulapeter.kubrikoCreator.ui.components.rightClickMenu
import com.pandulapeter.kubrikoCreator.ui.theme.CreatorMotion
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.action_drag_block
import kubriko.creator.generated.resources.action_more_options
import kubriko.creator.generated.resources.action_remove
import kubriko.creator.generated.resources.action_remove_section_start
import kubriko.creator.generated.resources.block_else_stray
import kubriko.creator.generated.resources.block_end_of
import kubriko.creator.generated.resources.block_end_stray
import kubriko.creator.generated.resources.block_other_missing
import kubriko.creator.generated.resources.block_parameter_by
import kubriko.creator.generated.resources.block_parameter_code
import kubriko.creator.generated.resources.block_parameter_message
import kubriko.creator.generated.resources.block_parameter_note
import kubriko.creator.generated.resources.block_parameter_opacity
import kubriko.creator.generated.resources.block_parameter_relative
import kubriko.creator.generated.resources.block_parameter_repeating
import kubriko.creator.generated.resources.block_parameter_seconds
import kubriko.creator.generated.resources.block_parameter_speed
import kubriko.creator.generated.resources.block_parameter_times
import kubriko.creator.generated.resources.block_parameter_zoom
import kubriko.creator.generated.resources.block_velocity_unit
import kubriko.creator.generated.resources.ic_close
import kubriko.creator.generated.resources.ic_drag_handle
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * One Block of an Event: its icon and name with the buttons that rearrange it, and its parameters under them.
 *
 * @param row What the list's keys reach in it.
 * @param selection How it shows the selection it is in.
 * @param onClick Called when it is clicked beside what is in it, with whether Shift was held, or null when it can't be selected.
 * @param actions What its menu offers ([blockRowActions]).
 * @param endedSection The kind of the Block whose section this one ends, if it is an end Block, which names it.
 */
@Composable
internal fun BlockRow(
    block: BlockDefinition,
    nesting: BlockNesting,
    scope: BlockScope,
    index: Int,
    dragState: BlockDragState,
    onBlockChange: (BlockDefinition) -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
    row: BlockListState.Row = remember { BlockListState.Row() },
    selection: BlockRowSelection = BlockRowSelection(),
    onClick: ((isShiftPressed: Boolean) -> Unit)? = null,
    actions: List<ContextAction> = emptyList(),
    flashKey: Any? = null,
    endedSection: BlockKind? = null,
) {
    val hover = rememberHoverRevealState()
    val menu = row.menu
    val kind = BlockKind.of(block)
    val isPointedAt = hover.isActive || menu.isOpen || selection.isAtKeys
    row.hasFields = kind.hasInlineParameters || block is BlockDefinition.Kotlin
    val customBlocks = if (block is BlockDefinition.CallBlock) remember(scope) { callableCustomBlocks(scope) } else emptyList()
    val accent = blockAccent(block, customBlocks)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = (nesting.depth * NESTING_INDENT).dp)
            .alpha(if ((dragState.dragged as? DraggedBlock.Existing)?.index == index) 0.4f else 1f)
            .clip(MaterialTheme.shapes.small)
            .background(if (nesting.role == BlockNesting.Role.PLAIN) MaterialTheme.colorScheme.surfaceContainer else MaterialTheme.colorScheme.surfaceContainerHigh)
            .then(if (onClick == null) Modifier else Modifier.selectedAs(selection).clickedAround(onClick))
            .accentEdge(accent.color)
            .flashBackground(flashKey, accent.color)
            .hoverReveal(hover)
            .rightClickMenu(menu)
            .padding(start = 8.dp, top = 2.dp, bottom = 6.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                modifier = Modifier.size(18.dp).listDragSource(dragState) { DraggedBlock.Existing(index, block) },
                painter = painterResource(Res.drawable.ic_drag_handle),
                contentDescription = stringResource(Res.string.action_drag_block),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Icon(
                modifier = Modifier.size(16.dp),
                painter = painterResource(blockIcon(block, customBlocks)),
                contentDescription = null,
                tint = accent.color,
            )
            Text(
                modifier = Modifier.weight(1f),
                text = endedSection?.let { stringResource(Res.string.block_end_of, blockTitleIn(it, scope)) } ?: blockTitleIn(kind, scope),
                style = MaterialTheme.typography.bodyMedium,
            )
            if (block is ActingBlock) ActedOnChoice(block, scope, onBlockChange)
            if (actions.isNotEmpty()) {
                RowActionsButton(
                    modifier = Modifier.revealedWhen(isPointedAt),
                    menu = menu,
                    actions = actions,
                    label = Res.string.action_more_options,
                )
            }
            IconActionButton(
                modifier = Modifier.revealedWhen(isPointedAt),
                icon = Res.drawable.ic_close,
                label = if (nesting.role == BlockNesting.Role.OPENS) Res.string.action_remove_section_start else Res.string.action_remove,
                onClick = onRemove,
            )
        }
        if (kind.hasInlineParameters) {
            Box(
                modifier = Modifier.padding(start = 46.dp, end = 8.dp).focusRequester(row.fields).focusGroup(),
            ) {
                InlineParameters(block, scope, onBlockChange)
            }
        }
        if (nesting.role == BlockNesting.Role.STRAY) {
            Text(
                modifier = Modifier.padding(start = 46.dp, bottom = 4.dp),
                text = stringResource(if (block == BlockDefinition.Else) Res.string.block_else_stray else Res.string.block_end_stray),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
        if (block.needsOther && scope.otherActor == null) {
            Text(
                modifier = Modifier.padding(start = 46.dp, bottom = 4.dp),
                text = stringResource(Res.string.block_other_missing),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
        if (block is BlockDefinition.Kotlin) {
            BufferedTextField(
                modifier = Modifier.fillMaxWidth().padding(start = 46.dp, end = 8.dp, bottom = 4.dp).heightIn(min = 72.dp).focusRequester(row.fields),
                value = block.code,
                onValueChange = { onBlockChange(block.copy(code = it)) },
                placeholder = stringResource(Res.string.block_parameter_code),
                isSingleLine = false,
                isWrapping = false,
                textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun InlineParameters(
    block: BlockDefinition,
    scope: BlockScope,
    onBlockChange: (BlockDefinition) -> Unit,
) = when (block) {
    is BlockDefinition.AddActor -> FlowRow(
        modifier = Modifier.animateContentSize(CreatorMotion.medium()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        ActorTypeValueField(block.actorType, scope, scope.actorTypeNames.filter(scope::canAdd)) { onBlockChange(block.adding(it, scope)) }
        OffsetParameters(block.x, block.y, scope, isVelocity = false) { x, y -> onBlockChange(block.copy(x = x, y = y)) }
        if (scope.kind == BlockTypeKind.ACTOR) {
            LabeledSwitch(
                label = stringResource(Res.string.block_parameter_relative),
                checked = block.isRelative,
                onCheckedChange = { onBlockChange(block.copy(isRelative = it)) },
            )
        }
        NewActorValues(block, scope, onBlockChange)
    }
    is BlockDefinition.MoveInDirection -> MoveInDirectionParameters(block, scope, onBlockChange)
    is BlockDefinition.MoveWithKeys -> MoveWithKeysParameters(block, scope, onBlockChange)
    is BlockDefinition.MoveTowardsNearest -> FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        ActorTypeValueField(block.actorType, scope) { onBlockChange(block.copy(actorType = it)) }
        SpeedParameter(block.speed, scope) { onBlockChange(block.copy(speed = it)) }
    }
    is BlockDefinition.MoveTowardsOther -> FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        SpeedParameter(block.speed, scope) { onBlockChange(block.copy(speed = it)) }
    }
    is BlockDefinition.SetNumber, is BlockDefinition.ChangeNumber, is BlockDefinition.SetText, is BlockDefinition.SetToggle, is BlockDefinition.SetColorProperty, is ListBlock,
    -> PropertyBlockParameters(block, scope, onBlockChange)
    is BlockDefinition.StartTimer -> FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        TimerChoice(block.timer, scope.timerNames, { onBlockChange(block.copy(timer = it)) })
        NumberValueField(
            label = Res.string.block_parameter_seconds,
            value = block.seconds,
            scope = scope,
            role = NumberRole.TIME,
            onValueChange = { onBlockChange(block.copy(seconds = it)) },
        )
        LabeledSwitch(
            label = stringResource(Res.string.block_parameter_repeating),
            checked = block.isRepeating,
            onCheckedChange = { onBlockChange(block.copy(isRepeating = it)) },
        )
    }
    is BlockDefinition.StopTimer -> TimerChoice(block.timer, scope.timerNames, { onBlockChange(block.copy(timer = it)) })
    is BlockDefinition.SwitchState -> SwitchStateParameters(block, scope, onBlockChange)
    is RoutineBlock -> RoutineBlockParameters(block, scope, onBlockChange)
    is BlockDefinition.GoToScene -> SceneValueField(block.scene, scope) { onBlockChange(block.copy(scene = it)) }
    is BlockDefinition.PlaySound, is BlockDefinition.PlayMusic -> AudioBlockParameters(block, scope, onBlockChange)
    is BlockDefinition.PauseGame -> MenuButton(
        label = stringResource(block.action.title),
        options = PauseAction.entries,
        optionText = { stringResource(it.title) },
        onSelected = { onBlockChange(block.copy(action = it)) },
    )
    is BlockDefinition.If -> IfParameters(block, scope, onBlockChange)
    is BlockDefinition.Repeat -> NumberValueField(
        label = Res.string.block_parameter_times,
        value = block.times,
        scope = scope,
        role = NumberRole.COUNT,
        onValueChange = { onBlockChange(block.copy(times = it)) },
    )
    is BlockDefinition.WithActors -> WithActorsParameters(block, scope, onBlockChange)
    is TimeBlock.Wait -> NumberValueField(
        label = Res.string.block_parameter_seconds,
        value = block.seconds,
        scope = scope,
        role = NumberRole.TIME,
        onValueChange = { onBlockChange(block.copy(seconds = it)) },
    )
    is MovingBlock.Patrol -> PatrolParameters(block, scope, onBlockChange)
    is MovingBlock.SlowToStop -> SlowToStopParameters(block, scope, onBlockChange)
    is OfferInteraction -> OfferInteractionParameters(block, scope, onBlockChange)
    is MovingBlock.ToPlace -> MovingBlockParameters(block, scope, onBlockChange)
    is TimeBlock.WaitUntil -> ConditionParameters(block.condition, scope) { onBlockChange(block.copy(condition = it)) }
    is BlockDefinition.SetVelocity -> OffsetParameters(block.x, block.y, scope, isVelocity = true) { x, y -> onBlockChange(block.copy(x = x, y = y)) }
    is BlockDefinition.AddToVelocity -> OffsetParameters(block.x, block.y, scope, isVelocity = true) { x, y -> onBlockChange(block.copy(x = x, y = y)) }
    is BlockDefinition.JumpTo -> OffsetParameters(block.x, block.y, scope, isVelocity = false) { x, y -> onBlockChange(block.copy(x = x, y = y)) }
    is BlockDefinition.SetFrame, is BlockDefinition.SetAnimation -> AnimationBlockParameters(block, scope, onBlockChange)
    is BlockDefinition.SetColor -> SetColorParameters(block, scope, onBlockChange)
    is BlockDefinition.SetOpacity -> PercentField(Res.string.block_parameter_opacity, block.percent, scope, NumberRole.OPACITY, { onBlockChange(block.copy(percent = it)) })
    is BlockDefinition.ChangeOpacity -> PercentField(Res.string.block_parameter_by, block.by, scope, NumberRole.CHANGE, { onBlockChange(block.copy(by = it)) })
    is BlockDefinition.SetSize -> SizeBlockParameters(block, scope, onBlockChange)
    is BlockDefinition.SetScale -> SizeBlockParameters(block, scope, onBlockChange)
    is BlockDefinition.ChangeScale -> SizeBlockParameters(block, scope, onBlockChange)
    is BlockDefinition.Animate -> AnimateParameters(block, scope, onBlockChange)
    is CameraBlock.MoveCamera -> OffsetParameters(block.x, block.y, scope, isVelocity = false) { x, y -> onBlockChange(block.copy(x = x, y = y)) }
    is CameraBlock.ShakeCamera -> ShakeCameraParameters(block, scope, onBlockChange)
    is CameraBlock.ZoomCamera -> PercentField(Res.string.block_parameter_zoom, block.zoom, scope, NumberRole.ZOOM, { onBlockChange(block.copy(zoom = it)) })
    is BlockDefinition.CallBlock -> CallBlockParameters(block, scope, onBlockChange)
    is BlockDefinition.SendEvent -> SendEventParameters(block, scope, onBlockChange)
    is BlockDefinition.ResultNumber, is BlockDefinition.ResultText, is BlockDefinition.ResultToggle -> ResultBlockParameters(block, scope, onBlockChange)
    is NoteBlock -> WordsField(block.text, Res.string.block_parameter_note, isSingleLine = false) { onBlockChange(block.copy(text = it)) }
    is BlockDefinition.Log -> WordsField(block.message, Res.string.block_parameter_message, isSingleLine = true) { onBlockChange(block.copy(message = it)) }
    is BlockDefinition.Stop, BlockDefinition.RunParentEvent, BlockDefinition.BounceOffEdge, BlockDefinition.RemoveSelf, BlockDefinition.BounceOffOther, BlockDefinition.RemoveOther,
    BlockDefinition.Else, BlockDefinition.End, is BlockDefinition.Kotlin, BlockDefinition.RestartScene, BlockDefinition.StopMusic, CameraBlock.FollowWithCamera, TimeBlock.RepeatForever,
    -> Unit
}

/**
 * What the Block is made of, in the user's own words, as wide as the row.
 */
@Composable
private fun WordsField(words: String, placeholder: StringResource, isSingleLine: Boolean, onWordsChange: (String) -> Unit) = BufferedTextField(
    modifier = Modifier.fillMaxWidth().padding(end = 8.dp),
    value = words,
    onValueChange = onWordsChange,
    placeholder = stringResource(placeholder),
    isSingleLine = isSingleLine,
)

/**
 * A speed of the Actor and its unit.
 */
@Composable
private fun SpeedParameter(speed: NumberValue, scope: BlockScope, onSpeedChange: (NumberValue) -> Unit) {
    NumberValueField(
        label = Res.string.block_parameter_speed,
        value = speed,
        scope = scope,
        role = NumberRole.SPEED,
        onValueChange = onSpeedChange,
    )
    UnitText(Res.string.block_velocity_unit)
}

/**
 * How far each section moves the Blocks in it to the right, in dp.
 */
private const val NESTING_INDENT = 20

/**
 * False for the Blocks whose title says it all; a Kotlin Block's code gets a field of its own below.
 */
private val BlockKind.hasInlineParameters
    get() = when (this) {
        BlockKind.STOP, BlockKind.RUN_PARENT_EVENT, BlockKind.BOUNCE_OFF_EDGE, BlockKind.REMOVE_SELF, BlockKind.BOUNCE_OFF_OTHER,
        BlockKind.REMOVE_OTHER, BlockKind.ELSE, BlockKind.END, BlockKind.KOTLIN, BlockKind.RESTART_SCENE, BlockKind.STOP_MUSIC, BlockKind.FOLLOW_WITH_CAMERA, BlockKind.REPEAT_FOREVER,
        -> false
        BlockKind.SET_VELOCITY, BlockKind.ADD_TO_VELOCITY, BlockKind.MOVE_IN_DIRECTION, BlockKind.MOVE_WITH_KEYS, BlockKind.JUMP_TO, BlockKind.SET_NUMBER, BlockKind.CHANGE_NUMBER,
        BlockKind.SET_TEXT, BlockKind.SET_TOGGLE, BlockKind.SET_COLOR_PROPERTY, BlockKind.CHANGE_NUMBER_LIST, BlockKind.CHANGE_TEXT_LIST, BlockKind.ADD_ACTOR, BlockKind.MOVE_TOWARDS_NEAREST, BlockKind.MOVE_TOWARDS_OTHER, BlockKind.START_TIMER,
        BlockKind.STOP_TIMER, BlockKind.START_ROUTINE, BlockKind.OFFER_INTERACTION, BlockKind.STOP_ROUTINE, BlockKind.SWITCH_STATE, BlockKind.GO_TO_SCENE, BlockKind.PAUSE_GAME, BlockKind.PLAY_SOUND, BlockKind.PLAY_MUSIC,
        BlockKind.NOTE, BlockKind.IF, BlockKind.REPEAT, BlockKind.WITH_ACTORS, BlockKind.WAIT, BlockKind.WAIT_UNTIL, BlockKind.WALK_TO, BlockKind.FOLLOW, BlockKind.KEEP_AWAY, BlockKind.WANDER, BlockKind.PATROL, BlockKind.TURN_TOWARDS, BlockKind.SLOW_TO_STOP, BlockKind.CALL_BLOCK, BlockKind.SEND_EVENT, BlockKind.RESULT_NUMBER, BlockKind.RESULT_TEXT, BlockKind.RESULT_TOGGLE, BlockKind.LOG, BlockKind.SET_FRAME, BlockKind.SET_ANIMATION, BlockKind.SET_COLOR,
        BlockKind.SET_OPACITY, BlockKind.CHANGE_OPACITY, BlockKind.SET_SIZE, BlockKind.SET_SCALE, BlockKind.CHANGE_SCALE, BlockKind.ANIMATE, BlockKind.MOVE_CAMERA, BlockKind.SHAKE_CAMERA, BlockKind.ZOOM_CAMERA,
        -> true
    }
