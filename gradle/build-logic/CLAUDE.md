<!--
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# CLAUDE.md — gradle/build-logic

Convention plugins for all Kubriko modules. The `includeBuild("gradle")` in root `settings.gradle.kts` makes these available by ID everywhere.

## Convention plugins

| Plugin ID | Class | Purpose |
|---|---|---|
| `kubriko-library` | `LibraryPlugin` | KMP library with Android + Desktop (JVM) + iOS (arm64/simulatorArm64) + Wasm/JS targets. No Compose. |
| `kubriko-desktop-library` | `DesktopLibraryPlugin` | KMP library with the Desktop (JVM) target alone, for a module with no common sources (`tool-game-testing`): Kotlin/Native builds no klib for an empty target, so publishing its iOS variants fails. Same toolchain and test dependencies. |
| `kubriko-compose-library` | `ComposeLibraryPlugin` | Same targets as above plus Compose Multiplatform and Compose compiler plugins. |
| `kubriko-style` | `StylePlugin` | ktlint through Spotless for `src/**/*.kt` and the module's `*.gradle.kts`, with the rules the root `.editorconfig` leaves enabled. Applied by both library plugins; every other module (the root, `creator`, the `app` modules) applies it itself. |
| `kubriko-creator-module` | `CreatorModulePlugin` | A child module of Kubriko Creator, not the `:creator` app (`:creator:foundation`, `:creator:ui-components`, `:creator:core`, `:creator:gradle-session`, `:creator:git`, `:creator:template`, `:creator:commands`, `:creator:ai`, `:creator:scene-runtime`, and `:creator:workspace`): plain Kotlin/JVM with serialization, `java-test-fixtures` (its fixtures get coroutines, serialization, and the test libraries), explicit API mode, `kubriko-style`, the jar named `kubriko-creator-<module>`, and the `kubrikoCreator.directory` system property for its tests. No toolchain: it compiles with the daemon's JDK 21, as the app does. |
| `kubriko-public-artifact` | `PublicArtifactPlugin` | Adds vanniktech Maven Publish; exposes `artifactMetadata { artifactId = "..." }` DSL. Always paired with one of the above. |

## KMP targets configured by both library plugins

- Android (`com.android.kotlin.multiplatform.library`; minSdk from version catalog, compileSdk and its minor API level from version catalog)
- Desktop JVM (`jvm("desktop")`)
- iOS: `iosArm64` + `iosSimulatorArm64` (klibs only; the final framework is declared by the app module, e.g. `app:ios`)
- Web: `wasmJs { browser() }` (experimental DSL, `@OptIn(ExperimentalWasmDsl::class)`; the executable is declared by the app module, e.g. `app:web`)

Desktop, iOS and Wasm share a `skikoMain` source set (Skia through Skiko), added to the default hierarchy template; put an actual that is identical on the three there.

All targets use JDK 21 toolchain (`jvmToolchain(21)`).

The iOS and Wasm test runs are disabled unless `-Pkubriko.runCommonTestsEverywhere=true`, as the nightly tests pass (they need a simulator or a browser), along with their dependencies and the test binaries they would consume; their `compileTestKotlin*` compilations still run in `build`, so `commonTest` must compile for every target. Android's host test compilation (`withHostTest`) is declared for the same reason, and because AGP warns about every module with a `commonTest` folder otherwise; its run (`testAndroidHostTest`) is disabled, since the tests run on the desktop JVM. The Wasm test tasks are matched by name, so re-check the `:engine:build --dry-run` task count after a KGP upgrade.

## Version constraints

- Build-logic itself compiles against **JDK 17** (`sourceCompatibility`, `targetCompatibility`, `jvmTarget` all set to 17).
- Module sources compile against **JDK 21** (toolchain set in `KotlinMultiplatform.kt`).
- Kotlin, Compose Multiplatform, and AGP versions come from `gradle/libs.versions.toml`.

## New published module — minimal build.gradle.kts

```kotlin
plugins {
    id("kubriko-compose-library")   // or kubriko-library if no Compose needed
    id("kubriko-public-artifact")
}

artifactMetadata {
    artifactId = "plugin-my-feature"   // becomes io.github.pandulapeter.kubriko:plugin-my-feature
}

kotlin {
    android {
        namespace = "com.pandulapeter.kubriko.myFeature"
    }
    sourceSets {
        commonMain.dependencies {
            api(projects.engine)
        }
    }
}
```

Then add the Gradle path (e.g. `:plugins:my-feature`) to the `include(...)` block in root `settings.gradle.kts`.

## Non-published module (example / internal)

Omit `kubriko-public-artifact` and the `artifactMetadata` block entirely.

## Feature-flag-driven dependency selection

Showcase flags in `gradle.properties` are consumed at configuration time via `project.findProperty(...)`. The pattern is:

```kotlin
implementation(
    if (project.findProperty("showcase.isDebugMenuEnabled") == "true")
        projects.tools.debugMenu
    else
        projects.tools.debugMenuNoop
)
```

Available flags (all `Boolean` strings): `showcase.areTestExamplesEnabled`, `showcase.isDebugMenuEnabled`, `showcase.isSceneEditorEnabled`, `showcase.shouldShowUnfinishedGames`.

The `app:shared` module also uses `codingfeline-buildkonfig` to bake these flags into a `BuildConfig` object at compile time.

## Publishing

`kubriko-public-artifact` wires vanniktech's `MavenPublishBaseExtension` in an `afterEvaluate` block:
- groupId is always `io.github.pandulapeter.kubriko`
- version is taken from `rootProject.version` (set by `library.version` in `gradle.properties`)
- Publishes to Maven Central with signed publications

Run: `./gradlew publishToMavenCentral --no-configuration-cache`

## Gotchas

- The `android { namespace = "..." }` block is required by AGP even for KMP library modules — do not omit it.
- `artifactMetadata` is resolved in `afterEvaluate`; accessing it outside that hook will see null values.
- A module applying `kubriko-public-artifact` without an `artifactId` fails at configuration time.
- iOS simulator target is `iosSimulatorArm64` only (no x86_64); Intel Mac simulators are not supported.
- The build-logic `build.gradle.kts` compiles at JVM 17, but every module's Kotlin source tree uses a JDK 21 toolchain — mismatching these breaks the includeBuild compilation.
- Every source file must start with the MPL-2.0 license header.
