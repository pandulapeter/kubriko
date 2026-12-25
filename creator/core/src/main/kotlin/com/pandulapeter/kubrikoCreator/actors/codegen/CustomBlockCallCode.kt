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

import com.pandulapeter.kubrikoCreator.actors.ActorFit
import com.pandulapeter.kubrikoCreator.actors.ActorTypeValue
import com.pandulapeter.kubrikoCreator.actors.ActorValue
import com.pandulapeter.kubrikoCreator.actors.BlockArgument
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.BlockTypeKind
import com.pandulapeter.kubrikoCreator.actors.CallsCustomBlock
import com.pandulapeter.kubrikoCreator.actors.CustomBlockResult
import com.pandulapeter.kubrikoCreator.actors.CustomBlockSignature
import com.pandulapeter.kubrikoCreator.actors.KotlinWord
import com.pandulapeter.kubrikoCreator.actors.OtherActor
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.PropertyKind
import com.pandulapeter.kubrikoCreator.actors.PropertyReference
import com.pandulapeter.kubrikoCreator.actors.actorsGivenTo
import com.pandulapeter.kubrikoCreator.actors.fitOf
import com.pandulapeter.kubrikoCreator.actors.fixedPath
import com.pandulapeter.kubrikoCreator.actors.fixedText
import com.pandulapeter.kubrikoCreator.actors.propertyReference

/**
 * The call of a custom Block's function ([EventFunctions]): every parameter in its order, given what the call says or,
 * where it says nothing (or something of another kind), the parameter's starting value, so a call made before a
 * parameter was added still compiles. A call Block of a custom Block that doesn't exist, or isn't generated, is a
 * comment, and a value or condition reading a result it doesn't have reads its kind's default.
 */
internal object CustomBlockCallCode {

    fun of(block: BlockDefinition.CallBlock, scope: BlockScope): BlockCode {
        generatedCustomBlockOf(block, scope)?.word?.let { word ->
            if (lacksActor(word, block, scope)) return BlockCode(listOf("// There is no Actor here to give ${word.functionName}."))
        }
        scope.customBlockCalledBy(block)?.takeUnless(scope::hasOtherFor)?.let { return BlockCode(listOf("// There is no other Actor here that is a ${it.otherActorType}, which ${it.name} needs.")) }
        val expression = expressionOf(block, scope)
            ?: return BlockCode(listOf(if (block.block.isEmpty()) "// Choose a custom Block for this Block." else "// There is no custom Block called ${block.block} to call."))
        return BlockCode(
            lines = listOf(expression),
            imports = importsOf(block, scope),
            managers = BlockCodeGenerator.managersReachedBy(block.manager, scope),
        )
    }

    /**
     * [call] as a Kotlin expression, or null if the custom Block it calls doesn't exist, isn't generated, or has no
     * result of the kind it reads.
     */
    fun expressionOf(call: CallsCustomBlock, scope: BlockScope): String? {
        val signature = generatedCustomBlockOf(call, scope) ?: return null
        signature.word?.let { return checkedWordCallOf(it, call, scope) }
        val receiver = if (scope.isOwn(call.manager)) "" else scope.managerField(checkNotNull(call.manager)) + "."
        val other = listOfNotNull(OtherActor.NAME.takeIf { signature.otherActorType != null })
        return (other + argumentsOf(signature.parameters, call.arguments, scope)).joinToString(prefix = "$receiver${signature.name}(", postfix = ")")
    }

    /**
     * The call of [word], made only while each Actor it takes is one, which may be known only as the game runs; null if none is.
     */
    private fun checkedWordCallOf(word: KotlinWord, call: CallsCustomBlock, scope: BlockScope): String? {
        val actors = scope.actorsGivenTo(word, call.arguments)
        val checks = checksOf(word, actors, scope) ?: return null
        val expression = wordCallOf(word, call.arguments, actors, scope)
        val result = call.readsResult
        return when {
            checks.isEmpty() -> expression
            result == null -> "if ($checks) $expression"
            else -> "(if ($checks) $expression else ${defaultOf(result)})"
        }
    }

