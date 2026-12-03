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
import com.pandulapeter.kubrikoCreator.actors.actorsFor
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
        val word = generatedCustomBlockOf(block, scope)?.word
        if (word != null && word.parameters.any { !isLeftOut(it, block.arguments) && it.definition is PropertyDefinition.Actor && actorFor(word, it, block.arguments, scope) == null }) {
            return BlockCode(listOf("// There is no Actor here to give ${word.functionName}."))
        }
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
        return argumentsOf(signature.parameters, call.arguments, scope).joinToString(prefix = "$receiver${signature.name}(", postfix = ")")
    }

    /**
     * The call of [word], made only while each Actor it takes is one, which may be known only as the game runs; null if none is.
     */
    private fun checkedWordCallOf(word: KotlinWord, call: CallsCustomBlock, scope: BlockScope): String? {
        val checks = word.parameters.filter { it.definition is PropertyDefinition.Actor && !isLeftOut(it, call.arguments) }.mapNotNull { parameter ->
            val actor = actorFor(word, parameter, call.arguments, scope) ?: return null
            "${nameOf(actor)} is ${classNameOf(parameter.kotlinType)}".takeIf { scope.fitOf(actor, parameter.kotlinType) == ActorFit.SOMETIMES }
        }.distinct().joinToString(" && ")
        val expression = wordCallOf(word, call.arguments, scope)
        val result = call.readsResult
        return when {
            checks.isEmpty() -> expression
            result == null -> "if ($checks) $expression"
            else -> "(if ($checks) $expression else ${defaultOf(result)})"
        }
    }

    /**
     * Whether a call giving [arguments] leaves [parameter] to the function's own default.
     */
    private fun isLeftOut(parameter: KotlinWord.Parameter, arguments: List<BlockArgument>) =
        parameter.hasDefault && arguments.none { it.parameter == parameter.definition.name && it.kind == PropertyKind.of(parameter.definition) }

    /**
     * The Actor a call giving [arguments] gives [parameter] of [word], or null when none here can be it.
     */
    private fun actorFor(word: KotlinWord, parameter: KotlinWord.Parameter, arguments: List<BlockArgument>, scope: BlockScope): ActorValue? {
        val actors = scope.actorsFor(word, parameter.definition.name)
        val given = arguments.firstOrNull { it.parameter == parameter.definition.name && it is BlockArgument.Actor } as? BlockArgument.Actor ?: return actors.firstOrNull()
        return given.value.takeIf { it in actors }
    }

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
    private fun wordCallOf(word: KotlinWord, arguments: List<BlockArgument>, scope: BlockScope) = if (word.isProperty) aliasOf(word.qualifiedName, scope) else word.parameters.mapNotNull { parameter ->
        val definition = parameter.definition
        if (isLeftOut(parameter, arguments)) return@mapNotNull null
        if (definition is PropertyDefinition.Actor) return@mapNotNull "${definition.name} = ${nameOf(checkNotNull(actorFor(word, parameter, arguments, scope)))}"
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
    }.joinToString(prefix = "${aliasOf(word.qualifiedName, scope)}(", postfix = ")")

    /**
     * What a generated file calls the hand-written function or enum [qualifiedName]: a name no member of its class has, which Kotlin would call instead, since none ends in an underscore.
     */
    private fun aliasOf(qualifiedName: String, scope: BlockScope): String {
        val name = qualifiedName.substringAfterLast('.')
        val isShared = scope.customBlocks.any { block -> block.word != null && namesImportedBy(block.word).any { it != qualifiedName && it.substringAfterLast('.') == name } }
        return (if (isShared) qualifiedName.replace('.', '_') else name) + "_"
    }

    private fun namesImportedBy(word: KotlinWord) = listOf(word.qualifiedName) + word.parameters.filter { it.choices.isNotEmpty() }.map { it.kotlinType }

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
        call.manager?.takeIf { !scope.isOwn(it) && generatedCustomBlockOf(call, scope) != null }
    }

    /**
     * What a call of [call]'s custom Block imports: a color or key parameter's type, which its starting value names, and
     * its function, when it is written in Kotlin.
     */
    fun importsOf(call: CallsCustomBlock, scope: BlockScope) = generatedCustomBlockOf(call, scope)?.let { signature ->
        listOfNotNull(
            ColorValueCode.IMPORT.takeIf { signature.parameters.any { it is PropertyDefinition.Color } },
            BlockCodeGenerator.KEY_IMPORT.takeIf { signature.parameters.any { it is PropertyDefinition.Key } },
            KotlinBodies.importOf(signature.name).takeIf { signature.kotlinBody },
            BlockCodeGenerator.SCENE_UNIT_EXTENSION_IMPORT.takeIf { signature.word?.parameters.orEmpty().any { it.kotlinType == "SceneUnit" } },
        ).toSet() + signature.word?.let(::namesImportedBy).orEmpty().map { "$it as ${aliasOf(it, scope)}" }
    }.orEmpty()

    /**
     * The custom Block [call] calls, if it gives what the call reads and its function is generated.
     */
    private fun generatedCustomBlockOf(call: CallsCustomBlock, scope: BlockScope): CustomBlockSignature? {
        val kind = if (scope.managerTypes.any { it.name == call.manager }) BlockTypeKind.MANAGER else scope.kind
        return scope.customBlockCalledBy(call)?.takeIf { it.word != null || GeneratedCode.isCustomBlockGenerated(it.name, it.parameters, kind) }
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
            is ActorTypeValue.Fixed -> value.name.takeIf { it in scope.actorTypeNames }?.let(BlockCodeGenerator::stringLiteral)
            is ActorTypeValue.Property -> ActorTypeValueCode.nameExpression(value, scope)
        } ?: "\"\""
        is BlockArgument.Sound -> pathOf(argument.value.fixedPath, argument.value.propertyReference, scope)
        is BlockArgument.Music -> pathOf(argument.value.fixedPath, argument.value.propertyReference, scope)
        is BlockArgument.Scene -> KeyValueCode.scene(argument.value, scope) ?: "\"\""
        is BlockArgument.Key -> KeyValueCode.key(argument.value, scope) ?: "Key.Unknown"
        is BlockArgument.Actor -> throw IllegalArgumentException("Only a hand-written function takes an Actor.")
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
