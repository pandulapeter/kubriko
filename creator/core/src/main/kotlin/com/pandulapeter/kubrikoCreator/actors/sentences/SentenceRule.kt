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

import com.pandulapeter.kubrikoCreator.foundation.DomainText

/**
 * Something read from a line, up to the token at [end].
 *
 * @param cost How far what is written is from the sentence it was read as: 0 for the sentence itself.
 */
internal data class Reading<out T>(
    val value: T,
    val end: Int,
    val cost: Int = 0,
)

/**
 * Reads one kind of thing from a line, in every way it can be.
 */
internal fun interface SentenceRule<out T> {

    fun readingsOf(line: SentenceLine, at: Int): List<Reading<T>>
}

/**
 * A line being read, which remembers what each rule read at each token.
 *
 * @param isTyped Whether it is being typed, so that it may stop anywhere, leave words out, and leave quotes out, rather than
 *   a whole sentence.
 * @param wholeText The line with the period it ends in, which a sentence has no part in.
 */
internal class SentenceLine(val text: String, val isTyped: Boolean, val wholeText: String = text) {
    val tokens = SentenceToken.of(text)
    private val readings = LinkedHashMap<Pair<SentenceRule<*>, Int>, List<Reading<*>>>()

    /**
     * What is being read, each with what it was read as so far, for a rule that starts with itself (a custom Block's sentence
     * starting with a number, which that custom Block may work out).
     */
    private val unfinished = HashMap<Pair<SentenceRule<*>, Int>, UnfinishedReadings>()

    private class UnfinishedReadings(var found: List<Reading<*>> = emptyList(), var isAsked: Boolean = false)

    fun isAtEnd(at: Int) = at == tokens.size

    /**
     * Whether the token at [at] is the one being typed, whose rest is still missing.
     */
    fun isUnfinished(at: Int) = isTyped && at == tokens.lastIndex && tokens[at].end == text.length

    @Suppress("UNCHECKED_CAST")
    fun <T> read(rule: SentenceRule<T>, at: Int): List<Reading<T>> {
        val key = rule to at
        readings[key]?.let { return it as List<Reading<T>> }
        unfinished[key]?.let { return it.apply { isAsked = true }.found as List<Reading<T>> }
        return readStartingWithItself(rule, key).also { readings[key] = it }
    }

    /**
     * Reads [key]'s rule, again as long as what it starts with, if that is itself, was read as more than the last time.
     */
    private fun <T> readStartingWithItself(rule: SentenceRule<T>, key: Pair<SentenceRule<T>, Int>): List<Reading<T>> {
        val started = UnfinishedReadings()
        unfinished[key] = started
        try {
            repeat(if (isTyped) MAXIMUM_ROUNDS_TYPED else MAXIMUM_ROUNDS) {
                val before = readings.size
                val found = rule.readingsOf(this, key.second).sortedBy { it.cost }.distinctBy { it.value to it.end }.let { if (isTyped) nearestOf(it) else it }
                if (!started.isAsked) return found
                // What was read on the way there was read from less than there is by now.
                readings.keys.drop(before).filter { it.second == key.second }.forEach(readings::remove)
                val isAll = found.size == started.found.size
                started.found = found
                if (isAll) return found
            }
            @Suppress("UNCHECKED_CAST")
            return started.found as List<Reading<T>>
        } finally {
            unfinished.remove(key)
        }
    }

    /**
     * The nearest [readings], counting those that reach the end of the line on their own, since only they are of use there.
     */
    private fun <T> nearestOf(readings: List<Reading<T>>) =
        if (readings.size <= MAXIMUM_READINGS) readings else readings.partition { isAtEnd(it.end) }.let { (whole, partial) -> whole.take(MAXIMUM_READINGS) + partial.take(MAXIMUM_READINGS) }

