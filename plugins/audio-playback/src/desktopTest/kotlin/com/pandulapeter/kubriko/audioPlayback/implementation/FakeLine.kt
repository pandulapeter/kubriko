/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.audioPlayback.implementation

import java.lang.reflect.Proxy
import javax.sound.sampled.Line

/** A line without controls that answers what [answers] has for the name of a method, and `null` to every other call. */
internal inline fun <reified T : Line> fakeLine(crossinline answers: (name: String, arguments: Array<Any?>) -> Any?): T =
    Proxy.newProxyInstance(T::class.java.classLoader, arrayOf(T::class.java)) { proxy, method, arguments ->
        when (method.name) {
            "isControlSupported" -> false
            "equals" -> proxy === arguments[0]
            "hashCode" -> System.identityHashCode(proxy)
            else -> answers(method.name, arguments ?: emptyArray())
        }
    } as T
