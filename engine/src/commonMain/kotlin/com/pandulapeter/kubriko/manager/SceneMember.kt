/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.manager

import com.pandulapeter.kubriko.actor.Actor

/** An actor that is in the scene, or was taken out of it by the batch being applied. */
internal class SceneMember(val actor: Actor) {
    /** Where it is in [SceneMembers.inOrder], or negative if it isn't in the scene. */
    var index = -1
    val isInScene get() = index >= 0

    /** What the actor's `hashCode` was when it was last filed. The actor's own may be another by now. */
    var hash = 0
    var identityHash = 0
    var nextByIdentity: SceneMember? = null
    var nextByHash: SceneMember? = null

    /** The one before it with the same slot, and the last one of the slot for its first. */
    var previousByHash: SceneMember = this

    /** The last [SceneMembers.newVisit] that came across it. */
    var visit = 0
}
