/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.sceneRuntime
import com.pandulapeter.kubrikoCreator.session.ProjectClasspath
import org.junit.Assume.assumeFalse
import java.io.File
import java.util.jar.JarEntry
import java.util.jar.JarOutputStream
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertSame
import kotlin.test.assertTrue

class ClassLoaderEntryPointLoaderTest {
    private val root = createTempDirectory().toFile()

    @AfterTest
    fun tearDown() {
        root.deleteRecursively()
    }

    private fun classesRegistering(vararg classNames: String) = File(root, "classes${root.list().orEmpty().size}").apply {
        File(this, "META-INF/services/com.pandulapeter.kubriko.creator.CreatorEntryPoint").apply { parentFile.mkdirs() }
            .writeText(classNames.joinToString("\n"))
    }

    private val copiesDirectory = File(root, "copies-of-classes")

    private fun load(vararg files: File) = ClassLoaderEntryPointLoader(root, copiesDirectory = copiesDirectory)
        .load(ProjectClasspath(kubrikoVersion = "1.0.0", files = files.toList()))

    @Test
    fun theProjectsEntryPointIsFoundThroughItsServicesFile() {
        val loaded = load(classesRegistering(TestEntryPoint::class.java.name))
        assertIs<TestEntryPoint>(loaded.entryPoint)
        loaded.close()
    }

    @Test
    fun classesCreatorAlreadyHasAreShared() {
        val loaded = load(classesRegistering(TestEntryPoint::class.java.name))
        assertEquals(TestEntryPoint::class.java, loaded.entryPoint::class.java)
        loaded.close()
    }

    @Test
    fun aProjectWithoutAnEntryPointIsReported() {
        val exception = assertFailsWith<EntryPointLoadingException> { load(File(root, "empty").apply { mkdirs() }) }
        assertEquals(SceneProblem.ENTRY_POINT_MISSING, exception.reason)
    }

    @Test
    fun aProjectWithSeveralEntryPointsIsReported() {
        val exception = assertFailsWith<EntryPointLoadingException> {
            load(classesRegistering(TestEntryPoint::class.java.name), classesRegistering(OtherTestEntryPoint::class.java.name))
        }
        assertEquals(SceneProblem.ENTRY_POINT_MULTIPLE, exception.reason)
        assertEquals(listOf("com.pandulapeter.kubrikoCreator.sceneRuntime.TestEntryPoint, com.pandulapeter.kubrikoCreator.sceneRuntime.OtherTestEntryPoint"), exception.arguments)
    }

    @Test
    fun anEntryPointThatCantBeLoadedIsReported() {
        val exception = assertFailsWith<EntryPointLoadingException> { load(classesRegistering("com.example.Missing")) }
        assertEquals(SceneProblem.ENTRY_POINT_NOT_LOADED, exception.reason)
    }

    @Test
    fun aClassFileThatCantBeReadIsReportedAsClassesThatCouldntBeLoaded() {
        val classes = File(root, "unreadable").apply { mkdirs() }
        val classFile = File(classes, "Broken.class").apply { writeText("") }
        classFile.setReadable(false)
        assumeFalse(classFile.canRead())
        val exception = assertFailsWith<EntryPointLoadingException> { load(classes) }
        assertEquals(SceneProblem.ENTRY_POINT_NOT_LOADED, exception.reason)
    }

    @Test
    fun onlyJarsUnderTheProjectRootAreCopied() {
        fun jar(path: String) = File(root, path).apply {
            parentFile.mkdirs()
            JarOutputStream(outputStream()).close()
        }
        val project = File(root, "game")
        val jarUnderRoot = jar("game/build/libs/game-desktop.jar")
        val jarOutsideRoot = jar("outside/.gradle-home/caches/modules-2/files-2.1/engine.jar")
        val copies = File(root, "copies").apply { mkdirs() }
        ClassLoaderEntryPointLoader(project).classLoaderOf(listOf(jarUnderRoot, jarOutsideRoot), copies, parent = ClassLoader.getPlatformClassLoader()).use {
            assertEquals(listOf("0-game-desktop.jar"), copies.list().orEmpty().toList())
        }
    }

    @Test
    fun theCopiedJarsAreDeletedWhenTheClassesAreClosed() {
        val jarName = "game-${System.nanoTime()}.jar"
        File(root, "build/libs/$jarName").apply {
            parentFile.mkdirs()
            JarOutputStream(outputStream()).close()
        }
        val loaded = load(File(root, "build/libs/$jarName"), classesRegistering(TestEntryPoint::class.java.name))
        val copies = copiesDirectory.listFiles().orEmpty().single()
        assertTrue(File(copies, "0-$jarName").isFile)
        loaded.close()
        assertFalse(copies.exists(), "$copies is left after closing")
    }

