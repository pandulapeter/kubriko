<!--
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# creator (Kubriko Creator)

A standalone desktop app for making Kubriko games without IntelliJ, inspired by GameMaker 6.1: Actor types and Manager
types are built from Events and Blocks and generated into plain Kotlin, Actors are placed in Scenes, and the game is
played with one click. This file holds what applies across Creator. Every package with Kotlin files has a `CLAUDE.md` of
its own with the rules about its code: read the one of each package you change (Claude Code loads it with the folder).
What is planned lives in `plan/` (start with `plan/README.md`).

## Running and testing

- `./gradlew :creator:run` publishes this repository's libraries first, as `<library.version>-creator`, and projects use
  them (`foundation/CLAUDE.md`). It opens a window, so an agent never runs it on the user's computer.
- `./gradlew :creator:allTests` runs every module's unit tests (also on Windows and Linux in `Tests`), and
  `:creator:<module>:test --tests …` one module's. Every landing runs the whole suite, not only the tests you
  touched: tests elsewhere catch leaks and races (a server left running, an exception escaping a scope), and Windows
  paths differ (write expected paths with `File`, not `/`). Line breaks don't: `.gitattributes` checks every file but `.bat` and `.cmd` ones out
  with `\n` on Windows too, so a test of Windows line breaks writes `\r\n` as a literal.
