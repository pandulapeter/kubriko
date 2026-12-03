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

Where the next session starts: what to do next. Each session rewrites it before it ends.
The rules are in `../CLAUDE.md`, what is planned in the other files here. A session that finished an item notes here whether its
review (`README.md`) ran and what it fixed; one that stopped before the review says so under Next, so the next session starts with it.

## Status

- Ask before every push (`git log origin/main..HEAD` shows what would go).
- `library.version` is 0.9.1 (raised on 2026-11-16, after 0.9.0; 0.8.0 is the last this file knew on Maven Central, so check there
  which of 0.9.0's changes are released). 0.9.0 holds library changes Creator uses: `Logger.log` building
  its list once, the `SpriteManager.newInstance(imageLoader, …)` overload, and session protocol 4 (`PressKeySteps`, `CaptureActors`),
  which `press_keys` steps and `take_screenshot`'s `actorType` use. It also has `KeyboardInputManager.isKeyPressed` no
  longer boxing the `Key` (75aa099c6), which Move with keys calls every frame, a nearest-sampled sprite region no longer
  showing a column of the texture beside it (919d4b60c, `LookEmitter`), and `SoundManager.play(uri, volume)` (b8aac7c97,
  85dc81c4c: a volume per play, NaN silent), which a Creator game's `playSound` calls only on a Kubriko that has it
  (`AudioCodeGenerator.takesSoundVolume`), and `BoxCollisionMask.size` resizing a box in place with a physics body's mass
  following any mask's `shapeRevision` (b437b5956, c254ebb80), and `EllipseCollisionMask` (10a7eb60e, b9752253b), which round
  Actors that may not stay round collide as, which the size and scale Blocks need and Animate's scale uses
  where the Kubriko has it (`SizeCode.hasResizableBoxMasks`). Kubriko has to be on Maven Central before a Creator
  release relies on any of them.
- `README.md` → Roadmap is in dependency order as of 2026-11-09: every file depends only on the ones before it, so work goes
  file by file from `01`. What waits on something outside this repository is under its file's Waiting on others.

## Next

The roadmap was reordered on 2026-12-01, at the user's request, around one goal: Creator as the editor Tesselar's gameplay
is written in, close to how a person would say it (NPC movement, story progression, character interactions), and then the
only tool Tesselar's development needs, while staying a tool for any game (`README.md` → Roadmap). Four files are new and
nothing in them is started: `02-gameplay-in-words.md`, `03-story.md`, `05-kotlin-in-creator.md`, and
`07-tesselar-gameplay.md`; the Traits and templates moved to `13-traits-and-templates.md`. This replaces the same day's
earlier ask for a beginner's MVP as what decides the order.

In `01-reuse-and-traits.md`, custom Blocks, custom Events, other Actors' Properties, acting on many Actors, the named Actor, and
creating with values are done up to what that file still lists under each; next in its order is moving and drawing the other Actor.
Nothing of it is written; what reading the code for it settled:

- **The Blocks:** setVelocity, addToVelocity, moveInDirection, stop, jumpTo, setColor, setOpacity, changeOpacity, setSize, setScale,
  and changeScale each take whether they act on the other Actor, shown as a choice only where there is one
  (`BlockScope.otherActor`), so each still reads as one sentence; a Manager type can then have them in its With Actors sections.
  A Block moving towards the other Actor is new. `stop` is a `data object` today, and `BlockDefinition.kt` is at its 500 lines, so
  make room there first. The assistant's system prompt is near its budget (`ClaudeAgentTest`): have `get_block_catalog` say it once
  per Block as a flag, as it does `needsOther`, rather than in each schema.
- **The classes:** `velocity`, `_setSize`, and the rest are generated only into a class whose own Blocks need them
  (`ActorTypeFeatures.needs`), so the types acted on (and the ones inheriting from them) have to get them too, worked out once for
  the project as `GeneratedFamilies.countedTypes` is, and only for the types reached, so that walls don't start updating.
- **Classes changed by hand or converted to code** have none of them, and have to keep compiling: a generated interface reached
  through a safe cast, as `GeneratedNamedActor` (`codegen/NamedActorCode.kt`) is for names.

Creating with values landed on 2026-12-03 (format 38): addActor gives the new Actor's Properties values (`AddActorCode`,
`core/.../actors/CLAUDE.md`). A medium review ran over it; four of its five findings are fixed, and the fifth, that Blocks read as
they are written even where a value has no Property any more, is how every missing reference reads (`HealthChecks` reports them).
The integration project's real build passed with it. No eval request asks for an Actor's name or for a value for a new Actor yet;
`EvalSetLiveTest` can record them when a live run is spent on the next items.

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
