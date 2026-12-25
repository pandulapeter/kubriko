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

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.Switch
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.CameraBlock
import com.pandulapeter.kubrikoCreator.actors.ConversationBlock
import com.pandulapeter.kubrikoCreator.actors.ListBlock
import com.pandulapeter.kubrikoCreator.actors.NoteBlock
import com.pandulapeter.kubrikoCreator.actors.NumberRole
import com.pandulapeter.kubrikoCreator.actors.OfferInteraction
import com.pandulapeter.kubrikoCreator.actors.RoutineBlock
import com.pandulapeter.kubrikoCreator.actors.SavingBlock
import com.pandulapeter.kubrikoCreator.actors.StoryBlock
import com.pandulapeter.kubrikoCreator.actors.TimeBlock
import com.pandulapeter.kubrikoCreator.actors.ToggleValue
import com.pandulapeter.kubrikoCreator.actors.propertyReference
import com.pandulapeter.kubrikoCreator.actors.withPropertyReference
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.block_parameter_by
import kubriko.creator.generated.resources.block_parameter_value

/**
 * The parameters of a Block that changes a Property: which of the Properties in [scope] (of the kind the Block needs)
 * it changes, and the value.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PropertyBlockParameters(
    block: BlockDefinition,
    scope: BlockScope,
    onBlockChange: (BlockDefinition) -> Unit,
) = FlowRow(
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalArrangement = Arrangement.spacedBy(4.dp),
    itemVerticalAlignment = Alignment.CenterVertically,
) {
    val reference = block.propertyReference ?: return@FlowRow
    PropertyChoice(reference, scope) { onBlockChange(block.withPropertyReference(it.manager, it.name)) }
    if (propertyChoices(scope, reference.kind).isEmpty()) return@FlowRow
    when (block) {
        is BlockDefinition.SetNumber -> NumberValueField(
            label = Res.string.block_parameter_value,
            value = block.value,
            scope = scope,
            role = NumberRole.VALUE,
            onValueChange = { onBlockChange(block.copy(value = it)) },
        )
        is BlockDefinition.ChangeNumber -> NumberValueField(
            label = Res.string.block_parameter_by,
            value = block.by,
            scope = scope,
            role = NumberRole.VALUE,
            onValueChange = { onBlockChange(block.copy(by = it)) },
        )
        is BlockDefinition.SetText -> TextValueField(block.value, scope, fieldWidth = 180.dp) { onBlockChange(block.copy(value = it)) }
        is BlockDefinition.SetToggle -> ToggleValueField(block.value, scope, onValueChange = { onBlockChange(block.copy(value = it)) }) { isOn ->
            Switch(checked = isOn, onCheckedChange = { onBlockChange(block.copy(value = ToggleValue.Fixed(it))) })
        }
        is BlockDefinition.SetColorProperty -> ColorValueField(
            value = block.value,
            scope = scope,
            onValueChange = { onBlockChange(block.copy(value = it)) },
        )
        is ListBlock -> ListChangeFields(block, scope, onBlockChange)
        is BlockDefinition.SetVelocity, is BlockDefinition.AddToVelocity, is BlockDefinition.MoveInDirection, is BlockDefinition.MoveWithKeys, is BlockDefinition.Stop, BlockDefinition.RunParentEvent,
        is BlockDefinition.JumpTo, is BlockDefinition.MoveTowardsOther, BlockDefinition.BounceOffEdge, BlockDefinition.RemoveSelf, BlockDefinition.BounceOffOther,
        BlockDefinition.RemoveOther, is BlockDefinition.AddActor, is BlockDefinition.MoveTowardsNearest,
        is BlockDefinition.StartTimer, is BlockDefinition.StopTimer, is BlockDefinition.SwitchState, is BlockDefinition.GoToScene, BlockDefinition.RestartScene,
        is BlockDefinition.PauseGame, is BlockDefinition.PlaySound, is BlockDefinition.PlayMusic, BlockDefinition.StopMusic, CameraBlock.FollowWithCamera, is CameraBlock.MoveCamera, is CameraBlock.ShakeCamera, is CameraBlock.ZoomCamera,
        is BlockDefinition.SetFrame, is BlockDefinition.SetAnimation, is BlockDefinition.SetColor, is BlockDefinition.SetOpacity,
        is BlockDefinition.ChangeOpacity, is BlockDefinition.SetSize, is BlockDefinition.SetScale, is BlockDefinition.ChangeScale, is BlockDefinition.Animate, is BlockDefinition.If, is BlockDefinition.WithActors, BlockDefinition.Else, is BlockDefinition.Repeat, BlockDefinition.End, is BlockDefinition.CallBlock, is BlockDefinition.SendEvent, is BlockDefinition.Log,
        is BlockDefinition.Kotlin, is BlockDefinition.ResultNumber, is BlockDefinition.ResultText, is BlockDefinition.ResultToggle, is TimeBlock, is RoutineBlock, is OfferInteraction, is NoteBlock, is ConversationBlock, is StoryBlock, is SavingBlock,
        -> Unit
    }
}