- Unit tests never see the user's settings folder: the build gives each module's test task one of its own under its
  build folder, emptied before every run (`useOwnCreatorSettingsDirectory`, for the app's tests too).
- Opt-in tests are skipped without their switch. Each kind is described beside it: the template builds and the web game
  (`template/src/test/.../template`, and the Village's in `commands`), the end-to-end checks
  (`src/test/.../endToEnd`), the benchmarks (`src/test/.../benchmark`), and the real Claude Agent
  (`ai/src/test/.../ai/assistant`). `KUBRIKO_STRESS=1` gives `RandomWindowTest` more seeds, as the nightly stress job does.
- Controllers are tested against the shared fakes, file code against real temporary folders, git against real temporary
  repositories, and sockets, the MCP server, and shell commands for real on localhost. Tests on real threads use
  `testing/blockingTest`, and assert that nothing happened only after `awaitIdle` on the dispatchers they gave the code
  under test, never after a fixed delay. A fake of an interface with a real implementation runs the same contract test
  as the real one (`GitRepositoryContract`).
- Test helpers other modules share live in a module's `src/testFixtures`, reached through
  `testImplementation(testFixtures(projects.creator.<module>))`; the Creator-independent ones are foundation's.
- UI is checked offscreen, through snapshots every new UI gets (`ui-components/CLAUDE.md`). Nothing is handed to the
  user as a check, and no list of checks is kept for a person: what needs hardware or an account no agent has is covered
  as far as unit tests and recorded outputs reach. An end-to-end scenario is added only for what unit tests and
  snapshots can't reach.

## Modules

Creator is split into Gradle modules, lowest first:

- `:creator:foundation` (`foundation`, `console`): files, the settings folder, typed texts, and console entries.
- `:creator:ui-components` (`ui.components`, `ui.theme`): the shared components and theme.
- `:creator:core` (`actors`, `code`, `project`, `scenes`, `screenplay`, `sprites`, `myBlocks`, `schema`): the model, code generation, and
  project files, with no Tooling API, JGit, Ktor, MCP, ACP, or engine dependency.
- `:creator:gradle-session` (`gradle`, `session`, `runConfigurations`): Gradle and game sessions.
- `:creator:git` (`git`): version control through JGit, which stays out of its API.
- `:creator:template` (`template`): project templates and upgrades.
- `:creator:commands` (`commands`, `context`): the commands and the AI's context.
- `:creator:ai` (`ai`, `mcp`): the MCP server and the in-app assistant.
- `:creator:scene-runtime` (`sceneRuntime`): the Scene editor's live preview, the only Creator module that runs the
  engine.
- `:creator:workspace` (`workspace`): the open project, `WorkspaceController` and its collaborators.
- `:creator`, the app (the root package, `ui`, `settings`, `recent`, `window`): the UI, settings, and window.

Beside them, `:creator:fixture-every-block` compiles the code generated for `EveryBlockTypes` (core's test fixtures,
written by `FixtureProjectWriter`) against this repository's engine and plugins, so every `:creator:allTests` builds
every Block's code, which `ProjectTemplateIntegrationTest` otherwise does only nightly. Its types put every Block into
every Event, so they are compiled, never played: its game spawns Actors without end. Nothing depends on it.
`:creator:fixture-playable` compiles `PlayableTypes` the same way, a project of types made to be played, each subject's
in an object of its own, and only `:creator:scene-runtime`'s tests depend on it: they tick its classes on the game test
kit (`scene-runtime/src/test/.../sceneRuntime/played`), which is where generated code is run rather than read.
`:creator:fixture-village` compiles the Village for the same tests, a small game using gameplay in words together, which
`VillageFixture` makes of an empty project with the commands the UI applies: a feature of games is added to it there. It
is also built as a real project nightly (`VillageBuildIntegrationTest`) and played in Creator (`endToEnd`'s
`VillageTest`).

A module depends only on lower ones, and `PackageLayeringTest` keeps each file in its module's layer, gives every new
package a layer, and catches an upward import inside one module. What another module uses is `public` under the explicit
API mode of `kubriko-creator-module`, the rest `internal`. Each module with resources has its own `strings.xml`,
`packageOfResClass`, and `StringResourcesTest`.

## Definition of done

Besides its tests passing, a change:

- Reuses the shared building blocks instead of writing its own: the files' and threads' in
  `foundation/.../foundation/CLAUDE.md`, `withEachLineBreakOf` for every text it edits that someone may have written,
  `withLineBreaksOf` for a file it writes whole, and `ProjectTree.walk` (or its `walkWithStamps`) for every walk through a
  project, the UI's in the app's `src/main/.../kubrikoCreator/CLAUDE.md`, and in command tests `CommandTesting.kt`.
- Has its unhappy paths designed: what happens when it throws, when it is cancelled, when it is called again while the
  first call runs, when a file has Windows line breaks, and when its file changes outside Creator.
- Plays what it generates: a Block, condition, value, or Event whose code does something over frames lands with a test
  that runs it (`scene-runtime/src/test/.../sceneRuntime/played`), as it lands with its golden text.
- Does no blocking I/O on the main thread, and lets no long-lived loop (a watcher, a server, a reader of a process's
  output) die on one exception.
- Tests against literals or the real implementation, never a copy of the code under test; a test that needs a network, a
  tool, or a switch skips itself with `Assume` rather than returning early.
- Adds to a `CLAUDE.md` only the rule or the why it introduces, in the package it is about; a new package gets one
  (`PackageLayeringTest` fails without it).
- Has landed (`.githooks/land`, whose readers check it against this list) before the next plan item starts.

## Principles

1. **Plain files, plain Gradle.** Nothing the build needs lives in editor-private files; deleting `.kubriko/` never
   breaks a build, it only turns block-built Actor types into ordinary code.
2. **Creator never rewrites code it didn't generate,** and stops updating generated code that was changed by hand.
3. **Every change outside Creator-owned files is shown as a diff and confirmed** (who owns which file is in
   `core/.../project/CLAUDE.md`).
4. **No engine changes for editor convenience**; editor-only runtime needs go into opt-in modules.
5. **The AI works on the project's files, as an agent in an IDE does.** Behavior is built from Blocks, so the user can read
   and change it, and Kotlin is for what Blocks can't do or when the user asks for code. What a turn leaves wrong is found
   by `check_project` and handed back to it, and one Undo puts every file the turn changed back.
6. **Nothing relevant to the project is hidden.** No simplified mode, and no switch that takes Kotlin files, Kotlin
   Blocks, or build output out of reach; making everything intuitive is the job, never hiding it.
7. **Creator stays on Kubriko's side.** A game's UI beyond its Manager types' texts is Compose, which is Kotlin, the
   user's own: a Manager type shows a hand-written Composable rather than a UI built from Blocks, since a real game's UI
   (Tesselar's theme, pause menu, settings panels, and platform effects) can't be built from them and would only be
   outgrown into code. Texts grow by what the demo games show every small game needs, one specific thing at a time.

## Everywhere

- **Every change the UI makes to a project is a command** (`commands/`), so undo and redo have one path, and every new
  editor feature lands with its command and tests. What it adds to the project's files is described where it is
  defined (`@Description`), which is all the AI needs to use it; a tool is only for what files can't do.
- Workspace state (the `CommandExecutor`, `BlockTypesController`, `SceneEditingController`) is confined to the main
  thread; background work hands its results back there.
- **Until Creator's first release there is one project format and no support for older ones**
  (`core/.../project/CLAUDE.md`).
- **The AI features have one switch:** every new AI surface reads `LocalIsAiEnabled` (or `isAiEnabled`) and joins
  `AiFeaturesOffTest`.

## Library side

What Creator needs from the libraries reaches projects only through a Kubriko release, since projects resolve Kubriko
from Maven Central and opted-in ones use Creator's own version, so a Creator release follows each Kubriko release that
changes its library side. Nothing goes into a published artifact before the Creator feature that uses it exists, and
library changes Creator needs follow the public API rules in the root `CLAUDE.md`.
