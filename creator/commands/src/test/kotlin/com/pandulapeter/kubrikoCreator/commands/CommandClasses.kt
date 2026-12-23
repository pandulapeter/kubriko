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

import java.io.File
import java.lang.reflect.Modifier
import java.util.jar.JarFile

/**
 * The class of every command there is, Kubriko Creator's own building blocks too, so that a test hears of a new one.
 */
internal fun commandClasses(): List<Class<*>> = classFilePaths(File(EditorCommand::class.java.protectionDomain.codeSource.location.toURI()))
    .map { it.removeSuffix(".class").replace('/', '.') }
    .filter { it.startsWith("com.pandulapeter.kubrikoCreator.") }
    .map { Class.forName(it, false, EditorCommand::class.java.classLoader) }
    .filter { EditorCommand::class.java.isAssignableFrom(it) && !it.isInterface && !Modifier.isAbstract(it.modifiers) }

/**
 * The class files of [location], a classes folder or, on this module's test classpath (where the test fixtures put
 * it first), the module's jar.
 */
private fun classFilePaths(location: File): List<String> = if (location.isDirectory) {
    location.walkTopDown().filter { it.extension == "class" }.map { it.relativeTo(location).invariantSeparatorsPath }.toList()
} else {
    JarFile(location).use { jar -> jar.entries().asSequence().map { it.name }.filter { it.endsWith(".class") }.toList() }
}
