<!--
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Rehearsals

A game made in Creator is checked by automated tests the way Creator itself is: small Kotlin tests that play a Scene for a few
seconds of game time, press keys, and check what the Actors did. Creator tells the game as a film, so they are its **rehearsals**: a
Scene played through before the show, to see that the cast does what the screenplay says. Most are written and kept up to date by the
AI, since that is where a beginner gets them for free, but each is a plain Kotlin test in the project's own test folders, so it runs in
IntelliJ, in `./gradlew`, and on CI exactly as Creator runs it.

Rehearsals are Kotlin, not Blocks: someone who never writes one still reads it, runs it, and sees what failed in plain words, and the
assistant does the writing. What matters is the integration: Creator finds the tests a project already has, shows them next to what
they rehearse, runs them with one click, and tells the user and the AI what broke.

Every test is a rehearsal, whether Creator wrote it or not: a project's existing JUnit tests show and run as rehearsals too. The word
is Creator's, in the UI and in what the AI reads (tool names, results, the system prompt, which says a rehearsal is a Kotlin test);
files, folders, Gradle tasks, and the library keep the usual test names, since that is what IntelliJ and Gradle show.

What exists to build on: `ProjectModules` and `DesktopModules` (the project's modules, from the files and from Gradle's `GradleProject`
model), `ProjectTree.walk`, the build lock and arguments every build shares (`classpathBuildLock`, `SessionInitScript.gradleArguments`),
`KotlinIdentifiers` for renames, the health checks, `WriteDescriptionButton`'s way of sending a prompt to the shown conversation,
Keep and Undo for a turn's changes (`TurnChangesCard`), the AI activity settings (`LocalAiActivitySettings`), and, in the library,
`TickSource.manual()` and what `:tools:test-fixtures` already does for this repository's own tests (a manual-tick instance,
`awaitProcessed`).

It comes before Tesselar's gameplay moves into Creator (`08-tesselar-gameplay.md`), since each behavior moved is pinned by a
rehearsal first.

## Finding the tests a project has

The priority, since every existing project (Tesselar has about seventy test files across eight modules, in `src/commonTest`,
`src/desktopTest`, and plain `src/test` folders) should show its rehearsals the moment it opens, opted in or not, before Creator writes a single one.

- **From the files first** (`rehearsals/ProjectRehearsals`, a new package of `:creator:core`, so `PackageLayeringTest` gives it a
  layer): every module's test source folders, found without Gradle, so opening never waits: Kotlin Multiplatform's
  `src/<sourceSet>Test/kotlin` (`commonTest`, `desktopTest`, `jvmTest`, `wasmJsTest`, `iosTest`, `androidUnitTest`,
  `androidInstrumentedTest`, and the rest), and plain JVM and Android modules' `src/test` and `src/androidTest`, Kotlin and Java alike.
  Every module counts, not only the ones that use Kubriko (`ProjectModules`), since a game's model module is often where its tests are.
- **From Gradle second:** the `GradleProject` model `DesktopModules` already fetches names each module's test tasks (`desktopTest`,
  `jvmTest`, `test`, `testDebugUnitTest`, `wasmJsBrowserTest`, `iosSimulatorArm64Test`, …), which decide what can run and where. A
  source folder a build file sets itself (`kotlin.srcDir`) comes from the session init script, which already reads the Kotlin
  extension, once a project is found to need it. Asked in the background after opening and again before the next run once a build
  file or the settings file changes, as the game's modules are; the result is kept in `.kubriko/local/rehearsals.json`, so the next
  opening shows the same list at once.
- **The tests in a file:** a light scanner (no compiler, like `KotlinIdentifiers`): the package, the classes, and their test
  functions, for kotlin.test, JUnit 4 and 5 (`@Test`, `@ParameterizedTest`, `@Ignore`, `@Disabled`, nested classes), and Kotest's
  usual spec styles (`test("…")`, `"…" { }`, `should("…")`). Names are shown as written when they are backticked sentences and split
  into words when they are camelCase (`ballBouncesOffTheWall` → "Ball bounces off the wall"). A file the scanner can't read is still
  listed and runs as a whole; a test it misses still shows up in the results of a run, which add it to the list.
