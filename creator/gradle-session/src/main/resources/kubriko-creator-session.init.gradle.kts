/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
// Kubriko Creator passes this script to the project's build, without touching the project's files. It adds two tasks to every Compose
// desktop application module: kubrikoCreatorClasspath compiles the module and writes its Kubriko version and runtime classpath (with the
// module's own output folders in place of its jar) to a file, for Kubriko Creator to load the project's classes itself, followed by what
// it takes to launch the game from them with tool-creator-session at the module's Kubriko version (the "launch." lines), for Kubriko
// Creator to play the game without Gradle, and the versions its runtime classpath resolved (the "library." lines), for Kubriko Creator to
// check against its own; with kubrikoCreatorHotReload, also how Compose Hot Reload would run it ("launch.hot" lines), so that changes
// reach the running game through its reload task, for which such a build makes everything too, since a build of the "reload" mode runs
// none of the project's tasks but Hot Reload's own: it loads what the build before it made, never code changed since, though the build
// scripts, buildSrc, and included builds run as they are by then. kubrikoCreatorWarmUp compiles
// one generated file next to the module's code, so that Kotlin's compile daemon is running and warm before the first change, even when
// the classpath build at opening found everything up to date. Nothing here keeps the configuration cache from being used.
if (gradle.startParameter.projectProperties["kubrikoCreatorMode"] != null) {
    gradle.allprojects {
        pluginManager.withPlugin("org.jetbrains.kotlin.multiplatform") {
            try {
                addWarmUpCompilations()
            } catch (exception: Exception) {
                logger.info("Kubriko Creator can't warm up Kotlin's compile daemon in $path.", exception)
            }
        }
    }
}

gradle.projectsEvaluated {
    val properties = gradle.startParameter.projectProperties
    // Included builds (such as build-logic) run this script too, without Kubriko Creator's properties.
    if (properties["kubrikoCreatorMode"] == null) return@projectsEvaluated
    if (properties["kubrikoCreatorMode"] == "reload") {
        allprojects { tasks.configureEach { enabled = name.startsWith("hotReload") || name.startsWith("hotSnapshot") } }
        return@projectsEvaluated
    }
    val classpathFile = properties["kubrikoCreatorClasspathFile"]
    allprojects {
        val run = tasks.findByName("run") as? JavaExec ?: return@allprojects
        val runtime = listOf("runtimeClasspath", "desktopRuntimeClasspath", "jvmRuntimeClasspath")
            .firstNotNullOfOrNull { configurations.findByName(it) } ?: return@allprojects
        val session = configurations.create("kubrikoCreatorSession") {
            isCanBeConsumed = false
            extendsFrom(runtime)
            @Suppress("UNCHECKED_CAST")
            runtime.attributes.keySet().forEach { key ->
                attributes.attribute(key as Attribute<Any>, runtime.attributes.getAttribute(key)!!)
            }
            withDependencies {
                add(project.dependencies.create("io.github.pandulapeter.kubriko:tool-creator-session:${kubrikoVersion(runtime)}"))
            }
        }
        // The classpath task hands Kubriko Creator the folders the module's jar is packed from, so that it isn't packed on every build.
        val target = runtime.name.removeSuffix("RuntimeClasspath")
        val jar = tasks.findByName(if (target.isEmpty()) "jar" else "${target}Jar") as? Jar
        // Compose Hot Reload's run task, for a play session that applies changes to the running game.
        val hotRun = if (properties["kubrikoCreatorHotReload"] == "true" && target.isNotEmpty()) {
            tasks.findByName("hotRun${target.replaceFirstChar { it.uppercase() }}") as? JavaExec
        } else {
            null
        }
        val hotArgumentFileTask = hotRun?.let { tasks.findByName("${it.name}Argfile") }
        val hotReloadTask = tasks.findByName("hotReload${target.replaceFirstChar { it.uppercase() }}Main")?.takeIf { hotArgumentFileTask != null }
        val hotSnapshotTask = tasks.findByName("hotSnapshot${target.replaceFirstChar { it.uppercase() }}Main")?.takeIf { properties["kubrikoCreatorHotReload"] != null }
        tasks.register("kubrikoCreatorClasspath") {
            group = "kubriko creator"
            // One of the project's tools runs on its own, and may not use Kubriko at all.
            val isTool = properties["kubrikoCreatorMode"] == "tool"
            val version = if (isTool) "" else kubrikoVersion(runtime)
            val resolvedArtifacts = runtime.incoming.artifacts.resolvedArtifacts
            val isPackedJarOnly = jar != null && run.classpath.minus(runtime).files == setOf(jar.archiveFile.get().asFile)
            val classpath = if (isPackedJarOnly) runtime else run.classpath
            val packedFiles = if (isPackedJarOnly) jar.source else files()
            val movedFiles = layout.buildDirectory.dir("kubrikoCreator/moved").get().asFile
            val java = run.javaLauncher.map { it.executablePath.asFile.absolutePath }.orElse("")
            val mainClass = run.mainClass.orElse("")
            val jvmArgs = run.jvmArgs.orEmpty()
            val workingDirectory = run.workingDir
            // Lenient, so that a project whose Kubriko version has no session library still gets its classpath.
            val sessionFiles = if (isTool) runtime.incoming.files else session.incoming.artifactView { lenient(true) }.files
            val ownFiles = run.classpath.minus(runtime)
            val hotJava = hotRun?.javaLauncher?.map { it.executablePath.asFile.absolutePath }
            val hotArgumentFiles = hotArgumentFileTask?.outputs?.files
            val hotReloadTaskName = hotReloadTask?.name
            if (hotReloadTask != null && hotArgumentFileTask != null) dependsOn(hotArgumentFileTask)
            if (hotSnapshotTask != null) dependsOn(hotSnapshotTask.inputs.files)
            inputs.files(classpath, packedFiles)
            doLast {
                val folders = linkedSetOf<File>()
                movedFiles.deleteRecursively()
                packedFiles.asFileTree.visit(Action<FileVisitDetails> {
                    if (!isDirectory) {
                        val path = relativePath.pathString
                        if (file.invariantSeparatorsPath.endsWith("/$path")) {
                            folders += File(file.invariantSeparatorsPath.removeSuffix("/$path"))
                        } else {
                            file.copyTo(File(movedFiles, path), overwrite = true)
                            folders += movedFiles
                        }
                    }
                })
                val file = File(classpathFile ?: throw GradleException("kubrikoCreatorClasspath needs kubrikoCreatorClasspathFile."))
                // The session's classpath is resolved on its own (its libraries may raise versions), so the game runs with the module's own
                // files and that.
                val launch = if (java.get().isEmpty() || mainClass.get().isEmpty()) {
                    emptyList()
                } else {
                    listOf("launch.java=${java.get()}", "launch.mainClass=${mainClass.get()}", "launch.workingDir=${workingDirectory.absolutePath}") +
                        jvmArgs.map { "launch.jvmArg=$it" } +
                        ((if (isPackedJarOnly) folders else ownFiles.files) + sessionFiles.files).map { "launch.classpath=${it.absolutePath}" }
                }
                // Without a JetBrains Runtime (which Gradle provisions for Hot Reload), the game is played without it.
                val hotJavaPath = try {
                    hotJava?.orNull
                } catch (exception: Exception) {
                    logger.warn("Kubriko Creator plays the game without Compose Hot Reload, which has no Java runtime here.", exception)
                    null
                }
                val hotArgumentFile = hotArgumentFiles?.files?.singleOrNull()
                val hotLaunch = if (launch.isEmpty() || hotJavaPath == null || hotArgumentFile == null || hotReloadTaskName == null) {
                    emptyList()
                } else {
                    listOf("launch.hotJava=$hotJavaPath", "launch.hotArgumentFile=${hotArgumentFile.absolutePath}", "launch.hotReloadTask=$hotReloadTaskName") +
                        sessionFiles.files.map { "launch.hotLibrary=${it.absolutePath}" }
                }
                val libraries = resolvedArtifacts.get()
                    .mapNotNull { it.id.componentIdentifier as? org.gradle.api.artifacts.component.ModuleComponentIdentifier }
                    .map { "library.${it.group}:${it.module}=${it.version}" }
                    .distinct()
                file.writeText((listOf("kubrikoVersion=$version") + (folders + classpath.files).map { it.absolutePath } + launch + hotLaunch + libraries).joinToString("\n"))
            }
        }
        val warmUpCompile = extra.properties[warmUpTaskProperty(runtime.name.removeSuffix("RuntimeClasspath"))]
        tasks.register("kubrikoCreatorWarmUp") {
            group = "kubriko creator"
            if (warmUpCompile != null) dependsOn(warmUpCompile)
        }
    }
}

