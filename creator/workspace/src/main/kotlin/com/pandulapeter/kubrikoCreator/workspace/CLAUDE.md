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
- Builds, git commands, and a turn's Undo wait for the writes too (`awaitWrites`): while one fails, builds go ahead with a
  console warning naming what isn't saved, and the others are refused. A build waits for the change being made first
  (`CommandExecutor.betweenChanges`), or it would compile a rename that reached the types but not every Scene.
- `ProjectChanges` is the one table routing changes, Creator's own and the watcher's. The watcher's walk is the only
  periodic one: after Creator's own writes, and for a snapshot taken before one (`OwnWrites.generation`), the project is
  walked, since the watcher never reports that write.
- What the center shows is one `WorkspaceSelection`, changed only through `SelectionController`. Going to a place in it
  is the controller's `revealed`, set with the selection and forgotten once anything else is shown, so it never lights
  up again later. It opens where it was left (`LastPlace`), but never in place of what was shown before the project was
  read, and `close()` stops following it before the Scene is disposed of, which would be kept as nothing. A Scene runs
  the project's code, so one Creator was killed on before it was shown for a while (a hang), or that kept throwing until
  Creator gave up, isn't opened by itself again; closing the project keeps it as any other place. The open side panel is kept apart
  (`LastPanel`).
- The Game map is computed once per burst of changes, off the main thread, and only while shown (`GameMapState`); its
  findings are the editors' (`ProjectHealth`), worked out once for both.

- An editor that applies what the user does a moment later (a page typed into, a name, a nudge) is an `OpenEdit` of
  `SelectionController.openEdits` while it is on the screen: saving as it leaves the composition is too late, since a
  closing project takes no more commands by then. `close()` commits them first, and `leaving` waits for them. A build waits for those holding what it
  compiles (`saveForBuild`), so the code editor's unsaved file is never left out of what is played.

## Builds

- **Opening never waits for Gradle.** The workspace builds the classpath and loads the project's classes right away,
  then compiles one generated file (`CreatorTaskRunner.warmUpCompiler`), since Kotlin's compile daemon starts only when
  something needs compiling. The warm-up is silent and never a failed build.
- **One build at a time:** builds never overlap, a play session's among them (`ProjectBuilds.holding`), since a
  second would need a daemon of its own; a cancelled build returns only once Gradle stopped it, or didn't within
  30 seconds, as the console then says. Whoever holds the change lock never waits for a build: a hold compares the
  files, which takes that lock.
- **Whatever runs the project's code goes through `ProjectBuilds.buildAndRun`:** one hold compares with what the user
  allowed (`RunPermission.isGiven`), since building runs the build files, builds, compares again, and runs or reads what
  was built, until nothing changes it any more (the game is up, the reload is over, the web copy is served, the Scene's
  classes are read), so that no other build slips code in between. The user is asked (`RunPermission.ask`) with the
  builds free, after which it is all done again. `buildOnly` is for a build nothing runs of, an agent's own included.
  What an agent does to the build files while a build runs can't be asked about, so it is said after it
  (`BuildHold.reportBuildChanges`).
