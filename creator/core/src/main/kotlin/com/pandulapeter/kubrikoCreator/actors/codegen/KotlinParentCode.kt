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

import com.pandulapeter.kubrikoCreator.actors.KotlinParent

/**
 * How the generated classes extend a hand-written one.
 */
internal object KotlinParentCode {
    /**
     * What the hand-written class is imported as, which no type and no Property can be called.
     */
    const val NAME = "KotlinParent_"

    /**
     * The call of [parent]'s constructor, which gets [body] if it takes one.
     */
    fun superclassOf(parent: KotlinParent, body: String, imports: MutableSet<String>): String {
        imports += "${parent.qualifiedName} as $NAME"
        return "$NAME(${parent.bodyParameter?.let { "$it = $body" }.orEmpty()})"
    }

    /**
     * Runs what [parent] does in [function], which Kubriko calls.
     */
    fun StringBuilder.appendCall(parent: KotlinParent?, function: String, argument: String = "") {
        if (parent?.overrides?.contains(function) == true) appendLine("        super<$NAME>.$function($argument)")
    }
}
