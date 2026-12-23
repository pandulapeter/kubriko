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
import com.pandulapeter.kubrikoCreator.actors.ActorTypeFamily
import com.pandulapeter.kubrikoCreator.actors.BlockArgument
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.CallsCustomBlock
import com.pandulapeter.kubrikoCreator.actors.CustomBlockCalls
import com.pandulapeter.kubrikoCreator.actors.CustomBlockNaming
import com.pandulapeter.kubrikoCreator.actors.DefinitionKinds
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.KotlinWord
import com.pandulapeter.kubrikoCreator.actors.ProjectCustomBlocks
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.PropertyKind
import com.pandulapeter.kubrikoCreator.actors.PropertyNaming
import com.pandulapeter.kubrikoCreator.actors.actorsGivenTo
import com.pandulapeter.kubrikoCreator.actors.customBlocks
import com.pandulapeter.kubrikoCreator.actors.fixedText
import com.pandulapeter.kubrikoCreator.actors.haveSameSignature
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.LookupProblem
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.SimilarNames

/**
 * Why the custom Block [event] can't be one of the type [scope] is about, as far as the type alone tells: its name (one
 * [otherNames], the type's other custom Blocks, don't have; one it inherits it replaces), and its parameters. Its
 * family's other members are checked by [validateFamilyCustomBlocks].
 */
internal fun validateCustomBlock(event: EventDefinition, scope: BlockScope, otherNames: List<String>): Rejection? =
    CustomBlockNaming.validate(event.name.orEmpty(), otherNames)?.let(::Rejection)
        ?: validateParameters(event.parameters, scope)

/**
 * Why [parameters] can't be a custom Block's of the type [scope] is about: a parameter of a kind a call can't give, named
 * as no Property may be, twice, or as one of the type's Properties (its family's too), which it would hide.
 */
internal fun validateParameters(parameters: List<PropertyDefinition>, scope: BlockScope): Rejection? = parameters.indices.firstNotNullOfOrNull { index ->
    val parameter = parameters[index]
    when {
        parameter is PropertyDefinition.Number && !parameter.initialValue.isFinite() -> Rejection(CommandProblem.NUMBER_INVALID)
        parameters.take(index).any { it.name.equals(parameter.name, ignoreCase = true) } -> Rejection(CommandProblem.PARAMETER_TAKEN)
        scope.properties.any { it.name.equals(parameter.name, ignoreCase = true) } -> Rejection(CommandProblem.PARAMETER_IS_PROPERTY, scope.typeName, parameter.name)
        else -> PropertyNaming.validateLocal(parameter.name, emptyList(), scope.kind)?.let(::Rejection) ?: validateStartingValue(parameter, scope)
    }
}

/**
 * Why [parameter] can't start as what it does: an Actor type, a sound, music, or a Scene that isn't there, or a key Compose
 * doesn't have. An empty one names none, which is fine.
 */
private fun validateStartingValue(parameter: PropertyDefinition, scope: BlockScope): Rejection? = when (parameter) {
    is PropertyDefinition.ActorType -> parameter.initialValue.ifEmpty { null }?.takeIf { it !in scope.actorTypeNames }
        ?.let { missingActorType(it, scope.actorTypeNames, scope.managerTypes.map { manager -> manager.name }) }
    is PropertyDefinition.Sound -> parameter.initialValue.ifEmpty { null }?.let { scope.audioFiles?.missingSound(it) }
    is PropertyDefinition.Music -> parameter.initialValue.ifEmpty { null }?.let { scope.audioFiles?.missingMusic(it) }
    is PropertyDefinition.Scene -> parameter.initialValue.ifEmpty { null }?.takeIf { scope.sceneNames?.contains(it) == false }
        ?.let { SimilarNames.rejection(LookupProblem.SCENE_MISSING, LookupProblem.SCENE_MISSING_SIMILAR, it, scope.sceneNames.orEmpty(), it) }
    is PropertyDefinition.Key -> parameter.initialValue.takeUnless { it.isKnown }?.let(::unknownKey)
    is PropertyDefinition.Number, is PropertyDefinition.Text, is PropertyDefinition.Toggle, is PropertyDefinition.Color -> null
    is PropertyDefinition.NumberList, is PropertyDefinition.TextList, is PropertyDefinition.Actor, is PropertyDefinition.Place -> Rejection(CommandProblem.PARAMETER_KIND_NOT_ALLOWED)
}

/**
 * Why [block] can't call what it calls from the Blocks [scope] is about: a custom Block that isn't there, one without the
 * result a value or a condition reads, a parameter it doesn't have or of another kind, one given twice, or a call that
 * would run the custom Block it is in again. One left unchosen is allowed, as a Property is.
 */
