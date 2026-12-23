/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.sceneRuntime

import com.pandulapeter.kubrikoCreator.foundation.DomainText

/**
 * Why a Scene can't be drawn.
 */
public enum class SceneProblem(override val english: String) : DomainText {
    ENTRY_POINT_MISSING("This game isn't set up for Kubriko Creator's Scene editor yet: it has no CreatorEntryPoint, which hands Kubriko Creator the game's Actors."),
    ENTRY_POINT_MULTIPLE("The game registers more than one CreatorEntryPoint (%1\$s). Keep one."),
    ENTRY_POINT_NOT_LOADED("The project's CreatorEntryPoint couldn't be loaded: %1\$s"),
    ENTRY_POINT_NOT_LOADED_NEWER_LIBRARY("The project's CreatorEntryPoint couldn't be loaded: %1\$s. It may use something from these libraries that Kubriko Creator's own older versions don't have: %2\$s. Or its classes may be out of date, which reloading the Scene fixes."),
    VIEW_FAILED("The project's code failed while the Scene was being shown: %1\$s"),
    VIEW_FAILED_NEWER_LIBRARY("The project's code failed while the Scene was being shown: %1\$s. It may use something from these libraries that Kubriko Creator's own older versions don't have: %2\$s. Or its classes may be out of date, which reloading the Scene fixes."),
    BUILD_FAILED("The project didn't build, so this Scene can't be shown. The console says what went wrong."),
    CLASSPATH_MISSING("The project built, but the build didn't say which classes it built: %1\$s is missing, so this Scene can't be shown. Try again builds it once more."),
    CLASSPATH_INVALID("The project built, but %1\$s doesn't list the classes it built, so this Scene can't be shown. Try again builds it once more."),
    CLASSPATH_NOT_READ("The project built, but Kubriko Creator couldn't read which classes it built, so this Scene can't be shown. Try again builds it once more. (%1\$s: %2\$s)"),
    NOT_PREPARED("Something unexpected went wrong while the project's classes were built for this Scene: %1\$s. Try again builds them once more."),
    UNSUPPORTED("Kubriko Creator can only edit the Scenes of projects on its own Kubriko version, %1\$s. This project uses %2\$s."),
    WAITING_FOR_APPROVAL("The project's code changed since you last ran the game, so this Scene is shown once you reload it."),
    UNSUPPORTED_LIBRARY("Kubriko Creator can't draw this project's Scenes: it uses %1\$s %2\$s, newer than the %3\$s Kubriko Creator runs with. Playing the game still works."),
}
