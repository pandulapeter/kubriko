<!--
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Handover

Where the next session starts: what to do next, and nothing about what was done. Each session rewrites it before it ends.
The rules are in `../CLAUDE.md` and each package's own, what is planned in the other files here, and what landed in
`git log`. A session that stopped before an item's review (`README.md`) says so under Next, so the next session starts
with it; a finished item leaves here only what the next session has to do because of it.

## The sixth review's wrap-up comes first

Decided by the user on 2026-12-15: the sixth review is finished before any new feature or anything under Next is started.
Its plans are carried out, and the wrap-up stopped on 2026-12-16 because the user's Mac was overwhelmed (see Status for how to
build now). **When the user asks to continue from this file, carry on here**, without asking which part they want. An
agent on it gets the Rules of `sixth-review/BATCH-BRIEF.md`, with the items in place of a batch's plans. After about half an
hour of work, at a natural stop, commit everything, update this file, and ask whether to continue. In this order:

1. The five findings below.
2. The bullets left in `sixth-review/README.md` under "Seen while carrying out the plans": the `OwnWrites` one first, as it
   holds a gap that lets an agent's change run unasked (reproduce it with a test) and shares its design with finding 4;
   then the moved page or document, the sprite just made, and what `EveryBlockTypes` doesn't reach of `ProjectShape`.
   M10's benchmark needs a machine that isn't busy: if there is none, the bullet moves to `16-later.md`.
3. Read the commits of 1 and 2 together with `git diff 7e5cf0298..3b54e0ee5`, which the read of the whole diff didn't
   cover, for a change that breaks another.
4. Delete `sixth-review/`, this section, and the mentions of the review under Next, and say so in the memory note
   `sixth-review.md`.

### Found by the read of the whole diff, not fixed yet

The read of `056d40aec..7e5cf0298` is done (the toolbar, console, palette, Block rows, Game map, the assistant panel's
layout, strings, and the UI packages' `CLAUDE.md` files weren't reached). What it found was traced by reading, never run:
each is verified and fixed as a bullet is, in a commit of its own, with a test seen failing first. The first two lose the
user's files, so they go first.

1. **A tool call recreates a project folder that is gone.** `McpToolServer.writeGuide` runs before every tool call, and
   `FileGuide.write` creates the missing parents, so `ProjectWatcher` reports the folder as back: the notice with Locate
   goes away, pending writes land in the skeleton, and every type is reloaded as deleted. `FileCheckpoints.take` does the
   same on its first use. Fix: `ProjectRoot.requirePresent` at the start of both (their callers handle `IOException`).
2. **Undo of a turn that began while the folder was gone can delete the project.** `FileCheckpoints.take` walks a missing
   folder as an empty one; once the folder is back, `restore` takes every file for one the turn created. Fix: the same
   `requirePresent` before and after the walk, so that turn just can't be undone.
3. **Engine, a regression 0.9.3 would ship: an Actor whose `hashCode` changes in the scene can't be removed** (a data class
   with a mutable field), and adding it again puts it there twice, since c5965f530 keeps `ActorBatchProcessor`'s
   `membership` set between batches. Fix: rebuild the set when it disagrees with the list, without allocating in the usual
   case; not an identity index, which would change what `equals` means for Actors.
4. **After Undo of a turn, the run gate can still ask though only the user's changes are left,** since
   `FileCheckpoints.restore` doesn't record its writes in `OwnWrites` (`RunApprovals.agentChangesBetween`). Fix: record
   each file put back as written by whoever had written it by the turn's first checkpoint; recording alone isn't enough
   when the agent used a command.
5. **The KDoc of `CLOSE_WORK_MARGIN_IN_MILLISECONDS` and `CLOSING_TIMEOUT_IN_MILLISECONDS` (`AppController`)** says quitting
   outlasts every step of a project's close, but closing the Gradle connection may take 30 seconds: say that the writes
   and the lock are always done first.

## Status

- Ask before every push (`git log origin/main..HEAD` shows what would go).
- Builds on the user's Mac run strictly one after the other, one building agent at a time, each Gradle run (a
  commit's hook included) with `GRADLE_OPTS="-Dorg.gradle.priority=low -Dorg.gradle.workers.max=1"` exported and through
  `nice -n 20`, since the Mac was overwhelmed on 2026-12-16 (this replaces the two workers `sixth-review/` still names):
  this work has the lowest priority there. Build as rarely as possible: read first, run single test classes, and leave the
  whole suite to the commit hook. There is no hurry, and nothing is skipped for it. Agents that only read may
  run beside the one that builds.
- 0.9.1 and 0.9.2 are on Maven Central, with every library change Creator uses (session protocol 4, `@BlockSentence` and
  `@EventSentence` in `tool-creator-api`, and the game test kit with its headless hooks). `library.version` is 0.9.3,
  unreleased. Kubriko has to be on Maven Central before a Creator release relies on it; until then
  `-Pcreator.localKubriko=true` publishes it to Maven Local (below).
- `README.md` → Roadmap is in dependency order: every file depends only on the ones before it, so work goes file by file
  from `01`. What waits on something outside this repository is under its file's Waiting on others.