internal fun validateCall(block: CallsCustomBlock, scope: BlockScope): Rejection? {
    if (block.block.isEmpty()) return null
    val manager = block.manager
    if (manager != null && scope.propertiesOf(manager) == null) return missingManagerType(manager, scope.managerTypes.map { it.name }, scope.actorTypeNames)
    val owner = manager ?: scope.typeName
    val signature = scope.customBlockOf(block.block, manager) ?: return SimilarNames.rejection(
        LookupProblem.CUSTOM_BLOCK_UNKNOWN,
        LookupProblem.CUSTOM_BLOCK_UNKNOWN_SIMILAR,
        block.block,
        if (scope.isOwnManager(manager)) scope.customBlocks.map { it.name } else scope.managerTypes.first { it.name == manager }.customBlocks.mapNotNull { it.name },
        owner,
        block.block,
    )
    if (block.readsResult == null && signature.word?.isProperty == true) return Rejection(CommandProblem.PROPERTY_CALLED, signature.name)
    block.readsResult?.takeIf { it != signature.result }?.let { return Rejection(CommandProblem.RESULT_NOT_GIVEN, signature.name, it.kind.serialName) }
    validateArguments(block.arguments, signature.parameters, signature.name, LookupProblem.PARAMETER_UNKNOWN, LookupProblem.PARAMETER_UNKNOWN_SIMILAR)?.let { return it }
    block.arguments.forEach { argument ->
        val choices = signature.word?.choicesOf(argument.parameter).orEmpty()
        if (choices.isNotEmpty() && argument.fixedText !in choices) return Rejection(CommandProblem.CHOICE_UNKNOWN, argument.parameter, signature.name, choices.joinToString())
    }
    signature.word?.let { word -> validateActors(block.arguments, word, scope)?.let { return it } }
    val called = scope.customBlockCalls?.calledBy(scope.typeName, block) ?: return null
    return if (scope.wouldRecurse(called)) Rejection(CommandProblem.CUSTOM_BLOCK_RECURSION, signature.name) else null
}

/**
 * Why a call of [word] giving [arguments] can't get the Actors it takes where [scope] is: one it names, or any at all when it names none.
 */
private fun validateActors(arguments: List<BlockArgument>, word: KotlinWord, scope: BlockScope): Rejection? {
    val misfit = scope.actorsGivenTo(word, arguments).entries.firstOrNull { it.value == null }?.key ?: return null
    return Rejection(CommandProblem.ACTOR_NOT_HERE, misfit, word.qualifiedName, word.parameters.first { it.definition.name == misfit }.kotlinType)
}

private fun BlockScope.isOwnManager(manager: String?) = manager == null || manager == typeName

/**
 * Why [parameterName] can't be the name of a Property of [typeName]: a custom Block of its family has a parameter of that
 * name, or an Event a local value, which would hide the Property in its Blocks.
 */
internal fun CommandContext.validatePropertyAgainstParameters(typeName: String, parameterName: String): Rejection? {
    val definition = requireType(typeName)
    val family = model.family
    val members = if (definition is ActorTypeDefinition) family.familyOf(family.rootOf(typeName)) else listOf(typeName)
    fun List<PropertyDefinition>.names() = any { it.name.equals(parameterName, ignoreCase = true) }
    return members.firstOrNull { member -> requireType(member).customBlocks.any { block -> block.parameters.names() } }
        ?.let { Rejection(CommandProblem.PROPERTY_IS_PARAMETER, it, parameterName) }
        ?: members.firstOrNull { member -> requireType(member).events.any { event -> event.locals.names() } }
            ?.let { Rejection(CommandProblem.PROPERTY_IS_LOCAL, it, parameterName) }
}

/**
 * Why the relatives of [member] in [family] (the Actor types as they would be after a change of parents) can't keep its custom
 * Blocks: the first of [customBlockProblemsOf] their family.
 */
internal fun validateFamilyCustomBlocks(family: ActorTypeFamily, member: String): Rejection? = customBlockProblemsOf(family, family.rootOf(member)).firstOrNull()?.second

/**
 * What keeps the types of the family [root] is the topmost type of from having the custom Blocks they do, each with the type it
 * is said of: one written in Kotlin, a parameter or a local value named like a Property its type has or inherits, or two of
 * one name taking other parameters.
 */