- **What each rehearsal touches:** the Actor types, Manager types, and Scenes a test file names (by the identifiers rename already
  follows, and Scene names in string literals), so a type shows its rehearsals and a change to a type knows which ones to run.
- **Watched** like every other source: a test file changed outside Creator shows within a second.
- **Unit tests** over real temporary folders laid out like Tesselar, the Showcase's `examples/`, a plain Android app, and the template;
  the scanner over files in every supported style, each with what it must not take for a test (a `@Test` in a comment or a string,
  a helper function in a test class); `GradleProject` models recorded from those projects.

## Running them

Anything with a JVM test task runs from the start (`desktopTest`, `jvmTest`, `test`, and Android's `testDebugUnitTest`), which is
nearly every test a game has; the web's and iOS's test tasks and Android's instrumented tests are listed, marked as not run by Creator
yet, and come later (below).

- **Gradle's own test launcher** (the Tooling API's `TestLauncher`), not a task run with its output parsed: one test, a class, a file,
  a module, or everything, with per-test events (started, passed, failed, skipped), durations, what each test printed, and failures
  with their expected and actual values (`TestAssertionFailure`) and stack traces. It runs in `:creator:gradle-session` with every
  other build's arguments and holds `classpathBuildLock`, so it never overlaps the Scene editor's builds or a play session's; the pending
  writes land first, as before a build.
- **One run at a time:** asking for another while one runs queues a single run of both sets after it, rather than cancelling the first,
  as the Scene editor's builds do. Stop cancels through the launcher's token and returns once Gradle has stopped. Tests that never end
  are the user's to stop, but the game test kit gives each game test a timeout of its own.
- **Rehearsals that don't compile** are a result of their own ("The rehearsals don't compile"), with the compiler's messages at their
  file and line, never mistaken for failing ones, and a game that doesn't compile says so before any rehearsal runs.
- **Results** (`RehearsalResults`) are kept per test in `.kubriko/local/rehearsal-results.json` (`JsonFileStore`), so the last run shows
  after reopening; a result whose file, or anything its rehearsal touches, changed since is marked as out of date rather than dropped.
- **Unhappy paths, tested against `FakeProjectBuild`:** a test task that disappears from the build, a filter that matches nothing
  (Gradle fails that run; Creator says no rehearsal matched), a daemon that dies midway, Windows paths in stack traces, and output that
  floods (each test keeps its last lines, as the console does). One run of the starter's rehearsals for real in
  `ProjectTemplateIntegrationTest`.

## Where they show

- **The sidebar** gains a Rehearsals group per module that has tests, after its Scenes: files in their folders, each rehearsal a row
  under its file with its last result (passed, failed, out of date, or not run). Running is `hoverReveal`'s button on any row and its
  `RightClickMenu` (Rehearse, Rehearse the file, Ask the assistant to fix it, Open in IntelliJ, Delete). A module with no tests shows no
  group.
- **The toolbar** gains Rehearse beside Play, which runs every rehearsal that can run, and shows the counts once it has (a quiet
  "24 passed", a red "2 failed"); its menu runs only the rehearsals of what changed since the last run.
