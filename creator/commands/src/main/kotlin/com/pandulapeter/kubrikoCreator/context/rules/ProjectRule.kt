/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.context.rules

/**
 * The rules about one subject of a project's content, which hold of what the commands write and of what the files say.
 */
internal fun interface ProjectRule {

    /**
     * What [project] breaks, worked out as it is asked for: the first is what a command says.
     */
    fun brokenIn(project: RuleProject): Sequence<Broken>
}
