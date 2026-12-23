/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.actor.traits

import com.pandulapeter.kubriko.actor.Actor

/**
 * Marker interface that ensures that [Actor]s implementing it can only be added once to the Scene.
 * Adding a second [Unique] [Actor] instance of the same type will have the side effect of removing the first one.
 * Adding the instance that is already in the scene has no effect, but one that only equals it replaces it like any other.
 */
interface Unique : Actor