- What exists is described by the code and each package's `CLAUDE.md`, never here: this file says only where to carry on.
- **For the 0.9.3 release notes,** decided by the user on 2026-12-16 (an API may change to avoid allocations): both break
  binary compatibility, so games are rebuilt. `MetadataManager.fps`, `totalRuntimeInMilliseconds`, and
  `activeRuntimeInMilliseconds` are a plain `Float` and `Long`s instead of `StateFlow`s: drop `.value`, read them directly in a
  Composable instead of `collectAsState()`, and use `snapshotFlow { metadataManager.fps }` instead of collecting.
  `ParticleEmitter.Mode.Continuous` takes a `ParticleEmitter.EmissionRate` (a `fun interface`) instead of `() -> Float`:
  `Continuous { 0.1f }` still compiles, only a stored function has to change. `measureAllocatedBytesPerFrame()` of
  `tool-game-testing` no longer subtracts the engine's share. Tesselar (on 0.9.2) needs the `MetadataManager` change when it
  moves to 0.9.3: `ui/overlay/RenderingInformation.kt` and `ui/settings/`'s `FrameRateThrottling.kt`,
  `RenderingSettings.kt`, and `DynamicQuality.kt`.

## Next

Only once the sixth review's wrap-up is done (above):

`01-proof-and-foundations.md`, from its start, in its Order. It was put first because the features of
`02-gameplay-in-words.md` (states, rules, routines, watching, sensing, the moving Blocks, places, Markers, and
interacting) all landed with generator tests, golden code, and a build of the integration project, but none of their
generated code is run by a test, the Village fixture they were to be proven on was never made, and nearly every review's
findings were a rename, a delete, an undo, or a usage missing something. No other plan file's item starts before it is
done, and until its last part is done no plan item adds an AI tool (`README.md` → Roadmap).

1. **Generated code that runs:** the playable fixture (`:creator:fixture-playable`, written by `PlayableProject`), its
   harness (`scene-runtime`'s tests, the `played` package, whose `CLAUDE.md` says how a subject adds its types and
   tests), the first subject, States and rules, and the played tests of frame time and of loading Scenes are done. Left are the other subjects of
   `01-proof-and-foundations.md`, one test file each, in its order, then the rule from then on. Expect them to find
   bugs: each is fixed in its own commit with the test that found it, before the next subject. Never play
   `EveryBlockTypes`: it spawns without end and runs the JVM out of memory. For the next subjects:
   - The fixture has Scenes (`ScenesTypes.scenes`, written to `files/scenes/`), and played tests go to one with
     `goToScene`/`awaitScene`, which wait on the generated `GeneratedScenes.shownScene`; a Scene that appears while
     the game runs goes into the `kubrikoCreator.appearingResources` classpath folder.
2. **The Village, played,** then **the benchmark** (At scale).
3. **Naming things once,** with its matrix test. It replaces working code, so it goes in steps that each keep
   `:creator:allTests` green: the traversal first, beside the functions it replaces, then one kind of name at a time moved
   onto it, then the old functions deleted.
4. **The AI's tools.**

Each of the four is reviewed as a plan item is (`README.md`), and deleted from the plan file once done.

## After that

- `02-gameplay-in-words.md` → Getting around obstacles (the navigation plugin's question), then the rest of that file in
  its Order.

## Working with the live app

- **Only headless.** The end-to-end checks and anything else that opens Creator's or a game's window never run on the user's Mac,
  where they would take the screen and the focus while the user works. Run them under Xvfb on Linux: publish to Maven Local as
  `:creator:run` does (`./gradlew :publishCreatorLibraries -Pcreator.localKubriko=true`), then `KUBRIKO_CREATOR_E2E=true
  KUBRIKO_CREATOR_VERSION=0.9.3-creator xvfb-run -a -s "-screen 0 1920x1080x24" ./gradlew :creator:test --tests "*endToEnd*" --rerun`,
  and look at `creator/build/end-to-end/<scenario>`; or dispatch `Tests`, whose `creator-end-to-end` job keeps the images as an
  artifact. On this Mac, a Linux container under Colima works: an `eclipse-temurin:21-jdk` image with `xvfb`, `libgl1`,
  `libfontconfig1`, and the X libraries, the repository copied into a volume (`docker cp`, never the host's build folders), a
  JetBrains Runtime 21 for linux-aarch64 unpacked and named in `org.gradle.java.installations.paths` (foojay has none for it),
  `-Pkotlin.internal.mpp.allowMultiplatformPublicationsOnUnsupportedHost=true` on the publish (Kotlin/Native has no
  linux-aarch64 host) with CI's three `publish…ToMavenLocal` tasks, and Playwright's Chromium in `KUBRIKO_CREATOR_CHROME` for
  the web step. Unit tests and offscreen snapshots (`uiTest`) open no window and run anywhere.
- Never recompile `:creator` while the user has `:creator:run` up.
- The integration test, which builds but opens no window: `KUBRIKO_CREATOR_INTEGRATION=true KUBRIKO_CREATOR_VERSION=0.9.3-creator
  ./gradlew :creator:template:test --tests "*ProjectTemplateIntegrationTest*" --rerun` (after `./gradlew :publishCreatorLibraries
  -Pcreator.localKubriko=true`, until 0.9.3 is on Maven Central; `everyTargetBuilds` also needs the Android SDK and Xcode).
