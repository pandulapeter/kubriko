/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.workspace

import com.pandulapeter.kubriko.creatorSession.protocol.SessionMode
import com.pandulapeter.kubrikoCreator.commands.PlayTarget

/**
 * The state of the workspace's session process.
 */
public sealed interface SessionState {

    /**
     * No session process runs.
     */
    public data object Idle : SessionState

    /**
     * Gradle is compiling the project and starting the session process, or the game on [target].
     *
     * @param phase What the start waits for besides the build, or null while it is the build alone.
     * @param isFirstBuild Whether the project hasn't been built for [target] yet, which takes far longer.
     * @param number Which of the workspace's starts it is, the first being 1, since one replaced by another on the same target
     *   would otherwise read the same.
     * @param isWaitingForUser Whether it goes on only once the user allows what changed to run.
     * @param isReplacing Whether the game before it still plays, until it may take its place.
     */
    public data class Starting(
        public val mode: SessionMode,
        public val target: PlayTarget = PlayTarget.DESKTOP,
        public val phase: StartPhase? = null,
        public val isFirstBuild: Boolean = false,
        public val number: Int = 1,
        public val isWaitingForUser: Boolean = false,
        public val isReplacing: Boolean = false,
    ) : SessionState

    /**
     * The session process is up and connected, or the game is up on [target], which only the desktop's session reaches.
     */
    public data class Running(
        public val mode: SessionMode,
        public val target: PlayTarget = PlayTarget.DESKTOP,
    ) : SessionState
}

/**
 * Where this session's game plays, or null when none does.
 */
public val SessionState.playTarget: PlayTarget?
    get() = when (this) {
        SessionState.Idle -> null
        is SessionState.Starting -> target
        is SessionState.Running -> target
    }
