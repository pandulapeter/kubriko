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
import com.pandulapeter.kubrikoCreator.actors.MovingBlock
import com.pandulapeter.kubrikoCreator.actors.codegen.BlockCodeGenerator.INDENT
import com.pandulapeter.kubrikoCreator.actors.values

/**
 * A patrol ([MovingBlock.Patrol]) in a routine: the place it walks to now (its leg) is a field, each place is worked out as
 * the Actor sets off for it and kept in fields of its own ([MovingCode.placeFieldsOf]), and one that is nowhere, an Actor that
 * is removed, or one that isn't there counts as reached at once. Reaching a place sets off for the next on the next frame,
 * so places that are all nowhere never keep a frame from ending.
 */
internal object PatrolCode {

    fun fieldsOf(block: MovingBlock.Patrol, prefix: String, index: Int, scope: BlockScope): List<String> =
        listOf("private var ${legField(prefix, index)} = 0") + block.places.flatMapIndexed { leg, place -> MovingCode.placeFieldsOf(place, prefix, keyOf(index, leg), scope) }

    fun nowhereCommentOf(block: MovingBlock.Patrol): String? = "// Add places for this Block to patrol through.".takeIf { block.places.isEmpty() }

    /**
     * Sets off for the first place.
     */
    fun startOf(block: MovingBlock.Patrol, prefix: String, index: Int, scope: BlockScope): BlockCode =
        BlockCode(listOf("${legField(prefix, index)} = 0")) + MovingCode.placeStartOf(block.places.first(), prefix, keyOf(index, 0), scope)

    /**
     * Walks to the place of the leg, and once there, sets off for the next, from the first again after the last.
     */
    fun waitingOf(block: MovingBlock.Patrol, prefix: String, index: Int, scope: BlockScope, deltaTime: String): BlockCode {
        val leg = legField(prefix, index)
        val speed = NumberValueCode.float(block.speed, scope)
        val starts = block.places.mapIndexed { number, place -> MovingCode.placeStartOf(place, prefix, keyOf(index, number), scope) }
        val arrivals = block.places.mapIndexed { number, place ->
            if (MovingCode.placeFieldsOf(place, prefix, keyOf(index, number), scope).isEmpty()) "true" else MovingCode.arrivalOf(place, MovingCode.WALK_FUNCTION, prefix, keyOf(index, number), speed, deltaTime)
        }
        val settingOff = starts.withIndex().filter { it.value.lines.isNotEmpty() }
        val lettingGo = block.places.mapIndexed { number, place ->
            if (MovingCode.placeFieldsOf(place, prefix, keyOf(index, number), scope).isEmpty()) emptyList() else MovingCode.placeEndOf(place, prefix, keyOf(index, number))
        }.withIndex().filter { it.value.isNotEmpty() }
        return BlockCode(
            lines = listOf("val _hasArrived = when ($leg) {") +
                arrivals.mapIndexed { number, arrival -> "$INDENT$number -> $arrival" } +
                "${INDENT}else -> true" +
                "}" +
                "if (!_hasArrived) return" +
                (if (lettingGo.isEmpty()) emptyList() else listOf("when ($leg) {") + lettingGo.map { (number, lines) -> "$INDENT$number -> ${lines.single()}" } + "}") +
                "$leg = ($leg + 1) % ${block.places.size}" +
                (if (settingOff.isEmpty()) emptyList() else listOf("when ($leg) {") + settingOff.flatMap { (number, start) -> listOf("$INDENT$number -> {") + start.lines.map { INDENT + INDENT + it } + "$INDENT}" } + "}") +
                "return",
            needs = NumberValueCode.needsOf(block.values.numbers, scope) + starts.flatMap { it.needs } + BlockNeed.WALKING + BlockNeed.MOVEMENT,
        )
    }

    private fun legField(prefix: String, index: Int) = "${prefix}Walk${index}Leg"

    private fun keyOf(index: Int, leg: Int) = "${index}Place$leg"
}
