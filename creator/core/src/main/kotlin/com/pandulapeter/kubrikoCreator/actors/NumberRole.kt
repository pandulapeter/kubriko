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

/**
 * What a number field of a Block, a condition, or a value is for, which [ValueTransform.number] gets with each number, as a
 * name's [NameRole] tells what it is named for: which numbers the field takes. The editor's fields, what the commands
 * check, and what a delete leaves behind all read it from here.
 *
 * @param limits The numbers it takes ([NumberLimits]).
 * @param isWhole Whether it takes only whole ones.
 * @param edges Which edges of the Scene it takes, being a position or something compared with one.
 */
public enum class NumberRole(
    public val limits: NumberLimits = NumberLimits.ANY,
    public val isWhole: Boolean = false,
    public val edges: Edges = Edges.NONE,
) {
    /**
     * A position or a velocity from left to right.
     */
    X(edges = Edges.HORIZONTAL),

    /**
     * A position or a velocity from top to bottom.
     */
    Y(edges = Edges.VERTICAL),

    /**
     * Any number: what a Property is set to, an argument, a result, or what one is compared with.
     */
    VALUE(edges = Edges.ANY),

    /**
     * What a count or a distance is compared with.
     */
    MEASURE,

    /**
     * A direction, in degrees.
     */
    DIRECTION,

    /**
     * How wide something sees, in degrees.
     */
    ANGLE(NumberLimits.NON_NEGATIVE),

    /**
     * A speed that goes the other way below 0.
     */
    SPEED,

    /**
     * A speed of getting somewhere, or of losing speed.
     */
    PACE(NumberLimits.NON_NEGATIVE),

    /**
     * How far something reaches or keeps.
     */
    DISTANCE(NumberLimits.NON_NEGATIVE),

    /**
     * How long something takes.
     */
    TIME(NumberLimits.NON_NEGATIVE),

    /**
     * How many times, which frame, or which item.
     */
    COUNT(NumberLimits.NON_NEGATIVE, isWhole = true),

    CHANCE(NumberLimits.PERCENT),
    OPACITY(NumberLimits.PERCENT),
    SIZE(NumberLimits.NON_NEGATIVE),
    SCALE(NumberLimits.NON_NEGATIVE),

    /**
     * What an opacity or a scale changes by.
     */
    CHANGE,
    VOLUME(NumberLimits.VOLUME),
    ZOOM(NumberLimits.ZOOM),

    /**
     * How strong a shake is, or how long it takes.
     */
    SHAKE(NumberLimits.NON_NEGATIVE),
    ;

    /**
     * Which edges of the Scene a field takes: any, only those that are a position on an axis, or none.
     */
    public enum class Edges(public val axis: Axis? = null) {
        NONE,
        ANY,
        HORIZONTAL(Axis.HORIZONTAL),
        VERTICAL(Axis.VERTICAL),
    }
}

/**
 * A [value] a number field holds, and what the field is for ([role]).
 */
public data class NumberUse(val value: NumberValue, val role: NumberRole) {

    /**
     * Whether [value] is finite, within what the field takes, and whole where the field is, as far as can be told before the
     * game runs ([NumberLimits.contains]).
     */
    public val isAccepted: Boolean
        get() = value.isFinite && value in role.limits && !(role.isWhole && value is NumberValue.Fixed && value.value != value.value.toLong().toFloat())

    /**
     * Whether [value] reads an edge where the field takes some, but not that one: one across its axis, or, being any
     * number, between two that don't face each other.
     */
    public val readsEdgeAcross: Boolean
        get() = role.edges.axis?.let(value::readsEdgeAcross)
            ?: (role.edges == NumberRole.Edges.ANY && value is NumberValue.BetweenEdges && value.from.axis != value.to.axis)

    /**
     * Whether [value] reads an edge where the field takes none.
     */
    public val readsEdgeNotTaken: Boolean get() = role.edges == NumberRole.Edges.NONE && value.readsEdges
}
