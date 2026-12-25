/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands.myBlocks

import com.pandulapeter.kubrikoCreator.foundation.DomainText

/**
 * Why one of the user's own Blocks can't be added, used, updated, or removed as asked.
 */
public enum class MyBlockProblem(override val english: String) : DomainText {
    NAMES_PROJECT("%1\$s uses %2\$s, which only this project has. Take it as a parameter of the Block instead, and then add it to My Blocks."),
    NOT_SHARED("%1\$s isn't one of this project's shared Blocks, and only those can be added to My Blocks."),
    DIFFERS("My Blocks already has another %1\$s. Look at what is different before replacing it, or give this one another name."),
    NAME_DIFFERS_ONLY_IN_CASE("My Blocks has %2\$s, which %1\$s is called too but for capital letters. Give this one another name."),
    CALLED_DIFFERENTLY("%2\$s in My Blocks calls %1\$s the way it is there now, so this one can't take its place. Give this one another name, and add it as a new Block."),
    TAKES_TIME_NOW("%1\$s takes time now, and another Block in My Blocks calls it where nothing can wait for it. Add this one as a new Block instead."),
    CALLED_IS_OLDER("My Blocks has a newer %1\$s, which is called another way. Update this project's %1\$s first."),
    OLDER_HERE("My Blocks already has a newer %1\$s. Update this project's from it instead."),
    UNREADABLE("Kubriko Creator can't read the %1\$s in My Blocks, so it leaves its file as it is: %2\$s."),
    NEWER("A newer Kubriko Creator saved the %1\$s in My Blocks. Update Kubriko Creator to use it."),
    UNKNOWN("My Blocks has no %1\$s."),
    UNKNOWN_SIMILAR("My Blocks has no %1\$s. Close matches: %2\$s."),
    CALLED_MISSING("%1\$s calls another Block that My Blocks no longer has, so it can't be used. Add it again from a project that has both."),
    CALLED("%2\$s in My Blocks calls %1\$s. Remove that one first."),
    ALREADY_HERE("This project already has it, as %1\$s."),
    NOT_A_COPY("%1\$s isn't a copy of a Block in My Blocks."),
    CHANGED_MEANWHILE("Nothing was done, since %1\$s in My Blocks was changed meanwhile, maybe by another Kubriko Creator."),
    CHANGED_HERE("Nothing was done, since this project's %1\$s was changed meanwhile. Look at what is different again."),
    CALLED_IN_KOTLIN("Kotlin in %1\$s calls %2\$s as it is now, and the one in My Blocks takes or gives something else. Take that call out first."),
    BUSY("Another Kubriko Creator is saving My Blocks. Try again in a moment."),
    NOT_WRITTEN("Kubriko Creator couldn't save %1\$s, so My Blocks stays as it was: %2\$s"),
}
