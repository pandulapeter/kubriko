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

## The sixth review's plans

Stopped by the user on 2026-12-10, for its cost: batches 1 to 9 of `sixth-review/README.md` → Execution are carried
out (each plan committed, tested, and deleted from its file), batches 10 to 21 are left, 42 plans. **Start none of them
unasked.** When the user says to go on, that `README.md` → Order says how: one fresh agent on Opus per batch, briefed
with `sixth-review/BATCH-BRIEF.md`, one at a time, then its step 3. A batch took 20 to 35 minutes and a few hundred
thousand tokens. Most of what is left is how the UI behaves (menus, renaming, the sidebar, the editors); the user may
ask for a few of them only.

Asked of the user on 2026-12-10, unanswered: whether to release Kubriko 0.9.1 (the engine and the keyboard, pointer,
and particle plugins no longer allocate per frame, which is worth a release by itself; it carries new public API, so
it could be 0.10.0).

## Status

- Ask before every push (`git log origin/main..HEAD` shows what would go).
- Builds on the user's Mac run strictly one after the other, one building agent at a time, each Gradle run (a
  commit's hook included) with `GRADLE_OPTS="-Dorg.gradle.priority=low -Dorg.gradle.workers.max=2"` exported, so
  Android Studio stays usable beside it. There is no hurry, and nothing is skipped for it. Agents that only read may
  run beside the one that builds.
- `library.version` is 0.9.1, unreleased. 0.9.0 is on Maven Central with every library change Creator used up to it
  (session protocol 4, `SoundManager.play(uri, volume)`, `BoxCollisionMask.size`, `EllipseCollisionMask`). 0.9.1 so far
  adds `@BlockSentence` (with `isExpensive` and `step`) and `@EventSentence` to `tool-creator-api`, and the game test kit
  (`tool-game-testing`) with its hooks (`ViewportManager.setHeadlessSize`, the input plugins' `pressKey`, `pressPointer`,
  and `connectVirtualGamepad`). Kubriko has to be on Maven Central before a Creator release
  relies on any of them; until then `-Pcreator.localKubriko=true` publishes it to Maven Local (below).
- `README.md` → Roadmap is in dependency order: every file depends only on the ones before it, so work goes file by file
  from `01`. What waits on something outside this repository is under its file's Waiting on others.
- What exists is described by the code and each package's `CLAUDE.md`, never here: this file says only where to carry on.

## Next

The user stopped all work on Kubriko Creator on 2026-12-10 over what it costs, doubting that anyone will use it: a
session asked to carry on asks first which part the user wants, the rest of the review's plans or this list, and how
much of it, before starting an agent.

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
   `EveryBlockTypes`: it spawns without end and runs the JVM out of memory. Open from the first subject:
   - Decided by the user on 2026-12-11: while a rule's minimum time runs, a carrying state reached again by its own
     rule takes the Actor the rule names now (the nearest), as it does without a minimum time; today it keeps the one
     it has until the time ends (`_first < _keptAt` leaves the kept rule itself out). The minimum time holds the state,
     never what it carries, and reaching the rule again doesn't extend it (`_hasEnteredState`). To do with the next
     subject: let the kept rule through for the carrying alone, with a played test (a nearer Prey moving in during a
     `Stalker`'s minimum time is the one scared from that frame on, and the time still ends when it would have), the
     golden files, and the line in the actors and codegen packages' `CLAUDE.md` saying which of "switching to the
     current state only replaces what it carries" and "only the rules above it may switch" wins.
   - The fixture has Scenes (`ScenesTypes.scenes`, written to `files/scenes/`), and played tests go to one with
     `goToScene`/`awaitScene`, which wait on the generated `GeneratedScenes.shownScene`; a Scene that appears while
     the game runs goes into the `kubrikoCreator.appearingResources` classpath folder.
   - A generated Actor's `isRemoved` is set only by the remove Blocks, so a carried Actor removed another way (Kotlin
     calling `actorManager.remove`) stays carried: set it in `onRemoved`, with its test.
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
  KUBRIKO_CREATOR_VERSION=0.9.1-creator xvfb-run -a -s "-screen 0 1920x1080x24" ./gradlew :creator:test --tests "*endToEnd*" --rerun`,
  and look at `creator/build/end-to-end/<scenario>`; or dispatch `Tests`, whose `creator-end-to-end` job keeps the images as an
  artifact. On this Mac, a Linux container under Colima works: an `eclipse-temurin:21-jdk` image with `xvfb`, `libgl1`,
  `libfontconfig1`, and the X libraries, the repository copied into a volume (`docker cp`, never the host's build folders), a
  JetBrains Runtime 21 for linux-aarch64 unpacked and named in `org.gradle.java.installations.paths` (foojay has none for it),
  `-Pkotlin.internal.mpp.allowMultiplatformPublicationsOnUnsupportedHost=true` on the publish (Kotlin/Native has no
  linux-aarch64 host) with CI's three `publish…ToMavenLocal` tasks, and Playwright's Chromium in `KUBRIKO_CREATOR_CHROME` for
  the web step. Unit tests and offscreen snapshots (`uiTest`) open no window and run anywhere.
- Never recompile `:creator` while the user has `:creator:run` up.
- The integration test, which builds but opens no window: `KUBRIKO_CREATOR_INTEGRATION=true KUBRIKO_CREATOR_VERSION=0.9.1-creator
  ./gradlew :creator:template:test --tests "*ProjectTemplateIntegrationTest*" --rerun` (after `./gradlew :publishCreatorLibraries
  -Pcreator.localKubriko=true`, until 0.9.1 is on Maven Central; `everyTargetBuilds` also needs the Android SDK and Xcode).