    /**
     * Where [words] can end when they start at [at], and what that costs. A typed line may leave out some of them, but not
     * the first one that says something ([FILLERS] don't, and may all be left out if [isOptional]), and may have fillers of its own
     * between them.
     */
    fun wordsAt(words: List<SentenceToken>, at: Int, isOptional: Boolean = false): List<Reading<Unit>> {
        if (!isTyped) return if (at + words.size <= tokens.size && words.indices.all { tokens[at + it].isAs(words[it]) }) listOf(Reading(Unit, at + words.size)) else emptyList()
        val key = words.indexOfFirst { !it.isFiller }.let { if (it < 0 && !isOptional) 0 else it }
        val best = HashMap<Int, Int>()
        fun match(word: Int, position: Int, cost: Int) {
            if (word == words.size) {
                best[position] = minOf(cost, best[position] ?: Int.MAX_VALUE)
                return
            }
            val expected = words[word]
            if (isAtEnd(position)) return match(words.size, position, cost + 1)
            val token = tokens[position]
            when {
                token.isAs(expected) -> match(word + 1, position + 1, cost)
                isUnfinished(position) && token.kind == SentenceToken.Kind.WORD && expected.text.startsWith(token.text, ignoreCase = true) -> match(word + 1, position + 1, cost + 1)
            }
            if (word != key) match(word + 1, position, cost + if (expected.isFiller) FILLER_COST else WORD_COST)
            if (token.isFiller && word > 0) match(word, position + 1, cost + FILLER_COST)
        }
        match(0, at, 0)
        return best.map { (end, cost) -> Reading(Unit, end, cost) }
    }

    /**
     * Where [name] can end when it starts at [at]: as it is written, in any case, or as much of it as is typed yet.
     */
    fun nameAt(name: List<SentenceToken>, at: Int): Reading<Unit>? {
        var cost = 0
        name.forEachIndexed { index, expected ->
            val token = tokens.getOrNull(at + index)
            when {
                token == null -> return if (isTyped && index > 0) Reading(Unit, tokens.size, cost + name.size - index) else null
                token.kind == expected.kind && token.text == expected.text -> Unit
                token.isAs(expected) -> cost += 1
                isUnfinished(at + index) && expected.text.startsWith(token.text, ignoreCase = true) -> return Reading(Unit, tokens.size, cost + 2 + name.size - index)
                else -> return null
            }
        }
        return Reading(Unit, at + name.size, cost)
    }

    private val SentenceToken.isFiller get() = text.lowercase() in FILLERS

    private companion object {
        const val FILLER_COST = 1
        const val WORD_COST = 3

        /**
         * The most ways one thing in a typed line is read, the nearest first, which keeps reading it fast.
         */
        const val MAXIMUM_READINGS = 60

        /**
         * How many times what starts with itself can be in itself at the start of a line, and in one being typed, where leaving words
         * out would never end it.
         */
        const val MAXIMUM_ROUNDS = 8
        const val MAXIMUM_ROUNDS_TYPED = 3

        /**
         * What can be left out or put in while typing without saying anything else.
         */
        val FILLERS = setOf("a", "an", "the", "of", "to", "for", "at", "by", "with", "is", "it", "in", "on", "its", "this", "actor", "actors", "x", "y", ",")
    }
}

/**
 * A place in a sentence for what [rule] reads.
 *
 * @param default What a typed line that stops before it gets there.
 */
internal class SentenceSlot<T>(val rule: SentenceRule<T>, val default: T)

internal infix fun <T> SentenceRule<T>.or(default: T) = SentenceSlot(this, default)

/**
 * Reads a sentence made of [pieces] with one of [slots] after each but the last, whose values [make] is given in their order.
 */
private class SentenceForm<T>(private val pieces: List<List<SentenceToken>>, private val slots: List<SentenceSlot<*>>, private val make: (List<Any?>) -> T?) : SentenceRule<T> {
    override fun readingsOf(line: SentenceLine, at: Int): List<Reading<T>> {
        var readings = listOf(Reading(emptyList<Any?>(), at))
        pieces.forEachIndexed { index, words ->
            if (readings.isEmpty()) return emptyList()
            if (words.isNotEmpty()) readings = readings.flatMap { reading -> line.wordsAt(words, reading.end, isOptional = index > 0 && pieces.first().isNotEmpty()).map { Reading(reading.value, it.end, reading.cost + it.cost) } }
            slots.getOrNull(index)?.let { slot -> readings = readings.flatMap { reading -> slot.readAfter(reading, line) } }
        }
        return readings.mapNotNull { reading -> make(reading.value)?.let { Reading(it, reading.end, reading.cost) } }
    }

