/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.actors.sentences

import com.pandulapeter.kubrikoCreator.actors.BlockArgument
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.CustomBlockResult
import com.pandulapeter.kubrikoCreator.actors.CustomBlockSentence
import com.pandulapeter.kubrikoCreator.actors.CustomBlockSignature
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.signaturesOf
import com.pandulapeter.kubrikoCreator.foundation.englishWith

/**
 * A call of a custom Block, whatever reads it.
 */
internal data class CustomBlockCallReading(val block: String, val manager: String?, val arguments: List<BlockArgument> = emptyList())

/**
 * Reads the calls of the custom Blocks [scope]'s Blocks can call, by their sentences, or by their names if they have none.
 */
internal class CallForms(
    private val scope: BlockScope,
    private val values: ValueForms,
) {
    private val callable: List<Pair<CustomBlockSignature, String?>> by lazy {
        scope.customBlocks.map { it to null } + scope.managerTypes.flatMap { type -> signaturesOf(type).map { it to type.name } }
    }

    val block: SentenceRule<BlockDefinition.CallBlock> = later {
        blocks
    }

    private val blocks by lazy {
        val run = callable.filter { (signature, _) -> signature.word?.isProperty != true }
        anyOf(
            anyOf(run.mapNotNull { (signature, owner) -> sentenceOf(signature, owner) }),
            form(BlockPhrase.CALL, namesOf(run) or null) { it },
        ).map { BlockDefinition.CallBlock(it.block, it.manager, it.arguments) }
    }

    /**
     * What [make] makes of a call reading the [result] of a custom Block.
     */
    fun <T : Any> resultOf(result: CustomBlockResult, make: (CustomBlockCallReading) -> T): SentenceRule<T> {
        val read by lazy {
            val giving = callable.filter { (signature, _) -> signature.result == result }
            anyOf(anyOf(giving.mapNotNull { (signature, owner) -> sentenceOf(signature, owner) }), form(ValuePhrase.RESULT, namesOf(giving) or null) { it }).map(make)
        }
        return later { read }
    }

    private fun sentenceOf(signature: CustomBlockSignature, owner: String?): SentenceRule<CustomBlockCallReading>? {
        val sentence = signature.sentence ?: return null
        val pieces = mutableListOf("")
        val slots = mutableListOf<SentenceSlot<BlockArgument?>>()
        CustomBlockSentence.partsOf(sentence, signature.parameters).forEach { part ->
            when (part) {
                is CustomBlockSentence.Part.Words -> pieces[pieces.lastIndex] += part.text
                is CustomBlockSentence.Part.Parameter -> {
                    slots += givenTo(part.parameter, signature) or null
                    pieces += ""
                }
            }
        }
        if (owner != null) pieces[pieces.lastIndex] += ValuePhrase.OF_OWNER.englishWith(listOf("", owner))
        val call = formOf(pieces, slots) { read -> CustomBlockCallReading(signature.name, owner, read.mapNotNull { it as BlockArgument? }.distinctBy { it.parameter }) }
        val after = CustomBlockSentence.parametersAfter(sentence, signature.parameters)
        return withArguments(call, { after }) { reading, arguments -> reading.copy(arguments = reading.arguments + arguments) }
    }

    /**
     * What a sentence's field of [parameter] holds, or null for what a call that doesn't give it has.
     */
    private fun givenTo(parameter: PropertyDefinition, signature: CustomBlockSignature): SentenceRule<BlockArgument?> {
        val hasOwnDefault = signature.word?.hasOwnDefaultFor(parameter.name) == true
        val unspoken = if (hasOwnDefault) null else BlockArgument.defaultOf(parameter)
        val given = values.argumentFor(parameter)
        val usual = NameRule(listOf(ValuePhrase.USUAL.englishWith(listOf(parameter.name)) to null))
        return SentenceRule { line, at -> line.read(given, at).map { reading -> Reading(reading.value.takeIf { it != unspoken }, reading.end, reading.cost) } + if (hasOwnDefault || unspoken == null) line.read(usual, at) else emptyList() }
    }

    /**
     * Those of [among] without a sentence, by their names.
     */
    private fun namesOf(among: List<Pair<CustomBlockSignature, String?>>): SentenceRule<CustomBlockCallReading> {
        val named = among.filter { (signature, _) -> signature.sentence == null }
        val parameters = named.associate { (signature, owner) -> (signature.name to owner) to signature.parameters }
        val names = NameRule(
            named.map { (signature, owner) ->
                val name = signature.name.substringAfterLast('.')
                (if (owner == null) name else ValuePhrase.OF_OWNER.englishWith(listOf(name, owner))) to CustomBlockCallReading(signature.name, owner)
            } + (UNCHOSEN to CustomBlockCallReading("", null)),
        )
        return withArguments(names, { parameters[it.block to it.manager].orEmpty() }) { reading, arguments -> reading.copy(arguments = arguments) }
    }

    private val argumentLists = HashMap<List<PropertyDefinition>, SentenceRule<List<BlockArgument>>>()

    /**
     * What [base] reads, and after it, the values given to those of [parametersOf] it that are named, which [add] adds to it.
     */
    fun <T> withArguments(base: SentenceRule<T>, parametersOf: (T) -> List<PropertyDefinition>, add: (T, List<BlockArgument>) -> T): SentenceRule<T> {
        val words = wordsBetween(BlockPhrase.WITH_ARGUMENTS)
        return SentenceRule { line, at ->
            val readings = line.read(base, at)
            readings + readings.flatMap { reading ->
                val parameters = parametersOf(reading.value)
                if (parameters.isEmpty() || line.isAtEnd(reading.end)) return@flatMap emptyList()
                val arguments = argumentLists.getOrPut(parameters) { argumentsOf(parameters) }
                line.wordsAt(words, reading.end).filterNot { line.isAtEnd(it.end) }.flatMap { with ->
                    line.read(arguments, with.end).map { Reading(add(reading.value, it.value), it.end, reading.cost + with.cost + it.cost) }
                }
            }
        }
    }

    private fun argumentsOf(parameters: List<PropertyDefinition>): SentenceRule<List<BlockArgument>> {
        val argument = anyOf(
            parameters.map { parameter ->
                form(ValuePhrase.ARGUMENT, NameRule(listOf(parameter.name to Unit)) or Unit, values.argumentFor(parameter) or BlockArgument.defaultOf(parameter)) { _, value -> value }
            },
        )
        return ListRule(argument, isAll = true, minimum = 1).map { list -> list.takeIf { it.distinctBy(BlockArgument::parameter).size == it.size } }
    }
}
