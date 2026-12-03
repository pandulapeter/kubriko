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

import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.KotlinWord
import com.pandulapeter.kubrikoCreator.actors.codegen.BlockCodeGenerator.SCENES_FIELD

/**
 * How generated classes reach the Managers that only the running game has, not the Scene editor, where no Block runs: the
 * hand-written ones whose members their Blocks call, named in full among the Managers of their [BlockCode], and the Manager types
 * extending a hand-written class, which may look up any of those as soon as it starts.
 */
internal object KotlinManagerCode {

    /**
     * The field [manager] is looked up in. A hand-written one's has an underscore, as no Property's name does, and its full name
     * where another has the same one.
     */
    fun fieldOf(manager: String, scope: BlockScope): String {
        if (!KotlinWord.isNamedBy(manager)) return scope.managerField(manager)
        val isShared = scope.customBlocks.any { it.word?.isInManager == true && it.word.owner != manager && nameOf(it.word.owner.orEmpty()) == nameOf(manager) }
        return "_" + if (isShared) manager.replace('.', '_') + SUFFIX else nameOf(manager)
    }

    private fun nameOf(manager: String) = manager.substringAfterLast('.').removeSuffix(SUFFIX).replaceFirstChar { it.lowercase() } + SUFFIX

    private const val SUFFIX = "Manager"

    /**
     * Whether a Manager may be looked up in a field called [name].
     */
    fun isField(name: String) = name.startsWith('_') && name.endsWith(SUFFIX)

    /**
     * Those of [managers] that only the running game has.
     */
    fun among(managers: Collection<String>, scope: BlockScope) = managers.filter { isOnlyInGame(it, scope) }

    private fun isOnlyInGame(manager: String, scope: BlockScope) = KotlinWord.isNamedBy(manager) || scope.managerTypes.any { it.name == manager && it.kotlinParent != null }

    /**
     * Those of [managers] that [wiring], a file changed by hand, doesn't create.
     */
    fun notCreatedBy(wiring: String, managers: List<String>): Set<String> {
        val code = KotlinBodies.codeOf(wiring)
        return managers.filterNotTo(HashSet()) { Regex("\\b${it.substringAfterLast('.')}(?:\\.newInstance)?\\s*\\(").containsMatchIn(code) }
    }

    /**
     * What an Actor looks [manager] up, or calls it outside its Blocks, on the condition of.
     */
    fun conditionOf(manager: String, scope: BlockScope) = if (isOnlyInGame(manager, scope)) "if (!$SCENES_FIELD.isInSceneEditor) " else ""
}
