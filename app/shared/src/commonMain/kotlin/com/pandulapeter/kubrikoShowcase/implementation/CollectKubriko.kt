/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoShowcase.implementation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.key
import com.pandulapeter.kubriko.Kubriko
import com.pandulapeter.kubriko.shared.StateHolder

/**
 * The [Kubriko] instance this [StateHolder] tells the debug menu about, `null` until it tells one. That of the [StateHolder] collected
 * before is forgotten at once: it is disposed soon, and not every [StateHolder] has one to replace it with.
 */
@Composable
internal fun StateHolder?.collectKubriko(): Kubriko? = key(this) { this?.kubriko?.collectAsState(null)?.value }
