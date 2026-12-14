/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.implementation

/**
 * A JavaScript expression for the Kotlin module's own linear memory, or `null` where it cannot be found, for the
 * bridges that copy bytes staged there into Skiko's module in one call.
 *
 * Kotlin/Wasm has no public way to name that memory from JavaScript, so this reads the generated glue an
 * `@JsFun` body is compiled into, which has moved between compiler versions: the module imports its memory from
 * `importObject.intrinsics` as of Kotlin 2.5, and exported it through a `wasmExports` binding before that. A layout
 * this knows neither of leaves the bridges on their fallbacks, which work but are several times slower, so recheck
 * it when Kotlin is bumped.
 */
internal const val KOTLIN_WASM_MEMORY_JS = "(typeof importObject !== 'undefined' && importObject.intrinsics && importObject.intrinsics.memory" +
        " || typeof wasmExports !== 'undefined' && wasmExports.memory || null)"
