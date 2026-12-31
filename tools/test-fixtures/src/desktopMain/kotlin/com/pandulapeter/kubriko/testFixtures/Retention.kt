/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.testFixtures

import java.lang.ref.WeakReference

/**
 * How many of these objects are still reachable, after giving the garbage collector several chances to find that they aren't.
 * It stops early once no more than [expected] are, so pass how many may stay. Nothing on the caller's own stack may hold them,
 * so create them in a function of its own.
 */
fun <T : Any> List<WeakReference<T>>.countRetained(expected: Int = 0): Int {
    repeat(20) {
        System.gc()
        if (count { it.get() != null } <= expected) return count { it.get() != null }
        Thread.sleep(25)
    }
    return count { it.get() != null }
}