internal fun customBlockProblemsOf(family: ActorTypeFamily, root: String): Sequence<Pair<ActorTypeDefinition, Rejection>> = sequence {
    val members = family.familyOf(root).mapNotNull(family::definitionOf)
    if (members.size > 1) members.filter { definition -> definition.customBlocks.any { it.kotlinBody } }.forEach { yield(it to Rejection(CommandProblem.KOTLIN_BODY_IN_FAMILY, it.name)) }
    val signatures = HashMap<String, Pair<String, EventDefinition>>()
    members.forEach { definition ->
        val properties = family.propertiesOf(definition.name)
        definition.events.forEach { event ->
            event.locals.firstOrNull { local -> properties.any { it.name.equals(local.name, ignoreCase = true) } }
                ?.let { yield(definition to Rejection(CommandProblem.LOCAL_IS_PROPERTY, definition.name, it.name)) }
        }
        definition.customBlocks.forEach { block ->
            block.parameters.firstOrNull { parameter -> properties.any { it.name.equals(parameter.name, ignoreCase = true) } }
                ?.let { yield(definition to Rejection(CommandProblem.PROPERTY_IS_PARAMETER, definition.name, it.name)) }
            val name = block.name ?: return@forEach
            val (declarer, declaration) = signatures.getOrPut(name) { definition.name to block }
            if (!haveSameSignature(declaration.parameters, block.parameters) || declaration.result != block.result) {
                yield(definition to Rejection(CommandProblem.CUSTOM_BLOCK_SIGNATURE_IN_FAMILY, declarer, name))
            }
        }
    }
}

/**
 * Why the family of the Actor type [changed] (as it would be with this change) can't keep its custom Blocks
 * ([validateFamilyCustomBlocks]).
 */
internal fun CommandContext.validateFamilyCustomBlocksWith(changed: ActorTypeDefinition): Rejection? =
    validateFamilyCustomBlocks(ActorTypeFamily(requireBlockTypes.actorTypes.value.map { if (it.name == changed.name) changed else it }), changed.name)

/**
 * Why the types [actorTypes] (as they would be after a change of parents) can't keep their custom Blocks' calls: one
 * could run its own custom Block again, now that the calls reach the new family's.
 */
internal fun validateNoRecursion(types: List<BlockTypeDefinition>): Rejection? =
    CustomBlockCalls(types).firstRecursive()?.let { Rejection(CommandProblem.CUSTOM_BLOCK_RECURSION_IN_FAMILY, it.name) }

/**
 * The names of the shared custom Blocks, with those of their files that couldn't be read, which keep their names, since a
 * save would otherwise fail on them until they are fixed.
 */
internal fun CommandContext.sharedCustomBlockNames(): List<String> =
    requireBlockTypes.projectBlocks.value.mapNotNull { it.name } +
        requireBlockTypes.unreadableFiles.value.filter { DefinitionKinds.PROJECT_BLOCKS.holds(it.path) }.map { it.name }

/**
 * Every custom Block name of the family of [typeName] (of the Manager type itself), which a new or renamed custom Block
 * may not take, so it never turns into another one's replacement by its name alone. An Actor type's and the project's own
 * custom Blocks ([ProjectCustomBlocks]) don't share names either, since the project's are called as the type's own, and
 * neither takes the name of a project custom Block's file that couldn't be read, or of what a hand-written parent declares.
 */
internal fun CommandContext.familyCustomBlockNames(typeName: String): List<String> {
    val projectNames = sharedCustomBlockNames()
    if (typeName == ProjectCustomBlocks.TYPE_NAME) {
        val parentNames = requireBlockTypes.actorTypes.value.mapNotNull { it.parent }.distinct().flatMap { parent -> requireBlockTypes.kotlinParents.value.firstOrNull { it.qualifiedName == parent }?.allNames.orEmpty() }
        return (projectNames + parentNames + requireBlockTypes.actorTypes.value.flatMap { type -> type.customBlocks.mapNotNull { it.name } }).distinct()
    }
    val family = model.family
    val isActorType = requireType(typeName) is ActorTypeDefinition
    val members = if (isActorType) family.familyOf(family.rootOf(typeName)) else listOf(typeName)
    val parentNames = kotlinParentOf(typeName)?.allNames.orEmpty()
    return (members.flatMap { member -> requireType(member).customBlocks.mapNotNull { it.name } } + parentNames + if (isActorType) projectNames else emptyList()).distinct()
}

/**
 * Why a parameter of a custom Block of [typeName] can't be called [parameterName]: a type of its family has a Property of
 * that name, which the parameter would hide, as [validatePropertyAgainstParameters] says the other way round.
 */
internal fun CommandContext.validateParameterAgainstFamily(typeName: String, parameterName: String): Rejection? {
    val family = model.family
    val members = if (requireType(typeName) is ActorTypeDefinition) family.familyOf(family.rootOf(typeName)) else listOf(typeName)
    return members.firstOrNull { member -> requireType(member).properties.any { it.name.equals(parameterName, ignoreCase = true) } }
        ?.let { Rejection(CommandProblem.PARAMETER_IS_PROPERTY, it, parameterName) }
}
