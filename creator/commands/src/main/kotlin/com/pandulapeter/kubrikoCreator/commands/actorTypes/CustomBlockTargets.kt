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
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.CustomBlockCallers
import com.pandulapeter.kubrikoCreator.actors.CustomBlockResult
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.KotlinIdentifiers
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.ProjectCustomBlocks
import com.pandulapeter.kubrikoCreator.actors.call
import com.pandulapeter.kubrikoCreator.actors.customBlockCallersOf
import com.pandulapeter.kubrikoCreator.actors.customBlockCalls
import com.pandulapeter.kubrikoCreator.actors.customBlockDeclarersOf
import com.pandulapeter.kubrikoCreator.actors.customBlockOwnerOf
import com.pandulapeter.kubrikoCreator.actors.customBlocks
import com.pandulapeter.kubrikoCreator.actors.customBlocksTakingTime
import com.pandulapeter.kubrikoCreator.commands.Applied
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.CompositeCommand
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.LookupProblem
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.ReplaceFiles
import com.pandulapeter.kubrikoCreator.commands.ReplaceTypes
import com.pandulapeter.kubrikoCreator.commands.SimilarNames
import com.pandulapeter.kubrikoCreator.context.RelationSubject
import com.pandulapeter.kubrikoCreator.context.UsagePlace
import com.pandulapeter.kubrikoCreator.context.kotlinUsagesOf
import java.io.IOException

/**
 * A custom Block as the commands changing it see it: the type that owns it ([customBlockOwnerOf]), the types declaring it
 * (which all take the same parameters), and the types whose calls may reach it.
 */
internal class CustomBlockTarget(
    val owner: String,
    val name: String,
    val declarers: List<String>,
    val callerTypes: List<String>,
    val callers: CustomBlockCallers,
)

/**
 * Why [typeName] has no custom Block called [name] of its own or inherited to change.
 */
internal fun CommandContext.validateCustomBlock(typeName: String, name: String): Rejection? = validateType(typeName, allowsProject = true) ?: run {
    val names = scopeOf(requireType(typeName)).customBlocks.filter { it.word == null }.map { it.name }
    if (name in names) null else SimilarNames.rejection(LookupProblem.CUSTOM_BLOCK_UNKNOWN, LookupProblem.CUSTOM_BLOCK_UNKNOWN_SIMILAR, name, names, typeName, name)
}

/**
 * The custom Block [name] that [typeName] has, which the command validated ([validateCustomBlock]).
 */
internal fun CommandContext.customBlockTarget(typeName: String, name: String): CustomBlockTarget {
    val types = requireBlockTypes.types.value
    val family = model.family
    val isProjects = typeName == ProjectCustomBlocks.TYPE_NAME ||
        (types.firstOrNull { it.name == typeName } is ActorTypeDefinition && customBlockDeclarersOf(customBlockOwnerOf(typeName, name, types, family), name, types, family).isEmpty())
    if (isProjects) {
        // Every Actor type may call it, unless it declares one of the name, whose calls don't reach the project's.
        val callers = requireBlockTypes.actorTypes.value.map { it.name }.filter { caller -> customBlockDeclarersOf(customBlockOwnerOf(caller, name, types, family), name, types, family).isEmpty() }
        return CustomBlockTarget(ProjectCustomBlocks.TYPE_NAME, name, listOf(ProjectCustomBlocks.TYPE_NAME), listOf(ProjectCustomBlocks.TYPE_NAME) + callers, CustomBlockCallers(name, manager = null))
    }
    val owner = customBlockOwnerOf(typeName, name, types, family)
    val isManagerType = types.firstOrNull { it.name == owner } is ManagerTypeDefinition
    return CustomBlockTarget(
        owner = owner,
        name = name,
        declarers = customBlockDeclarersOf(owner, name, types, family),
        callerTypes = if (isManagerType) types.map { it.name } else customBlockCallersOf(owner, types, family),
        callers = CustomBlockCallers(name, manager = owner.takeIf { isManagerType }),
    )
}

/**
 * The declaration of [target] its owner has, whose parameters every declaration of it has too.
 */
internal fun CommandContext.declarationOf(target: CustomBlockTarget): EventDefinition =
    target.declarers.firstNotNullOf { declarer -> requireType(declarer).customBlocks.firstOrNull { it.name == target.name } }

/**
 * Applies [change] to every type that declares or calls [target], as one step whose undo puts back each type it changed,
 * and the files of its Kotlin bodies, whose signatures follow it ([kotlinBodyFilesAfter]) when it is called [newName].
 */