- **The Rehearsals panel** (beside the console, `AnimatedSidePanel`'s way): the run's tree with a summary bar, and for a failed rehearsal
  what a beginner needs first: the failure in plain words ("Expected 3, but it was 2"), expected and actual side by side when the
  failure has them, the rehearsal's own lines around the failing one, highlighted, and the stack trace shortened to the project's
  frames, each a link to its file and line. What the rehearsal printed is a fold away.
- **A test file in the center** opens in the code editor (`06-kotlin-in-creator.md`) with its rehearsals' results in the gutter.
- **Next to what they rehearse:** an Actor type's, Manager type's, or Scene's header lists the rehearsals that touch it and their state,
  and its right-click menu offers "Write a rehearsal with the assistant".
- **Committing** (`ui/git`): when rehearsals are failing, or game code changed since the last run, the commit form says so with
  Rehearse one click away. It never refuses the commit.
- **Offscreen snapshots** (`WorkspaceScreenTest`) of the sidebar group in every state, the panel with a passing run, a failing one, and
  one that doesn't compile, the toolbar button, and a test file with its gutter.

## The project's rehearsals

A rehearsal is written with the game test kit (`tool-game-testing`: a game instance without a window, time that moves only
when told, and input from the test rather than a keyboard, a pointer, or a gamepad). The library keeps the usual test names, since games written without Creator use it too; the project's
own helper is where the word rehearsal comes in.

```kotlin
class BallRehearsal {

    @Test
    fun `the ball bounces off the left wall`() = rehearse(scene = "main") {
        val ball = actor<Ball>()
        ball.horizontalSpeed = -5f
        advanceBy(milliseconds = 2_000)
        assertTrue(ball.horizontalSpeed > 0)
    }

    @Test
    fun `pressing space starts the game`() = rehearse {
        press(Key.Spacebar)
        advanceUntil(timeoutInMilliseconds = 1_000) { manager<GameStateManager>().isPlaying }
    }
}
```

- **The project's side** (a `TemplateStep`, so existing projects get it as an upgrade, and the starter from the start): the
  `ViewportManager` the template's `Game.kt` builds from `GameSettings` moves into the generated wiring
  (`KubrikoWiring.createGameManagers(firstScene)`, which also takes the `SerializationManager` from the user-owned
  `GameSerialization`), so fewer upgrades are needed later, and `Game()` and the user-owned
  `src/desktopTest/kotlin/<package>/Rehearsal.kt` (`rehearse { }`, over the kit's `gameTest`) both call it, so a rehearsal plays the same
  game the window shows; `kotlin-test` and the kit in `desktopTest`'s dependencies; and one example rehearsal of the Ball. The Kubriko
  dependency sync (`KubrikoBuildFiles`) learns test source sets, so the kit comes and goes with what the tests name, in the test
  dependencies, never the game's.
- **Tested:** the starter's example rehearsal passing in `ProjectTemplateIntegrationTest`, which also proves Scenes load from
  Compose resources on the test classpath of a real project before anything else builds on it.

## Writing them

Test files are Kotlin the user and agents edit as files, as they do every other file (`../CLAUDE.md` → Principle 5).

- **Ownership:** test source folders become a Shared row of `../core/.../project/CLAUDE.md` → Files and ownership. Creator itself
  writes them only for New rehearsal and when a rename follows into them; the user writes them anywhere. A change the assistant makes
  to a test file shows as a diff in the turn's card with Keep and Undo, which is how Principle 3 holds for them.
- **Tools, by `01-proof-and-foundations.md` → The AI's tools:** `rehearse` (a filter by module, file, rehearsal, or "what touches
  this type"; waits for the run and returns the counts and each failure in short) and `read_rehearsal_results` (one rehearsal's
  failure in full, with the compiler's messages when it doesn't compile), since they run and read the game. Listing, reading, and
  writing test files is the files.
- **Rehearsals the user wrote:** a Creator setting beside the other AI activity settings (`LocalAiActivitySettings`), "The assistant
  may change rehearsals I wrote", on by default. Off, the in-app assistant's edit or delete of a test file Creator didn't create (the
  files it created are listed in `.kubriko/rehearsals.json`, Creator-owned and committed, so everyone working on the project agrees)
  is asked about through the permission handler (`PermissionHandler`, `UndoableEdits`) with its diff, and a rejection reaches the
  agent as a refused tool call. An outside agent can't be asked, so its change shows in the next turn's summary (`ChangesSummary`),
  and the health checks name a failing rehearsal it changed. Rehearsals the AI created are never held back, and the user's own edits
  never are. Unit tests hold an edit of a hand-written file with the setting off, allowed, rejected, and cancelled with its turn.
- **New rehearsal without the assistant:** the Rehearsals group's "New rehearsal" picks an Actor type, a Manager type, or a Scene and
  writes a file with one example rehearsal filled in from it (its first Property, its Scene), so a beginner edits a working one instead
  of starting from a blank file.
- **Renames follow** into test files as into Kotlin Blocks (`KotlinIdentifiers`), in the same undo step, whatever the setting says,
  since a rename that left them behind would break them; a delete leaves test files alone and the health checks name the rehearsal that
  now refers to nothing.

## The AI keeps them

