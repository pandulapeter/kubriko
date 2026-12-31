/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.sceneEditor.implementation.helpers

/**
 * Lets a `StateFlow` or a Compose state follow [held] by identity. Both ignore a value that equals the one before, which an
 * actor that is a data class does once it was created again from its state, although only the new one is in the scene.
 */
internal class IdentityHolder<out T>(val held: T)
