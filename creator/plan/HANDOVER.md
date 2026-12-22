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

## Status

- Ask before every push (`git log origin/main..HEAD` shows what would go).
- Builds on the user's Mac run strictly one after the other, one building agent at a time, each Gradle run (a
  commit's hook included) with `GRADLE_OPTS="-Dorg.gradle.priority=low -Dorg.gradle.workers.max=1"` exported and through
  `nice -n 20`, since the Mac was overwhelmed on 2026-12-16: this work has the lowest priority there. Build as rarely as possible: read first, run single test classes, and leave the
  whole suite to the commit hook. There is no hurry, and nothing is skipped for it. Agents that only read may
  run beside the one that builds.
- 0.9.1 and 0.9.2 are on Maven Central, with every library change Creator uses (session protocol 4, `@BlockSentence` and
  `@EventSentence` in `tool-creator-api`, and the game test kit with its headless hooks). `library.version` is 0.10.0,
  unreleased. Kubriko has to be on Maven Central before a Creator release relies on it; until then
  `-Pcreator.localKubriko=true` publishes it to Maven Local (below).
- `README.md` → Roadmap is in dependency order: every file depends only on the ones before it, so work goes file by file
  from `01`. What waits on something outside this repository is under its file's Waiting on others.
- What exists is described by the code and each package's `CLAUDE.md`, never here: this file says only where to carry on.
- **For the 0.10.0 release notes,** decided by the user on 2026-12-16 (an API may change to avoid allocations): both break
  binary compatibility, so games are rebuilt. `MetadataManager.fps`, `totalRuntimeInMilliseconds`, and
  `activeRuntimeInMilliseconds` are a plain `Float` and `Long`s instead of `StateFlow`s: drop `.value`, read them directly in a
  Composable instead of `collectAsState()`, and use `snapshotFlow { metadataManager.fps }` instead of collecting.
  `ParticleEmitter.Mode.Continuous` takes a `ParticleEmitter.EmissionRate` (a `fun interface`) instead of `() -> Float`:
  `Continuous { 0.1f }` still compiles, only a stored function has to change. `measureAllocatedBytesPerFrame()` of
  `tool-game-testing` no longer subtracts the engine's share.
  Tesselar already reads them this way.

## Next

`01-proof-and-foundations.md`, from its start, in its Order. It comes first because nearly every review's findings of the
features of `02-gameplay-in-words.md` were a rename, a delete, an undo, or a usage missing something. No other plan file's
item starts before it is done, and until its last part is done no plan item adds an AI tool (`README.md` → Roadmap).

1. **Naming things once,** with its matrix test. It replaces working code, so it goes in steps that each keep
   `:creator:allTests` green: the traversal first, beside the functions it replaces, then one kind of name at a time moved
   onto it, then the old functions deleted. Where it all is today: `BlockReferences.kt`, `ConditionReferences.kt`,
   `StateReferences.kt`, `StartingReferences.kt`, and the `…Edits.kt` files in core's `actors` rename, `ProjectRelations`,
   `ProjectReferences`, and `ReferenceCleanup` in commands' `context` find usages and delete, and `MissingReferenceChecks`
   checks what is gone. `ValueTransform` with `withValues` (`BlockValues.kt`) already reaches every value.
2. **The AI's tools.**

Each of the two is reviewed as a plan item is (`README.md`), and deleted from the plan file once done. Each part of the
later files that adds to games adds to the Village too (`VillageFixture`), played by `VillageTest`. Never play
`EveryBlockTypes`: it spawns without end and runs the JVM out of memory.

## After that

- `02-gameplay-in-words.md` → Getting around obstacles (the navigation plugin's question), then the rest of that file in
  its Order.

## Working with the live app

- **Only headless.** The end-to-end checks and anything else that opens Creator's or a game's window never run on the user's Mac,
  where they would take the screen and the focus while the user works. Run them under Xvfb on Linux: publish to Maven Local as
  `:creator:run` does (`./gradlew :publishCreatorLibraries -Pcreator.localKubriko=true`), then `KUBRIKO_CREATOR_E2E=true
  KUBRIKO_CREATOR_VERSION=0.10.0-creator xvfb-run -a -s "-screen 0 1920x1080x24" ./gradlew :creator:test --tests "*endToEnd*" --rerun`,
  and look at `creator/build/end-to-end/<scenario>`; or dispatch `Tests`, whose `creator-end-to-end` job keeps the images as an
  artifact. On this Mac, the container `kubriko-e2e` under Colima (stopped; `colima start`, `docker start kubriko-e2e`, and stop both after) has all of this, `/work/e2e.sh publish` runs the Village's scenario on the tree in `/work/village`, and a new one is made of: an `eclipse-temurin:21-jdk` image with `xvfb`, `libgl1`,
  `libfontconfig1`, and the X libraries, the repository copied into a volume (`docker cp`, never the host's build folders), a
  JetBrains Runtime 21 for linux-aarch64 unpacked and named in `org.gradle.java.installations.paths` (foojay has none for it),
  `-Pkotlin.internal.mpp.allowMultiplatformPublicationsOnUnsupportedHost=true` on the publish (Kotlin/Native has no
  linux-aarch64 host) with CI's three `publish…ToMavenLocal` tasks, and Playwright's Chromium in `KUBRIKO_CREATOR_CHROME` for
  the web step. Unit tests and offscreen snapshots (`uiTest`) open no window and run anywhere.
- Never recompile `:creator` while the user has `:creator:run` up.
- The integration test, which builds but opens no window: `KUBRIKO_CREATOR_INTEGRATION=true KUBRIKO_CREATOR_VERSION=0.10.0-creator
  ./gradlew :creator:template:test --tests "*ProjectTemplateIntegrationTest*" --rerun` (after `./gradlew :publishCreatorLibraries
  -Pcreator.localKubriko=true`, until 0.10.0 is on Maven Central; `everyTargetBuilds` also needs the Android SDK and Xcode).