    private fun <S> SentenceSlot<S>.readAfter(reading: Reading<List<Any?>>, line: SentenceLine): List<Reading<List<Any?>>> =
        if (line.isTyped && line.isAtEnd(reading.end) && reading.end > 0) {
            listOf(Reading(reading.value + default, reading.end, reading.cost + 1))
        } else {
            line.read(rule, reading.end).map { Reading(reading.value + it.value, it.end, reading.cost + it.cost) }
        }
}

private val argument = Regex("%[0-9]\\\$s")

private fun piecesOf(text: String) = text.split(argument).map(SentenceToken::of)

/**
 * The words between what [text] puts together.
 */
internal fun wordsBetween(text: DomainText): List<SentenceToken> = piecesOf(text.english)[1]

internal fun <T : Any> form(text: String, make: () -> T?): SentenceRule<T> = SentenceForm(piecesOf(text), emptyList()) { make() }

@Suppress("UNCHECKED_CAST")
internal fun <A, T : Any> form(text: String, first: SentenceSlot<A>, make: (A) -> T?): SentenceRule<T> = SentenceForm(piecesOf(text), listOf(first)) { make(it[0] as A) }

@Suppress("UNCHECKED_CAST")
internal fun <A, B, T : Any> form(text: String, first: SentenceSlot<A>, second: SentenceSlot<B>, make: (A, B) -> T?): SentenceRule<T> =
    SentenceForm(piecesOf(text), listOf(first, second)) { make(it[0] as A, it[1] as B) }

@Suppress("UNCHECKED_CAST")
internal fun <A, B, C, T : Any> form(text: String, first: SentenceSlot<A>, second: SentenceSlot<B>, third: SentenceSlot<C>, make: (A, B, C) -> T?): SentenceRule<T> =
    SentenceForm(piecesOf(text), listOf(first, second, third)) { make(it[0] as A, it[1] as B, it[2] as C) }

@Suppress("UNCHECKED_CAST")
internal fun <A, B, C, D, T : Any> form(text: String, first: SentenceSlot<A>, second: SentenceSlot<B>, third: SentenceSlot<C>, fourth: SentenceSlot<D>, make: (A, B, C, D) -> T?): SentenceRule<T> =
    SentenceForm(piecesOf(text), listOf(first, second, third, fourth)) { make(it[0] as A, it[1] as B, it[2] as C, it[3] as D) }

internal fun <T : Any> form(text: DomainText, make: () -> T?): SentenceRule<T> = form(text.english, make)

internal fun <A, T : Any> form(text: DomainText, first: SentenceSlot<A>, make: (A) -> T?): SentenceRule<T> = form(text.english, first, make)

internal fun <A, B, T : Any> form(text: DomainText, first: SentenceSlot<A>, second: SentenceSlot<B>, make: (A, B) -> T?): SentenceRule<T> = form(text.english, first, second, make)

internal fun <A, B, C, T : Any> form(text: DomainText, first: SentenceSlot<A>, second: SentenceSlot<B>, third: SentenceSlot<C>, make: (A, B, C) -> T?): SentenceRule<T> =
    form(text.english, first, second, third, make)

internal fun <A, B, C, D, T : Any> form(text: DomainText, first: SentenceSlot<A>, second: SentenceSlot<B>, third: SentenceSlot<C>, fourth: SentenceSlot<D>, make: (A, B, C, D) -> T?): SentenceRule<T> =
    form(text.english, first, second, third, fourth, make)

/**
 * Reads a sentence whose words [pieces] are, with one of [slots] after each but the last.
 */
internal fun <T : Any> formOf(pieces: List<String>, slots: List<SentenceSlot<*>>, make: (List<Any?>) -> T?): SentenceRule<T> = SentenceForm(pieces.map(SentenceToken::of), slots, make)

