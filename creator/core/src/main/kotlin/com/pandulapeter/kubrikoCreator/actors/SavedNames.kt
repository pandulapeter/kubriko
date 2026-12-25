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

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * What saved games call the project's things, so that one saved before a rename is still read after it: everything is saved as it
 * was called first, and only what was renamed or deleted since is here, each kind by the name it has now. What is new under a name
 * something else is or was saved as is saved under another.
 *
 * @param types The types and the cast.
 * @param properties The Properties, by the type declaring them and their name, `Story.ore`, each saved as a name alone.
 * @param files The sounds and music, by their paths.
 */
@Serializable
public data class SavedNames(
    @SerialName("types") val types: Map<String, String> = emptyMap(),
    @SerialName("properties") val properties: Map<String, String> = emptyMap(),
    @SerialName("beats") val beats: Map<String, String> = emptyMap(),
    @SerialName("scenes") val scenes: Map<String, String> = emptyMap(),
    @SerialName("files") val files: Map<String, String> = emptyMap(),
) {
    internal fun ofType(name: String): String = types.savedAs(name)

    internal fun ofBeat(name: String): String = beats.savedAs(name)

    internal fun ofProperty(type: String, name: String): String = "${ofType(type)}.${ofPropertyAlone(type, name)}"

    internal fun ofPropertyAlone(type: String, name: String): String = properties.filterKeys { it.startsWith("$type.") }.mapKeys { it.key.substringAfter('.') }.savedAs(name)

    /**
     * What each type or member of the cast that isn't saved under its own name is saved as, by its name, those of names something
     * else is saved as too, and what was deleted, by a name nothing has.
     */
    internal val savedTypes: Map<String, String> get() = types.withAllSaved()

    /**
     * What each Scene is saved as, as [savedTypes] tells it of types.
     */
    internal val savedScenes: Map<String, String> get() = scenes.withAllSaved()

    /**
     * What each sound and music file is saved as, as [savedTypes] tells it of types.
     */
    internal val savedFiles: Map<String, String> get() = files.withAllSaved()

    /**
     * What was deleted is among them, or a saved game naming it would be taken to mean what is called that now.
     */
    private fun Map<String, String>.withAllSaved() =
        (keys + values).filter { MARK !in it }.associateWith { savedAs(it) }.filter { (name, saved) -> name != saved } + filterKeys { it.startsWith(MARK) }

    private fun withTypeRenamed(from: String, to: String): SavedNames {
        // Those of a type that is gone, and was called what this one is now, are put aside as the type is.
        val owners = properties.keys.map { it.substringBefore('.') }.distinct().associateWith { it }
        val renamed = owners.moved(from, to).let { others -> if (from in owners) others + (to to from) else others }
        return copy(
            types = types.renamed(from, to),
            properties = renamed.entries.flatMap { (now, before) -> properties.filterKeys { it.startsWith("$before.") }.map { (name, saved) -> "$now.${name.substringAfter('.')}" to saved } }.toMap(),
        )
    }

    private fun withBeatRenamed(from: String, to: String): SavedNames = copy(beats = beats.renamed(from, to))

    private fun withSceneRenamed(from: String, to: String): SavedNames = copy(scenes = scenes.renamed(from, to))

    private fun withPropertiesOf(type: String, change: (Map<String, String>) -> Map<String, String>): SavedNames {
        val own = properties.filterKeys { it.startsWith("$type.") }
        return copy(properties = properties - own.keys + change(own.mapKeys { it.key.substringAfter('.') }).mapKeys { "$type.${it.key}" })
    }

    private fun Map<String, String>.savedAs(name: String): String = this[name] ?: generateSequence(name) { "$it$MARK" }.first { it !in values }

    /**
     * Entries of what is gone stay, so that nothing new is taken for it: what had the name [to] and is gone is kept under one nothing
     * can have, until [to] is free again.
     */
    private fun Map<String, String>.renamed(from: String, to: String): Map<String, String> {
        val saved = savedAs(from)
        return moved(from, to).withSaved(to, saved)
    }

    /**
     * These with [name], which nothing in them is called, saved as [saved], noted only where it wouldn't be anyway.
     */
    private fun Map<String, String>.withSaved(name: String, saved: String): Map<String, String> = if (savedAs(name) == saved) this else this + (name to saved)

    /**
     * These once what is called [name] is deleted: what it was saved as stays taken, under a name nothing can have, so that whatever is
     * called that next doesn't start with what a saved game kept for it.
     */
    private fun Map<String, String>.deleted(name: String): Map<String, String> =
        this - name + (generateSequence("$MARK$name") { "$MARK$it" }.first { it !in this } to savedAs(name))

    /**
     * These once what was deleted last of those called [name] is back.
     */
    private fun Map<String, String>.restored(name: String): Map<String, String> {
        val key = generateSequence("$MARK$name") { "$MARK$it" }.takeWhile { it in this }.lastOrNull() ?: return this
        return (this - key).withSaved(name, getValue(key))
    }

    /**
     * These without [from], which is free from now on, and with what [to] was put aside.
     */
    private fun Map<String, String>.moved(from: String, to: String): Map<String, String> {
        val moved = LinkedHashMap(this - from)
        moved.remove(to)?.let { gone -> moved[generateSequence("$to$MARK") { "$it$MARK" }.first { it !in moved }] = gone }
        generateSequence("$from$MARK") { "$it$MARK" }.takeWhile { it in moved }.lastOrNull()?.let { putAside -> moved[from] = moved.getValue(putAside).also { moved.remove(putAside) } }
        return moved
    }

    /**
     * These once what is of [kind] is called [to] instead of [from], a Property being one of the type [owner].
     */
    public fun renamed(kind: Kind, from: String, to: String, owner: String?): SavedNames = when (kind) {
        Kind.TYPE -> withTypeRenamed(from, to)
        Kind.PROPERTY -> withPropertiesOf(checkNotNull(owner)) { it.renamed(from, to) }
        Kind.BEAT -> withBeatRenamed(from, to)
        Kind.SCENE -> withSceneRenamed(from, to)
        Kind.FILE -> copy(files = files.renamed(from, to))
    }

    /**
     * These once what is of [kind] and called [name] is deleted, a Property being one of the type [owner].
     */
    public fun deleted(kind: Kind, name: String, owner: String?): SavedNames = changed(kind, owner) { it.deleted(name) }

    /**
     * These once what [deleted] noted last of [kind] and [name] is undone.
     */
    public fun restored(kind: Kind, name: String, owner: String?): SavedNames = changed(kind, owner) { it.restored(name) }

    private fun changed(kind: Kind, owner: String?, change: (Map<String, String>) -> Map<String, String>): SavedNames = when (kind) {
        Kind.TYPE -> copy(types = change(types))
        Kind.PROPERTY -> withPropertiesOf(checkNotNull(owner), change)
        Kind.BEAT -> copy(beats = change(beats))
        Kind.SCENE -> copy(scenes = change(scenes))
        Kind.FILE -> copy(files = change(files))
    }

    public enum class Kind { TYPE, PROPERTY, BEAT, SCENE, FILE }

    public companion object {
        internal val EMPTY: SavedNames = SavedNames()

        /**
         * Whether [name], one of [savedTypes] or the like, stands for something that was deleted.
         */
        internal fun isDeleted(name: String): Boolean = name.startsWith(MARK)

        /**
         * What tells a name nothing in a project can have.
         */
        private const val MARK = '\t'
    }
}
