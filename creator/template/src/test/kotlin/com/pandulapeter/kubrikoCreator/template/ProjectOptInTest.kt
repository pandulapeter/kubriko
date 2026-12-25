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
import com.pandulapeter.kubrikoCreator.actors.store.BlockTypeStore
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import com.pandulapeter.kubrikoCreator.testing.HandMadeProject
import com.pandulapeter.kubrikoCreator.testing.testAndroidVersions
import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(EditorMutation::class)
class ProjectOptInTest {
    private val root = createTempDirectory().toFile()
    private val optIn = ProjectOptIn(root, "1.2.3")

    @AfterTest
    fun cleanUp() {
        root.deleteRecursively()
    }

    @Test
    fun aGameOfTwoModulesGetsWhatTheTypesNeedInTheOneWithItsKubrikoInstance() {
        HandMadeProject.writeTo(root)
        val instance = optIn.findInstances().single()
        assertEquals(KubrikoInstance(HandMadeProject.INSTANCE_PATH, HandMadeProject.INSTANCE_LINE, "game"), instance)
        assertFalse(optIn.isOptedIn)
        val change = assertIs<OptInChange.Proposed>(optIn.changeFor(instance))
        assertEquals(emptyList(), change.byHand)
        assertTrue(optIn.apply(change))
        assertTrue(optIn.isOptedIn)

        assertEquals(GeneratedCodeLocation("game/src/commonMain/kotlin", "com.example.caves", "com.example.caves.resources"), BlockTypeStore.open(root)!!.codeLocation)
        assertEquals(TemplateUpgrade.UpToDate, ProjectUpgrader(root).check())
        assertNull(GameTargets(root, testAndroidVersions).read())
        assertEquals("com.example.caves.GameEntryPoint\n", text("game/src/jvmMain/resources/META-INF/services/com.pandulapeter.kubriko.creator.CreatorEntryPoint"))
        text("game/src/commonMain/kotlin/com/example/caves/GameEntryPoint.kt").let { entryPoint ->
            assertContains(entryPoint, "package com.example.caves\n")
            assertContains(entryPoint, " * game/src/jvmMain/resources/META-INF/services.\n")
        }
        assertContains(text("game/src/commonMain/kotlin/com/example/caves/GameSerialization.kt"), "import com.example.caves.generated.GeneratedActorTypes\n")
        assertEquals(
            """
            package com.example.caves.world

            import com.example.caves.GameSerialization
            import com.example.caves.generated.KubrikoWiring
            import com.pandulapeter.kubriko.Kubriko
            import com.pandulapeter.kubriko.manager.ActorManager

            class World(private val clock: Clock) {

                /* Kubriko.newInstance( isn't called here. */
                val kubriko = Kubriko.newInstance(
                    GameSerialization.createSerializationManager(),
                    *KubrikoWiring.createManagers().toTypedArray(),
                    ActorManager.newInstance(shouldComposeLayers = false), // The caves (all of them).
                    clock,
                    isLoggingEnabled = true,
                )
            }
            """.trimIndent() + "\n",
            text(instance.path),
        )
        assertEquals(
            """
            plugins {
                alias(libs.plugins.multiplatform)
                alias(libs.plugins.compose)
                alias(libs.plugins.compose.compiler)
                alias(libs.plugins.kotlin.serialization)
            }

            kotlin {
                jvm()
                sourceSets {
                    commonMain.dependencies {
                        implementation(libs.compose.resources)
                        implementation(libs.kubriko)
                    }
                }
            }

            compose.resources {
                packageOfResClass = "com.example.caves.resources"
            }
            """.trimIndent() + "\n",
            text("game/build.gradle.kts"),
        )
        assertContains(text("build.gradle.kts"), "    alias(libs.plugins.kotlin.serialization) apply false\n}\n")
        text("gradle/libs.versions.toml").let { catalog ->
            assertContains(catalog, "kotlin-serialization = { id = \"org.jetbrains.kotlin.plugin.serialization\", version.ref = \"kotlin\" }\n")
            assertContains(catalog, "compose-resources = { module = \"org.jetbrains.compose.components:components-resources\", version.ref = \"compose\" }\n")
        }
    }

    @Test
    fun nothingIsChangedOnceAFileIsNotAsItWasShown() {
        HandMadeProject.writeTo(root)
        val instance = optIn.findInstances().single()
        val change = assertIs<OptInChange.Proposed>(optIn.changeFor(instance))
        file("game/build.gradle.kts").appendText("// mine\n")
        val before = files()
        assertFalse(optIn.apply(change))
        assertEquals(before, files())
    }

