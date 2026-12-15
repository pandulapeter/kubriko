/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ai.assistant

import com.agentclientprotocol.model.ContentBlock
import com.pandulapeter.kubrikoCreator.actors.BlockTypeKind
import com.pandulapeter.kubrikoCreator.actors.DefinitionPaths
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.ProjectCustomBlocks
import com.pandulapeter.kubrikoCreator.commands.actorTypes.serialName
import com.pandulapeter.kubrikoCreator.console.ConsoleEntry
import java.util.Base64

/**
 * What the user is looking at, offered to the agent with their next message: as links naming the file the agent
 * reads when it needs to, rather than pasted content, except for a console problem, which is short, and pictures
 * ([Screenshot]), sent as images to agents that take images.
 */
public sealed interface AttentionChip {

    /**
     * Tells chips apart, so that one the user turned on or off stays so while it is the same.
     */
    public val key: String

    /**
     * Whether the chip is sent unless the user leaves it out; otherwise it is sent only once the user turns it on.
     */
    public val isOnByDefault: Boolean get() = true

    /**
     * Whether the chip is sent, given the [toggled] keys: those the user turned from how they are by default.
     */
    public fun isSentWith(toggled: Set<String>): Boolean = isOnByDefault != (key in toggled)

    /**
     * What the chip adds to the prompt it is sent with.
     */
    public fun toContent(): ContentBlock

    /**
     * The Scene open in the editor.
     */
    public data class Scene(
        val name: String,
    ) : AttentionChip {
        override val key: String get() = "scene:$name"

        override fun toContent(): ContentBlock = ContentBlock.ResourceLink(
            name = "Scene $name",
            uri = "$URI_SCHEME://scenes/$name",
            description = "The Scene open in the editor: $name.json in composeResources/files/scenes.",
        )
    }

    /**
     * The Actor type or Manager type selected.
     */
    public data class BlockType(
        val name: String,
        val isManager: Boolean,
    ) : AttentionChip {
        override val key: String get() = "type:$name"

        override fun toContent(): ContentBlock = ContentBlock.ResourceLink(
            name = if (name == ProjectCustomBlocks.TYPE_NAME) SHARED_CUSTOM_BLOCKS.replaceFirstChar { it.uppercase() } else (if (isManager) "Manager type " else "Actor type ") + name,
            uri = "$URI_SCHEME://types/$name",
            description = if (name == ProjectCustomBlocks.TYPE_NAME) {
                "The shared custom Blocks open in the editor, each a file in ${DefinitionPaths.PROJECT_BLOCKS_DIRECTORY}."
            } else {
                "The type selected in the editor, in ${fileOf(name, isManager)}."
            },
        )
    }

    /**
     * The Event shown in the type editor, by its index among the type's Events, as commands address Events.
     */
    public data class Event(
        val typeName: String,
        val isManager: Boolean,
        val index: Int,
        val type: EventType,
    ) : AttentionChip {
        override val key: String get() = "event:$typeName:$index:$type"

        override fun toContent(): ContentBlock = ContentBlock.ResourceLink(
            name = "Event $index (${type.serialName}) of " + if (typeName == ProjectCustomBlocks.TYPE_NAME) SHARED_CUSTOM_BLOCKS else (if (isManager) "Manager type " else "Actor type ") + typeName,
            uri = "$URI_SCHEME://types/$typeName/events/$index",
            description = "The Event selected in the editor, by its index " +
                if (typeName == ProjectCustomBlocks.TYPE_NAME) "among the files in ${DefinitionPaths.PROJECT_BLOCKS_DIRECTORY}, by name." else "in ${fileOf(typeName, isManager)}.",
        )
    }

    /**
     * A picture, captured when the message is sent ([contentOf]).
     */
    public sealed interface Screenshot : AttentionChip

    /**
     * What the running game shows.
     */
    public data object GameScreen : Screenshot {
        override val key: String get() = "game"

        override fun toContent(): ContentBlock = ContentBlock.Text("A screenshot of the running game follows.")
    }

    /**
     * The open Scene as the Scene editor draws it, sent only once the user turns it on for this Scene, since a picture with
     * every message costs far more than the Scene's link.
     */
    public data class SceneScreen(
        val sceneName: String,
    ) : Screenshot {
        override val key: String get() = "scene-screen:$sceneName"

        override val isOnByDefault: Boolean get() = false

        override fun toContent(): ContentBlock = ContentBlock.Text("A picture of the open Scene as the Scene editor shows it follows.")
    }

    /**
     * A problem in the console: the latest one, or the one the user asks about ([isChosen]), which is sent even after the
     * latest one was turned off while it was the same.
     */
    public data class Problem(
        val message: String,
        val location: String?,
        val isChosen: Boolean = false,
    ) : AttentionChip {
        override val key: String get() = (if (isChosen) "chosen-problem" else "problem") + ":$location:$message"

        override fun toContent(): ContentBlock = ContentBlock.Text("A problem in the console: " + listOfNotNull(location, message).joinToString(": "))
    }

    public companion object {
        private const val URI_SCHEME = "kubriko-creator"

        /**
         * The chips for the editor's state: the open Scene (and its picture), otherwise the selected type and the Event shown
         * of it ([shownEvent], left out when it is another type's), and the console's latest problem, unless something went
         * well after it ([latestProblem], as `ConsoleLines.latestProblem` keeps it), or instead the one the user asks about
         * ([chosenProblem]).
         */
        public fun of(
            openScene: String?,
            selectedType: String?,
            isSelectedTypeManager: Boolean,
            latestProblem: ConsoleEntry.Failing?,
            canSendGameScreen: Boolean = false,
            shownEvent: Event? = null,
            canSendSceneScreen: Boolean = false,
            chosenProblem: ConsoleEntry.Failing? = null,
        ): List<AttentionChip> = listOfNotNull(
            openScene?.let(::Scene),
            openScene?.takeIf { canSendSceneScreen }?.let(::SceneScreen),
            selectedType?.takeIf { openScene == null }?.let { BlockType(it, isSelectedTypeManager) },
            shownEvent?.takeIf { openScene == null && it.typeName == selectedType },
            (chosenProblem ?: latestProblem)?.let { Problem(it.message, it.location, isChosen = chosenProblem != null) },
            GameScreen.takeIf { canSendGameScreen },
        )

        /**
         * What [chips] send: each one's content, and for a [Screenshot] the PNG [capture] takes, left out if it takes none.
         */
        public suspend fun contentOf(chips: List<AttentionChip>, capture: suspend (Screenshot) -> ByteArray?): List<ContentBlock> = chips.flatMap { chip ->
            if (chip is Screenshot) {
                capture(chip)?.let { png -> listOf(chip.toContent(), ContentBlock.Image(data = Base64.getEncoder().encodeToString(png), mimeType = "image/png")) }.orEmpty()
            } else {
                listOf(chip.toContent())
            }
        }
    }
}

/**
 * What the AI is told the stand-in of the shared custom Blocks ([ProjectCustomBlocks.TYPE_NAME]) is.
 */
private const val SHARED_CUSTOM_BLOCKS = "the shared custom Blocks"

private fun fileOf(typeName: String, isManager: Boolean) = "$typeName.json in " + DefinitionPaths.folderPath(if (isManager) BlockTypeKind.MANAGER else BlockTypeKind.ACTOR, "")
