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

import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.changesOwnValue
import com.pandulapeter.kubrikoCreator.actors.codegen.BlockCodeGenerator.INDENT

/**
 * The local values of a routine, or of a custom Block that takes time, whose run spans frames: those its Blocks change are
 * fields of its function's own, which take their starting values again whenever its run counter shows a new run, so the
 * function needs nothing of whatever starts it, and are read into locals of their names, so its Blocks read them as an
 * Event's. The others are never anything but their starting values.
 */
internal object RoutineLocalsCode {

    /**
     * The fields the function [prefix] names keeps [event]'s changed local values in, and the run it last gave them their
     * starting values for.
     */
    fun fieldsOf(prefix: String, event: EventDefinition): List<String> = changedLocalsOf(event).let { changed ->
        if (changed.isEmpty()) emptyList() else listOf("private var ${startedRunFieldOf(prefix)} = -1") + changed.map { "private var ${fieldOf(prefix, it.name)} = ${BlockCodeGenerator.initialValueLiteral(it)}" }
    }

    /**
     * [lines], the body of the function [prefix] names running [event], of [eventType], with its local values declared
     * before them, those it changes kept in their fields after them, however the lines return.
     */
    fun withLocals(prefix: String, event: EventDefinition, eventType: EventType, lines: List<String>): List<String> {
        if (event.locals.isEmpty()) return lines
        val changed = changedLocalsOf(event)
        val fixed = event.locals.filter { it !in changed }.map { "val ${it.name} = ${BlockCodeGenerator.initialValueLiteral(it)}" }
        if (changed.isEmpty()) return fixed + lines
        val run = RoutineCode.runFieldOf(eventType, prefix)
        val started = startedRunFieldOf(prefix)
        val starting = listOf("if ($started != $run) {", "$INDENT$started = $run") +
            changed.map { "$INDENT${fieldOf(prefix, it.name)} = ${BlockCodeGenerator.initialValueLiteral(it)}" } + "}"
        val reads = changed.map { "var ${it.name} = ${fieldOf(prefix, it.name)}" }
        return starting + fixed + reads + "try {" + lines.map { if (it.isEmpty()) it else INDENT + it } + "} finally {" +
            changed.map { "$INDENT${fieldOf(prefix, it.name)} = ${it.name}" } + "}"
    }

    private fun changedLocalsOf(event: EventDefinition): List<PropertyDefinition> = event.locals.filter { event.changesOwnValue(it.name) }

    private fun fieldOf(prefix: String, local: String) = "${prefix}_$local"

    private fun startedRunFieldOf(prefix: String) = "${prefix}LocalsRun"
}
