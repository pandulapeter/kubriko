---
name: quality
description: The Kubriko quality run — finds and fixes what players, developers building games, and Kubriko Creator's users can run into (crashes, lost work, wrong behaviour, dropped frames) in the whole repository, one area, or everything since a version. Invoke this skill WHENEVER the user asks for a quality run, or to review, audit, test, sweep, or bug hunt the codebase, a module, a platform, performance, or a refactor, or before a release. Not for a single diff or PR (that is /code-review) or the release itself (release-notes).
---

# Quality run

`/quality` takes the whole repository, `/quality <area>` one part (`creator` all of Kubriko Creator), `/quality since <version>`
what changed.

**Serious** is, for a player, a crash, a freeze, a lost save, or a game doing something else than its code says (a key held for
good); for a developer, a game built on the last release that no longer compiles or meets another behaviour than its
documentation promises, or a Scene, project, or code damaged; for anyone, an allocation or growing work every frame, or a cost
that grows with the time played. **Minor** is the rest.

## 1. What is known comes first

- A red `Tests` run of `main` (not a macOS job without a runner), then the tests the newest `<ordinal>-review.md` memory note
  names as holding its finds.
- Then what the notes left open here. The user's decisions and `documentation/KNOWN_ISSUES.md` stand; else **nothing is accepted
  as rare**: each ends as fixed, as shown unreachable by a test, as a dependency's (reported), or as a question to the user,
  with a recommendation.
- **Asked first, always**: a change of published API or observable behaviour, a stored format, or the product. Search the known
  consumer (`../Tesselar`) for what would change.

## 2. The standing tests, before a cell is hunted

- Name the randomized test that holds the cell's axis there; where there is none and one can, it is written first. Today (a run
  adds its own):
  - engine: `ActorBatchModelTest`, `ActorLifecycleChurnTest`, `TickSourceLifecycleTest`;
  - input from any thread: `GamepadRandomInputTest`, `GamepadRandomPlatformInputTest`, `KeyboardThreadingTest`,
    `PointerThreadingTest`, `HeldKeySidesRandomizedTest`; saves: `SharedStorageNamesTest`, `FullLocalStorageTest`;
  - bodies coming and going, at any speed and frame rate: `CollisionMembershipRandomTest`, `ObstacleMembershipRandomTest`,
    `PhysicsMembershipRandomTest`, `PhysicsSpeedRandomTest`, `PhysicsFreezeRandomTest`, `PhysicsFrameRateRandomTest`;
  - against brute force: `SpatialHashGridTest`, `CollisionManagerContractTest`, `SweepAndPruneTest`, `PathFinderRandomTest`,
    `NavigatorRandomTest`, `AtlasPackerTest`, `GeneratedSolidGridTest`;
  - Creator: `FollowedTypeTest`, `WrittenPageLayoutsTest`, `RandomPixelsTest`, `RandomSpriteEditingTest`,
    `CommandHistoryRandomTest`, `ProjectOrderRandomTest`, `MayflyOrderModelTest`, `SceneEndModelTest`, `RandomWindowTest`.
- **Compare rather than expect**: thousands of random inputs (`KUBRIKO_STRESS=1` where a test reads it) through two things that
  must agree. Where the code changed since the last release, that release (a worktree at its tag); where it didn't, 60 frames a
  second against 15 and 240, the fast path against the plain one, the desktop against `wasmJsBrowserTest` and
  `iosSimulatorArm64Test` (`-Pkubriko.runCommonTestsEverywhere=true`).
- Break the code once under each test this run adds or leans on: it has to fail.

## 3. The hunt, on new ground alone

**A cell is one platform (hunted live) or one area (read) on one axis.** [LEDGER.md](LEDGER.md) holds what was covered. A
platform's cell is new again once a release was tagged since, an area's once its product code changed.

