<!--
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# template

New projects, template upgrades, and the game's targets.

- **Template upgrades** (`template/ProjectUpgrader`): template files belong to the user, so an upgrade is shown as a
  diff, offers to commit first, and applies only to a file that still looks like the template's; others are listed with
  what to add by hand, and a file that already has the change counts as done. It applies exactly the diff that was shown,
  all files or none. A change's `after` is null for a file it deletes. A new template version is a `TemplateStep` per file it changes, added to `TemplateSteps.FILES`; the version
  number follows from them. A step using what only a newer Kubriko has says so (`isPossible`): until the project is on
  that one, the step is neither offered nor recorded as done.
- Template version 5's `KubrikoWiring.isLoggingEnabled` is set by a property only the play session sets, so Log Blocks
  cost nothing in a released game.
- A project is never moved to a Kubriko version that can't be downloaded from where it looks (`KubrikoAvailability`),
  which a Creator started without its libraries would otherwise do to every project it opens: it keeps its version, the
  console says why, and a new project isn't created at all.
- **New projects:** the name is the game's, shown to players, so it may hold any letters; `ProjectNaming` folds what
  goes into paths, Gradle, and code to a to z, and keeps it off the names Windows keeps for devices (`con`), which no
  folder there can have. The desktop installers and app are named after it with what file names refuse on Windows or
  macOS (`:`, `/`) turned into spaces, since the name may change to anything later.
- A creation that fails removes what it wrote and comes back to the form as filled in (`AppScreen.NewProject.form`, not
  the request, which drops the template behind an idea). `CreationFailure` tells the causes by class name, since the
  Gradle daemon's reach the Tooling API as placeholders, and blames a folder only when a path names it.
- A location Creator may not write in (`Files.isWritable`, which reads Windows' access lists) is refused before anything
  is written, and Maven Central answering with an error is told apart from no network.
- What a creation is doing (`CreationProgress`) is reported from whichever thread does it, Gradle's own included, and
  may still come after the creation was cancelled.
- Cancelling a creation interrupts its thread (`runInterruptible`, so `ProjectCreator` stays a plain blocking call) and
  waits for Gradle to stop, at most 30 seconds, so one that never confirms can't hold everything after it. The next
  opening or creation waits for the cleanup without a time limit, since it may remove where that one writes; quitting
  waits within its own. A project finished just as it was cancelled is removed too, a folder that was there before kept.
- **Opting a project in** (`ProjectOptIn`): a project made without Creator gets `.kubriko/project.json` with
  `templateVersion` 0 (no template file to upgrade), the template's `GameEntryPoint.kt` and `GameSerialization.kt`, and the
  generated Managers in the `Kubriko.newInstance` call the user chose, before the game's own, since of two Managers of a
  class Kubriko keeps the later one, which the game may have handed to others. What the build can't be told to do safely is
  a step by hand (`OptInStep`), and what would leave a project that can't work is refused (`OptInProblem`). The libraries
  follow when the project is opened again, as any opted-in one's do.
- **Targets** (`GameTargets`): `set_target` makes only the change whose `changeId` was shown, and its undo turns the
  target back only when that restores every file exactly (`isReversible`), since turning off drops whole blocks with
  what the user added to them; otherwise it clears the history.
- Only the template's shape is edited, a file that lost it is left to the user, turning a target off leaves its files,
  and a catalog entry goes only if it is still as turning Android on added it and nothing uses it. The desktop is always
  on.
- Android is a library target of the game's module plus an `androidApp` module, since the Android Gradle plugin's
  application plugin can't share a module with Kotlin Multiplatform; turning it on writes `sdk.dir` into
  `local.properties` when nothing else names it. iOS is a framework the Xcode project in `iosApp/` builds through
  Gradle; the game's name and version reach the app through a plist the last build phase copies in, but the bundle ID is
  read before any phase runs, so Creator keeps the `.xcconfig` line.
- `:publishCreatorLibraries` publishes the Android libraries everywhere and the iOS ones only on a Mac, the one host
  that builds them.
- **Entry points:** the web, Android, and iOS ones read Play from this Scene or beat and the Log Blocks switch only in debug
  builds (`PlaySwitchesUpgrade`); the web has none, so it reads them only on a page served from a loopback host.
- Compose for Web draws no text when the browser's language isn't a language tag (`en-US@posix`), so the web `Main.kt`
  hands it the languages without such a modifier first (`WebLocaleUpgrade`).
- Every entry point calls `Game()` without sizing it (`GameSizeUpgrade`), since a size keeps a fixed aspect ratio from
  letterboxing.
