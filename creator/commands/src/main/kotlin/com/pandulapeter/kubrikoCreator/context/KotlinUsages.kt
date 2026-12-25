/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.context

import com.pandulapeter.kubrikoCreator.actors.ActorTypeFamily
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.CustomEventNaming
import com.pandulapeter.kubrikoCreator.actors.GeneratedNames
import com.pandulapeter.kubrikoCreator.actors.KotlinIdentifiers
import com.pandulapeter.kubrikoCreator.actors.KotlinWord
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.OtherActor
import com.pandulapeter.kubrikoCreator.actors.RoutineNaming
import com.pandulapeter.kubrikoCreator.actors.StateNaming
import com.pandulapeter.kubrikoCreator.actors.TimerNaming
import com.pandulapeter.kubrikoCreator.actors.customBlockCallersOf
import com.pandulapeter.kubrikoCreator.actors.otherActorTypesOf
import com.pandulapeter.kubrikoCreator.actors.timerSharersOf

/**
 * The Kotlin Blocks and Kotlin UI of [types] using [subject] ([ProjectRelations.subjectOf]), which are left as they are when
 * it is deleted: a type's Property or custom Block and what is generated for a Timer, a routine, a state, or a custom Event, as the
 * code around them reaches it, a Manager type through its field, and a Scene, a member of the cast, a conversation, a beat, or a file as code names one. A type's class is
 * among [ProjectRelations], since its name is no ordinary word.
 */
internal fun kotlinUsagesOf(subject: RelationSubject, types: List<BlockTypeDefinition>, family: ActorTypeFamily, words: List<KotlinWord> = emptyList()): List<Usage> {
    val naming = kotlinNamingOf(subject, types, family) ?: return emptyList()
    return buildList {
        fun add(place: RelationPlace) = add(Usage(UsagePlace.InModel(place), RelationKind.NAMES_IN_KOTLIN, subject, UsageEffect.KOTLIN_TO_CHANGE))
        types.filterNot { subject == RelationSubject.Type(it.name) }.forEach { type ->
            type.events.forEachIndexed { eventIndex, event ->
                val others by lazy(LazyThreadSafetyMode.NONE) { otherActorTypesOf(event, words, family, type.name) }
                event.blocks.forEachIndexed { blockIndex, block ->
                    if (block is BlockDefinition.Kotlin && naming.isNaming(type.name, block.code) { others[blockIndex] }) add(RelationPlace.Type(type.name, eventIndex, blockIndex))
                }
            }
            if ((type as? ManagerTypeDefinition)?.kotlinUi?.let { code -> naming.isNaming(type.name, code) { null } } == true) add(RelationPlace.KotlinUi(type.name))
        }
    }
}

private fun interface KotlinNaming {

    /**
     * Whether [code] of the type [typeName] uses what this is about, where the other Actor is one of [otherActorType].
     */
    fun isNaming(typeName: String, code: String, otherActorType: () -> String?): Boolean
}

private fun kotlinNamingOf(subject: RelationSubject, types: List<BlockTypeDefinition>, family: ActorTypeFamily): KotlinNaming? {
    fun isManagerType(name: String) = types.any { it is ManagerTypeDefinition && it.name == name }
    return when (subject) {
        is RelationSubject.Type -> if (isManagerType(subject.name)) namingAnywhere(setOf(BlockScope.managerFieldOf(subject.name))) else null
        is RelationSubject.Property -> if (isManagerType(subject.owner)) {
            KotlinNaming { typeName, code, _ ->
                KotlinIdentifiers.find(code).any {
                    it.name == subject.name && (it.receiver == BlockScope.managerFieldOf(subject.owner) || (typeName == subject.owner && KotlinIdentifiers.isReachedThrough(it, null)))
                }
            }
        } else {
            val members = family.familyOf(subject.owner).toSet()
            KotlinNaming { typeName, code, otherActorType ->
                KotlinIdentifiers.find(code).any {
                    it.name == subject.name && ((typeName in members && KotlinIdentifiers.isReachedThrough(it, null)) || (it.receiver == OtherActor.NAME && otherActorType() in members))
                }
            }
        }
        is RelationSubject.Timer -> TimerNaming.generatedNamesOf(subject.name).toSet().let { names -> namingItsOwn(timerSharersOf(subject.owner, types, family)) { it in names } }
        is RelationSubject.Routine -> RoutineNaming.generatedNamesOf(subject.name).toSet().let { names -> namingItsOwn(timerSharersOf(subject.owner, types, family)) { it in names } }
        is RelationSubject.State -> StateNaming.generatedNamesOf(subject.name).toSet().let { names -> namingItsOwn(family.familyOf(subject.owner)) { it in names || StateNaming.isLimitedFunctionOf(it, subject.name) } }
        is RelationSubject.CustomBlock -> {
            val callers = customBlockCallersOf(subject.owner, types, family).toSet() + subject.owner
            val managerField = BlockScope.managerFieldOf(subject.owner).takeIf { isManagerType(subject.owner) }
            KotlinNaming { typeName, code, _ ->
                KotlinIdentifiers.find(code).any {
                    it.name == subject.name && KotlinIdentifiers.isCall(code, it) && if (it.receiver == null || it.receiver == "this") typeName in callers else it.receiver == managerField
                }
            }
        }
        is RelationSubject.CustomEvent -> namingAnywhere(CustomEventNaming.generatedNamesOf(subject.name).toSet())
        is RelationSubject.CastMember -> namingQuoted(subject.name)
        is RelationSubject.Scene -> namingQuoted(subject.name)
        is RelationSubject.Conversation -> namingQuoted(subject.name)
        is RelationSubject.Beat -> KotlinNaming { _, code, _ -> isNamingBeat(code, subject.name) }
        is RelationSubject.Resource -> resourceNaming(subject).let { isNaming -> KotlinNaming { _, code, _ -> isNaming(code) } }
        is RelationSubject.Page, is RelationSubject.Image, is RelationSubject.Folder -> null
    }
}

/**
 * Whether [code] names the beat [name] as the generated code does, `Story.Beats.Opening`, or `Beats.Opening` in the storyline itself.
 */
private fun isNamingBeat(code: String, name: String) = KotlinIdentifiers.find(code).zipWithNext().any { (before, named) ->
    named.name == name && before.name == GeneratedNames.BEATS && code.substring(before.range.last + 1, named.range.first).trim(' ', '\n', '`') == "."
}

private fun namingAnywhere(names: Set<String>) = KotlinNaming { _, code, _ -> KotlinIdentifiers.find(code).any { it.name in names } }

private fun namingQuoted(name: String) = quoted(name).let { quoted -> KotlinNaming { _, code, _ -> quoted in code } }

/**
 * Finds the generated members [isMember] picks where a type of [holders] names them as its own.
 */
private fun namingItsOwn(holders: Collection<String>, isMember: (String) -> Boolean) = KotlinNaming { typeName, code, _ ->
    typeName in holders && KotlinIdentifiers.find(code).any { isMember(it.name) && (it.receiver == null || it.receiver == "this") }
}

/**
 * [name] in a string, as `goToScene("level-2")` names a Scene.
 */
internal fun quoted(name: String): String = "\"$name\""
