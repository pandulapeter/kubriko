/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands.managerTypes

import com.pandulapeter.kubrikoCreator.actors.FollowedType
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.ScreenTextDefinition
import com.pandulapeter.kubrikoCreator.actors.textKey
import com.pandulapeter.kubrikoCreator.actors.withTextReplaced
import com.pandulapeter.kubrikoCreator.commands.Applied
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandTarget
import com.pandulapeter.kubrikoCreator.commands.FollowedEdit
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.WriteCommand
import com.pandulapeter.kubrikoCreator.commands.actorTypes.requireBlockTypes
import com.pandulapeter.kubrikoCreator.commands.actorTypes.requireManagerType
import com.pandulapeter.kubrikoCreator.commands.actorTypes.validateText
import com.pandulapeter.kubrikoCreator.commands.changedFieldsOf
import com.pandulapeter.kubrikoCreator.commands.retainedBytesOf
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

@OptIn(EditorMutation::class)
public object EditText : WriteCommand<EditText.Input> {
    override val name: String = "edit_text"
    override val inputSerializer: KSerializer<Input> = Input.serializer()

    override fun target(context: CommandContext, input: Input): CommandTarget? = CommandTarget.BlockType(input.managerType)

    override fun validate(context: CommandContext, input: Input): Rejection? = context.validateTextIndex(input.managerType, input.index)
        ?: context.validateText(input.managerType, input.text, previousFont = context.requireManagerType(input.managerType).texts[input.index].fontFile)

    override fun validateRestoring(context: CommandContext, input: Input): Rejection? = context.validateTextIndex(input.managerType, input.index)

    override fun followed(input: Input, type: FollowedType): Input? = type.text(input.index)?.let { input.copy(managerType = type.now.name, index = it) }

    override fun edit(input: Input, found: Input, type: FollowedType): FollowedEdit<Input, *>? {
        val manager = type.now as? ManagerTypeDefinition ?: return null
        val shown = type.shownText(input.index) ?: return null
        val now = manager.texts.getOrNull(found.index) ?: return null
        return FollowedEdit(ScreenTextDefinition.serializer(), manager.textKey(found.index), shown, input.text, now) { found.copy(text = it) }
    }

    override fun retainedBytes(input: Input): Long = retainedBytesOf(input)

    override suspend fun apply(context: CommandContext, input: Input): Applied {
        val definition = context.requireManagerType(input.managerType)
        context.requireBlockTypes.put(definition.withTextReplaced(input.index, input.text))
        val previous = definition.texts[input.index]
        return Applied(inverse = Invocation(EditText, input.copy(text = previous)), mergePart = changedFieldsOf(ScreenTextDefinition.serializer(), previous, input.text))
    }

    override fun mergeKey(input: Input): Any? = if (input.isTyped) Triple(input.managerType, input.index, name) else null

    /**
     * @param isTyped Whether the change is typed, which merges with what was typed into the same fields of the text before
     *   it, unlike a choice, each of which is a step; the type editor says which, and the AI's edits count as typed.
     */
    @Serializable
    public data class Input(
        @SerialName("managerType") val managerType: String,
        @SerialName("index") val index: Int,
        @SerialName("text") val text: ScreenTextDefinition,
        @Transient val isTyped: Boolean = true,
    )
}