    @Test
    fun theCopiesAKubrikoCreatorThatIsGoneLeftBehindAreDeletedByTheNextLoad() {
        val ended = ProcessBuilder(File(System.getProperty("java.home"), "bin/java").path, "-version")
            .redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.DISCARD).start()
        ended.waitFor()
        val left = File(copiesDirectory, "classes-${ended.pid()}-1").apply { File(this, "0-game.jar").apply { parentFile.mkdirs() }.writeText("jar") }
        val inUse = load(classesRegistering(TestEntryPoint::class.java.name))
        assertFalse(left.exists())
        val copies = copiesDirectory.listFiles().orEmpty().single()
        load(classesRegistering(TestEntryPoint::class.java.name)).close()
        assertEquals(listOf(copies), copiesDirectory.listFiles().orEmpty().toList(), "the copies of classes still loaded are kept")
        inUse.close()
    }

    @Test
    fun aRebuiltFolderDoesntChangeTheClassesLoadedFromItButItsResourcesStayReadable() {
        val classes = File(root, "game/build/classes").apply { mkdirs() }
        val probePath = SnapshotProbe::class.java.name.replace('.', '/') + ".class"
        val classFile = File(classes, probePath).apply {
            parentFile.mkdirs()
            writeBytes(checkNotNull(SnapshotProbe::class.java.classLoader.getResourceAsStream(probePath)).use { it.readBytes() })
        }
        val resource = File(classes, "files/scene.json").apply { parentFile.mkdirs(); writeText("{}") }
        val copies = File(root, "copies").apply { mkdirs() }
        ClassLoaderEntryPointLoader(root).classLoaderOf(listOf(classes), copies, parent = ClassLoader.getPlatformClassLoader()).use { classLoader ->
            classFile.writeText("rebuilt into something that isn't a class")
            resource.writeText("{ }")
            assertEquals(classLoader, classLoader.loadClass(SnapshotProbe::class.java.name).classLoader)
            assertEquals("{ }", classLoader.getResource("files/scene.json")!!.readText())
            assertTrue(copies.list().orEmpty().isEmpty(), "folders aren't copied")
        }
    }

    @Test
    fun aClassRebuiltBetweenTwoLoadsIsLoadedAsItIsNow() {
        val name = SnapshotProbe::class.java.name
        val path = name.replace('.', '/') + ".class"
        val classFile = File(root, "game/build/classes/$path").apply { parentFile.mkdirs(); writeText("not a class yet") }
        val classes = listOf(File(root, "game/build/classes"))
        val copies = File(root, "copies").apply { mkdirs() }
        val loader = ClassLoaderEntryPointLoader(root)
        loader.classLoaderOf(classes, copies, parent = ClassLoader.getPlatformClassLoader()).use { classLoader ->
            assertFailsWith<ClassFormatError> { classLoader.loadClass(name) }
        }
        classFile.writeBytes(checkNotNull(SnapshotProbe::class.java.classLoader.getResourceAsStream(path)).use { it.readBytes() })
        repeat(2) {
            loader.classLoaderOf(classes, copies, parent = ClassLoader.getPlatformClassLoader()).use { classLoader ->
                assertEquals(classLoader, classLoader.loadClass(name).classLoader)
            }
        }
    }

    @Test
    fun aClassLoadedAgainIsTheSameClassAndItsBytesAreDropped() {
        val name = SnapshotProbe::class.java.name
        val bytes = checkNotNull(SnapshotProbe::class.java.classLoader.getResourceAsStream(name.replace('.', '/') + ".class")).use { it.readBytes() }
        val classFiles = hashMapOf(name to bytes)
        ProjectClassLoader(emptyArray(), classFiles, ClassLoader.getPlatformClassLoader()).use { classLoader ->
            val loaded = classLoader.loadClass(name)
            assertFalse(name in classFiles)
            assertSame(loaded, classLoader.loadClass(name))
            assertEquals(classLoader, loaded.classLoader)
        }
    }

    @Test
    fun theClassesReadAreLoadedWhateverIsBuiltMeanwhileOrReleasedUnloaded() {
        val name = SnapshotProbe::class.java.name
        val path = name.replace('.', '/') + ".class"
        val classes = classesRegistering(TestEntryPoint::class.java.name)
        val jar = File(root, "build/libs/game.jar").apply { parentFile.mkdirs() }
        fun writeJar() = JarOutputStream(jar.outputStream()).use { output ->
            output.putNextEntry(JarEntry(path))
            output.write(checkNotNull(SnapshotProbe::class.java.classLoader.getResourceAsStream(path)).use { it.readBytes() })
        }
        writeJar()
        val loader = ClassLoaderEntryPointLoader(root, copiesDirectory = copiesDirectory)
        val classpath = ProjectClasspath(kubrikoVersion = "1.0.0", files = listOf(classes, jar))
        val read = loader.read(classpath)
        val copy = copiesDirectory.listFiles().orEmpty().single()
        jar.writeText("rebuilt into something that isn't a jar")
        assertEquals(listOf("0-game.jar"), copy.list().orEmpty().toList())
        read.load().close()
        assertFalse(copy.exists())
        writeJar()
        loader.read(classpath).close()
        assertEquals(emptyList(), copiesDirectory.listFiles().orEmpty().toList())
    }
}

class SnapshotProbe
