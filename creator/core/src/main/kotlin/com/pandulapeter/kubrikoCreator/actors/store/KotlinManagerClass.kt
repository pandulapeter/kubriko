/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.actors.store

import com.pandulapeter.kubrikoCreator.actors.BlockTypeKind
import com.pandulapeter.kubrikoCreator.actors.KotlinParent
import com.pandulapeter.kubrikoCreator.actors.PropertyNaming

/**
 * Which hand-written classes Manager types can have as their parent.
 */
internal object KotlinManagerClass {
    /**
     * The functions Kubriko calls, most of which the generated classes also have.
     */
    private val generatedOverrides = setOf("onInitialize", "onUpdate", "onDispose", "Composable")

    /**
     * The functions the generated classes declare for Events and texts, with what they take, or which Kubriko's input calls.
     */
    private val generatedFunctions = Regex(
        "on(?:GameStarted\\(Kubriko\\)|EveryFrame\\(Int\\)|Key(?:Pressed|Released)\\w*\\((?:Key)?\\)|\\w+(?:Added|Removed)\\(\\)|\\w+Finished\\(Int\\)|\\w+Received\\(.*\\))|" +
            "whileKeyHeld\\w+\\(Int\\)|notify\\w+(?:Added|Removed)\\(\\)|(?:asText|handleActiveKeys)\\(.*\\)",
    )

    /**
     * [type] as a parent Manager types can have, or null when the generated classes couldn't extend it: one that isn't an abstract
     * Manager, whose constructor needs something, that is an Actor too, or that has members of their names.
     */
    fun parentOf(type: KotlinClass, classes: Map<String, KotlinClass>): KotlinParent? {
        if (type.isInterface || !type.isAbstract || type.needs.isNotEmpty()) return null
        val line = type.lineIn(classes)
        val traits = HashSet<String>()
        val types = if (line.last().extendsManager) type.typesOf(line, classes, traits) else null
        if (types == null || traits.isNotEmpty()) return null
        val (abstract, concrete) = type.membersOf(types).partition { "abstract" in it.modifiers }
        val overrides = concrete.filter { it.isFunction && it.name in generatedOverrides && "override" in it.modifiers }
        if (overrides.any { "final" in it.modifiers } || (concrete - overrides.toSet()).any(::isGenerated)) return null
        return KotlinParent(
            qualifiedName = type.qualifiedName,
            path = type.path,
            kind = BlockTypeKind.MANAGER,
            properties = abstract.map { member -> types.first { member in it.members }.propertyOf(member, BlockTypeKind.MANAGER) ?: return null },
            memberNames = (concrete - overrides.toSet()).flatMapTo(HashSet()) { it.takenNames },
            overrides = overrides.mapTo(HashSet()) { it.name },
            types = types.mapTo(LinkedHashSet()) { it.qualifiedName },
        )
    }

    /**
     * Whether the generated classes may declare [member], or a property with its accessor, themselves.
     */
    private fun isGenerated(member: KotlinClass.Member) = if (member.isFunction) {
        generatedFunctions.matches("${member.name}(${member.parameterTypes.joinToString()})") || member.takenNames.any { it != member.name && PropertyNaming.isDeclaredByGeneratedManagers(it) }
    } else {
        // The fields behind Properties, and those looking hand-written Managers up, begin with an underscore.
        member.name.startsWith('_') || PropertyNaming.isDeclaredByGeneratedManagers(member.name)
    }
}
