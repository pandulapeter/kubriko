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

import com.pandulapeter.kubrikoCreator.actors.CustomBlockResult
import com.pandulapeter.kubrikoCreator.actors.GeneratedCodeLocation
import com.pandulapeter.kubrikoCreator.actors.KotlinIdentifiers
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.PropertyKind

/**
 * Custom Blocks written in Kotlin ([com.pandulapeter.kubrikoCreator.actors.EventDefinition.kotlinBody]): each is an
 * extension function of its type's generated class in a file of the project's own, which Kubriko Creator makes once and
 * keeps the signature of in step with the custom Block's name, parameters, and result. The generated class declares no
 * function of that name, so every call reaches the extension.
 */
public object KotlinBodies {

    /**
     * The package Kotlin bodies go to, beside the generated one.
     */
    public const val PACKAGE: String = "blocks"

    /**
     * What an import of a Kotlin body starts with in the code generators' import lists, which a generated file then names
     * in its project's package ([resolvedImport]), since a Block's code doesn't know the package.
     */
    private const val IMPORT_PREFIX = "kotlinBody:"

    /**
     * The import a call of the Kotlin body called [name] needs ([resolvedImport] makes it real).
     */
    internal fun importOf(name: String) = IMPORT_PREFIX + name

    /**
     * [import] as a generated file of the project's [packageName] writes it.
     */
    internal fun resolvedImport(import: String, packageName: String) =
        if (import.startsWith(IMPORT_PREFIX)) "$packageName.$PACKAGE.${import.removePrefix(IMPORT_PREFIX)}" else import

    /**
     * The path of the file the custom Block [name] of the type [typeName] is written in, relative to the project root.
     */
    public fun pathOf(location: GeneratedCodeLocation, typeName: String, name: String): String =
        "${location.directoryOf(PACKAGE)}/$typeName${name.replaceFirstChar { it.uppercaseChar() }}.kt"

    /**
     * The declaration of the custom Block [name] of [typeName] taking [parameters] and working out [result], up to its body.
     */
    public fun signatureOf(typeName: String, name: String, parameters: List<PropertyDefinition>, result: CustomBlockResult?): String =
        parameters.joinToString(prefix = "fun $typeName.$name(", postfix = ")") { "${it.name}: ${PropertyKind.of(it).kotlinType}" } +
            (result?.let { ": ${it.kind.kotlinType}" } ?: "")

    /**
     * What a new file of the custom Block [name] of [typeName] starts as: its function, doing nothing yet but working out its
     * result's default, so the game still builds.
     */
    public fun textOf(location: GeneratedCodeLocation, typeName: String, name: String, parameters: List<PropertyDefinition>, result: CustomBlockResult?, description: String?): String {
        val imports = listOfNotNull(
            ColorValueCode.IMPORT.takeIf { parameters.any { it is PropertyDefinition.Color } },
            BlockCodeGenerator.KEY_IMPORT.takeIf { parameters.any { it is PropertyDefinition.Key } },
            "${location.packageName}.${ActorTypeCodeGenerator.GENERATED_PACKAGE}.$typeName",
        ).sorted()
        return buildString {
            appendLine("package ${location.packageName}.$PACKAGE")
            appendLine()
            imports.forEach { appendLine("import $it") }
            appendLine()
            appendLine("/**")
            appendLine(" * ${description ?: "The custom Block $name of $typeName, written in Kotlin."}")
            appendLine(" */")
            appendLine("${signatureOf(typeName, name, parameters, result)} {")
            result?.let { appendLine("    return ${CustomBlockCallCode.defaultOf(it)}") }
            appendLine("}")
        }
    }

    /**
     * [text] with the declaration of the custom Block [oldName] of [typeName] made [signature]: its name, parameters, and
     * result, keeping its body, in which each parameter of [renamedParameters] (old names to new ones) is renamed too; or
     * null when the file no longer declares it so. Comments and strings are never taken for code.
     */
    public fun withSignature(text: String, typeName: String, oldName: String, signature: String, renamedParameters: Map<String, String> = emptyMap()): String? {
        val code = codeOf(text)
        val start = Regex("fun\\s+" + Regex.escape(typeName) + "\\s*\\.\\s*" + Regex.escape(oldName) + "\\s*\\(").find(code) ?: return null
        var depth = 0
        var index = start.range.last
        while (index < code.length) {
            when (code[index]) {
                '(' -> depth++
                ')' -> if (--depth == 0) break
            }
            index++
        }
        if (index >= code.length) return null
        val bodyStart = (index + 1 until code.length).firstOrNull { code[it] == '{' || code[it] == '=' } ?: return null
        val body = renamedParameters.entries.fold(text.substring(bodyStart)) { renamed, (old, new) -> KotlinIdentifiers.withRenamed(renamed, old, new) }
        return text.substring(0, start.range.first) + signature + " " + body
    }

    /**
     * [text] with its comments and strings blanked out, so that what is found in it is code, at the same place.
     */
    internal fun codeOf(text: String): String = text.replace(commentOrString) { match -> match.value.replace(Regex("[^\\n]"), " ") }

    /**
     * [text] with only its comments blanked out, at the same place as [codeOf] has the code.
     */
    internal fun withoutComments(text: String): String = text.replace(commentOrString) { match -> if (match.value.startsWith('/')) match.value.replace(Regex("[^\\n]"), " ") else match.value }

    // Possessive, since a group repeated otherwise takes a stack frame for each character of a long string.
    private val commentOrString = Regex("//[^\\n]*|/\\*[\\s\\S]*?\\*/|\"\"\"[\\s\\S]*?\"\"\"|\"(?:\\\\.|[^\"\\\\\\n])*+\"|'(?:\\\\.[^'\\n]*|[^'\\\\\\n])'")
}
