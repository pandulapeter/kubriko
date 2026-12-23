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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.commands.CommandExecutor
import com.pandulapeter.kubrikoCreator.commands.commandContext
import com.pandulapeter.kubrikoCreator.commands.testScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher

/**
 * The type editor showing [definition] in a project with [others] too, whose commands are applied, undone, and redone for real.
 */
@OptIn(ExperimentalCoroutinesApi::class)
internal class EditedType(definition: BlockTypeDefinition, vararg others: BlockTypeDefinition) {
    private val name = definition.name
    private val testScope = TestScope(UnconfinedTestDispatcher())
    private val context = testScope.commandContext(definition, *others)
    private val blockTypes = context.blockTypes!!
    val commands = CommandExecutor(context, testScope.testScope())

    /**
     * The type as the project has it now.
     */
    val current: BlockTypeDefinition get() = blockTypes.get(name)!!

    val undoableSteps: Int get() = commands.history.value.undoable.size

    @Composable
    fun Editor(highlight: ActorTypeHighlight? = null) {
        val all by blockTypes.types.collectAsState()
        val shown = all.first { it.name == name }
        BlockTypeEditor(
            definition = shown,
            scope = BlockScope.of(shown, all),
            sprites = SpriteChoices(),
            inheritance = if ((shown as? ActorTypeDefinition)?.parent == null) Inheritance() else Inheritance.of(shown, all),
            isChangedByHand = false,
            onCommand = commands::dispatch,
            currentDefinition = { current },
            onCommandIfValid = commands::dispatchIfValid,
            onTypeSelected = {},
            highlight = highlight,
        )
    }
}
