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
- 0.10.0 is on Maven Central. `library.version` is 0.10.1, unreleased, and has what showing the Actors' states and
  the story needs (`CreatorEntryPoint.describeActor` and `describeGame`, and session protocol 5), so projects can show them only on Creator's own local build until it
  is released. Kubriko has to be on Maven Central before a Creator release relies on it; until then
  `-Pcreator.localKubriko=true` publishes it to Maven Local (below).
- `README.md` → Roadmap is in dependency order: every file depends only on the ones before it, so work goes file by file
  from the first. What waits on something outside this repository is under its file's Waiting on others.
- What exists is described by the code and each package's `CLAUDE.md`, never here: this file says only where to carry on.

## Next

1. **Land the reuse features** kept in `refs/wip/creator`, commits on top of `b59c665c4` that are in no branch: turning Blocks into a
   custom Block and back, Actors that stay when the Scene changes, custom Blocks given another Actor, and a Kotlin body rather than a
   Kotlin Block from the AI. They have their tests and were read through twice for errors, but nothing of them was ever compiled or run.
   - `git diff b59c665c4 refs/wip/creator | git apply -3`, then compile every module's tests while writing the golden files again
     (`KUBRIKO_CREATOR_UPDATE_GOLDEN=true`, `GeneratedCodeGoldenTest` and `FormatFixturesTest`, which fail that once), and read their diffs.
   - Run the whole suite, fix what fails, and commit, a feature a commit where they come apart. Their parts of
     `01-reuse-and-traits.md` are deleted by the diff already.
   - `git update-ref -d refs/wip/creator` once they are in.
2. Then `01-reuse-and-traits.md` in its Order.
3. The next session on Linux or in CI runs the end-to-end checks (`VillageTest`), the template builds, and the web game: the story changed
   the Village, the entry files, and the templates (versions 17 and 18), which only unit tests have checked.

- A game that places its own Actors tells the registry which one is which member where it creates them
  (`GeneratedActorTypes.create`, `ActorCreationCode`).
- `BlockDefinition`, `ActorTypeValidation`, `SessionController`, `BlockTypesController`, and `CommandExecutor` are just under the size limit:
  a feature that has to add to one starts with a commit that only splits it by cohesion.
- Each part that adds to games adds to the Village too (`VillageFixture`), played by `VillageTest`. Never play
  `EveryBlockTypes`: it spawns without end and runs the JVM out of memory.
- The next live run of the assistant (`EvalSetLiveTest`) also tries the requests not run yet: `rename-brick`, `named-brick`,
  `second-ball`, `bricks-take-hits`, `broken-list`, `paddle-freezes`, `baker-asks-for-apples`, `lost-sheep-story`, `saved-score`,
  `explode-the-same-way`, and `written-backwards`.

## Working with the live app

- **Only headless.** The end-to-end checks and anything else that opens Creator's or a game's window never run on the user's Mac,
  where they would take the screen and the focus while the user works. Run them under Xvfb on Linux: publish to Maven Local as
  `:creator:run` does (`./gradlew :publishCreatorLibraries -Pcreator.localKubriko=true`), then `KUBRIKO_CREATOR_E2E=true
  KUBRIKO_CREATOR_VERSION=0.10.1-creator xvfb-run -a -s "-screen 0 1920x1080x24" ./gradlew :creator:test --tests "*endToEnd*" --rerun`,
  and look at `creator/build/end-to-end/<scenario>`; or dispatch `Tests`, whose `creator-end-to-end` job keeps the images as an
  artifact. On this Mac, the container `kubriko-e2e` under Colima (stopped; `colima start`, `docker start kubriko-e2e`, and stop both after) has all of this, `/work/e2e.sh publish` runs the Village's scenario on the tree in `/work/village` (put there from `git archive HEAD`, deleting the sources it no longer has), and a new one is made of: an `eclipse-temurin:21-jdk` image with `xvfb`, `libgl1`,
  `libfontconfig1`, and the X libraries, the repository copied into a volume (`docker cp`, never the host's build folders), a
  JetBrains Runtime 21 for linux-aarch64 unpacked and named in `org.gradle.java.installations.paths` (foojay has none for it),
  `-Pkotlin.internal.mpp.allowMultiplatformPublicationsOnUnsupportedHost=true` on the publish (Kotlin/Native has no
  linux-aarch64 host) with CI's three `publish…ToMavenLocal` tasks, and Playwright's Chromium in `KUBRIKO_CREATOR_CHROME` for
  the web step. Unit tests and offscreen snapshots (`uiTest`) open no window and run anywhere.
- Never recompile `:creator` while the user has `:creator:run` up.
- The integration test, which builds but opens no window: `KUBRIKO_CREATOR_INTEGRATION=true KUBRIKO_CREATOR_VERSION=0.10.1-creator
  ./gradlew :creator:template:test --tests "*ProjectTemplateIntegrationTest*" --rerun` (after `./gradlew :publishCreatorLibraries
  -Pcreator.localKubriko=true`, until 0.10.1 is on Maven Central; `everyTargetBuilds` also needs the Android SDK and Xcode).