/**
 * What [change] makes of what [this] reads, leaving out what it makes nothing of.
 */
internal fun <A, B : Any> SentenceRule<A>.map(change: (A) -> B?): SentenceRule<B> = SentenceRule { line, at -> line.read(this, at).mapNotNull { reading -> change(reading.value)?.let { Reading(it, reading.end, reading.cost) } } }

/**
 * What [this] reads, [cost] further from it.
 */
internal fun <T> SentenceRule<T>.costing(cost: Int): SentenceRule<T> = SentenceRule { line, at -> line.read(this, at).map { it.copy(cost = it.cost + cost) } }

/**
 * What [this] reads while a line is typed, [cost] further from it than what is written the way it would be.
 */
internal fun <T> SentenceRule<T>.whileTyping(cost: Int): SentenceRule<T> = costing(cost).let { rule -> SentenceRule { line, at -> if (line.isTyped) line.read(rule, at) else emptyList() } }

/**
 * What [this] reads of a whole line, and nothing of one being typed, for what shouldn't be offered.
 */
internal fun <T> SentenceRule<T>.onlyWhole(): SentenceRule<T> = SentenceRule { line, at -> if (line.isTyped) emptyList() else line.read(this, at) }

internal fun <T> anyOf(rules: List<SentenceRule<T>>) = SentenceRule { line, at -> rules.flatMap { line.read(it, at) } }

internal fun <T> anyOf(vararg rules: SentenceRule<T>): SentenceRule<T> = anyOf(rules.asList())

/**
 * [this], made only as it is first read, for rules that read each other.
 */
internal fun <T> later(rule: () -> SentenceRule<T>): SentenceRule<T> = SentenceRule { line, at -> line.read(rule(), at) }

/**
 * One of [names], each with what it stands for.
 */
internal class NameRule<T>(names: List<Pair<String, T>>) : SentenceRule<T> {
    private val names = names.map { (name, value) -> SentenceToken.of(name) to value }

    override fun readingsOf(line: SentenceLine, at: Int): List<Reading<T>> = names.mapNotNull { (name, value) -> line.nameAt(name, at)?.let { Reading(value, it.end, it.cost) } }
}

/**
 * Several of [element], listed as [joined] lists them: at least [minimum].
 */
internal class ListRule<T>(private val element: SentenceRule<T>, isAll: Boolean, private val minimum: Int) : SentenceRule<List<T>> {
    private val between = wordsBetween(ConditionPhrase.LISTED)
    private val beforeLastOfTwo = wordsBetween(if (isAll) ConditionPhrase.AND else ConditionPhrase.OR)
    private val beforeLast = wordsBetween(if (isAll) ConditionPhrase.LAST_AND else ConditionPhrase.LAST_OR)

    override fun readingsOf(line: SentenceLine, at: Int): List<Reading<List<T>>> {
        val lists = mutableListOf<Reading<List<T>>>()
        var listed = line.read(element, at).map { Reading(listOf(it.value), it.end, it.cost) }
        if (minimum <= 1) lists += listed
        while (listed.isNotEmpty() && listed.first().value.size <= line.tokens.size) {
            listed.forEach { list -> lists += list.followedBy(if (list.value.size == 1) beforeLastOfTwo else beforeLast, line) }
            if (line.isTyped) listed.filter { it.value.size > 1 }.forEach { list -> lists += list.followedBy(beforeLastOfTwo, line) }
            listed = listed.flatMap { it.followedBy(between, line) }
        }
        return lists
    }

    private fun Reading<List<T>>.followedBy(separator: List<SentenceToken>, line: SentenceLine): List<Reading<List<T>>> {
        if (line.isTyped && line.isAtEnd(end + separator.size) && separator.indices.all { line.tokens[end + it].isAs(separator[it]) }) return listOf(copy(end = end + separator.size, cost = cost + 1))
        if (separator.indices.any { index -> line.tokens.getOrNull(end + index)?.isAs(separator[index]) != true }) return emptyList()
        return line.read(element, end + separator.size).map { Reading(value + it.value, it.end, cost + it.cost) }
    }
}
