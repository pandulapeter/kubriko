/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.template

import com.pandulapeter.kubrikoCreator.actors.GeneratedCodeLocation
import com.pandulapeter.kubrikoCreator.actors.KotlinIdentifiers
import com.pandulapeter.kubrikoCreator.actors.KotlinText
import com.pandulapeter.kubrikoCreator.actors.store.BlockTypeStore
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import com.pandulapeter.kubrikoCreator.project.BuildFiles
import com.pandulapeter.kubrikoCreator.project.KotlinPackages
import com.pandulapeter.kubrikoCreator.project.KubrikoBuildFiles
import com.pandulapeter.kubrikoCreator.project.ProjectTree
import com.pandulapeter.kubrikoCreator.project.ResourceScanner
import com.pandulapeter.kubrikoCreator.project.UnreadableProjectFileException
import com.pandulapeter.kubrikoCreator.project.VersionCatalog
import com.pandulapeter.kubrikoCreator.project.withUnixLineBreaks
import java.io.File

/**
 * Lets the project in [rootDirectory], which wasn't made in Kubriko Creator, have types built from Blocks: adds its
 * `.kubriko/project.json`, what the Scene editor finds the types through, what the generated code needs of the build, and the
 * generated Managers to the Kubriko instance the types join. The libraries of Kubriko itself follow once the project is opened
 * ([KubrikoBuildFiles]). Everything here blocks.
 *
 * @param creatorVersion The version of this Kubriko Creator, which the project's settings record.
 */
