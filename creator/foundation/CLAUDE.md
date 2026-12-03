<!--
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# :creator:foundation

What every other module builds on, knowing nothing about projects. Its test fixtures (`testing/`: `testDirectory()`,
`blockingTest`, `creatorSourceRoots()`) are every module's.

- `./gradlew :creator:run` runs against this repository's libraries however it is started: `settings.gradle.kts` turns
  on `creator.localKubriko` for any build that runs one of its run tasks (by path, or by name from the root or
  `creator/`, where `../gradlew run` starts it) and puts `:publishCreatorLibraries` first. That publishes the libraries
  as `<library.version>-creator` (so they never shadow a real release) and bundles that version and `mavenLocal()` into
  `creator.properties`, so projects use them. Packaged builds, and `-Pcreator.localKubriko=false`, bundle
  `library.version` as it is, which projects only move to once Maven Central has it.