    /**
     * What has to hold for [word] to be called, given [actors]: each Actor that only the running game knows to be of the class
     * it takes is one, joined by `&&`, or empty if nothing has to; null if an Actor it takes isn't there.
     */
    private fun checksOf(word: KotlinWord, actors: Map<String, ActorValue?>, scope: BlockScope): String? = word.parameters.filter { it.definition.name in actors }.mapNotNull { parameter ->
        val actor = actors[parameter.definition.name] ?: return null
        "${nameOf(actor)} is ${classNameOf(parameter.kotlinType)}".takeIf { scope.fitOf(actor, parameter.kotlinType) == ActorFit.SOMETIMES }
    }.distinct().joinToString(" && ")

    /**
     * What a routine waiting for [call] of a hand-written function that takes time checks every frame, from the one it called
     * it: its step, given [deltaTime], which says whether it goes on, made only while each Actor the function takes still is
     * one. Null if [call] isn't of such a function, or there is no Actor here to give it, so nothing was called.
     */
    fun stepConditionOf(call: BlockDefinition.CallBlock, scope: BlockScope, deltaTime: String): String? {
        val word = generatedCustomBlockOf(call, scope)?.word ?: return null
        val step = word.stepQualifiedName ?: return null
        val checks = checksOf(word, scope.actorsGivenTo(word, call.arguments), scope) ?: return null
        return (if (checks.isEmpty()) "" else "$checks && ") + "${calleeOf(word.copy(qualifiedName = step), scope)}($deltaTime)"
    }

    /**
     * Whether a call giving [arguments] leaves [parameter] to the function's own default.
     */
    private fun isLeftOut(parameter: KotlinWord.Parameter, arguments: List<BlockArgument>) =
        parameter.hasDefault && arguments.none { it.parameter == parameter.definition.name && it.kind == PropertyKind.of(parameter.definition) }

    private fun nameOf(actor: ActorValue) = when (actor) {
        ActorValue.THIS -> "this"
        ActorValue.OTHER -> OtherActor.NAME
    }

    /**
     * What generated code calls [kotlinType], a library's Trait in full, since the file doesn't import it.
     */
    private fun classNameOf(kotlinType: String) = if (kotlinType in KotlinWord.actorTraits) "com.pandulapeter.kubriko.actor.traits.$kotlinType" else kotlinType

    /**
     * The call of a hand-written function, naming its arguments and leaving those with no value to the function's defaults, or
     * a hand-written property's name.
     */
    private fun wordCallOf(word: KotlinWord, arguments: List<BlockArgument>, actors: Map<String, ActorValue?>, scope: BlockScope) = if (word.isProperty) calleeOf(word, scope) else word.parameters.mapNotNull { parameter ->
        val definition = parameter.definition
        if (isLeftOut(parameter, arguments)) return@mapNotNull null
        actors[definition.name]?.let { return@mapNotNull "${definition.name} = ${nameOf(it)}" }
        if (parameter.choices.isNotEmpty()) {
            val entry = arguments.firstNotNullOfOrNull { argument -> argument.takeIf { it.parameter == definition.name }?.fixedText?.takeIf { it in parameter.choices } }
            if (entry == null && parameter.hasDefault) return@mapNotNull null
            return@mapNotNull "${definition.name} = ${aliasOf(parameter.kotlinType, scope)}.${entry ?: parameter.choices.first()}"
        }
        val value = argumentsOf(listOf(definition), arguments, scope).single()
        val converted = when (parameter.kotlinType) {
            "Int" -> "($value).toInt()"
            "SceneUnit" -> "($value).sceneUnit"
            else -> value
        }
        "${definition.name} = $converted"
    }.joinToString(prefix = "${calleeOf(word, scope)}(", postfix = ")")

