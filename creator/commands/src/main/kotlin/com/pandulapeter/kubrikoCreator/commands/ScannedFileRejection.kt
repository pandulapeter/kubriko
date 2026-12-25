/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands

import com.pandulapeter.kubrikoCreator.actors.ResourceKind

/**
 * Whether it may only be true as of the last resource scan: it says that a file or folder isn't there, or still is, which
 * may have been made or deleted since. One no file could be at stays missing whatever a scan finds.
 */
internal val Rejection.mayBeOutdated: Boolean
    get() = when (reason) {
        CommandProblem.RESOURCE_TAKEN, CommandProblem.FILE_TAKEN, CommandProblem.FILE_MISSING,
        LookupProblem.DOCUMENT_MISSING, LookupProblem.DOCUMENT_MISSING_SIMILAR,
        LookupProblem.FOLDER_MISSING, LookupProblem.FOLDER_MISSING_SIMILAR,
        -> true
        LookupProblem.RESOURCE_MISSING, LookupProblem.RESOURCE_MISSING_SIMILAR,
        LookupProblem.SPRITE_MISSING, LookupProblem.SPRITE_MISSING_SIMILAR,
        LookupProblem.FONT_MISSING, LookupProblem.FONT_MISSING_SIMILAR,
        LookupProblem.SOUND_MISSING, LookupProblem.SOUND_MISSING_SIMILAR,
        LookupProblem.MUSIC_MISSING, LookupProblem.MUSIC_MISSING_SIMILAR,
        -> ResourceKind.of(arguments.first()) != null
        else -> false
    }
