<!--
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Kubriko
*A 2D game engine based on Compose Multiplatform*

<img src="documentation/images/logo.png" width="128px"  alt="Kubriko logo"/>

This repository contains the source code of the Kotlin Multiplatform library and its plugins / tooling, as well as the Kubriko Showcase application that demonstrates the engine's capabilities.

## 🎮 Overview
Kubriko aims to offer a lightweight, scalable, and easy-to-use solution for creating simple 2D games for **Android**, **Desktop** (Windows, Linux, macOS), **iOS** and **Web**.
It achieves this goal by exposing a [Composable](https://www.jetbrains.com/compose-multiplatform/) function that can easily be embedded into [Kotlin Multiplatform](https://kotlinlang.org/docs/multiplatform.html) projects.

<img src="documentation/images/screenshot_01.png" width="32%" /> <img src="documentation/images/screenshot_02.png" width="32%" /> <img src="documentation/images/screenshot_03.png" width="32%" />

The engine is highly modular, because its core functionality can be extended in a granular fashion using different plugins.
These plugins cover most needs of simple games; from viewport scaling and object management, through persistence, input handling, and audio playback, all the way to shaders and physics simulation.
Kubriko also offers a number of tools, such as a Scene Editor and a Debug Menu, that can be useful during development.

<img src="documentation/images/screenshot_04.png" width="32%" /> <img src="documentation/images/screenshot_05.png" width="32%" /> <img src="documentation/images/screenshot_06.png" width="32%" />

The tech stack is easy to extend by creating custom plugins, and the low-level integration makes it possible to communicate with platform API-s in a straightforward way.

> [!NOTE]
> The Kotlin/Wasm export functionality of Compose Multiplatform is currently in beta. This also applies to the Web version of games created with Kubriko. Check out [this page](https://github.com/pandulapeter/kubriko/blob/main/documentation/KNOWN_ISSUES.md) for a complete list of limitations.

## 🎨 Showcase app
Clone this repository and run the `app` module for the supported targets (Android, Desktop, iOS, Web) to check out what the engine is capable of.

You can find the pre-built applications following these links:

[<img src="./documentation/images/badge_android.png" alt="Download for Android" height="32px" />](https://play.google.com/store/apps/details?id=com.pandulapeter.kubrikoShowcase)
[<img src="./documentation/images/badge_ios.png" alt="Download for iOS" height="32px" />](https://apps.apple.com/app/id6743525729)
[<img src="./documentation/images/badge_windows.png" alt="Download for Windows" height="32px" />](https://store.steampowered.com/app/3585120/Kubriko_Showcase/)
[<img src="./documentation/images/badge_macos.png" alt="Download for macOS" height="32px" />](https://store.steampowered.com/app/3585120/Kubriko_Showcase/)
[<img src="./documentation/images/badge_linux.png" alt="Download for Linux" height="32px" />](https://store.steampowered.com/app/3585120/Kubriko_Showcase/)
[<img src="./documentation/images/badge_web.png" alt="Open in browser" height="32px" />](https://pandulapeter.com/kubriko/)

> [!NOTE]
> Some of the links above might not be available / up to date, so the best way to try Kubriko Showcase is to build the project yourself.

## 🚀 Quick start
A complete desktop game: a square spinning in the middle of the window. Kubriko 0.10.0 needs **Java 21**, and is built with **Kotlin 2.5.0** and **Compose Multiplatform 1.13.0**, so use at least those versions (and on Android, `minSdk` 29 and `compileSdk` 37.1). The [Getting started](https://github.com/pandulapeter/kubriko/blob/main/documentation/GETTING_STARTED_01.md) tutorial sets up a project for every platform and builds a whole game, step by step.

`build.gradle.kts`:

```kotlin
plugins {
    kotlin("jvm") version "2.5.0"
    id("org.jetbrains.kotlin.plugin.compose") version "2.5.0"
    id("org.jetbrains.compose") version "1.13.0"
}

repositories {
    google()
    mavenCentral()
}

dependencies {
    implementation(compose.desktop.currentOs)
    implementation("io.github.pandulapeter.kubriko:engine:0.10.0")
}

kotlin {
    jvmToolchain(21)
}

compose.desktop {
    application {
        mainClass = "MainKt"
    }
}
```

`src/main/kotlin/Main.kt`:

```kotlin
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.window.singleWindowApplication
import com.pandulapeter.kubriko.Kubriko
import com.pandulapeter.kubriko.KubrikoViewport
import com.pandulapeter.kubriko.actor.body.BoxBody
import com.pandulapeter.kubriko.actor.traits.Dynamic
import com.pandulapeter.kubriko.actor.traits.Visible
import com.pandulapeter.kubriko.helpers.extensions.rad
import com.pandulapeter.kubriko.helpers.extensions.sceneUnit
import com.pandulapeter.kubriko.manager.ActorManager
import com.pandulapeter.kubriko.types.SceneSize

class SpinningSquare : Visible, Dynamic {

    override val body = BoxBody(initialSize = SceneSize(200.sceneUnit, 200.sceneUnit))

    override fun update(deltaTimeInMilliseconds: Int) {
        body.rotation += (deltaTimeInMilliseconds * 0.001f).rad
    }

    override fun DrawScope.draw() = drawRect(color = Color.Red, size = body.size.raw)
}

private val kubriko = Kubriko.newInstance(
    ActorManager.newInstance(initialActors = listOf(SpinningSquare())),
)

fun main() = singleWindowApplication(title = "My game") {
    KubrikoViewport(kubriko = kubriko)
}
```

Run it with `./gradlew run`. The engine brings the Compose foundation, Kotlin coroutines, and `kotlinx-collections-immutable` (whose types appear in its API) with it, so they need no dependency of their own.

## 📚 Learning
Follow the links below to get started with the first steps of integrating the library, to read the full documentation,
or to join our Discord server where you can discuss more advanced topics with the community, or promote your own creations.

[<img src="documentation/images/badge_getting_started.png" alt="Getting started" height="32px" />](https://github.com/pandulapeter/kubriko/blob/main/documentation/GETTING_STARTED_01.md)
[<img src="documentation/images/badge_documentation.png" alt="Documentation" height="32px" />](https://github.com/pandulapeter/kubriko/blob/main/documentation/README.md)
[<img src="documentation/images/badge_community.png" alt="Join the community" height="32px" />](https://discord.gg/RTK4pqbuVR)

Another way to learn about Kubriko is to explore this repository and understand how the various examples are implemented.

And the best way, of course, is having fun while creating your very own games!

## 🏗️ Project structure
Besides hosting the engine's source code, this repository also serves as the documentation for its feature set. Each top-level folder / module has its own Readme file that contains general information about the relevant piece of functionality:
- [app](https://github.com/pandulapeter/kubriko/tree/main/app) - The menu system for the showcase app. It ties together the modules located in the `examples` folder.
- [creator](https://github.com/pandulapeter/kubriko/tree/main/creator) - Kubriko Creator, a standalone desktop game editor. It's in the early stages of development and not yet released.
- [documentation](https://github.com/pandulapeter/kubriko/tree/main/documentation) - Contains markdown files with an overview of the Kubriko API.
- [engine](https://github.com/pandulapeter/kubriko/tree/main/engine) - Defines the core components of Kubriko.
- [examples](https://github.com/pandulapeter/kubriko/tree/main/examples) - Contains the implementation modules of the games, demos, and tests from the Showcase app.
- [plugins](https://github.com/pandulapeter/kubriko/tree/main/plugins) - These modules can be used to extend the functionality of Kubriko.
- [tools](https://github.com/pandulapeter/kubriko/tree/main/tools) - Extensions that can be useful during development such as the Scene Editor. 

For more details, read the KDoc comments for the classes and functions that are exposed in the public API.

## 📜 Artifacts

Expand the sections below to see the complete list of all Kubriko dependencies hosted on [MavenCentral](https://repo1.maven.org/maven2/io/github/pandulapeter/kubriko/).

<details>
<summary>Engine</summary>


- `io.github.pandulapeter.kubriko:engine`

</details>
<details>
<summary>Plugins</summary>


- `io.github.pandulapeter.kubriko:plugin-audio-playback`
- `io.github.pandulapeter.kubriko:plugin-collision`
- `io.github.pandulapeter.kubriko:plugin-gamepad-input`
- `io.github.pandulapeter.kubriko:plugin-keyboard-input`
- `io.github.pandulapeter.kubriko:plugin-navigation`
- `io.github.pandulapeter.kubriko:plugin-particles`
- `io.github.pandulapeter.kubriko:plugin-persistence`
- `io.github.pandulapeter.kubriko:plugin-physics`
- `io.github.pandulapeter.kubriko:plugin-pointer-input`
- `io.github.pandulapeter.kubriko:plugin-serialization`
- `io.github.pandulapeter.kubriko:plugin-shaders`
- `io.github.pandulapeter.kubriko:plugin-sprites`

</details>
<details>
<summary>Tools</summary>


- `io.github.pandulapeter.kubriko:tool-debug-menu`
- `io.github.pandulapeter.kubriko:tool-debug-menu-api`
- `io.github.pandulapeter.kubriko:tool-debug-menu-noop`
- `io.github.pandulapeter.kubriko:tool-game-testing`
- `io.github.pandulapeter.kubriko:tool-logger`
- `io.github.pandulapeter.kubriko:tool-scene-editor`
- `io.github.pandulapeter.kubriko:tool-scene-editor-api`
- `io.github.pandulapeter.kubriko:tool-scene-editor-noop`
- `io.github.pandulapeter.kubriko:tool-ui-components`

</details>

The latest version is:

[![](https://maven-badges.sml.io/sonatype-central/io.github.pandulapeter.kubriko/engine/badge.svg?style=flat)](https://repo1.maven.org/maven2/io/github/pandulapeter/kubriko/)

## 🔒 Shrinking & obfuscation
ProGuard / R8 only run on the JVM targets; iOS and Web are optimized by their own compilers. Kubriko tells Managers and Actors apart by their class, so each of those has to stay a class of its own: class merging could otherwise give two of them one class, and one would silently pass for the other. On Android the engine ships those rules to R8 itself, as consumer rules inside its artifact. ProGuard on Desktop doesn't read them, so there the rules are among those to copy. For the JVM targets the Showcase's rule files (linked below, with explanatory comments) double as the reference.

| Platform | Tool | What you need to add                                                                                                               |
|---|---|------------------------------------------------------------------------------------------------------------------------------------|
| Android | R8 | Nothing - the engine ships its consumer rules; see [`app/android/proguard-rules.pro`](https://github.com/pandulapeter/kubriko/blob/main/app/android/proguard-rules.pro) |
| Desktop | ProGuard | Copy from [`app/desktop/proguard-rules.pro`](https://github.com/pandulapeter/kubriko/blob/main/app/desktop/proguard-rules.pro)     |
| iOS | Kotlin/Native | Nothing - handled by the compiler                                                                                                  |
| Web | Kotlin/Wasm | Nothing - handled by the compiler                                                                                                  |

## 🫶️ Support
Displaying the [Kubriko logo](https://github.com/pandulapeter/kubriko/blob/main/documentation/images/logo.png) in games created with the engine, or just mentioning Kubriko somewhere in the credits is highly appreciated!
Also, if you create anything with Kubriko that you're proud of, don't hesitate to reach out to me via [email](mailto:pandulapeter@gmail.com) or [Discord](https://discord.gg/RTK4pqbuVR)!

Kubriko is my pet project, that I'm developing in my free time. If you found it useful, I'm happy to accept donations through the following means:

[<img src="documentation/images/badge_coffee.png" alt="Buy me a coffee" height="32px" />](https://buymeacoffee.com/pandulapeter)
[<img src="documentation/images/badge_sponsor.png" alt="Sponsor on GitHub" height="32px" />](https://github.com/sponsors/pandulapeter/)

Thank you in advance!

## 🤝 Contributing
Any help in making Kubriko a better engine is very welcome!
- For improvement ideas or bug reports simply create a [new issue](https://github.com/pandulapeter/kubriko/issues/new). Make sure to provide as many details as possible and use the correct labels.
- For code contributions use the [project board](https://github.com/users/pandulapeter/projects/11) to make sure that the issue you want to fix is not already being worked on. Please leave a comment as well so that the issue can be assigned to you! After that fork the project, commit your changes, push them to the repository, and create a [pull request](https://github.com/pandulapeter/kubriko/compare).

## ⚖️ License
This library is published under the Mozilla Public License Version 2.0, which can be found [here](https://github.com/pandulapeter/kubriko/blob/main/LICENSE).
You are free to use the Kubriko engine to develop your own proprietary games at no cost and without attribution.

However, if you create derivative works (such as forks or competing engines), these must be open source and include a link back to this repository.