- **What the project starts** (`EntryPointChoice`) is one entry point of each kind, which Gradle names (`EntryPointFinder`), so
  a project laid out by hand is read as it is: a player asks its build hold for the one of its kind and never assumes where
  the template has it. A game started from another one (`start_game`'s `entryPoint`) keeps to it until it ends: its changes are
  built, and it is started again, from there. This computer's choice comes before the project's default (`EntryPointSettings`), which also says which are
  tools where the build suggests it wrong. The desktop one's module is what every build, play session, and Scene class comes from. A changed
  build file asks Gradle for them again before the next build rather than at once, since that configures the whole build, so
  what turns the template's own platforms on in Play's menu is its files (`TargetPlayers`).

## Playing

- What plays the game is wired in `WorkspacePlaying`: a new way of playing, or of looking into a game that plays, goes
  there rather than into the controller. The gate stays in the controller, since the Scene editor shares it.
- Where to play (`PlayTargetChoice`) and which entry points are this computer's choices (`.kubriko/local/`).
- **The web** (`WebPlayer`) builds the development distribution rather than running webpack's dev server, which would
  hold a Gradle daemon while the game is open, and serves a copy of it (`WebGameCopies`), so that a build that may not
  run yet reaches no page. Only the files that changed are copied, told by size and time. The browser's console isn't
  Creator's, so the console says where the game and its logs are. `-Dkubriko.creator.browser=none` keeps the browser
  closed.
- **Running what an agent changed** waits for the user (`RunGate` on `RunApprovals`): the Scene editor, the desktop
  game's Hot Reload, and the web game load no code an agent changed until the user plays, reloads the Scene, updates the
  game from the console, or answers a request of `start_game` or `play`. The Scene's Reload and the game's update
  approve the files as they are when asked for, and Play as they are when its turn to build comes, since it says to play
  what is there. What an agent changes during that build is asked about for an agent's run, and holds the rest until the
  user allows it. What the user changes while no agent works never counts: nothing is compared unless an agent may have
  changed something (`RunApprovals.mustCompare`). When the gate opens, all load what waited. Where a change can't be
  told, the console says that rather than that something changed.
- **What the game's code never asks for is said** (`PlaySwitchReport`, `PlaySwitches`): Play from a Scene or a beat and the Log
  Blocks work through switches of the generated wiring that an entry point sets, which only the template's are sure to.
- **A game the user started never fails because an agent wrote something** (`HeldGameStart`), nor does a restart that
  takes a change in: it waits in a bar under the toolbar until the user plays it anyway, now or once no agent works, or
  stops it, or nothing is left to allow. A game holding a change (`HeldGameChange`) says so only in the console, since
  that recurs while an agent works.
- **A game that plays goes on until the one replacing it may start** (`SessionController.takeTurn`), and plays on if
  that never happens. A desktop game with Hot Reload loads what it runs from copies the play build makes again, so the
  next one is compiled and compared first (`GameBuilds.compile`), and only then ends it and is built to play. A game
  that restarts for a change starts within the hold that built it (`GivenHold`).
- The Actors' states are drawn by the game (`ShownStates` tells it as it comes up), so only on the desktop, whose session
  takes commands. A project too old to tell them says so in the console rather than showing nothing.
- **Android:** an emulator is named by its virtual device, since its serial changes with every start, and started
  detached, writing to a file rather than a pipe, so it outlives the game and Creator. The console shows what the app's
  process prints and its errors (`logcat --pid`), never the rest of the device's log. A change while it plays reaches it
  the next time it is played.
- **iOS simulators** are listed only once the iOS target is on and the Mac has Xcode. Xcode's build waits for the writes
  and holds the build lock (`ProjectBuilds.holding`), since its build phase runs Gradle on the same
  project. The Simulator app shows the game, or DeviceHub, which takes its place in Xcode 27.
- The switches are launch arguments, which `NSUserDefaults` reads as property lists, so a Scene's name is quoted.
  `simctl launch --console-pty` runs inside `script`, since `simctl` itself holds back what it prints into a pipe, and
  names the app's process sometimes after its first lines, so those are held until then.
- **New simulators** (`IosSimulatorSetup`): only iPhones and iPads an installed iOS version runs are offered, the newest
  first by the oldest version they run, since `simctl`'s own order changes and the iPod touch calls itself an iPhone. A
  name any simulator has is refused, since Play's menu would show two alike, and the new one is chosen before Play's
  places are looked for again, so whichever look ends last keeps it.
- **The console keeps plain text** (`ConsoleEntryTexts`): escape sequences are left out, and so is the middle of a very long
  text as it is added, since the console lays every entry out whole. An action's own copy for the AI keeps more of it.
  Everything the AI reads of the console goes through a `ConsoleExcerpt`, which bounds it in total.
- **Logs:** Kubriko's `Logger` entries reach Creator only through the desktop's session, so a Log Block also prints
  (`[source] message`, on one line), as the Scene loader does its failures, for `PrintedLogs` to read back. The print is
  generated into each Block rather than `KubrikoWiring`, which a project that changed it by hand would lack.
- A project without `.kubriko/project.json` has no types until it is opened again with one, whoever wrote it: `OptInOffer`
  looks for it with every change of the project's files, and the screen opens the project again once it is there.