internal suspend fun CommandContext.changeCustomBlock(target: CustomBlockTarget, newName: String = target.name, change: (BlockTypeDefinition) -> BlockTypeDefinition): Applied {
    val before = target.declarers.associateWith { requireType(it) }
    val changed = (target.declarers + target.callerTypes).distinct().mapNotNull { name -> requireType(name).let { type -> change(type).takeIf { it != type } } }
    val files = when (val outcome = kotlinBodyFilesAfter(before, changed.associateBy { it.name }, target.name, newName)) {
        is KotlinBodyFiles.Refused -> return Applied.failed(outcome.rejection)
        is KotlinBodyFiles.Changed -> outcome.contents
    }
    val applied = ReplaceTypes.apply(this, ReplaceTypes.Input(changed.ifEmpty { listOf(requireType(target.owner)) }))
    if (files.isEmpty()) return applied
    val filesApplied = try {
        ReplaceFiles.apply(this, ReplaceFiles.Input(files))
    } catch (exception: IOException) {
        applied.inverse?.apply(this)
        return Applied.failed(Rejection(CommandProblem.KOTLIN_BODY_NOT_WRITTEN, files.keys.last(), exception.message ?: exception.toString()))
    }
    return applied.copy(inverse = Invocation(CompositeCommand, CompositeCommand.Input(listOfNotNull(filesApplied.inverse, applied.inverse))))
}

/**
 * Why [target] can't change what it works out to [result]: a Result Block of what it works out now would be left in it,
 * a value or a condition still reads it, or Kotlin would stop compiling: a Kotlin Block of it returning (with a value or
 * without, which the function's new type may not take), or, once it works out something else, Kotlin calling it, which
 * may use what it works out now.
 */
internal fun CommandContext.validateResultChange(target: CustomBlockTarget, result: CustomBlockResult?): Rejection? {
    val current = declarationOf(target).result
    if (current == result) return null
    if (current == null && target.name in scopeOf(requireType(target.owner)).customBlocksTakingTime) return Rejection(CommandProblem.RESULT_OF_CUSTOM_BLOCK_TAKING_TIME, target.name)
    val declarations = target.declarers.flatMap { declarer -> requireType(declarer).customBlocks.filter { it.name == target.name }.map { declarer to it } }
    declarations.firstOrNull { (_, event) -> event.blocks.any { block -> block.givesResult(current) } }
        ?.let { (declarer, _) -> return Rejection(CommandProblem.RESULT_BLOCKS_LEFT, declarer, checkNotNull(current).kind.serialName) }
    declarations.firstOrNull { (_, event) -> event.blocks.any { block -> block is BlockDefinition.Kotlin && returnsFromFunction(block.code, target.name) } }
        ?.let { (declarer, _) -> return Rejection(CommandProblem.RESULT_RETURNED_IN_KOTLIN, declarer, target.name) }
    resultReaderOf(target)?.let { return Rejection(CommandProblem.RESULT_STILL_READ, it, target.name) }
    if (current == null) return null
    return kotlinCallerOf(target)?.let { Rejection(CommandProblem.RESULT_CALLED_IN_KOTLIN, it, target.name) }
}

/**
 * The first type with a value or a condition reading what [target] works out, or null if none does.
 */
internal fun CommandContext.resultReaderOf(target: CustomBlockTarget): String? = target.callerTypes.firstOrNull { caller ->
    requireType(caller).events.any { event -> event.blocks.any { block -> block.customBlockCalls.any { it.readsResult != null && target.callers.isCalledBy(caller, it.call) } } }
}

/**
 * The first type whose Kotlin calls [target], which can't follow a change of what its function takes or gives, or null if none does.
 */
internal fun CommandContext.kotlinCallerOf(target: CustomBlockTarget): String? =
    kotlinUsagesOf(RelationSubject.CustomBlock(target.owner, target.name), model.typesWithStandIns, model.family)
        .firstOrNull()
        ?.let { usage -> ((usage.place as? UsagePlace.InModel)?.place?.owner as? RelationSubject.Type)?.name ?: target.owner }

/**
 * Whether [code] has a `return` that ends the function it is in, called [functionName]: not one in a comment or a string's
 * text, nor one labeled with another name (`return@forEach`), which only ends a lambda.
 */
internal fun returnsFromFunction(code: String, functionName: String): Boolean = KotlinIdentifiers.find(code).any { occurrence ->
    val labelStart = occurrence.range.last + 2
    val labelEnd = labelStart + functionName.length
    occurrence.name == "return" &&
        (code.getOrNull(labelStart - 1) != '@' || (code.startsWith(functionName, labelStart) && code.getOrNull(labelEnd)?.let { it.isLetterOrDigit() || it == '_' } != true))
}

private fun BlockDefinition.givesResult(result: CustomBlockResult?) = when (this) {
    is BlockDefinition.ResultNumber -> result == CustomBlockResult.NUMBER
    is BlockDefinition.ResultText -> result == CustomBlockResult.TEXT
    is BlockDefinition.ResultToggle -> result == CustomBlockResult.TOGGLE
    else -> false
}
