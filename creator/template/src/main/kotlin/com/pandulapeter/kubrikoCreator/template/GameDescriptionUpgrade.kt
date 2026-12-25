/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.template

import com.pandulapeter.kubrikoCreator.actors.codegen.ActorDescriptionCode
import com.pandulapeter.kubrikoCreator.actors.codegen.GameDescriptionCode
import com.pandulapeter.kubrikoCreator.actors.codegen.ManagerTypeCodeGenerator
import com.pandulapeter.kubrikoCreator.project.KubrikoBuildFiles

/**
 * Template version 18: `GameEntryPoint` tells Kubriko Creator where the game's story is, so that it can be followed beside the
 * console. One that reports no Kubriko instances has none to tell of, so it counts as done.
 */
internal object GameDescriptionUpgrade : TemplateStep {
    private const val SINCE = "0.10.1"
    private const val INSTANCE_IMPORT = "import com.pandulapeter.kubriko.Kubriko"
    override val version = 18

    /**
     * Both what the function overrides and what it calls have to be there, or the game would no longer compile.
     */
    override fun isPossible(context: TemplateContext) = context.kubrikoVersion?.let { KubrikoBuildFiles.compareVersions(it, SINCE) >= 0 } == true &&
        context.read(context.wiringPath)?.let(GameDescriptionCode::isProvidedBy) != false

    override fun isDone(text: String, context: TemplateContext) = GameDescriptionCode.FUNCTION in text || !RunningInstancesUpgrade.reportsInstances(text)

    override fun change(text: String, context: TemplateContext): String? {
        val lines = text.lines()
        val line = lines.indices.singleOrNull { lines[it].trim().startsWith("override fun ${ActorDescriptionCode.ENTRY_POINT_FUNCTION}(") && lines[it].endsWith(")") && !lines.isContinuedAfter(it) }
            ?: lines.indices.singleOrNull { RunningInstancesUpgrade.isEntryPointFunction(lines, it) }
            ?: return null
        val indent = lines[line].takeWhile { it == ' ' }
        val override = "${indent}override fun ${GameDescriptionCode.FUNCTION}(instance: Kubriko) = ${ManagerTypeCodeGenerator.WIRING_NAME}.${GameDescriptionCode.FUNCTION}(instance)"
        val changed = lines.take(line + 1) + listOf("", override) + lines.drop(line + 1)
        return if (INSTANCE_IMPORT in changed) changed.joinToString("\n") else ProjectUpgrader.withImport(changed, INSTANCE_IMPORT)
    }
}
