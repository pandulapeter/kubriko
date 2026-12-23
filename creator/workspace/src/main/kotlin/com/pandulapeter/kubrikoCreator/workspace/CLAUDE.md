<!--
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# workspace

The open project: `WorkspaceController` wires its collaborators, each of which is tested on its own;
`WorkspaceControllerTest` keeps only cases about the wiring between them.

## Life and changes

- Each workspace, its session server, and its watcher run in a scope of their own, a child of the app's. `close()`
  (`WorkspaceClosing`) goes in this order: the changes already requested are made and new ones refused, so a type change
  is in memory before the writes are awaited; the game stops and every process it started is gone
  (`CLOSE_GAME_TIMEOUT_IN_MILLISECONDS`, as long as `GameProcess` can take); the pending writes are done (this
  computer's choices too, `LatestValueSaver`), a failed one getting up to 10 seconds of retries; only then is
  the scope cancelled and the project's lock released; and the Gradle connection is closed last, since a stuck build can
  hold it up for longer than reopening the project waits, which has to find the lock free. Opening a project waits for the previous one to close, and an opening that fails or is
  cancelled closes what it started.
- While the project's folder is gone (`ProjectFolderPresence`), every change is refused and nothing regenerates;
  closing doesn't wait for the writes, which can't land, and a folder that comes back gets them at once.
- Builds and git commands wait for the writes too (`awaitWrites`): while one fails, git commands are refused and builds
  go ahead with a console warning naming what isn't saved.
- `ProjectChanges` is the one table routing changes, Creator's own and the watcher's. The watcher's walk is the only
  periodic one: after Creator's own writes, and for a snapshot taken before one (`OwnWrites.generation`), the project is
  walked, since the watcher never reports that write.
- What the center shows is one `WorkspaceSelection`, changed only through `SelectionController`. Going to a place in it
  is the controller's `revealed`, set with the selection and forgotten once anything else is shown, so it never lights
  up again later. It opens where it was left (`LastPlace`), but never in place of what was shown before the project was
  read, and `close()` stops following it before the Scene is disposed of, which would be kept as nothing. A
  Scene runs the project's code, so one that Creator never got to show for a while isn't opened by itself again.
- The Game map is computed once per burst of changes, off the main thread, and only while shown (`GameMapState`); its
  findings are the editors' (`ProjectHealth`), worked out once for both.

- An editor that applies what the user does a moment later (a page typed into, a name, a nudge) is an `OpenEdit` of
  `SelectionController.openEdits` while it is on the screen: saving as it leaves the composition is too late, since a
  closing project takes no more commands by then. `close()` commits them first, and `leaving` waits for them.

## Builds

- **Opening never waits for Gradle.** The workspace builds the classpath and loads the project's classes right away,
  then compiles one generated file (`CreatorTaskRunner.warmUpCompiler`), since Kotlin's compile daemon starts only when
  something needs compiling. The warm-up is silent and never a failed build.
- **One build at a time:** builds never overlap, a play session's among them (`CreatorTaskRunner.buildLock`), since a
  second would need a daemon of its own; a cancelled build returns only once Gradle stopped it, or didn't within
  30 seconds, as the console then says.
- **The game's module** (`GameModuleChoice`) is the desktop module every build, play session, and Scene class comes
  from. A changed build file asks Gradle for the modules again before the next build rather than at once, since that
  configures the whole build.

## Playing

- What plays the game is wired in `WorkspacePlaying`: a new way of playing, or of looking into a game that plays, goes
  there rather than into the controller. The gate stays in the controller, since the Scene editor shares it.
- Where to play (`PlayTargetChoice`) and the module are this computer's choices (`.kubriko/local/`).
- **The web** (`WebPlayer`) builds the development distribution rather than running webpack's dev server, which would
  hold a Gradle daemon while the game is open. The browser's console isn't Creator's, so the console says where the game
  and its logs are. `-Dkubriko.creator.browser=none` keeps the browser closed.
- **Running what an agent changed** waits for the user (`RunGate` on `RunApprovals`): the Scene editor, the desktop
  game's Hot Reload, and the web game load no code an agent changed until the user plays, reloads the Scene, updates the
  game from the console, or answers a request of `start_game` or `play`; each of those approves the files as they are
  before it builds, and what an agent changed during the build of either is asked about before the game runs
  (`mayStart`). When the gate opens, all load what waited. A game holding a change (`HeldGameChange`) is updated with it
  once allowed, even while a turn still runs, as long as no agent changed anything after that, the build of the change
  included: what was allowed is the files as they were.
- **Android:** an emulator is named by its virtual device, since its serial changes with every start, and started
  detached, writing to a file rather than a pipe, so it outlives the game and Creator. The console shows what the app's
  process prints and its errors (`logcat --pid`), never the rest of the device's log. A change while it plays reaches it
  the next time it is played.
- **iOS simulators** are listed only once the iOS target is on and the Mac has Xcode. Xcode's build waits for the writes
  and holds the build lock (`CreatorTaskRunner.runOutside`), since its build phase runs Gradle on the same
  project. The Simulator app shows the game, or DeviceHub, which takes its place in Xcode 27.
- The switches are launch arguments, which `NSUserDefaults` reads as property lists, so a Scene's name is quoted.
  `simctl launch --console-pty` runs inside `script`, since `simctl` itself holds back what it prints into a pipe, and
  names the app's process sometimes after its first lines, so those are held until then.
- **New simulators** (`IosSimulatorSetup`): only iPhones and iPads an installed iOS version runs are offered, the newest
  first by the oldest version they run, since `simctl`'s own order changes and the iPod touch calls itself an iPhone. A
  name any simulator has is refused, since Play's menu would show two alike, and the new one is chosen before Play's
  places are looked for again, so whichever look ends last keeps it.
- **Logs:** Kubriko's `Logger` entries reach Creator only through the desktop's session, so a Log Block also prints
  (`[source] message`, on one line), as the Scene loader does its failures, for `PrintedLogs` to read back. The print is
  generated into each Block rather than `KubrikoWiring`, which a project that changed it by hand would lack.
