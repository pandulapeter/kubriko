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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.commands.CommandExecutor
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.commandContext
import com.pandulapeter.kubrikoCreator.commands.gatedChange
import com.pandulapeter.kubrikoCreator.commands.testScope
import com.pandulapeter.kubrikoCreator.ui.FakeTextClipboard
import com.pandulapeter.kubrikoCreator.ui.LocalTextClipboard
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject

/**
 * The type editor showing [definition] in a project with [others] too, whose commands are applied, undone, and redone for real.
 */
@OptIn(ExperimentalCoroutinesApi::class)
internal class EditedType(definition: BlockTypeDefinition, vararg others: BlockTypeDefinition) {
    /**
     * What the type shown is called now.
     */
    var name = definition.name
    private val testScope = TestScope(UnconfinedTestDispatcher())
    private val context = testScope.commandContext(definition, *others)
    private val blockTypes = context.blockTypes!!
    val commands = CommandExecutor(context, testScope.testScope())
    val clipboard = FakeTextClipboard()

    /**
     * The type as the project has it now.
     */
    val current: BlockTypeDefinition get() = blockTypes.get(name)!!

    val undoableSteps: Int get() = commands.history.value.undoable.size

    /**
     * Makes [invocation] as an AI client does once [gate] opens, behind which every change asked for until then waits.
     */
    fun <I> changeByAi(gate: CompletableDeferred<Unit>, invocation: Invocation<I>) {
        val arguments = Json.encodeToJsonElement(invocation.command.inputSerializer, invocation.input).jsonObject
        commands.dispatch(gatedChange(gate))
        testScope.testScope().launch { commands.call(invocation.command.name, arguments) }
    }

    /**
     * The editor of the type, in the scope [scopeOf] gives it among every type.
     */
    @Composable
    fun Editor(highlight: ActorTypeHighlight? = null, scopeOf: (BlockTypeDefinition, List<BlockTypeDefinition>) -> BlockScope = { shown, all -> BlockScope.of(shown, all) }) {
        val all by blockTypes.types.collectAsState()
        val shown = all.first { it.name == name }
        CompositionLocalProvider(LocalTextClipboard provides clipboard, LocalBlockTurning provides rememberBlockTurning(context)) {
            BlockTypeEditor(
                definition = shown,
                scope = scopeOf(shown, all),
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
}
