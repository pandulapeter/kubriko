/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.actors.codegen

import com.pandulapeter.kubrikoCreator.actors.KotlinIdentifiers

/**
 * The generated class of an Actor type turned into the user's own code: out of the `generated` package, without the
 * header that marks it as Kubriko Creator's, and importing the generated classes it reached from inside their package.
 */
internal object ConvertedCode {

    /**
     * [generatedText], the generated class of the Actor type [name], as a file of [packageName]: every generated class
     * of [generatedNames] its code names is imported by name rather than by a wildcard, so a class of the user's package
     * with the same name can't take its place, unless it imports another class of that name already. Comments and
     * strings don't count as naming one, except for their templates. Its line breaks are kept.
     *
     * @throws IllegalArgumentException If [generatedText] isn't in the `generated` package of [packageName].
     */
    fun of(generatedText: String, name: String, packageName: String, generatedNames: Set<String>): String {
        val lineBreak = if ("\r\n" in generatedText) "\r\n" else "\n"
        val lines = GeneratedFile.withoutHeader(generatedText).replace("\r\n", "\n").split('\n')
        val generatedPackage = "$packageName.${ActorTypeCodeGenerator.GENERATED_PACKAGE}"
        val packageIndex = lines.indexOfFirst { it.startsWith("package ") }
        require(packageIndex >= 0 && lines[packageIndex].removePrefix("package ").trim() == generatedPackage) { "$name isn't in $generatedPackage." }
        val importIndices = lines.indices.filter { it > packageIndex && lines[it].startsWith("import ") }
        val bodyStart = ((importIndices.lastOrNull() ?: packageIndex) + 1 until lines.size).firstOrNull { lines[it].isNotBlank() } ?: lines.size
        val body = lines.subList(bodyStart, lines.size)
        val namesInCode = KotlinIdentifiers.find(body.joinToString("\n")).mapTo(HashSet()) { it.name }
        val importedNames = importIndices.map { lines[it].trim().substringAfterLast(' ').substringAfterLast('.') }.toSet()
        val generatedImports = (generatedNames - name - importedNames)
            .filter { it in namesInCode }
            .map { "import $generatedPackage.$it" }
        val imports = (importIndices.map { lines[it] } + generatedImports).distinct().sorted()
        return buildList {
            addAll(lines.subList(0, packageIndex))
            add("package $packageName")
            add("")
            if (imports.isNotEmpty()) {
                addAll(imports)
                add("")
            }
            addAll(body)
        }.joinToString(lineBreak)
    }
}
