/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.actors.codegen

import com.pandulapeter.kubrikoCreator.actors.ActingBlock
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.codegen.BlockCodeGenerator.DIRECTION_FUNCTION
import com.pandulapeter.kubrikoCreator.actors.codegen.BlockCodeGenerator.SCENE_OFFSET_IMPORT
import com.pandulapeter.kubrikoCreator.actors.codegen.BlockCodeGenerator.SCENE_UNIT_EXTENSION_IMPORT
import com.pandulapeter.kubrikoCreator.actors.codegen.BlockCodeGenerator.offsetCode
import com.pandulapeter.kubrikoCreator.actors.codegen.OtherActorCode.OTHER

/**
 * The statements of the Blocks that move or draw an Actor: on the one whose Block it is, the members its class declares for it, and
 * on the other Actor, those of the interface the classes acted on implement ([ActedOnCode]), so that one changed by hand or
 * converted to code before it was acted on still compiles, and is left as it is.
 */
internal object ActingBlockCode {

    /**
     * What the other Actor is called as that interface. No Property's name starts with an underscore, so the values still read
     * the Properties.
     */
    private const val ACTED_ON = "_other"

    fun of(block: ActingBlock, scope: BlockScope): BlockCode = if (block.onOther) onOther(block, scope) else statement(block, scope, actor = "")

    private fun onOther(block: ActingBlock, scope: BlockScope): BlockCode {
        val statement = statement(block, scope, actor = if (block is BlockDefinition.JumpTo) "$OTHER." else "$ACTED_ON.")
        val line = statement.lines.single()
        return statement.copy(
            lines = listOf(
                when {
                    block is BlockDefinition.SetColor && block.colors.isEmpty() -> line
                    block !is BlockDefinition.JumpTo -> "${ActedOnCode.INTERFACE}.${ActedOnCode.OF_FUNCTION}($OTHER)?.let { $ACTED_ON -> $line }"
                    scope.otherActor?.actorType == null -> "if ($OTHER is ${ActorTypeValueCode.POSITIONABLE}) $line"
                    else -> line
                },
            ),
            // The other Actor's class declares what it needs ([ActedOnTypes]).
            needs = emptySet(),
        )
    }

    /**
     * The one statement of [block], on the Actor [actor] (with the dot after it) is, or the one whose Block it is if it is empty.
     */
    private fun statement(block: ActingBlock, scope: BlockScope, actor: String): BlockCode = when (block) {
        is BlockDefinition.SetVelocity -> movement(actor, "velocity = ${offsetCode(block.x, block.y, scope)}")
        is BlockDefinition.AddToVelocity -> movement(actor, "velocity += ${offsetCode(block.x, block.y, scope)}")
        is BlockDefinition.MoveInDirection -> {
            val arguments = "(${NumberValueCode.float(block.direction, scope)}, ${NumberValueCode.float(block.speed, scope)})"
            BlockCode(
                lines = listOf(if (actor.isEmpty()) "velocity = $DIRECTION_FUNCTION$arguments" else "$actor${ActedOnCode.DIRECTION_FUNCTION}$arguments"),
                needs = setOf(BlockNeed.MOVEMENT, BlockNeed.DIRECTION),
            )
        }
        is BlockDefinition.Stop -> BlockCode(listOf("${actor}velocity = SceneOffset.Zero"), needs = setOf(BlockNeed.MOVEMENT), imports = setOf(SCENE_OFFSET_IMPORT))
        is BlockDefinition.JumpTo -> movement(actor, "body.position = ${offsetCode(block.x, block.y, scope)}")
        is BlockDefinition.SetColor -> AppearanceCode.setColor(block, scope, actor)
        is BlockDefinition.SetOpacity -> AppearanceCode.setOpacity(block, scope, actor)
        is BlockDefinition.ChangeOpacity -> AppearanceCode.changeOpacity(block, scope, actor)
        is BlockDefinition.SetSize -> SizeCode.setSize(block, scope, actor)
        is BlockDefinition.SetScale -> SizeCode.setScale(block, scope, actor)
        is BlockDefinition.ChangeScale -> SizeCode.changeScale(block, scope, actor)
    }

    private fun movement(actor: String, change: String) = BlockCode(
        lines = listOf("$actor$change"),
        needs = setOf(BlockNeed.MOVEMENT),
        // An Actor type's class always imports the extension, and a Manager type only moves other Actors.
        imports = setOfNotNull(SCENE_OFFSET_IMPORT, SCENE_UNIT_EXTENSION_IMPORT.takeIf { actor.isNotEmpty() }),
    )
}