    /**
     * What names [word] in a generated file: a member of the class it extends through `this`, which no parameter hides, and
     * a Manager's through the field that is looked up in.
     */
    private fun calleeOf(word: KotlinWord, scope: BlockScope) = when {
        word.owner == null -> aliasOf(word.qualifiedName, scope)
        word.isInManager -> "${KotlinManagerCode.fieldOf(word.owner, scope)}.${word.functionName}"
        else -> "this.${word.functionName}"
    }

    /**
     * What a generated file calls the hand-written function or enum [qualifiedName]: a name no member of its class has, which Kotlin would call instead, since none ends in an underscore.
     */
    private fun aliasOf(qualifiedName: String, scope: BlockScope): String {
        val name = qualifiedName.substringAfterLast('.')
        val isShared = scope.customBlocks.any { block -> block.word != null && namesImportedBy(block.word).any { it != qualifiedName && it.substringAfterLast('.') == name } }
        return (if (isShared) qualifiedName.replace('.', '_') else name) + "_"
    }

    private fun namesImportedBy(word: KotlinWord) =
        listOfNotNull(word.qualifiedName.takeIf { word.owner == null }, word.stepQualifiedName?.takeIf { word.owner == null }) + word.parameters.filter { it.choices.isNotEmpty() }.map { it.kotlinType }

    /**
     * What a call gives each of [parameters], in their order: what [arguments] say for it or, where they say nothing (or
     * something of another kind), its starting value.
     */
    fun argumentsOf(parameters: List<PropertyDefinition>, arguments: List<BlockArgument>, scope: BlockScope) = parameters.map { parameter ->
        val argument = arguments.firstOrNull { it.parameter == parameter.name && it.kind == PropertyKind.of(parameter) } ?: BlockArgument.defaultOf(parameter)
        argumentExpression(checkNotNull(argument), scope)
    }

    /**
     * A Result Block ([block]) ends its custom Block with what it works out, if that is the custom Block's result, and is
     * a comment otherwise, so a custom Block whose result changed by hand still compiles.
     */
    fun resultOf(block: BlockDefinition, scope: BlockScope): BlockCode {
        val (result, value) = when (block) {
            is BlockDefinition.ResultNumber -> CustomBlockResult.NUMBER to NumberValueCode.float(block.value, scope)
            is BlockDefinition.ResultText -> CustomBlockResult.TEXT to TextAndToggleValueCode.text(block.value, scope)
            is BlockDefinition.ResultToggle -> CustomBlockResult.TOGGLE to TextAndToggleValueCode.toggle(block.value, scope)
            else -> throw IllegalArgumentException("$block is no Result Block.")
        }
        return BlockCode(listOf(if (scope.customBlockResult == result) "return $value" else "// This Result Block only works in a custom Block whose result is a ${result.kind.name.lowercase()}."))
    }

    /**
     * What a value or a condition reading the [result] of a custom Block it can't call reads instead.
     */
    fun defaultOf(result: CustomBlockResult) = when (result) {
        CustomBlockResult.NUMBER -> "0f"
        CustomBlockResult.TEXT -> "\"\""
        CustomBlockResult.TOGGLE -> "false"
    }

    /**
     * The Manager types [calls] reach, of those whose custom Block they can call, which the generated class looks up.
     */
    fun managersOf(calls: List<CallsCustomBlock>, scope: BlockScope) = calls.mapNotNullTo(HashSet()) { call ->
        val called = generatedCustomBlockOf(call, scope)
        called?.word?.let { word -> word.owner.takeIf { word.isInManager } } ?: call.manager?.takeIf { !scope.isOwn(it) && called != null }
    }