// The requested version rather than the resolved one, so that a version that can't be found is reported as such.
fun Project.kubrikoVersion(runtime: Configuration) = runtime.incoming.resolutionResult.allDependencies
    .mapNotNull { it.requested as? org.gradle.api.artifacts.component.ModuleComponentSelector }
    .firstOrNull { it.group == "io.github.pandulapeter.kubriko" && it.module == "engine" }
    ?.version ?: throw GradleException("$path does not depend on the Kubriko engine.")

// The Kotlin Gradle plugin isn't on an init script's classpath, so its model is reached through Groovy's dynamic calls. The warm-up
// compilation sees the main one's code and classpath, and its file changes on every build, so that it always compiles.
fun Project.addWarmUpCompilations() {
    @Suppress("UNCHECKED_CAST")
    val targets = extensions.getByName("kotlin").withGroovyBuilder { getProperty("targets") } as NamedDomainObjectCollection<Any>
    targets.matching { it.withGroovyBuilder { getProperty("platformType") }.toString() == "jvm" }.all {
        val target = withGroovyBuilder { getProperty("name") } as String
        @Suppress("UNCHECKED_CAST")
        val compilations = withGroovyBuilder { getProperty("compilations") } as NamedDomainObjectContainer<Any>
        val warmUp = compilations.create("kubrikoCreatorWarmUp")
        warmUp.withGroovyBuilder { "associateWith"(compilations.getByName("main")) }
        val directory = layout.buildDirectory.dir("kubrikoCreator/warmUp/$target")
        val source = tasks.register("kubrikoCreatorWarmUpSource${target.replaceFirstChar { it.uppercase() }}") {
            outputs.dir(directory)
            outputs.upToDateWhen { false }
            doLast {
                directory.get().file("KubrikoCreatorWarmUp.kt").asFile.writeText("internal object KubrikoCreatorWarmUp { const val TIME = ${System.nanoTime()}L }\n")
            }
        }
        (warmUp.withGroovyBuilder { getProperty("defaultSourceSet") }.withGroovyBuilder { getProperty("kotlin") } as SourceDirectorySet).srcDir(source)
        val compileTaskName = warmUp.withGroovyBuilder { getProperty("compileKotlinTaskName") } as String
        tasks.named(compileTaskName) { outputs.cacheIf { false } }
        extra[warmUpTaskProperty(target)] = compileTaskName
    }
}

fun warmUpTaskProperty(target: String) = "kubrikoCreatorWarmUpTask.$target"