    @Test
    fun instancesOfTestsAndOfTheBuildAreNoGame() {
        val code = "package a.b\n\nimport com.pandulapeter.kubriko.Kubriko\n\nval kubriko = Kubriko.newInstance()\n"
        write("build.gradle.kts", "")
        write("src/commonTest/kotlin/WorldTest.kt", code)
        write("buildSrc/src/main/kotlin/Task.kt", code)
        write("src/main/kotlin/Other.kt", "package a.b\n\nimport a.Kubriko\n\nval kubriko = Kubriko.newInstance()\n")
        assertEquals(emptyList(), optIn.findInstances())
        write("src/main/kotlin/Game.kt", code + "val other = Kubriko.newInstance()\n")
        assertEquals(listOf(5, 6), optIn.findInstances().map { it.line })
    }

    @Test
    fun theResourcesPackageTheCodeUsesIsKept() {
        HandMadeProject.writeTo(root)
        write("game/src/commonMain/composeResources/drawable/cave.png", "")
        write("game/src/commonMain/kotlin/com/example/caves/Sprites.kt", "package com.example.caves\n\nimport caves.game.generated.resources.Res\n")
        optIn(optIn.findInstances().single())
        assertEquals("caves.game.generated.resources", BlockTypeStore.open(root)!!.codeLocation!!.resourcesPackage)
        assertFalse("packageOfResClass" in text("game/build.gradle.kts"))
    }

    @Test
    fun theResourcesPackageIsFoundHoweverTheCodeNamesItAndNeverTakenFromAnotherModule() {
        HandMadeProject.writeTo(root)
        val sprites = "game/src/commonMain/kotlin/com/example/caves/Sprites.kt"
        fun packageAfter(code: String): Any {
            write(sprites, "package com.example.caves\n\n$code\n")
            return when (val change = optIn.changeFor(optIn.findInstances().single())) {
                is OptInChange.Refused -> change.problem
                is OptInChange.Proposed -> Regex("packageOfResClass = \"(.*)\"").find(change.changes.single { it.path == "game/build.gradle.kts" }.after.orEmpty())?.groupValues?.get(1) ?: "its own"
            }
        }
        assertEquals("com.example.caves.resources", packageAfter("import caves.app.generated.resources.Res"), "the module has no resources")
        write("game/src/commonMain/composeResources/drawable/cave.png", "")
        listOf("import caves.game.generated.resources.*", "import caves.game.generated.resources.Res as GameRes", "val cave = caves.game.generated.resources.Res.drawable.cave")
            .forEach { assertEquals("its own", packageAfter(it), it) }
        assertEquals("its own", packageAfter("import caves.app.generated.resources.Res\nimport caves.game.generated.resources.cave"))
        assertEquals(OptInProblem.RESOURCES_PACKAGE_UNKNOWN, packageAfter("import caves.app.generated.resources.Res"))
        assertEquals(OptInProblem.RESOURCES_PACKAGE_UNKNOWN, packageAfter("import com.example.art.*"))
    }

    @Test
    fun aProjectThatLostItsSettingsGetsThemBackAndNothingTwice() {
        HandMadeProject.writeTo(root)
        optIn(optIn.findInstances().single())
        val settings = file(".kubriko/project.json")
        val before = files()
        settings.delete()
        val change = assertIs<OptInChange.Proposed>(optIn.changeFor(optIn.findInstances().single()))
        assertEquals(emptyList(), change.byHand)
        assertEquals(listOf(".kubriko/project.json"), change.changes.map { it.path })
        assertTrue(optIn.apply(change))
        assertEquals(before, files())
    }

    @Test
    fun theSettingsAreWrittenLastSoThatOneCutShortCanBeDoneAgain() {
        HandMadeProject.writeTo(root)
        val change = assertIs<OptInChange.Proposed>(optIn.changeFor(optIn.findInstances().single()))
        assertEquals(".kubriko/project.json", change.changes.last().path)
        change.changes.dropLast(1).forEach { write(it.path, it.after.orEmpty()) }
        assertFalse(optIn.isOptedIn)
        val rest = assertIs<OptInChange.Proposed>(optIn.changeFor(optIn.findInstances().single()))
        assertEquals(listOf(".kubriko/project.json"), rest.changes.map { it.path })
    }

