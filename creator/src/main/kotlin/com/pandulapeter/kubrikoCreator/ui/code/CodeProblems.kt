/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.code

import com.pandulapeter.kubrikoCreator.console.ConsoleEntry
import com.pandulapeter.kubrikoCreator.console.ConsoleLines
import java.io.File

/**
 * What the last build found wrong in each file of the project at [rootDirectory], by the file's path from there and the line.
 */
internal fun ConsoleLines.problemsByFile(rootDirectory: File): Map<String, Map<Int, List<ConsoleEntry.Problem>>> {
    if (firstProblem !is ConsoleEntry.Problem) return emptyMap()
    return entries.filterIsInstance<ConsoleEntry.Problem>()
        .takeLast(problemCount)
        .mapNotNull { problem -> pathInProject(problem, rootDirectory)?.let { it to problem } }
        .groupBy({ it.first }, { it.second })
        .mapValues { (_, problems) -> problems.groupBy { it.line ?: 1 } }
}

/**
 * The path of the file of [problem] from [rootDirectory], or null for one that isn't known or is outside it.
 */
internal fun pathInProject(problem: ConsoleEntry.Problem, rootDirectory: File): String? = problem.path?.let { path ->
    val root = rootDirectory.normalize()
    root.resolve(path).normalize().takeIf { it.startsWith(root) }?.toRelativeString(root)?.replace(File.separatorChar, '/')
}
