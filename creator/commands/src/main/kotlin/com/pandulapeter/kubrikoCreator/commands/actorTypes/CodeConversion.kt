/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands.actorTypes

import com.pandulapeter.kubrikoCreator.actors.ActorTypeFamily
import com.pandulapeter.kubrikoCreator.actors.DefinitionPaths
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.codegen.ActorTypeCodeGenerator
import com.pandulapeter.kubrikoCreator.actors.customBlocks
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.context.RelationKind
import com.pandulapeter.kubrikoCreator.context.RelationPlace
import com.pandulapeter.kubrikoCreator.context.RelationSubject
import com.pandulapeter.kubrikoCreator.context.UsagePlace
import com.pandulapeter.kubrikoCreator.context.handWrittenKotlin
import com.pandulapeter.kubrikoCreator.context.projectReferences
import com.pandulapeter.kubrikoCreator.template.GameSerializationFile
import com.pandulapeter.kubrikoCreator.template.ProposedFileChange
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.security.MessageDigest

/**
 * What converting an Actor type to code changes, shown before it is made: refused when its class couldn't keep
 * working as the user's own, otherwise the files it creates, changes, and deletes.
 */
public sealed interface CodeConversion {

    /**
     * It can't be converted, for [rejection]'s reason.
     */
    public data class Refused(val rejection: Rejection) : CodeConversion

    /**
     * @param changes The class created in the game's package, `GameSerialization.kt` registering it (unless it has to
     *   be done by hand), and the definition and generated class deleted.
     * @param byHand What the user has to change by hand, the files Kubriko Creator can't change for them.
     * @param importsToChange The hand-written Kotlin files that import the class from the generated package, which the
     *   user changes to import it from the game's package, since Kubriko Creator never rewrites code it didn't generate.
     */
    public data class Proposed(
        val actorType: String,
        val changes: List<ProposedFileChange>,
        val byHand: List<String>,
        val importsToChange: List<String> = emptyList(),
    ) : CodeConversion {
        /**
         * Names exactly these changes, so that the user confirming them can be told from the files having changed since.
         */
        public val id: String by lazy {
            val digest = MessageDigest.getInstance("SHA-256")
            changes.forEach { change -> listOf(change.path, change.before, change.after.orEmpty()).forEach { digest.update((it + "\u0000").toByteArray()) } }
            (byHand + importsToChange).forEach { digest.update((it + "\u0000").toByteArray()) }
            digest.digest().joinToString("") { "%02x".format(it) }.take(16)
        }

        /**
         * The change to `GameSerialization.kt`, if Kubriko Creator makes it.
         */
        public val serializationChange: ProposedFileChange? get() = changes.firstOrNull { it.path.endsWith("/${GameSerializationFile.NAME}") }
    }
}

/**
 * What converting the Actor type [name] to code would change, read from the files once every change made so far is
 * written, so the class shown is the one the conversion writes.
 */
internal suspend fun CommandContext.codeConversionOf(name: String): CodeConversion {
    validateType(name)?.let { return CodeConversion.Refused(it) }
    val blockTypes = requireBlockTypes
    if (!blockTypes.awaitWrites()) return CodeConversion.Refused(Rejection(CommandProblem.CONVERT_NOT_GENERATED, name))
    val definition = blockTypes.actorType(name)
    if (definition == null || blockTypes[name] is ManagerTypeDefinition) return CodeConversion.Refused(Rejection(CommandProblem.CONVERT_MANAGER_TYPE, name))
    val family = ActorTypeFamily(blockTypes.actorTypes.value)
    if (family.parentOf(name) != null || family.hasChildren(name)) return CodeConversion.Refused(Rejection(CommandProblem.CONVERT_IN_A_FAMILY, name))
    if (definition.customBlocks.any { it.kotlinBody }) return CodeConversion.Refused(Rejection(CommandProblem.CONVERT_KOTLIN_BODY, name))
    val namedIn = projectReferences(RelationSubject.Type(name)).usagesOf(RelationSubject.Type(name)).mapNotNull { usage ->
        val place = (usage.place as? UsagePlace.InModel)?.place ?: return@mapNotNull null
        place.takeIf { it !is RelationPlace.Scene || usage.kind == RelationKind.SAVES_REFERENCE_TO }?.toString()
    }.distinct()
    if (namedIn.isNotEmpty()) return CodeConversion.Refused(Rejection(CommandProblem.CONVERT_NAMED_ELSEWHERE, name, namedIn.joinToString()))
    val location = checkNotNull(blockTypes.codeLocation)
    val root = project.rootDirectory
    return withContext(ioDispatcher) {
        val classPath = blockTypes.convertedClassPath(name)
        if (File(root, classPath).exists()) return@withContext CodeConversion.Refused(Rejection(CommandProblem.CONVERT_CLASS_EXISTS, classPath, name))
        val classText = try {
            blockTypes.convertedClass(name)
        } catch (_: IOException) {
            return@withContext CodeConversion.Refused(Rejection(CommandProblem.CONVERT_NOT_GENERATED, name))
        }
        val serializationPath = "${location.packageDirectory}/${GameSerializationFile.NAME}"
        val serialization = File(root, serializationPath).takeIf { it.isFile }?.readText()
        val registered = serialization?.let { GameSerializationFile.withMetadataOf(it, name) }
        val definitionPath = DefinitionPaths.definitionPath(definition)
        val generatedPath = "${location.directoryOf(ActorTypeCodeGenerator.GENERATED_PACKAGE)}/$name.kt"
        CodeConversion.Proposed(
            actorType = name,
            changes = listOfNotNull(
                ProposedFileChange(classPath, before = "", after = classText.replace("\r\n", "\n"), isNew = true),
                registered?.takeIf { it != serialization }?.let { ProposedFileChange(serializationPath, before = serialization.replace("\r\n", "\n"), after = it.replace("\r\n", "\n")) },
                ProposedFileChange(definitionPath, before = File(root, definitionPath).readTextOrEmpty(), after = null),
                ProposedFileChange(generatedPath, before = File(root, generatedPath).readTextOrEmpty(), after = null),
            ),
            byHand = if (registered == null) listOf(serializationPath) else emptyList(),
            importsToChange = importersOf(name, location.packageName),
        )
    }
}

/**
 * The hand-written Kotlin files that reach the generated class [name]: importing it (under its name or another), naming
 * it after a wildcard import of the generated package, or naming it with its package, by their paths from the project's
 * root.
 */
private fun CommandContext.importersOf(name: String, packageName: String): List<String> {
    val generatedPackage = Regex.escape("$packageName.${ActorTypeCodeGenerator.GENERATED_PACKAGE}")
    val type = Regex.escape(name)
    val importsIt = Regex("^import\\s+$generatedPackage\\.$type(\\s+as\\s+\\w+)?\\s*$", RegexOption.MULTILINE)
    val importsAll = Regex("^import\\s+$generatedPackage\\.\\*\\s*$", RegexOption.MULTILINE)
    val namesIt = Regex("\\b$type\\b")
    val qualifiesIt = Regex("\\b$generatedPackage\\.$type\\b")
    return handWrittenKotlin().filter { (_, text) ->
        importsIt.containsMatchIn(text) || qualifiesIt.containsMatchIn(text) || (importsAll.containsMatchIn(text) && namesIt.containsMatchIn(text))
    }.keys.sorted()
}

private fun File.readTextOrEmpty() = if (isFile) readText().replace("\r\n", "\n") else ""