public class ProjectOptIn(
    private val rootDirectory: File,
    private val creatorVersion: String,
) {
    /**
     * Whether the project has types built from Blocks already, or can have them as it is.
     */
    public val isOptedIn: Boolean get() = File(rootDirectory, BlockTypeStore.SETTINGS_FILE).exists()

    /**
     * Whether the project's settings can be read too, so that it opens with its types rather than not at all.
     */
    public val canOpenWithTypes: Boolean
        get() = try {
            BlockTypeStore.open(rootDirectory) != null
        } catch (_: UnreadableProjectFileException) {
            false
        }

    /**
     * Every place of the project's code, its tests and its build aside, that creates a Kubriko instance the types can join.
     */
    public fun findInstances(): List<KubrikoInstance> {
        val buildFiles = BuildFiles(rootDirectory)
        return ProjectTree.walk(rootDirectory).filter { it.isFile && it.extension == "kt" }.mapNotNull { file ->
            file.relativeTo(rootDirectory).invariantSeparatorsPath.takeIf { path -> sourceFolderOf(path)?.let { isMainSourceSet(sourceSetOf(it)) } == true && !buildFiles.isBuildCode(path) }?.let { it to file }
        }.flatMap { (path, file) ->
            KubrikoInstanceCall.linesIn(file.readText().withUnixLineBreaks()).map { KubrikoInstance(path, it, ResourceScanner.moduleOf(rootDirectory, path)) }
        }.sortedWith(compareBy({ it.module }, { it.path }, { it.line })).toList()
    }

    /**
     * What it takes for the types to join the game through [instance], without changing anything.
     */
    public fun changeFor(instance: KubrikoInstance): OptInChange {
        val sourceDirectory = sourceFolderOf(instance.path)
        val instanceText = read(instance.path)
        if (sourceDirectory == null || instanceText == null) return OptInChange.Refused(OptInProblem.NO_KUBRIKO_INSTANCE)
        val catalog = read(VersionCatalog.FILE)?.takeIf { VersionCatalog.kubrikoVersion(it) != null } ?: return OptInChange.Refused(OptInProblem.NO_VERSION_CATALOG)
        val buildPath = pathIn(instance.module, KubrikoBuildFiles.BUILD_FILE)
        val buildText = read(buildPath) ?: return OptInChange.Refused(OptInProblem.NO_BUILD_FILE, listOf(buildPath))
        if (explicitApi.containsMatchIn(KotlinText.codeOf(buildText))) return OptInChange.Refused(OptInProblem.EXPLICIT_API, listOf(buildPath))
        val sources = ModuleSources(rootDirectory, sourceDirectory)
        val packageName = sources.packageFor(instance.path).ifEmpty { return OptInChange.Refused(OptInProblem.CODE_WITHOUT_PACKAGE, listOf(instance.path)) }
        val pluginCode = pluginCode()
        if (packageName.split('.').any { it in KotlinIdentifiers.hardKeywords }) return OptInChange.Refused(OptInProblem.PACKAGE_NAME_KEYWORD, listOf(packageName))
        val desktopSourceSet = desktopSourceSetOf(instance.module, sourceSetOf(sourceDirectory), buildText, pluginCode)
            ?: return OptInChange.Refused(OptInProblem.NO_DESKTOP_TARGET, listOf(instance.path))
        val build = OptInBuildFiles(catalog, buildText, if (instance.module.isEmpty()) null else read(KubrikoBuildFiles.BUILD_FILE), pluginCode)
        val byHand = mutableListOf<Pair<OptInStep, String>>()
        REQUIRED_PLUGINS.forEach { plugin -> if (!build.apply(plugin.id, plugin.alias, plugin.versionedLike)) byHand += plugin.step to buildPath }
        if (!build.addResourcesLibrary(sourceSetOf(sourceDirectory))) return OptInChange.Refused(OptInProblem.NO_DEPENDENCIES, listOf(buildPath, sourceSetOf(sourceDirectory)))
        val resourcesPackage = resourcesPackage(instance.module, buildText, sources, packageName, build)
            ?: return OptInChange.Refused(OptInProblem.RESOURCES_PACKAGE_UNKNOWN, listOf(sourceDirectory))
        val location = GeneratedCodeLocation(sourceDirectory, packageName, resourcesPackage)

        val servicePath = pathIn(instance.module, "src/$desktopSourceSet/resources/$SERVICE_FILE")
        val ownServicePath = ownServicePath()
        val hasSerialization = KubrikoInstanceCall.hasSerialization(instanceText, instance.line)
        // A project that lost its settings, or whose opting in was cut short, has some of the files already.
        val hasSerializationFile = read(location.ownFile(GameSerializationFile.NAME))?.contains(GENERATED_TYPES) == true
        val hasEntryPointFile = read(location.ownFile(ENTRY_POINT_FILE))?.contains(GENERATED_MANAGERS) == true
        val created = buildList {
            if (!hasSerializationFile) add(location.ownFile(GameSerializationFile.NAME) to templateFile(GameSerializationFile.NAME, packageName))
            if (ownServicePath == null) {
                if (!hasEntryPointFile) {
                    add(location.ownFile(ENTRY_POINT_FILE) to templateFile(ENTRY_POINT_FILE, packageName).replace(TEMPLATE_SERVICE_FOLDER, servicePath.substringBeforeLast('/')))
                }
                add(servicePath to "$packageName.${ENTRY_POINT_FILE.removeSuffix(".kt")}\n")
            }
            // Last, since having it is what counts as opted in: until then, what was cut short can be done again.
            add(BlockTypeStore.SETTINGS_FILE to BlockTypeStore.settingsTextOf(location, creatorVersion))
        }
        created.firstOrNull { (path, _) -> File(rootDirectory, path).exists() }?.let { (path, _) -> return OptInChange.Refused(OptInProblem.FILE_IN_THE_WAY, listOf(path)) }
        if (ownServicePath != null && !namesEntryPointWithTypes(ownServicePath)) byHand += OptInStep.COMPLETE_ENTRY_POINT to ownServicePath
        val changedInstance = KubrikoInstanceCall.withGeneratedManagers(instanceText, instance.line, packageName, addsSerialization = !hasSerialization)
        if (changedInstance == null) byHand += OptInStep.ADD_MANAGERS to instance.path
        when {
            hasSerialization -> if (!hasSerializationFile || !KubrikoInstanceCall.hasGameSerialization(instanceText, instance.line)) byHand += OptInStep.COMPLETE_SERIALIZATION to instance.path
            KubrikoInstanceCall.hasArguments(instanceText, instance.line) && mentionsSerializationManager(location) -> byHand += OptInStep.CHECK_SERIALIZATION to instance.path
        }
        val changed = listOf(
            Triple(VersionCatalog.FILE, catalog, build.catalog),
            Triple(KubrikoBuildFiles.BUILD_FILE, read(KubrikoBuildFiles.BUILD_FILE).orEmpty(), build.rootText).takeIf { build.rootText != null },
            Triple(buildPath, buildText, build.moduleText),
            Triple(instance.path, instanceText, changedInstance ?: instanceText),
        ).filterNotNull().filter { (_, before, after) -> before != after }
        return OptInChange.Proposed(
            changes = changed.map { (path, before, after) -> ProposedFileChange(path, before, after) } + created.map { (path, text) -> ProposedFileChange(path, before = "", after = text, isNew = true) },
            byHand = byHand,
        )
    }

    /**
     * Makes exactly the changes of [confirmed], which [changeFor] returned and the user saw, if every file is still as it found
     * it, and none of them otherwise.
     *
     * @return Whether they were made.
     * @throws FileChangeException If a file couldn't be changed, with the ones changed before it put back.
     */
    @EditorMutation
    public fun apply(confirmed: OptInChange.Proposed): Boolean = applyAll(rootDirectory, confirmed.changes).also { areMade -> if (areMade) OptInSteps(rootDirectory).keep(confirmed.byHand) }

    /**
     * The package of the `Res` class of the module's resources, which [build] is told to put it into if the module says none and
     * has no resources, or null if it can't be told.
     */
    private fun resourcesPackage(module: String, buildText: String, sources: ModuleSources, packageName: String, build: OptInBuildFiles): String? {
        val code = KotlinText.withoutComments(buildText)
        resourcesPackageIn(code)?.let { return it }
        val used = if (sources.hasResources) (sources.resourcePackages() - otherResourcePackages(buildText)).filterNot { isDefaultOfAnother(it, module) } else emptyList()
        return when {
            used.size == 1 -> used.single()
            sources.hasResources || RESOURCES_PACKAGE_SETTING in code -> null
            else -> "$packageName.${GeneratedCodeLocation.RESOURCES_PACKAGE}".also(build::setResourcesPackage)
        }
    }

    /**
     * Whether Compose puts the `Res` class of another module than the one in [module] into [resourcesPackage], which it names
     * after the module unless its build file says otherwise.
     */
    private fun isDefaultOfAnother(resourcesPackage: String, module: String): Boolean {
        val name = resourcesPackage.removeSuffix(DEFAULT_RESOURCES_SUFFIX).takeIf { it != resourcesPackage }?.substringAfterLast('.') ?: return false
        fun nameOf(path: String) = path.substringAfterLast('/').lowercase().replace('-', '_')
        if (module.isNotEmpty()) return name != nameOf(module)
        return buildScripts().map { it.parentFile.relativeTo(rootDirectory).invariantSeparatorsPath }.any { it.isNotEmpty() && nameOf(it) == name }
    }

    private fun resourcesPackageIn(code: String) = resourcesPackageSetting.find(code)?.groupValues?.get(1)

    /**
     * The packages of the `Res` classes of the project's other modules, as their build files, other than [buildText], name them.
     */
    private fun otherResourcePackages(buildText: String) = buildScripts().mapNotNull { file ->
        file.readText().withUnixLineBreaks().takeIf { it != buildText }?.let { resourcesPackageIn(KotlinText.withoutComments(it)) }
    }.toSet()

    private fun buildScripts() = ProjectTree.walk(rootDirectory, skipped = setOf("src")).filter { it.isFile && it.name == KubrikoBuildFiles.BUILD_FILE }

    /**
     * The code of the project's own Gradle plugins, without its comments.
     */
    private fun pluginCode(): String {
        val buildFiles = BuildFiles(rootDirectory)
        return ProjectTree.walk(rootDirectory).filter { file ->
            file.isFile && file.name != KubrikoBuildFiles.BUILD_FILE && file.name != KubrikoBuildFiles.SETTINGS_FILE && file.name.substringAfterLast('.') in pluginCodeExtensions &&
                buildFiles.isBuildCode(file.relativeTo(rootDirectory).invariantSeparatorsPath)
        }.joinToString("\n") { KotlinText.withoutComments(it.readText()) }
    }

    /**
     * Whether the entry point the file at [servicePath] names hands Kubriko Creator the types' Managers already.
     */
    private fun namesEntryPointWithTypes(servicePath: String): Boolean {
        val name = read(servicePath).orEmpty().lines().map { it.substringBefore('#').trim() }.firstOrNull { it.isNotEmpty() }?.substringAfterLast('.') ?: return false
        return ProjectTree.walk(rootDirectory).any { it.isFile && it.name == "$name.kt" && GENERATED_MANAGERS in it.readText() }
    }

    /**
     * Whether code of the game beside what Kubriko Creator writes at [location] speaks of a SerializationManager, which may then
     * reach the Kubriko instance under another name.
     */
    private fun mentionsSerializationManager(location: GeneratedCodeLocation): Boolean {
        val own = setOf(location.ownFile(GameSerializationFile.NAME), location.ownFile(ENTRY_POINT_FILE)).map { File(rootDirectory, it) }
        val generated = File(rootDirectory, location.ownFile("generated"))
        return ProjectTree.walk(rootDirectory).any { file ->
            file.isFile && file.extension == "kt" && file !in own && !file.startsWith(generated) &&
                sourceFolderOf(file.relativeTo(rootDirectory).invariantSeparatorsPath)?.let { isMainSourceSet(sourceSetOf(it)) } == true &&
                "SerializationManager" in KotlinText.codeOf(file.readText())
        }
    }

    /**
     * The source set of [module] that only its desktop target has, or null if it seems to have none or the code of [sourceSet]
     * is for other platforms: what its build file or the
     * project's own Gradle plugins call the target, or the folder it keeps such code in. A module that is only for the JVM has
     * its own one, `main`.
     */
    private fun desktopSourceSetOf(module: String, sourceSet: String, buildText: String, pluginCode: String): String? = when {
        sourceSet == JVM_SOURCE_SET -> sourceSet.takeUnless { isAndroidModule(module, buildText) }
        sourceSet in desktopSourceSets -> sourceSet
        otherPlatformsSourceSet.matches(sourceSet) -> null
        else -> desktopTargetIn(KotlinText.withoutComments(buildText))?.let { it + SOURCE_SET_SUFFIX }
            ?: desktopSourceSets.firstOrNull { File(rootDirectory, pathIn(module, "src/$it")).isDirectory }
            ?: desktopTargetIn(pluginCode)?.let { it + SOURCE_SET_SUFFIX }
    }

    private fun isAndroidModule(module: String, buildText: String) =
        androidPlugin.containsMatchIn(KotlinText.withoutComments(buildText)) || File(rootDirectory, pathIn(module, "src/$JVM_SOURCE_SET/AndroidManifest.xml")).exists()

    private fun desktopTargetIn(code: String) = desktopTarget.find(code)?.let { it.groupValues[1].ifEmpty { "jvm" } }

    /**
     * The path of the file that names an entry point the project has already, or null if it has none.
     */
    private fun ownServicePath() = ProjectTree.walk(rootDirectory).firstOrNull { it.isFile && it.name == SERVICE_FILE.substringAfterLast('/') && it.parentFile.name == "services" }
        ?.relativeTo(rootDirectory)?.invariantSeparatorsPath

    private fun templateFile(name: String, packageName: String) = TemplateRenderer.renderContent(TemplateFiles.readResource("$TEMPLATE_CODE_FOLDER/$name${TemplateFiles.TEMPLATE_SUFFIX}"), mapOf("PACKAGE" to packageName))

    private fun GeneratedCodeLocation.ownFile(name: String) = "$packageDirectory/$name"

    private fun read(path: String) = File(rootDirectory, path).takeIf { it.isFile }?.readText()?.withUnixLineBreaks()

    private fun pathIn(module: String, path: String) = if (module.isEmpty()) path else "$module/$path"

    /**
     * A Gradle plugin the generated code needs.
     */
    private class RequiredPlugin(val id: String, val alias: String, val versionedLike: List<String>, val step: OptInStep)

    private companion object {
        val REQUIRED_PLUGINS = listOf(
            RequiredPlugin(OptInBuildFiles.COMPOSE_PLUGIN, "compose", emptyList(), OptInStep.APPLY_COMPOSE_PLUGIN),
            RequiredPlugin(OptInBuildFiles.COMPOSE_COMPILER_PLUGIN, "compose-compiler", OptInBuildFiles.KOTLIN_PLUGINS, OptInStep.APPLY_COMPOSE_COMPILER_PLUGIN),
            RequiredPlugin(OptInBuildFiles.SERIALIZATION_PLUGIN, "kotlin-serialization", OptInBuildFiles.KOTLIN_PLUGINS, OptInStep.APPLY_SERIALIZATION_PLUGIN),
        )
        const val ENTRY_POINT_FILE = "GameEntryPoint.kt"
        const val SERVICE_FILE = "META-INF/services/com.pandulapeter.kubriko.creator.CreatorEntryPoint"
        const val TEMPLATE_CODE_FOLDER = "templates/starter/src/commonMain/kotlin/__PACKAGE__"
        const val TEMPLATE_SERVICE_FOLDER = "src/desktopMain/resources/META-INF/services"
        const val SOURCE_SET_SUFFIX = "Main"
        const val JVM_SOURCE_SET = "main"
        const val RESOURCES_PACKAGE_SETTING = "packageOfResClass"
        const val DEFAULT_RESOURCES_SUFFIX = ".generated.resources"
        const val GENERATED_TYPES = "GeneratedActorTypes.metadata"
        const val GENERATED_MANAGERS = "KubrikoWiring.createManagers("
        val androidPlugin = Regex("""com\.android\.|plugins\.android\b|(?m)^\s*android\s*\{""")

        /**
         * The source sets of platforms other than the desktop, whose code the desktop's doesn't see.
         */
        val otherPlatformsSourceSet = Regex("""(?:android|apple|native|js|web|wasm(?:Js|Wasi)?|(?:ios|macos|tvos|watchos|linux|mingw|androidNative)(?:Arm\d+|X\d+|SimulatorArm\d+|DeviceArm\d+)?)Main""")
        val desktopSourceSets = listOf("desktopMain", "jvmMain")
        val pluginCodeExtensions = setOf("kt", "kts", "java", "gradle", "groovy")
        val resourcesPackageSetting = Regex("""\b$RESOURCES_PACKAGE_SETTING\s*=\s*"([\w.]+)"""")
        val desktopTarget = Regex("""\bjvm\s*(?:\(\s*(?:"(\w+)"\s*)?\)|\{)""")
        val explicitApi = Regex("""\bexplicitApi\s*\(\s*\)|\bexplicitApi\s*=""")

        /**
         * The Kotlin source folder the file at [path] is in (`game/src/commonMain/kotlin`), or null outside one.
         */
        fun sourceFolderOf(path: String) = Regex("""^((?:.*/)?src/\w+/kotlin)/""").find(path)?.groupValues?.get(1)

        fun sourceSetOf(sourceDirectory: String) = sourceDirectory.removeSuffix("/kotlin").substringAfterLast('/')

        fun isMainSourceSet(sourceSet: String) = sourceSet == JVM_SOURCE_SET || sourceSet.endsWith(SOURCE_SET_SUFFIX)
    }

    /**
     * The Kotlin files of one source folder, [sourceDirectory].
     */
    private class ModuleSources(private val rootDirectory: File, sourceDirectory: String) {
        private val sourceSets = File(rootDirectory, sourceDirectory).parentFile.parentFile
        private val packages = ProjectTree.walkWithinSources(File(rootDirectory, sourceDirectory)).filter { it.isFile && it.extension == "kt" }
            .map { file -> KotlinPackages.of(file, file.relativeTo(rootDirectory).invariantSeparatorsPath) }.filter { it.isNotEmpty() }.toSet()

        /**
         * The package every file is in or below, or the one of the file at [path] if that says too little of the game (`com`).
         */
        fun packageFor(path: String): String {
            val shared = packages.map { it.split('.') }.reduceOrNull { first, second -> first.zip(second).takeWhile { (one, other) -> one == other }.map { it.first } }.orEmpty()
            return if (shared.size > 1 || packages.size == 1) shared.joinToString(".") else KotlinPackages.of(File(rootDirectory, path), path)
        }

        /**
         * Whether the module has resources, whose `Res` class is then in a package its code is written against.
         */
        val hasResources = sourceSets.listFiles().orEmpty().any { File(it, "composeResources").isDirectory }

        /**
         * The packages the module's code uses a `Res` class from: those it imports one from, by any name, and those named as
         * Compose names them.
         */
        fun resourcePackages(): Set<String> = ProjectTree.walkWithinSources(sourceSets).filter { it.isFile && it.extension == "kt" }
            .flatMap { file ->
                val code = KotlinText.codeOf(file.readText().withUnixLineBreaks())
                (resourceImport.findAll(code) + defaultPackage.findAll(code)).map { it.groupValues[1].replace("`", "") }
            }.toSet()

        private companion object {
            val resourceImport = Regex("""(?m)^import\s+([\w.`]+)\.Res\b""")
            val defaultPackage = Regex("""([\w.`]+\.generated\.resources)\b""")
        }
    }
}
