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
 * How generated classes reach the hand-written Managers whose members their Blocks call, named in full among the Managers of
 * their [BlockCode]. The Scene editor, where no Block runs, has none of them.
 */
internal object KotlinManagerCode {

    /**
     * The field [manager] is looked up in, whose underscore no Property's name has: its full name where another has the same one.
     */
    fun fieldOf(manager: String, scope: BlockScope): String {
        val isShared = scope.customBlocks.any { it.word?.isInManager == true && it.word.owner != manager && nameOf(it.word.owner.orEmpty()) == nameOf(manager) }
        return "_" + if (isShared) manager.replace('.', '_') + SUFFIX else nameOf(manager)
    }

    private fun nameOf(manager: String) = manager.substringAfterLast('.').removeSuffix(SUFFIX).replaceFirstChar { it.lowercase() } + SUFFIX

    private const val SUFFIX = "Manager"

    /**
     * Those of [managers] that are hand-written.
     */
    fun among(managers: Collection<String>) = managers.filter(KotlinWord::isNamedBy)

    /**
     * What an Actor looks the Manager up in [field] on the condition of.
     */
    fun conditionOf(field: String) = if (field.startsWith('_')) "if (!$SCENES_FIELD.isInSceneEditor) " else ""
}
