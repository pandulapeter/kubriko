<!--
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# session

Starts the game and talks to it, through the init script that adds Creator's tasks to a project without touching it.

- Every build's arguments come from `SessionInitScript.gradleArguments`, and the script and the classpath file keep
  stable paths, since Gradle reuses a configuration cache only for the same init scripts and `-P` values; the script
  works with the configuration cache. The classpath lists the folders the module's jar is packed from in place of the
  jar, so the jar isn't packed, and the versions its runtime classpath resolved (`library.` lines).
- **Playing** builds the classpath into a file of its own (`SessionInitScript.playClasspathFileOf`), so the Scene
  editor's builds don't touch it, and Creator starts the game process itself (`GameProcess`), so no Gradle daemon is
  held while the game runs. The classpath goes through an `@argfile`, since Windows caps a command line at 32,767
  characters, and the game runs from a copy of the class files, since the Scene editor rebuilds them meanwhile. The copies
  a crashed Creator left are deleted by the next game of the project and by the next Creator as it starts, except a
  copy whose game still runs: a killed Creator's shutdown hook never runs, so its game plays on, and its copy names the
  game's process (`ProcessFolders.keepWhileRunning`). A build
  without `launch.` lines (its `run` task has no main class) fails to play: no Gradle task could run such a game either.
- **What a game runs is what was built when it started:** the copies are made before its process starts, so before it
  says Hello, and Hot Reload's own copies (`build/run/`) change only with a reload and the next play build, which
  deletes and copies them again and so never runs while such a game plays. Resources are read where they are, so they
  aren't covered.
- The game prints in UTF-8, which Creator reads, whatever the system's encoding and the `run` task's arguments are
  (`GameLaunch.command`).
- What a process prints is read through `readLinesUntilExit`, never by waiting for the end of its output, which a helper
  it leaves running holds open.
- A reload's Gradle run compiles none of the game's code (the init script's `reload` mode): the build before it made all
  that Hot Reload hands to the game, which is whatever class files changed since the last reload, so no other build may
  run in between. It still configures the project, so build scripts, `buildSrc`, and included builds are compiled and
  run as they are by then: one an agent changed since the last comparison is only said afterwards
  (`BuildHold.reportBuildChanges`).
- A reload applies only code: a changed superclass, interface, instance field, or a class with static state restarts the
  game from the same Scene (`ClassShape`). A game waits for the one before it to end, since Hot Reload's pid file is
  shared.
- **The session** (`tool-creator-session`) runs at the project's Kubriko version and reports to `SessionServer` (which
  takes only the first connection that says Hello after each launch): a session of any version runs, and a command it is
  too old for is refused (`SessionController.request` takes the version a command needs and answers
  `GameAnswer.Unsupported`, which the game commands reject with `error_game_unsupported`).
- A game or agent Creator starts joins `LiveGameProcesses`, whose shutdown hook ends it however the JVM exits.
