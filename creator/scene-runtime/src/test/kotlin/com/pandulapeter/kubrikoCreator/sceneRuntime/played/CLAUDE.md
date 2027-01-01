<!--
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# sceneRuntime/played (tests)

The behavior tests of generated code: the classes generated for `PlayableTypes` (core's test fixtures, compiled by
`:creator:fixture-playable` as `com.example.playable.generated`), ticked on the game test kit. A test here checks what
the actors and codegen packages' `CLAUDE.md` say a Block, condition, value, or Event does over frames.

- **A file per subject, or more for a large one,** named for it (`StatesAndRulesTest`), beside one object of types per subject in the fixture
  (`StatesAndRulesTypes`, listed in `PlayableTypes.all`). A type is made for what one test has to tell apart: its rules
  and conditions read number Properties, which the test sets on the Actor between frames, and it shows what it did by
  its state, its place, and Properties its Blocks change. A new subject adds types rather than Blocks to another's, so
  no subject's tests change with it, and no type may add Actors without end.
- **`playableGameTest { }`** (`PlayableGame.kt`) is how a game of `PlayableTypes` starts, except in a test of one wired by hand: the Managers `Game.kt` makes, a seeded
  random, and no Scene unless given a `firstScene`, so a test places its Actors (`place`, which plays the frame they start on; `placeTogether` for several of the same age). Time is the kit's (`advanceFrames`, `advanceBy`,
  `advanceUntil`), a frame 16 ms long unless the test asks for another (`frameDurationInMilliseconds`). It never opens the
  storage saved games are in, and starts at once as if there were none, unless `isStorageAwaited`; `show` of `GameStorage`
  opens it, which a test keeps in memory from run to run. The Village's tests
  play `:creator:fixture-village` through `villageGameTest { }` (`VillageGame.kt`), once its Scene is there.
- **A Scene** is one of the fixture's (`ScenesTypes.scenes`, written where a game reads them). `goToScene` plays frames
  until it is shown and its Actors have started: its file is read on another thread in real time, so the number of frames
  a load takes is never what a test asserts, and only the kit's limit of real time bounds the wait. A Scene that appears
  while the game runs is written into the empty folder the test task puts on the classpath
  (`kubrikoCreator.appearingResources`), and deleted again by the test.
- **Every subject that tests what happens over frames calls `assertNoFrameAllocates()`** in each kind of frame it has, once the game is settled (nothing added or removed from then on), in
  the state whose frames it is about: the thousands of frames it plays are also how a test shows that something holds.
- A test that fails for what the generated code does is a bug in the generator: it is fixed there, with the golden
  files (`GeneratedCodeGoldenTest`), in the commit that adds the test.
