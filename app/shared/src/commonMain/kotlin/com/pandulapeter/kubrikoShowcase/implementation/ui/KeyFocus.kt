/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoShowcase.implementation.ui

import androidx.compose.ui.Modifier

/**
 * Keeps the Showcase's own buttons from taking the keys an example needs while one is open ([isExampleOpen]). Only Android needs it, where
 * the first key gives the focus to one of them, and a game hears only the keys that nothing focused has a use for.
 */
internal expect fun Modifier.leavingKeysToExample(isExampleOpen: Boolean): Modifier