- Platforms: Android, the web, iOS, the desktop, Creator's window.
- Published areas: the engine's lifecycle; its drawing; collision, navigation, and physics; input; audio; saved data
  (persistence, serialization, the Scene editor); sprites, shaders, and particles; the other tools; the Showcase and examples.
- Creator's areas: Blocks and their Kotlin; commands and undo; projects, builds, and git; the assistant; the UI.
- Axes:
  1. interruption: disposed or killed while starting, loading, or saving; focus lost; a full disk; a hung process;
  2. one thing in many hands: added, removed, replaced, renamed, or shared, in any order, by two instances, or by the user, the
     assistant, and the IDE;
  3. plain results, against a second calculation or the documentation;
  4. order: calls from any thread during a tick, answers that come late or overtake each other;
  5. frame rates: 5 and 240 a second, zero and very long deltas, paused;
  6. input: taps shorter than a frame, several devices, a handler that changes what it handles;
  7. broken input: NaN, zero, and negative sizes, damaged saves, files written by hand, names that are Kotlin's or refer to
     themselves;
  8. long sessions: leaks, drift, overflow;
  9. size: 10,000 Actors, Tesselar's project;
  10. an update over the last release's games, saves, or projects;
  11. weak devices and odd windows: 4x throttling, an old Android, resized, rotated, tiny.
- **Never by choice.** Rounds take turns: a platform, a published area, a platform, one of Creator's. Each list goes on after
  its newest line in the ledger, and every round takes the axis after the last round's, both starting over at the end; a covered
  cell, or a pair that cannot meet, moves on to the next axis. `since` takes only changed areas, most product lines first; an
  area asked for alternates with the platforms that can show it.
- A round is one hunter, at most 90 minutes, who leaves the code as it is and does common acts in the middle of one another. Its
  brief: the cell, the build, what the tests cover, what is known or settled.
- **Live rounds run release builds, never in a window on the user's Mac**: `:app:android:assembleRelease` on `emulator
  -no-window` (`android_smoke.sh` opens every entry), `:app:web:wasmJsBrowserDistribution` in headless Chrome, the desktop and
  Creator under Xvfb (the container in `creator/plan/HANDOVER.md`). Nothing touches an iOS simulator without its window: a
  throwaway test there.
- A finding is an input or a sequence, the path through the code, and the wrong outcome. **Verify each against `HEAD`**, with a
  failing test where one can. Performance is measured, never argued from reading.

## 4. Fix by cause

- **Look for the same mistake elsewhere first.** One lane a cause, its design in two lines before the code, landed by itself
  (`commit-messages` skill).
- A fix is traced through the guides' and the KDoc's examples; a guide changes with it.
- A test fails without the fix, and the input that showed it enters the randomized test of its area.
- **Expect the first version to be wrong**; the right one is most often smaller. Wrong a third time, it is taken out.

## 5. When to stop

**Four rounds in a row, two live and two reading, without a serious find, or no new ground left**, and not one more. After
twelve the run ends anyway.

## 6. The machine

One live platform with at most two readers beside it, and two lanes of fixes, building only through `.githooks/gradle`. Builds
wait for other projects'. Nothing is timed beside one. Each agent has its own worktree and scratch folder.

## 7. Finish

- The ledger's lines: **a run without any did not run this skill.** Then `.githooks/gradle build` once.
- A cheap agent looks for false claims in the `CLAUDE.md` files of changed folders (`.github/scripts/check_doc_names.py
  <paths>`).
- The memory note: decisions, what was disproven, the test holding each serious find, and the measure: serious finds in code
  landed after `896c01289` (`git blame`) over the landings since the last run (`landing-log` in the git common directory). Where
  it hasn't fallen, `BRIEF` in `landing.py` or a test changes.
- The report: serious finds a round; the fixes; every problem left, with why. Nothing is pushed or published. **It never calls
  its own work ready**: it names the commit from which a fresh session starts `/quality since <commit>`.
