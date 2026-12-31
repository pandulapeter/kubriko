/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.actors

import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

/**
 * What the project's hand-written functions ([KotlinWord]) were, so that Blocks follow one renamed outside Kubriko Creator, and
 * those calling one that is gone still say what it was.
 *
 * @param words Every word there was, as last seen, those that are gone first.
 * @param renames The names of words that became another one, by the old name.
 * @param parameterRenames The same for the parameters of a word, by its name.
 * @param renamed The renames seen each time while Kubriko Creator ran, in order: what is put back from before some of them follows
 *   those ([renamingSince]), whatever is called by the old names now.
 */
@Serializable
public data class KotlinWordHistory(
    val words: List<Known> = emptyList(),
    val renames: Map<String, String> = emptyMap(),
    val parameterRenames: Map<String, Map<String, String>> = emptyMap(),
    @Transient val renamed: List<Map<String, String>> = emptyList(),
) {
    /**
     * @param shape What tells it from other words whatever it and its parameters are called: its sentence, types, and result.
     */
    @Serializable
    public data class Known(
        val name: String,
        val sentence: String,
        val parameters: List<String>,
        val shape: String,
        val isGone: Boolean = false,
    )

    /**
     * What the word [name] read as when it was last there, its parameters by their names, or null when it never was there.
     */
    public fun sentenceOf(name: String): String? = words.firstOrNull { it.name == name }?.let { word -> PropertyPlaceholders.withPlaceholdersAsText(word.sentence) { true } }

    /**
     * [this] once the words are [current]. One that is gone became the only new one like it, those that were still there last time
     * before any other; with several alike on either side, none did.
     */
    public fun after(current: List<KotlinWord>): KotlinWordHistory {
        val now = current.map(::knownOf)
        val namesNow = now.mapTo(HashSet()) { it.name }
        val before = words.associateBy { it.name }
        val gone = words.filter { it.name !in namesNow }.map { it.copy(isGone = true) }
        val renames = renames - namesNow
        val (goneBefore, goneNow) = gone.filter { it.name !in renames }.partition { before.getValue(it.name).isGone }
        val unclaimed = goneBefore.groupBy { it.shape } + goneNow.groupBy { it.shape }
        val added = now.filter { before[it.name]?.isGone != false }.groupBy { it.shape }
        val renamed = added.mapNotNull { (shape, words) ->
            val old = unclaimed[shape]?.singleOrNull() ?: return@mapNotNull null
            words.singleOrNull()?.let { old to it }
        }
        val kept = now.mapNotNull { word -> before[word.name]?.let { it to word } }
        val parameters = parameterRenames.toMutableMap()
        (renamed + kept).forEach { (old, new) ->
            val changed = parametersRenamed(old, new)
            val known = parameterRenames[old.name].orEmpty() - new.parameters.toSet() + changed
            if (known.isEmpty()) parameters -= new.name else parameters[new.name] = known
        }
        val renamedNow = renamed.associate { (old, new) -> old.name to new.name }
        return KotlinWordHistory(gone.takeLast(MAX_GONE) + now, renames + renamedNow, parameters, if (renamedNow.isEmpty()) this.renamed else this.renamed + renamedNow)
    }

    /**
     * What calls the words what they are called now where they are named as when the first [count] of [renamed] had been seen, or
     * null when none was since. One that is gone since, while one like it is back under the old name, is called by that.
     */
    public fun renamingSince(count: Int): NameTransform? = renamed.drop(count).ifEmpty { null }?.let { later ->
        val known = words.associateBy { it.name }
        renamingWords { old ->
            val new = later.fold(old) { name, renames -> renames[name] ?: name }
            if (known[new]?.isGone == true && known[old]?.takeIf { !it.isGone }?.shape == known[new]?.shape) old else new
        }
    }

    /**
     * What calls the words that aren't there by their old names any more what they are called now, as their Blocks soon will
     * ([followedIn]), or null when none was renamed.
     */
    public fun renamingGone(): NameTransform? = renames.ifEmpty { null }?.let {
        val current = words.filterNot { it.isGone }.mapTo(HashSet()) { it.name }
        renamingWords { currentNameOf(it, current) }
    }

    private fun renamingWords(nameOf: (String) -> String) = NameTransform { use ->
        if (KotlinWord.isNamedBy(use.name) && (use.kind == NamedKind.CUSTOM_BLOCK || use.kind == NamedKind.CUSTOM_EVENT)) nameOf(use.name) else use.name
    }

    /**
     * What [name] is called among the words called [current] now, or [name] itself when nothing says.
     */
    private fun currentNameOf(name: String, current: Set<String>): String {
        val seen = HashSet<String>()
        var latest = name
        while (latest !in current && seen.add(latest)) latest = renames[latest] ?: return name
        return latest.takeIf { it in current } ?: name
    }

    /**
     * [type] with the words that were renamed, and their parameters, called what they are among [current], where [taken] are the
     * names of the Properties its Blocks reach, which an Event's value of the same name is never taken for. Kotlin Blocks stay as
     * they are: a name in them may be anything.
     */
    public fun followedIn(type: BlockTypeDefinition, current: List<KotlinWord>, taken: Set<String>): BlockTypeDefinition {
        if (renames.isEmpty() && parameterRenames.isEmpty()) return type
        val byName = current.associateBy { it.qualifiedName }
        val withCalls = type.withBlocks { block ->
            block.withCustomBlockCalls { call, _ ->
                if (!KotlinWord.isNamedBy(call.block)) return@withCustomBlockCalls call
                val word = byName[currentNameOf(call.block, byName.keys)] ?: return@withCustomBlockCalls call
                val names = word.parameters.map { it.definition.name }
                val given = call.arguments.mapTo(HashSet()) { it.parameter }
                call.copy(
                    block = word.qualifiedName,
                    arguments = call.arguments.map { argument ->
                        currentParameterOf(word, argument.parameter, names)?.takeIf { it !in given }?.let(argument::withParameter) ?: argument
                    },
                )
            }
        }
        return withCalls.withEvents(
            withCalls.events.map { event ->
                val name = event.customEvent?.takeIf { event.type.isCustomEvent && KotlinWord.isNamedBy(it) } ?: return@map event
                val word = byName[currentNameOf(name, byName.keys)] ?: return@map event
                val names = word.parameters.map { it.definition.name }
                val own = event.locals.mapTo(HashSet()) { it.name }
                parameterRenames[word.qualifiedName].orEmpty().keys.filter { it !in taken && it !in own }.fold(event.copy(customEvent = word.qualifiedName)) { changed, old ->
                    currentParameterOf(word, old, names)?.let { new -> changed.withBlocksChanged { if (it is BlockDefinition.Kotlin) it else it.withPropertyRenamed(old, new) } } ?: changed
                }
            },
        )
    }

    /**
     * What the parameter [name] of [word] is called now, or null when it still is or nothing says.
     */
    private fun currentParameterOf(word: KotlinWord, name: String, current: List<String>): String? {
        val renamed = parameterRenames[word.qualifiedName] ?: return null
        val seen = HashSet<String>()
        var latest = name
        while (latest !in current && seen.add(latest)) latest = renamed[latest] ?: return null
        return latest.takeIf { it in current && it != name }
    }

    public companion object {
        private const val MAX_GONE = 500

        private fun knownOf(word: KotlinWord): Known {
            val parameters = word.parameters.map { it.definition.name }
            val sentence = parameters.foldIndexed(word.sentence) { index, text, name -> text.replace("{$name}", "{$index}") }
            return Known(
                name = word.qualifiedName,
                sentence = word.sentence,
                parameters = parameters,
                shape = listOf(sentence, word.parameters.joinToString { it.kotlinType }, word.result?.name.orEmpty(), word.isEvent).joinToString("|"),
            )
        }

        /**
         * The parameters of [old] that [new] calls otherwise, by their old names: those at the same place, unless one only moved.
         */
        private fun parametersRenamed(old: Known, new: Known): Map<String, String> {
            if (old.parameters.size != new.parameters.size || old.shape.substringAfter('|') != new.shape.substringAfter('|')) return emptyMap()
            return old.parameters.zip(new.parameters).filter { (before, after) -> before != after }.toMap()
                .takeIf { changed -> changed.keys.none { it in new.parameters } && changed.values.none { it in old.parameters } }.orEmpty()
        }
    }
}
