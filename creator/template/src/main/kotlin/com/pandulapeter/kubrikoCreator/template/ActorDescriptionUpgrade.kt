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
import com.pandulapeter.kubrikoCreator.actors.codegen.ManagerTypeCodeGenerator
import com.pandulapeter.kubrikoCreator.project.KubrikoBuildFiles

/**
 * Template version 16: `GameEntryPoint` tells Kubriko Creator what each Actor is doing, so that Play can show the Actors'
 * states. One that reports no Kubriko instances has none to show them in, so it counts as done.
 */
internal object ActorDescriptionUpgrade : TemplateStep {
    private const val SINCE = "0.10.1"
    private const val OVERRIDE = "override fun ${ActorDescriptionCode.ENTRY_POINT_FUNCTION}("
    private const val ACTOR_IMPORT = "import com.pandulapeter.kubriko.actor.Actor"
    override val version = 16

    /**
     * Both what the function overrides and what it calls have to be there, or the game would no longer compile.
     */
    override fun isPossible(context: TemplateContext) = context.kubrikoVersion?.let { KubrikoBuildFiles.compareVersions(it, SINCE) >= 0 } == true &&
        context.read(context.wiringPath)?.let(ActorDescriptionCode::isProvidedBy) != false

    override fun isDone(text: String, context: TemplateContext) = ActorDescriptionCode.ENTRY_POINT_FUNCTION in text || !RunningInstancesUpgrade.reportsInstances(text)

    override fun change(text: String, context: TemplateContext): String? {
        val lines = text.lines()
        val line = instancesLineOf(lines) ?: return null
        val indent = lines[line].takeWhile { it == ' ' }
        val override = "$indent${OVERRIDE}actor: Actor) = ${ManagerTypeCodeGenerator.WIRING_NAME}.${ActorDescriptionCode.FUNCTION}(actor)"
        val changed = lines.take(line + 1) + listOf("", override) + lines.drop(line + 1)
        return if (ACTOR_IMPORT in changed) changed.joinToString("\n") else ProjectUpgrader.withImport(changed, ACTOR_IMPORT)
    }

    private fun instancesLineOf(lines: List<String>) = lines.indices.singleOrNull { RunningInstancesUpgrade.isEntryPointFunction(lines[it]) }
}
