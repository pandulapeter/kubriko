/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.testing

import java.io.File

/**
 * A small game made without Kubriko Creator: its Kubriko instance in the module `game` ([INSTANCE_PATH], [INSTANCE_LINE]), and its
 * window in `app`.
 */
public object HandMadeProject {
    public const val INSTANCE_PATH: String = "game/src/commonMain/kotlin/com/example/caves/world/World.kt"
    public const val INSTANCE_LINE: Int = 9

    /**
     * Writes it into [root], on the given versions of its libraries.
     */
    public fun writeTo(root: File, kubrikoVersion: String = "0.10.0", kotlinVersion: String = "2.5.0", composeVersion: String = "1.13.0") {
        fun write(path: String, text: String) = File(root, path).apply { parentFile.mkdirs() }.writeText(text.trimIndent() + "\n")
        write(
            "settings.gradle.kts",
            """
            pluginManagement {
                repositories {
                    google()
                    mavenCentral()
                    gradlePluginPortal()
                }
            }

            dependencyResolutionManagement {
                repositories {
                    google()
                    mavenCentral()
                }
            }

            rootProject.name = "Caves"
            include(":app", ":game")
            """,
        )
        write("gradle.properties", "org.gradle.jvmargs=-Xmx2g -Dfile.encoding=UTF-8")
        write(
            "gradle/libs.versions.toml",
            """
            [versions]
            compose = "$composeVersion"
            kotlin = "$kotlinVersion"
            kubriko = "$kubrikoVersion"

            [libraries]
            kubriko = { module = "io.github.pandulapeter.kubriko:engine", version.ref = "kubriko" }

            [plugins]
            compose = { id = "org.jetbrains.compose", version.ref = "compose" }
            compose-compiler = { id = "org.jetbrains.kotlin.plugin.compose", version.ref = "kotlin" }
            multiplatform = { id = "org.jetbrains.kotlin.multiplatform", version.ref = "kotlin" }
            """,
        )
        write(
            "build.gradle.kts",
            """
            plugins {
                alias(libs.plugins.compose) apply false
                alias(libs.plugins.compose.compiler) apply false
                alias(libs.plugins.multiplatform) apply false
            }
            """,
        )
        write(
            "game/build.gradle.kts",
            """
            plugins {
                alias(libs.plugins.multiplatform)
                alias(libs.plugins.compose)
                alias(libs.plugins.compose.compiler)
            }

            kotlin {
                jvm()
                sourceSets {
                    commonMain.dependencies {
                        implementation(libs.kubriko)
                    }
                }
            }
            """,
        )
        write(
            INSTANCE_PATH,
            """
            package com.example.caves.world

            import com.pandulapeter.kubriko.Kubriko
            import com.pandulapeter.kubriko.manager.ActorManager

            class World(private val clock: Clock) {

                /* Kubriko.newInstance( isn't called here. */
                val kubriko = Kubriko.newInstance(
                    ActorManager.newInstance(shouldComposeLayers = false), // The caves (all of them).
                    clock,
                    isLoggingEnabled = true,
                )
            }
            """,
        )
        write(
            "game/src/commonMain/kotlin/com/example/caves/world/Clock.kt",
            """
            package com.example.caves.world

            import com.pandulapeter.kubriko.manager.Manager

            class Clock : Manager()
            """,
        )
        write(
            "game/src/commonMain/kotlin/com/example/caves/ui/Caves.kt",
            """
            package com.example.caves.ui

            import androidx.compose.runtime.Composable
            import androidx.compose.runtime.remember
            import com.example.caves.world.Clock
            import com.example.caves.world.World
            import com.pandulapeter.kubriko.KubrikoViewport

            @Composable
            fun Caves() {
                val world = remember { World(Clock()) }
                KubrikoViewport(kubriko = world.kubriko)
            }
            """,
        )
        write(
            "app/build.gradle.kts",
            """
            plugins {
                alias(libs.plugins.multiplatform)
                alias(libs.plugins.compose)
                alias(libs.plugins.compose.compiler)
            }

            kotlin {
                jvm()
                sourceSets {
                    commonMain.dependencies {
                        implementation(project(":game"))
                    }
                    jvmMain.dependencies {
                        implementation(compose.desktop.currentOs)
                    }
                }
            }

            compose.desktop {
                application {
                    mainClass = "com.example.caves.app.MainKt"
                }
            }
            """,
        )
        write(
            "app/src/jvmMain/kotlin/com/example/caves/app/Main.kt",
            """
            package com.example.caves.app

            import androidx.compose.ui.window.singleWindowApplication
            import com.example.caves.ui.Caves

            fun main() = singleWindowApplication { Caves() }
            """,
        )
    }
}
