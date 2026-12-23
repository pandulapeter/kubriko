/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.staticCompositionLocalOf
import com.pandulapeter.kubrikoCreator.actors.ResourceKind
import com.pandulapeter.kubrikoCreator.commands.CommandExecutor
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.actorTypes.drawingActorAsNewSprite
import com.pandulapeter.kubrikoCreator.commands.resources.AddResource
import com.pandulapeter.kubrikoCreator.commands.resources.CreateSprite
import com.pandulapeter.kubrikoCreator.commands.resources.newResourcePathsOf
import com.pandulapeter.kubrikoCreator.ui.sprites.SpriteEditorState
import com.pandulapeter.kubrikoCreator.ui.sprites.makeSprite
import com.pandulapeter.kubrikoCreator.workspace.SelectionController
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.action_add_sprite
import org.jetbrains.compose.resources.stringResource

/**
 * How an Actor type gets a sprite the project doesn't have yet, each as one step to undo.
 *
 * @param onDraw Makes a new, see-through sprite of a name and size, draws the Actor type as it, and opens it to be drawn on,
 *   unless it is refused, returning why.
 * @param onAdd Asks for image files, adds them, and draws the Actor type as the first.
 */
internal class NewActorSprites(
    val onDraw: (actorType: String, name: String, width: Int, height: Int) -> Rejection?,
    val onAdd: (actorType: String) -> Unit,
)

/**
 * The open project's [NewActorSprites], or null where there is none.
 */
internal val LocalNewActorSprites = staticCompositionLocalOf<NewActorSprites?> { null }

@Composable
internal fun rememberNewActorSprites(commands: CommandExecutor, selection: SelectionController?, spriteEditor: SpriteEditorState): NewActorSprites {
    val scope = rememberCoroutineScope()
    val fileChoosing = LocalFileChoosing.current
    val chooseTitle = stringResource(Res.string.action_add_sprite)
    return remember(commands, selection, spriteEditor, scope, fileChoosing, chooseTitle) {
        NewActorSprites(
            onDraw = { actorType, name, width, height ->
                val path = ResourceKind.pathOf(ResourceKind.SPRITE, name, "png")
                commands.makeSprite(drawingActorAsNewSprite(actorType, path, listOf(Invocation(CreateSprite, CreateSprite.Input(path, width, height)))), path, selection, spriteEditor, scope)
            },
            onAdd = { actorType ->
                val sources = fileChoosing.resourceFiles(ResourceKind.SPRITE, chooseTitle)
                val adding = sources.zip(commands.context.newResourcePathsOf(sources.map { it.name })).mapNotNull { (source, path) -> path?.let { AddResource.Input(source.file.path, it) } }
                adding.firstOrNull()?.let { first -> commands.dispatch(drawingActorAsNewSprite(actorType, first.path, adding.map { Invocation(AddResource, it) })) }
            },
        )
    }
}
