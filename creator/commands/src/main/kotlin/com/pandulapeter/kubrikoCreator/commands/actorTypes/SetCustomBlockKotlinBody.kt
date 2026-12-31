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

import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.FollowedType
import com.pandulapeter.kubrikoCreator.actors.ProjectCustomBlocks
import com.pandulapeter.kubrikoCreator.actors.codegen.KotlinBodies
import com.pandulapeter.kubrikoCreator.actors.withCustomBlockDetails
import com.pandulapeter.kubrikoCreator.commands.Applied
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.CommandTarget
import com.pandulapeter.kubrikoCreator.commands.CompositeCommand
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.RemoveCreatedFile
import com.pandulapeter.kubrikoCreator.commands.ReplaceFiles
import com.pandulapeter.kubrikoCreator.commands.ReplaceTypes
import com.pandulapeter.kubrikoCreator.commands.WriteCommand
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import com.pandulapeter.kubrikoCreator.project.withEachLineBreakOf
import kotlinx.coroutines.withContext
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.io.File
import java.io.IOException

/**
 * Writes a custom Block in Kotlin, or in Blocks again. Turning its Kotlin body on makes its file
 * ([KotlinBodies.pathOf]) unless one is there (whose declaration it brings up to the custom Block's signature), which is the
 * user's from then on, so undoing removes it only while it
 * still holds what it was made with ([RemoveCreatedFile]); turning it off leaves the file as it is.
 */
@OptIn(EditorMutation::class)
public object SetCustomBlockKotlinBody : WriteCommand<SetCustomBlockKotlinBody.Input> {
    override val name: String = "set_custom_block_kotlin_body"
    override val inputSerializer: KSerializer<Input> = Input.serializer()

    override fun target(context: CommandContext, input: Input): CommandTarget? = CommandTarget.BlockType(input.actorType)

    override fun validate(context: CommandContext, input: Input): Rejection? = context.validateCustomBlock(input.actorType, input.customBlock) ?: run {
        val target = context.customBlockTarget(input.actorType, input.customBlock)
        val declaration = context.declarationOf(target)
        val family = context.model.family
        when {
            !input.isKotlin || declaration.kotlinBody -> null
            target.owner == ProjectCustomBlocks.TYPE_NAME -> Rejection(CommandProblem.PROJECT_BLOCK_KOTLIN_BODY)
            context.requireBlockTypes.codeLocation == null -> Rejection(CommandProblem.NO_ACTOR_TYPES)
            context.requireType(target.owner) is ActorTypeDefinition && family.familyOf(family.rootOf(target.owner)).size > 1 -> Rejection(CommandProblem.KOTLIN_BODY_IN_FAMILY, target.owner)
            declaration.otherActorType != null -> Rejection(CommandProblem.KOTLIN_BODY_WITH_OTHER, target.name)
            declaration.blocks.isNotEmpty() -> Rejection(CommandProblem.KOTLIN_BODY_HAS_BLOCKS, target.name)
            else -> null
        }
    }

    override fun followed(input: Input, type: FollowedType): Input? = input.copy(actorType = type.now.name)

    override fun retainedBytes(input: Input): Long = 0

    override suspend fun apply(context: CommandContext, input: Input): Applied {
        val target = context.customBlockTarget(input.actorType, input.customBlock)
        val definition = context.requireType(target.owner)
        val declaration = context.declarationOf(target)
        if (declaration.kotlinBody == input.isKotlin) return Applied(inverse = null, isUnchanged = true)
        val changed = definition.withCustomBlockDetails(target.name) { it.copy(kotlinBody = input.isKotlin) }
        if (!input.isKotlin) return ReplaceTypes.apply(context, ReplaceTypes.Input(listOf(changed)))
        val location = checkNotNull(context.requireBlockTypes.codeLocation)
        val path = KotlinBodies.pathOf(location, target.owner, target.name)
        val bytes = KotlinBodies.textOf(location, target.owner, target.name, declaration.parameters, declaration.result, declaration.description).toByteArray()
        val file = try {
            withContext(context.ioDispatcher) { if (File(context.project.rootDirectory, path).exists()) null else ReplaceFiles.writeNew(context, path, bytes) }
        } catch (exception: IOException) {
            return Applied.failed(Rejection(CommandProblem.KOTLIN_BODY_NOT_WRITTEN, path, exception.message ?: exception.toString()))
        }
        val applied = try {
            ReplaceTypes.apply(context, ReplaceTypes.Input(listOf(changed)))
        } catch (exception: Exception) {
            file?.let { withContext(context.ioDispatcher) { runCatching { ReplaceFiles.delete(context, it) }.exceptionOrNull()?.let(exception::addSuppressed) } }
            throw exception
        }
        if (file == null) return applied.withSignatureFollowed(context, path, target.owner, target.name, KotlinBodies.signatureOf(target.owner, target.name, declaration.parameters, declaration.result))
        return applied.copy(inverse = Invocation(CompositeCommand, CompositeCommand.Input(listOfNotNull(Invocation(RemoveCreatedFile, RemoveCreatedFile.Input(path, bytes)), applied.inverse))))
    }

    /**
     * [this] change with the declaration in the file at [path], which was there already and may predate changes made while
     * the custom Block was written in Blocks, made [signature]; a file no longer declaring it is left to the user.
     */
    private suspend fun Applied.withSignatureFollowed(context: CommandContext, path: String, typeName: String, name: String, signature: String): Applied {
        val changed = try {
            withContext(context.ioDispatcher) {
                val text = File(context.project.rootDirectory, path).readText()
                KotlinBodies.withSignature(text, typeName, name, signature)?.withEachLineBreakOf(text)?.takeIf { it != text }
            }
        } catch (_: IOException) {
            null
        } ?: return this
        val filesApplied = try {
            ReplaceFiles.apply(context, ReplaceFiles.Input(mapOf(path to changed.toByteArray())))
        } catch (exception: IOException) {
            inverse?.apply(context)
            return Applied.failed(Rejection(CommandProblem.KOTLIN_BODY_NOT_WRITTEN, path, exception.message ?: exception.toString()))
        }
        return copy(inverse = Invocation(CompositeCommand, CompositeCommand.Input(listOfNotNull(filesApplied.inverse, inverse))))
    }

    @Serializable
    public data class Input(
        @SerialName("actorType") val actorType: String,
        @SerialName("customBlock") val customBlock: String,
        @SerialName("isKotlin") val isKotlin: Boolean,
    )
}