    /**
     * What a call of [call]'s custom Block imports: a color, key, or place parameter's type, which its value names, and
     * its function, when it is written in Kotlin.
     */
    fun importsOf(call: CallsCustomBlock, scope: BlockScope) = generatedCustomBlockOf(call, scope)?.takeUnless { it.word != null && lacksActor(it.word, call, scope) }?.let { signature ->
        listOfNotNull(
            ColorValueCode.IMPORT.takeIf { signature.parameters.any { it is PropertyDefinition.Color } },
            BlockCodeGenerator.KEY_IMPORT.takeIf { signature.parameters.any { it is PropertyDefinition.Key } },
            KotlinBodies.importOf(signature.name).takeIf { signature.kotlinBody },
            BlockCodeGenerator.SCENE_UNIT_EXTENSION_IMPORT.takeIf { signature.word?.parameters.orEmpty().any { it.kotlinType == "SceneUnit" || it.definition is PropertyDefinition.Place } },
            BlockCodeGenerator.SCENE_OFFSET_IMPORT.takeIf { signature.parameters.any { it is PropertyDefinition.Place } },
        ).toSet() + signature.word?.let(::namesImportedBy).orEmpty().map { "$it as ${aliasOf(it, scope)}" }
    }.orEmpty()

    /**
     * Whether a call of [word] has no Actor here for one of its Actor parameters, so it is a comment.
     */
    private fun lacksActor(word: KotlinWord, call: CallsCustomBlock, scope: BlockScope) = null in scope.actorsGivenTo(word, call.arguments).values

    /**
     * The custom Block [call] calls, if it gives what the call reads, has the other Actor it needs, and its function is generated.
     */
    private fun generatedCustomBlockOf(call: CallsCustomBlock, scope: BlockScope): CustomBlockSignature? {
        val kind = if (scope.managerTypes.any { it.name == call.manager }) BlockTypeKind.MANAGER else scope.kind
        return scope.customBlockCalledBy(call)?.takeIf(scope::hasOtherFor)?.takeIf { it.word != null || GeneratedCode.isCustomBlockGenerated(it.name, it.parameters, kind) }
    }

    /**
     * What [argument] gives, as a Kotlin expression.
     */
    fun argumentExpression(argument: BlockArgument, scope: BlockScope) = when (argument) {
        is BlockArgument.Number -> NumberValueCode.float(argument.value, scope)
        is BlockArgument.Text -> TextAndToggleValueCode.text(argument.value, scope)
        is BlockArgument.Toggle -> TextAndToggleValueCode.toggle(argument.value, scope)
        is BlockArgument.Color -> ColorValueCode.color(argument.value, scope)
        is BlockArgument.ActorType -> when (val value = argument.value) {
            is ActorTypeValue.Fixed -> value.name.takeIf { scope.actorTypeOf(it) != null }?.let(BlockCodeGenerator::stringLiteral)
            is ActorTypeValue.Property -> ActorTypeValueCode.nameExpression(value, scope)
        } ?: "\"\""
        is BlockArgument.Sound -> pathOf(argument.value.fixedPath, argument.value.propertyReference, scope)
        is BlockArgument.Music -> pathOf(argument.value.fixedPath, argument.value.propertyReference, scope)
        is BlockArgument.Scene -> KeyValueCode.scene(argument.value, scope) ?: "\"\""
        is BlockArgument.Key -> KeyValueCode.key(argument.value, scope) ?: "Key.Unknown"
        is BlockArgument.Actor -> throw IllegalArgumentException("Only a hand-written function takes an Actor.")
        is BlockArgument.Place -> PlaceValueCode.offset(argument.value, scope)
    }

    /**
     * The path of an audio file an argument gives, as a Kotlin expression: the fixed one, what a Property holds, or an
     * empty path, which `GeneratedAudio` plays nothing for.
     */
    private fun pathOf(fixed: String?, property: PropertyReference?, scope: BlockScope) = when {
        fixed != null -> BlockCodeGenerator.stringLiteral(fixed)
        property != null && scope.hasProperty(property) -> BlockCodeGenerator.propertyExpression(property, scope)
        else -> "\"\""
    }
}