- **The system prompt** (`AssistantSystemPrompt`) gains a section on rehearsals: what they are (Kotlin tests through the project's
  `rehearse { }`), and to write one after building a rule the player relies on and before fixing a bug (failing first, then passing);
  name them as sentences about the game; rehearse rules, not pixels; keep each to a few seconds of game time; run the rehearsals that
  touch what a turn changed before ending it; and never delete, skip, or loosen a failing rehearsal to make it pass without saying why
  and asking.
- **Every write command's result** names the rehearsals that touch what it changed ("`BallRehearsal` uses `Ball`"), as the
  screenplay's pages do, so the agent knows what to run without listing every one; `ChangesSummary` tells it about runs the user
  started and their results.
- **The turn's card** marks a rehearsal that was failing and was changed in the turn, so loosening one never passes unseen.
- **The context:** the digest gains one line (how many rehearsals, how many failing, and when they last ran).
- **Asking the assistant:** "Ask the assistant to fix it" on a failed rehearsal and "Write a rehearsal with the assistant" on a type or
  Scene send their prompt to the conversation the assistant shows (`WriteDescriptionButton`'s way), so the work is seen and reviewed
  like any other turn. The fix prompt asks the agent to decide first whether the game or the rehearsal is wrong, and to ask the user
  when it can't tell.
- **The screenplay and the writers' room:** each slice the writers' room builds ends with a rehearsal of its rule,
  run and passing; a page's rule can link to its rehearsal, and the Game map shows the rehearsals beside the cast, the crew, and the
  Scenes.
- **Health checks:** failing rehearsals, rehearsals that don't compile, and rehearsals that name something deleted.
- **Outside agents** get the same tools over MCP; one that writes files itself (Claude Code in a terminal) is picked up by the watcher.
  The template's `AGENTS.md` says what rehearsals are, where they go, which kit they use, and how to run them (`./gradlew desktopTest`).
- **Guards:** `EvalSet` requests that write, run, and fix rehearsals ("the ball sometimes goes through the paddle"),
  `TokenBudgetTest` budgets for `rehearse`, `read_rehearsal_results`, and the digest line, `AiFeaturesOffTest` covers the new
  setting and the assistant's entries, and a live scenario (`AssistantLiveScenariosTest`) on the Breakout fixture: asked to make a
  brick take two hits, the agent changes the type, adds a rehearsal of it, runs it, and ends with every rehearsal passing.

## The story's rehearsals

The generated story gains test helpers in the project's own `desktopTest` (`Rehearsal.kt`'s side, never the library kit, which knows
nothing of Creator): `startAt(beat)`, `choose(index)`, and `storyReaches(beat)` over the generated Story Manager
(`03-story.md`), so a storyline's path is a rehearsal the assistant writes. Tested in `ProjectTemplateIntegrationTest` with the
Village's storyline.

## Custom Blocks' tests

Custom Blocks (`04-reuse-and-traits.md`) are where a project's reusable logic lives, so each can have rehearsals of its own, shown
on its editor's header as a type's are.

- **A Kotlin body comes with a test:** its creation command writes a test file beside it (`src/desktopTest/kotlin/<package>/blocks/
  <Name>Test.kt`), calling the function directly when it touches no Actor and through `rehearse { }` when it does, and the system
  prompt asks the AI to cover each parameter's edges (zero, negative, the default) and to run them before ending its turn.
- **One built from Blocks** gets "Write a rehearsal with the assistant" like a type, since its generated function is called the same
  way; what a rehearsal touches includes the custom Blocks it calls.
- **My Blocks** (the library shared between projects) keeps a custom Block's tests with it, and copies them into a project with it.
- **Tested:** the command's file against the template, a passing and a failing test of a Kotlin body in
  `ProjectTemplateIntegrationTest`, and an `EvalSet` request that writes a Kotlin body and its test.

## Other targets

- **The other targets' rehearsals:** the web's in the headless Chrome Creator already finds (`HeadlessChrome`), iOS's on a simulator,
  and Android's instrumented tests on the devices and emulators Play lists.

## Order

Finding the tests first, then running them with the panel, the sidebar group, and the read and run tools, which together serve every
project that already has tests. Then the project's rehearsals (the template step), then writing rehearsals, the setting, and the
AI's side of them, then the story's rehearsals, custom Blocks' tests, the writers' room's and the screenplay's part, and the other
targets' rehearsals last.
