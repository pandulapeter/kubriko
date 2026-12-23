/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.actors.store

import com.pandulapeter.kubrikoCreator.actors.codegen.KotlinBodies
import com.pandulapeter.kubrikoCreator.actors.codegen.ManagerTypeCodeGenerator.WIRING_NAME
import com.pandulapeter.kubrikoCreator.project.KotlinPackages

/**
 * The classes a hand-written Kotlin file creates instances of, as its source text says. Where that isn't certain it creates none,
 * since a Manager created twice is only replaced by the later one, and one never created stops the game.
 */
internal class KotlinCreations(text: String, enums: List<KotlinEnum>) {
    private val code = KotlinBodies.codeOf(text)
    private val imports = importLine.findAll(code).mapTo(HashSet()) { it.groupValues[1].replace("`", "") }
    private val functions = function.findAll(code).mapTo(HashSet()) { it.groupValues[1] }
    private val names = creation.findAll(code).mapTo(HashSet()) { it.groupValues[1] + it.groupValues[2] } - enums.flatMapTo(HashSet()) { it.entries }
    private val factories = factory.findAll(code).map { it.groupValues[1] }.toList()

    /**
     * The names of the plugins' Managers it gives the Kubriko instance the generated wiring's are given to, which is only certain
     * of the file's only one.
     */
    val pluginManagers: Set<String> = if ("$WIRING_NAME.createManagers" !in code || factories.count { it.substringAfterLast('.') == "Kubriko" } != 1) {
        emptySet()
    } else {
        factories.filter { it.endsWith("Manager") && isFromKubriko(it) }.mapTo(HashSet()) { it.substringAfterLast('.') }
    }
    val packageName = KotlinPackages.declaredPackage(text.lineSequence())

    /**
     * Whether it creates the class called [qualifiedName], by its full name or one its package or imports give it.
     */
    fun creates(qualifiedName: String): Boolean {
        val name = qualifiedName.substringAfterLast('.')
        if (qualifiedName in names) return true
        if (name !in names) return false
        val ownPackage = qualifiedName.substringBeforeLast('.')
        return imports.firstOrNull { it.endsWith(".$name") }?.let { it == qualifiedName } ?: (packageName == ownPackage || "$ownPackage.*" in imports)
    }

    /**
     * Whether it declares a function called as the class [qualifiedName] is, which a call may mean instead.
     */
    fun hidesCreationOf(qualifiedName: String) = packageName == qualifiedName.substringBeforeLast('.') && qualifiedName.substringAfterLast('.') in functions

    private fun isFromKubriko(name: String) = name.startsWith(KUBRIKO_PACKAGE) ||
        (imports.firstOrNull { it.endsWith(".$name") }?.startsWith(KUBRIKO_PACKAGE) ?: imports.any { it.startsWith(KUBRIKO_PACKAGE) && it.endsWith(".*") })

    private companion object {
        const val KUBRIKO_PACKAGE = "com.pandulapeter.kubriko."
        val factory = Regex("(?U)(?<![\\w.])((?:\\w+\\.)*\\p{Lu}\\w*)\\.newInstance\\s*\\(")
        val importLine = Regex("(?mU)^import\\s+([\\w.`]+(?:\\.\\*)?)\\s*;?\\s*$")
        val function = Regex("(?mU)^(?:[\\w@]+\\s+)*fun\\s+(\\w+)\\s*\\(")

        /**
         * A constructor's call or reference, neither a declaration nor the class another one extends.
         */
        val creation = Regex("(?U)(?<![\\w.])(?<!\\b(?:fun|class)\\s)(?<!:\\s)((?:\\w+\\.)*\\p{Lu}\\w*)\\s*\\(|::(\\p{Lu}\\w*)")
    }
}