    @Test
    fun aSerializationManagerThatMayReachTheGameUnderAnotherNameIsPointedOut() {
        HandMadeProject.writeTo(root)
        write("game/src/commonMain/kotlin/com/example/caves/Managers.kt", "package com.example.caves\n\nval managers = listOf(SerializationManager.newInstance())\n")
        val change = assertIs<OptInChange.Proposed>(optIn.changeFor(optIn.findInstances().single()))
        assertEquals(listOf(OptInStep.CHECK_SERIALIZATION to HandMadeProject.INSTANCE_PATH), change.byHand)
        assertTrue(optIn.apply(change))
        assertEquals(change.byHand, OptInSteps(root).take())
        assertEquals(emptyList(), OptInSteps(root).take(), "they are told once")
    }

    @Test
    fun codeThatIsNotBuiltForTheDesktopIsRefused() {
        val code = "package a.b\n\nimport com.pandulapeter.kubriko.Kubriko\n\nval kubriko = Kubriko.newInstance()\n"
        HandMadeProject.writeTo(root)
        fun problemOf(path: String): OptInProblem {
            write(path, code)
            return assertIs<OptInChange.Refused>(optIn.changeFor(optIn.findInstances().single { it.path == path })).problem.also { file(path).delete() }
        }
        listOf("androidMain", "iosMain", "iosSimulatorArm64Main", "wasmJsMain", "webMain").forEach { assertEquals(OptInProblem.NO_DESKTOP_TARGET, problemOf("game/src/$it/kotlin/a/b/Other.kt"), it) }
        write("android/build.gradle.kts", "plugins {\n    id(\"com.android.application\")\n}\n\ndependencies {\n}\n")
        assertEquals(OptInProblem.NO_DESKTOP_TARGET, problemOf("android/src/main/kotlin/a/b/Other.kt"))
        write("android/build.gradle.kts", "plugins {\n    id(\"my-android-app\")\n}\n\ndependencies {\n}\n")
        write("android/src/main/AndroidManifest.xml", "<manifest/>")
        assertEquals(OptInProblem.NO_DESKTOP_TARGET, problemOf("android/src/main/kotlin/a/b/Other.kt"))
    }

    @Test
    fun aPackageWithAWordOfKotlinIsRefused() {
        HandMadeProject.writeTo(root)
        root.walkTopDown().filter { it.extension == "kt" }.forEach { it.writeText(it.readText().replace("com.example.caves", "`in`.studio.caves")) }
        assertEquals(OptInChange.Refused(OptInProblem.PACKAGE_NAME_KEYWORD, listOf("in.studio.caves")), optIn.changeFor(optIn.findInstances().single()))
    }

    @Test
    fun aResourcesPackageSetInTheBuildIsKept() {
        HandMadeProject.writeTo(root)
        file("game/build.gradle.kts").appendText("\ncompose.resources {\n    packageOfResClass = \"com.example.art\"\n}\n")
        optIn(optIn.findInstances().single())
        assertEquals("com.example.art", BlockTypeStore.open(root)!!.codeLocation!!.resourcesPackage)
    }

    @Test
    fun aGameWithASerializationManagerAndAnEntryPointOfItsOwnKeepsBoth() {
        HandMadeProject.writeTo(root)
        val world = file("game/src/commonMain/kotlin/com/example/caves/world/World.kt")
        world.writeText(world.readText().replace("clock,", "createSerializationManager(),"))
        val service = "game/src/jvmMain/resources/META-INF/services/com.pandulapeter.kubriko.creator.CreatorEntryPoint"
        write(service, "com.example.caves.Mine\n")
        val change = assertIs<OptInChange.Proposed>(optIn.changeFor(optIn.findInstances().single()))
        assertEquals(listOf(OptInStep.COMPLETE_ENTRY_POINT to service, OptInStep.COMPLETE_SERIALIZATION to "game/src/commonMain/kotlin/com/example/caves/world/World.kt"), change.byHand)
        assertTrue(change.changes.none { it.path == service || it.path.endsWith("GameEntryPoint.kt") })
        assertTrue(optIn.apply(change))
        assertContains(world.readText(), "newInstance(\n        *KubrikoWiring.createManagers().toTypedArray(),\n        ActorManager")
    }

    @Test
    fun pluginsVersionedInTheBuildFilesGetTheirVersionThere() {
        HandMadeProject.writeTo(root)
        file("gradle/libs.versions.toml").writeText("[versions]\nkubriko = \"0.10.0\"\n\n[libraries]\nkubriko = { module = \"io.github.pandulapeter.kubriko:engine\", version.ref = \"kubriko\" }\n")
        write("build.gradle.kts", "plugins {\n    kotlin(\"multiplatform\") version \"2.5.0\" apply false\n}\n")
        file("game/build.gradle.kts").let { build ->
            build.writeText("plugins {\n    kotlin(\"multiplatform\")\n    id(\"org.jetbrains.compose\")\n    kotlin(\"plugin.compose\")\n}\n" + build.readText().substringAfter("}\n"))
        }
        optIn(optIn.findInstances().single())
        assertEquals("plugins {\n    kotlin(\"multiplatform\") version \"2.5.0\" apply false\n    kotlin(\"plugin.serialization\") version \"2.5.0\" apply false\n}\n", text("build.gradle.kts"))
        assertContains(text("game/build.gradle.kts"), "    kotlin(\"plugin.compose\")\n    kotlin(\"plugin.serialization\")\n}\n")
        assertContains(text("game/build.gradle.kts"), "implementation(compose.components.resources)\n")
    }

