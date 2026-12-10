<!--
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Export

Release builds of a game for every target, the Project settings they read (Release, Icons, and Signing), and Play on a real iOS device,
which needs the signing. Every value lives where the build reads it, so the project still builds the same in IntelliJ and without
`.kubriko/` (`../CLAUDE.md` → Principles 1).

## Build variants

Two variants, named the same on every platform:

- **Debug** is what Play already runs: the play session, logging, Play from this Scene, hot reload, and the debugger (`10-debugger.md`).
  Exporting it is offered only where someone else runs it: an Android debug APK for testers, and an unminified web build with source maps.
  Desktop has no debug export, since Play is that.
- **Release** is what Export makes, and the only variant a player gets: shrunk, optimized, obfuscated where the platform can be, and with
  nothing of Creator left in it.

### What a release build has stripped

- **Creator's glue moves out of the game's sources.** `GameEntryPoint`, its `META-INF/services` file, and every target's reads of
  `kubriko.creator.logging`, `kubriko.creator.scene`, and `kubriko.creator.beat` (the desktop `Main.kt`, the web's `Main.kt`, Android's
  `MainActivity`, and iOS's `MainViewController`) move into a source folder (`src/creatorMain`) that the build adds only when the
  `kubriko.creator` Gradle property is set, which only Creator's init script sets. `tool-creator-api` stays in `commonMain`, since the
  words' annotations need it at compile time and leave nothing in the classes (SOURCE retention); with nothing referring to
  `CreatorEntryPoint` outside `creatorMain`, the shrinker drops it, and the check below proves it. A template upgrade; IntelliJ and plain
  Gradle builds then compile what a release has.
- **Log Blocks are removed, not just skipped:** the build generates `CreatorBuild.IS_CREATOR`, a `const val` from the `kubriko.creator`
  property (as Editions' `GameEdition` is, below), and Log Blocks generate `if (CreatorBuild.IS_CREATOR && isLoggingEnabled)`, which the
  Kotlin compiler removes with their strings on every platform, with no shrinker rule.
- **What stays:** `scene-editor-api`, since Scenes load at runtime through `EditableMetadata` (it is small, and the shrinker removes what the
  game doesn't use), and the serialization of Actor states. Neither is Creator's: a hand-written Kubriko game has them too.
- **Checked, not assumed:** after every release export, Creator looks inside the result for `com.pandulapeter.kubriko.creator` classes,
  `kubriko.creator.` strings, and a Log Block's text, and fails the export if it finds one. The integration test does the same for every
  template.

### Optimization per platform

| Platform | Release build |
|---|---|
| Desktop | Compose's release packaging with ProGuard: shrinking, optimization, and obfuscation, with the rules from `app/desktop/proguard-rules.pro` written into the project (desktop ProGuard reads no consumer rules) and the user's own from Project settings. Needs a JDK with `jmods`, which the JDK Creator downloads is. |
| Web | The Kotlin/Wasm production distribution: dead code elimination, Binaryen's optimizer, and webpack's minified JavaScript. Names are stripped rather than obfuscated, which is what Wasm offers. Exported as static files, zipped. |
| Android | R8 in full mode with `isMinifyEnabled` and `isShrinkResources`; the engine's consumer rules ship with its artifact. |
| iOS | The Kotlin/Native release framework (optimized, no debug info) in Xcode's Release configuration; Kotlin/Native has no obfuscation step. |

Shrinking breaks things only at runtime (a class kept by name, a reflective lookup in hand-written code), so **Play release build** runs the
release variant from Creator before it is exported (without the session: the console shows its output and exit code), and the export
smoke-tests it by starting it and waiting a few seconds for a crash.

## Editions

A demo and a full version, a free and a paid one, a build for an event: the same game made more than once, with some differences.

- **The beginner's way, in one module.** A template upgrade (as `GameSettings-10` was) adds editions to the build: `gradle.properties`
  lists them (`game.editions=full,demo`, the first being the default) with what differs for each (`game.edition.demo.name`,
  `.applicationIdSuffix`, so both install side by side on a phone, and `.version`), and the build reads `-Pkubriko.edition` (which
  Creator passes, and IntelliJ and plain Gradle leave out, building the default) into a generated `GameEdition` constant beside
  `GameSettings`. Blocks get a condition "the edition is", and hand-written code reads `GameEdition.current`. The constant is known at
  compile time in a release build, so the compiler drops what only another edition uses, as it drops Log Blocks
  (above), and the export check looks for it. Each edition other than the default gets a run configuration
  per target in `.run/`, so IntelliJ plays the demo too. Removing the last edition but one removes the block again as a diff.
- **Project settings → Editions:** added, renamed, reordered (the first is the default), and removed, each with its name, application
  ID suffix, version, and the Scenes it leaves out. Identity shows each value with the edition overriding it, so a demo's name is set
  where the game's is.
- **Scenes per edition.** An edition can leave Scenes and Scene folders out (`.kubriko/project.json`); its generated Scene registry
  lists only its own, a Block naming a left-out Scene is a health check warning for that edition, and its build leaves the files out
  of its resources. Whether Compose resources can be filtered per build without a module per edition is the first thing to find
  out; if they can't, a left-out Scene is only unreachable, and Project settings says so rather than promising a smaller game.
- **Editions laid out by hand, found rather than made:** a module per edition (`:app:demo:desktop`), Android product flavors, several iOS
  schemes, a Gradle property the build already reads, or IntelliJ run configurations passing one. Project settings → Entry points
  puts each into an edition (a flavor, scheme, or module whose name is an edition's starts there), so Play and Export treat it as
  they treat the generated ones, without Creator touching the build; a project with editions of both kinds is fine.
- **Playing and exporting.** Play's menu offers the edition only when there are several. Choosing one chooses every target's entry
  point together and the Scene editor's classes (a Block reading `GameEdition` previews as it plays); Export makes the editions
  chosen in one go, each named, versioned, and signed as its own identity says (Exporting games, below).
- **Checked** with unit tests over the property block (parsed exactly as the template's Gradle code parses it, as `GameSettings.of`
  is), the registry per edition, and recorded flavor models, and one end-to-end scenario on a copy of the Breakout fixture that adds a
  demo edition leaving a Scene out, builds both, and plays the demo, whose `GameEdition` Block shows.

## Exporting games

| Target | How | Signing |
|---|---|---|
| Web | The Wasm distribution task, zipped as static files | None |
| Android | APK and AAB, with the SDK the first-run setup downloads (`12-installing-creator.md`). | Keystore created with `keytool` into a signing profile (Signing, below), stored outside the project with a prominent backup reminder, passwords in the OS keychain |
| Windows | `packageExe` / `packageMsi`, on Windows only | Authenticode through `signtool`, the user's certificate |
| macOS | `packageDmg`, on macOS only | Signing and notarization with the user's Apple Developer account |
| Linux | `packageDeb` / `packageRpm`, on Linux only | None standard |
| iOS | `xcodebuild`, on macOS with Xcode only | The user's Apple Developer account |

Desktop installers build only for the host OS; an optional generated GitHub Actions workflow builds all three (as this repository does for the
Showcase). Every export is the release variant (above), named and versioned from Project settings → Identity, and signed with the
signing profile the project names (Signing, below); keystores and certificates stay outside the project. A project with editions
(Editions, above) exports the ones chosen in one go, each from its own entry points, with its own name, version, and
application ID, and the check of what a release has stripped also looks for what only another edition uses. The desktop
installers are named after the game with what Windows' and macOS's file names refuse turned into spaces (template
version 15); a Linux package's name has rules of its own (lowercase, no spaces), which the Linux export works out.

## Project settings

New sections of the Project settings dialog (`ProjectSettingsDialog`), beside its other pages:

- **Release:** whether release builds are obfuscated (on by default), and extra shrinker rules for hand-written code, both read by the
  build (above).
- **Icons:** one square source image, from which every platform's icon is generated (Android adaptive, `.icns`, `.ico`, PNG sizes, and
  the web favicon), written where each platform's build reads it.
- **Signing:** which signing profile each target uses, from the profiles on this machine (below).
- **Identity:** raising the version number with each release export, offered in the export dialog.
- **The AI:** the guide describes where Release and Icons are kept. Signing is never in the project's files, since it is secret.

### Signing

Signing secrets never go into the project: it is committed, and often public. Creator keeps per-machine signing profiles in its
settings folder (keystore path, alias, certificate name, and Apple team ID), with every password in the system's keychain, and the
project only names a profile in `.kubriko/local/`. Project settings → Signing picks or creates a profile; a project whose profile isn't
on this machine (a fresh clone, a teammate) asks for one at its first release export instead of failing. An Android keystore is
created with `keytool`, with a prominent reminder to back it up.

## Play on an iOS device

Built for the device with the signing profile's team, installed and started with `xcrun devicectl`, and its output streamed to the
console. iOS devices are `PlayTarget.Kind.IOS` too (by an `ios-device:` ID), with a source of places and a start in `TargetPlayers`,
which `WorkspaceController.play` runs through `SessionController.playElsewhere`, as `IosSimulatorPlayer` does. The session reaches a device over the network, through the WebSocket variant of
`10-debugger.md` → Other targets. A device without a
profile that allows it says what is missing rather than failing in Xcode's words. `devicectl` runs through `ToolProcesses`, as `adb`,
`emulator`, `simctl`, and `xcodebuild` do, with `FakeToolProcesses` replaying recorded outputs, so the device list, the state of each
launch, and every failure (no profile, install refused, and a crash) are unit tested.

## All of Tesselar's development

The last check of `11-tesselar.md`, here since it needs everything up to the exports.

Repeated until it passes: an agent does each of these on Tesselar (`~/Projects/Tesselar`) through Creator alone (its UI and its
assistant's tools, headlessly), and anything that sends it to another tool becomes an item of the plan file it belongs to,
done before the check runs again.

- A new species, from its model and animations to its behavior and where the region places it.
- A new side story with its cast, conversations, and beats, tried from each beat, with its rehearsals.
- A change to how something is drawn (a shader's look, the grass, a light), tuned while the game plays.
- A change to a mechanic behind a word (the path search, the car's handling), with its unit tests and a measurement.
- A new settings entry in its Compose UI, with its strings.
- A region painted and populated, and a model's variation added.
- A Kubriko version raise through its version catalog.
- The tests run, a failure read and fixed, the change committed on a branch, pushed, and merged.
- The game played on the desktop, the web, an Android emulator, and an iOS simulator, with a problem found on one of them
  looked into through the debugger.
- Release builds exported for every target.

## Order

Release and its build variant first, then what a release build has stripped, Editions, Signing, Icons, the exports target by
target (web, desktop, Android, then iOS), Play on an iOS device, and the generated GitHub Actions workflow, which also runs the
rehearsals, then the check of all of Tesselar's development last.