    @Test
    fun aConventionPluginThatAppliesThemIsLeftToIt() {
        HandMadeProject.writeTo(root)
        file("settings.gradle.kts").appendText("\npluginManagement { includeBuild(\"build-logic\") }\n")
        write("build-logic/settings.gradle.kts", "")
        write(
            "build-logic/src/main/kotlin/ModulePlugin.kt",
            "class ModulePlugin { val ids = listOf(\"org.jetbrains.compose\", \"org.jetbrains.kotlin.plugin.compose\", \"org.jetbrains.kotlin.plugin.serialization\")\n  fun a() { jvm(\"desktop\") } }\n",
        )
        write("game/build.gradle.kts", "plugins {\n    id(\"game-module\")\n}\n\nkotlin {\n    sourceSets {\n        commonMain.dependencies {\n        }\n    }\n}\n")
        val change = assertIs<OptInChange.Proposed>(optIn.changeFor(optIn.findInstances().single()))
        assertEquals(emptyList(), change.byHand)
        assertTrue(optIn.apply(change))
        assertContains(text("game/build.gradle.kts"), "plugins {\n    id(\"game-module\")\n}\n")
        assertTrue(file("game/src/desktopMain/resources/META-INF/services").isDirectory)
    }

    @Test
    fun whatCanNotBeOptedInSaysWhy() {
        HandMadeProject.writeTo(root)
        val instance = optIn.findInstances().single()
        fun refusalAfter(path: String, change: (String) -> String): OptInChange {
            val file = file(path)
            val before = file.readText()
            file.writeText(change(before))
            return optIn.changeFor(instance).also { file.writeText(before) }
        }
        val build = "game/build.gradle.kts"
        assertEquals(OptInChange.Refused(OptInProblem.NO_VERSION_CATALOG), refusalAfter("gradle/libs.versions.toml") { it.replace("kubriko = \"", "engine = \"") })
        assertEquals(OptInChange.Refused(OptInProblem.EXPLICIT_API, listOf(build)), refusalAfter(build) { it.replace("jvm()", "jvm()\n    explicitApi()") })
        assertEquals(OptInChange.Refused(OptInProblem.NO_DESKTOP_TARGET, listOf(instance.path)), refusalAfter(build) { it.replace("jvm()", "jvmToolchain(21)") })
        assertEquals(OptInChange.Refused(OptInProblem.NO_DEPENDENCIES, listOf(build, "commonMain")), refusalAfter(build) { it.replace("commonMain.dependencies {", "commonTest.dependencies {") })
        val taken = "game/src/commonMain/kotlin/com/example/caves/GameSerialization.kt"
        write(taken, "package com.example.caves\n")
        assertEquals(OptInChange.Refused(OptInProblem.FILE_IN_THE_WAY, listOf(taken)), optIn.changeFor(instance))
        file(taken).delete()
        file(build).renameTo(file("game/build.gradle"))
        assertEquals(OptInChange.Refused(OptInProblem.NO_BUILD_FILE, listOf(build)), optIn.changeFor(instance))
    }

    @Test
    fun codeInNoPackageCanNotBeOptedIn() {
        HandMadeProject.writeTo(root)
        file("game/src").walkTopDown().filter { it.extension == "kt" }.forEach { it.writeText(it.readText().substringAfter('\n')) }
        val instance = optIn.findInstances().single()
        assertEquals(OptInChange.Refused(OptInProblem.CODE_WITHOUT_PACKAGE, listOf(instance.path)), optIn.changeFor(instance))
    }

    private fun optIn(instance: KubrikoInstance) = assertTrue(optIn.apply(assertIs<OptInChange.Proposed>(optIn.changeFor(instance))))

    private fun files() = root.walkTopDown().filter { it.isFile }.associate { it.path to it.readText() }

    private fun file(path: String) = File(root, path)

    private fun text(path: String) = file(path).readText()

    private fun write(path: String, text: String) = file(path).apply { parentFile.mkdirs() }.writeText(text)
}
