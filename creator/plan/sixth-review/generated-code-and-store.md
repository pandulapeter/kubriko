<!--
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Sixth review: generated code, infrastructure, and the type store

Plans for the findings of `README.md` → Order, step 3, verified against `main` at `6cf9e992e`. Paths are under
`creator/`. G14 (nothing runs the generated code) is `../01-proof-and-foundations.md` → Generated code that runs, and is
not repeated here; several plans below name the behavior test they add once that harness exists.

**Order.** The store plans touch the same files and go M4, M5, M10, then M14. `BlockTypeStore.kt` is at 449 of its 500
lines and `BlockTypesController.kt` at 484, so new logic goes into the store's helpers (`GeneratedCodeFiles`, new small
classes), never into those two files. G4, G5, and G12 each change generated text, so each updates
`GeneratedCodeGoldenTest`'s golden files (`KUBRIKO_CREATOR_UPDATE_GOLDEN=true`) in its own commit. I8 goes before M14,
since both change naming validation. G15 and I22, from the regression read, stand alone; G15 changes generated text
too, and goes after G12, which rewrites the same `load`.

## I1: Apply exactly the upgrade the user confirmed, all files or none, and refuse one whose files changed since

**Challenged:** amended — the dialog shows `projectUpgrade` live, so "the one shown" is the last check, which
`current()` returns; `isNew` only for a file that is missing, not one that is empty; `BreakoutProjectTest` calls the old
`apply()` too.
**Kind:** bug  ·  **Severity:** medium
**Files:** `template/src/main/kotlin/com/pandulapeter/kubrikoCreator/template/ProjectUpgrader.kt`,
`template/.../template/ProposedFileChanges.kt`, `template/.../template/CLAUDE.md`,
`commands/src/main/kotlin/com/pandulapeter/kubrikoCreator/commands/project/UpgradeProject.kt`,
`commands/.../commands/CommandProblem.kt`, `src/main/kotlin/com/pandulapeter/kubrikoCreator/ui/texts/CommandProblemTexts.kt`,
`src/main/composeResources/values/strings.xml`, `template/src/test/.../template/ProjectUpgraderTest.kt`,
`commands/src/test/.../commands/project/ProjectUpgradeCommandsTest.kt`, `src/test/.../endToEnd/BreakoutProjectTest.kt`

### Problem
The upgrade dialog (`ui/WorkspaceDialogs.kt` → `ProjectUpgradeDialog`) shows the diff of `WorkspaceController.projectUpgrade`,
but the command it runs ignores that and computes the changes again, then writes file by file:

```kotlin
// ProjectUpgrader.apply()
val upgrade = check()
if (upgrade is TemplateUpgrade.Needed) {
    upgrade.changes.forEach { change ->
        val file = File(rootDirectory, change.path)
        val raw = if (file.isFile) file.readText() else ""
        if (raw.withUnixLineBreaks() == change.before) change.writeTo(file, raw)
    }
}
```

So a template file edited (in IntelliJ, by git, or by the AI) after the dialog opened gets changes the user never saw;
a file that changed between that `check()` and its write is skipped without a word; and a write that fails halfway
leaves some of the user's build files upgraded and the rest not, with no rollback. These are files that belong to the
user (`template/CLAUDE.md` → Template upgrades), which Principle 3 says are changed only as a confirmed diff.

### Fix
- `ProjectUpgrader.apply(confirmed: TemplateUpgrade.Needed): Boolean` replaces `apply()`: it makes exactly
  `confirmed.changes` through the existing `applyAll(rootDirectory, changes)` (`ProposedFileChanges.kt`), which checks
  every file against `before` first, writes none if one differs, and puts back what it wrote when a later write throws;
  it records the template version only when `check()` afterwards is `UpToDate` (as now). It returns false when
  `applyAll` found a file changed.
- `check()` marks a file created from nothing as such: when `context.read(path)` is null and `WhenMissing.CREATE_EMPTY`
  supplies `""`, the change is built with `isNew = true` (today `before = ""` with `isNew = false`, which `applyAll`
  would refuse because the file doesn't exist). A file that exists but is empty stays `isNew = false`.
- `UpgradeProject.apply` reads `context.buildFiles.current()` (`WorkspaceController._projectUpgrade`, which the dialog
  shows live, so the diff on screen when Apply is clicked, and which `validate` already checked), calls
  `upgrader.apply(it)` on `ioDispatcher`, and on false returns
  `Applied.failed(Rejection(CommandProblem.UPGRADE_CHANGED_SINCE_SHOWN))` after `context.buildFiles.onUpgraded()`, which
  refreshes the check so the dialog shows the new diff. An `IOException` from a failed write becomes a failure naming
  the file (`applyAll` has already put the others back).
- New `CommandProblem.UPGRADE_CHANGED_SINCE_SHOWN("The template files changed since the upgrade was shown: review it
  again.")`, its line in `CommandProblemTexts.kt`, and its string.
- `template/CLAUDE.md` → Template upgrades gains: an upgrade applies the diff that was shown, all files or none.

The AI calling `upgrade_project` applies the same last check, which is what `validate` has always trusted
(`validatingTrustsTheLastCheckInsteadOfReadingTheFiles`).

### Tests
- `ProjectUpgraderTest`: the existing `apply()` cases call `apply(check() as Needed)`; add
  `aFileChangedAfterTheCheckLeavesEveryFileAsItWas` and `aFailingWritePutsBackTheFilesWrittenBeforeIt` (a read-only
  target file, skipped with `Assume` where the file system ignores the flag), and `aMissingGradlePropertiesIsCreated`.
- `BreakoutProjectTest` (end-to-end, `assertEquals(TemplateUpgrade.UpToDate, ProjectUpgrader(directory).apply())`)
  applies what `check()` returns and asserts `check()` is `UpToDate` afterwards.
- `ProjectUpgradeCommandsTest.applyingChecksAgainWhenTheLastCheckIsStale` now expects `UPGRADE_CHANGED_SINCE_SHOWN` and an
  `onUpgraded` call; add `theUpgradeShownIsTheOneApplied` (a file changed after the check gets none of the new changes).

## M5: Report hand edits to the generated support files, and let them be discarded

**Challenged:** amended — a type's discard shows no diff (`ChangedByHandNotice` confirms in an `AlertDialog`, and the
UI has no generated text to compare with), so the support file's discard confirms the same way; the `unregenerated`
result `writePending` builds while files are unreadable or the project is read-only carries the new set, or it would
be cleared and reported again; the controller's line budget; neither discard command is a tool.
**Kind:** bug  ·  **Severity:** medium
**Files:** `core/src/main/kotlin/com/pandulapeter/kubrikoCreator/actors/store/RegeneratedCode.kt`,
`core/.../actors/store/GeneratedCodeFiles.kt`, `core/.../actors/store/BlockTypeStore.kt` (the `found` and write calls
only), `core/.../actors/store/BlockTypes.kt`, `core/.../actors/store/BlockTypesController.kt`,
`core/.../actors/store/BlockTypesListener.kt`, `core/.../actors/store/CLAUDE.md`,
`workspace/src/main/kotlin/com/pandulapeter/kubrikoCreator/workspace/BlockTypesReport.kt`, `workspace/.../WorkspaceStatus.kt`,
`commands/src/main/kotlin/com/pandulapeter/kubrikoCreator/commands/actorTypes/DiscardGeneratedFileChanges.kt` (new),
`commands/.../commands/CommandRegistry.kt`, `commands/.../commands/CommandProblem.kt`,
`commands/.../context/HandWrittenKotlin.kt`, `commands/src/testFixtures/.../commands/CommandTesting.kt`,
`src/main/kotlin/com/pandulapeter/kubrikoCreator/ui/WorkspaceNotices.kt`, `ui/GeneratedCodeNotice.kt` (new),
`ui/actorTypes/ChangedByHandNotice.kt` (its confirmation shared),
`ui/CommandTitles.kt`, `ui/texts/CommandProblemTexts.kt`, `src/main/composeResources/values/strings.xml` (and the
workspace module's), tests named below

### Problem
`GeneratedCodeFiles.writeUnlessChangedByHand` stops updating any generated file changed by hand, support files
included (`GeneratedScenes`, `GeneratedActorTypes`, `KubrikoWiring`, `GeneratedAudio`, `GeneratedSprites`, and every
`GeneratedNames.ALL` file). But only types' names get out:

```kotlin
// BlockTypeStore.found
changedByHand = generatedCode.changedByHand.filterTo(HashSet()) { it in typeNames },
```

So a stray edit to `GeneratedScenes.kt` silently freezes Scene loading and custom Event delivery at that version; only
`KubrikoWiring` says anything, and only when it misses a Manager (`managersNotCreated`). Nothing can bring such a file
back: `PendingWrite.Overwrite(name)` reaches `writeUnlessChangedByHand(isOverwriting = …)` only for types' files, and
`DiscardChangesMadeByHand` validates its input as a type (`context.validateType`).

### Fix
- `RegeneratedCode` gains `supportFilesChangedByHand: Set<String>` (the names in `GeneratedNames.ALL` among
  `generatedCode.changedByHand`), filled by `found`.
- `BlockTypeStore.regenerate` passes `isOverwriting = name in overwriting` to every support file's
  `writeUnlessChangedByHand` (the registry, Scenes, the `GeneratedFile.RESOURCES` loop, the interfaces, settings, wiring,
  audio, and sprites), so `PendingWrite.Overwrite(<support name>)` discards it. Keep the store within its limit by
  moving the support files' writes into a `GeneratedSupportFiles` helper beside `GeneratedCodeFiles`.
- `BlockTypes` gains `supportFilesChangedByHand: StateFlow<Set<String>>` (with a default returning an empty flow, so
  the fakes keep compiling), and `discardChangesMadeByHand` accepts these names. `BlockTypesListener` gains
  `onSupportFileChangedByHand(name)`, called once per name until it is no longer changed;
  `BlockTypesReport` appends a `WorkspaceStatus.SUPPORT_FILE_CHANGED_BY_HAND` error ("%1$s.kt was changed by hand, so
  Kubriko Creator no longer updates it, and the game may not follow your changes. Discard the changes to bring it
  back."). `KubrikoWiring`'s existing Managers message stays. In `writePending`, the `unregenerated` `RegeneratedCode`
  (built while a definition file is unreadable or the project is read-only) carries the current set as it carries
  `changedByHand`, so such a batch neither clears it nor reports its files again later. `BlockTypesController.kt` is at
  484 of 500 lines: it gains only the flow (two lines), the carried field, and the listener calls beside
  `leftoversChangedByHand`'s; M4, which goes first, moves `reportFailure` out, and the count is rechecked after C1 and
  C12 (`assistant-and-commands.md`), which add to it too.
- A new command `DiscardGeneratedFileChanges` (`discard_generated_file_changes`, input `file`, one of
  `GeneratedNames.ALL`, `CommandTarget.Project`, `isDestructive = true`, no inverse, as `DiscardChangesMadeByHand`),
  rejected with the existing `CommandProblem.NOT_CHANGED_BY_HAND` when the file isn't changed by hand, and with a new
  `CommandProblem.NOT_A_GENERATED_FILE` for a name outside that list. A separate command
  keeps `DiscardChangesMadeByHand`'s type validation honest. Like that one it has no `description`, so it is no tool:
  the AI sees the changed files (below) and tells the user, who discards them.
- UI: a `GeneratedCodeNotice` bar in `WorkspaceNotices`, shaped like `ProjectUpgradeNotice` (same motion, `NoticeEnter`
  / `NoticeExit`), listing the files with a Discard changes button per file, which asks first in the same confirmation
  as the type's discard (`ChangedByHandNotice`'s `DiscardConfirmation`, made shared and given the file's name; neither
  shows a diff, since the UI holds no generated text to compare with), and a dismiss. Strings in the app's
  `strings.xml`.
- `HandWrittenKotlin.generatedKotlinChangedByHand` includes the support files, so the AI sees them too.
- `actors/store/CLAUDE.md`: the support files changed by hand are reported and can be discarded like a type's.

### Tests
- `BlockTypeStoreTest`: `aSupportFileChangedByHandIsReportedAndKept`, `overwritingASupportFileDiscardsItsChanges`.
- `BlockTypesControllerTest`: `aSupportFileChangedByHandIsReportedOnce` and
  `aSupportFileStaysReportedWhileADefinitionFileIsUnreadable` (the set survives an `unregenerated` batch, and the
  listener isn't called again).
- `DiscardGeneratedFileChangesTest` against the fakes (`CommandTesting.kt`): accepted for a changed file, refused for an
  unchanged one or a name that isn't a support file.
- A `WorkspaceScreenTest` snapshot of the notice.

## G4: Move generated Actors by the frame's real time, capping only hitches

**Challenged:** amended — the cap does do what its KDoc says (it bounds how far an Actor moves between two collision
checks, which is what keeps a fast one from passing a thin one), so the decision now names that trade.
**Kind:** bug  ·  **Severity:** medium
**Files:** `core/src/main/kotlin/com/pandulapeter/kubrikoCreator/actors/codegen/ActorClassCode.kt`,
`core/src/main/resources/codegen/GeneratedMovement.kt`, `core/.../actors/codegen/CLAUDE.md`,
`core/src/test/.../actors/codegen/ActorTypeCodeGeneratorTest.kt`, `core/src/test/.../actors/codegen/MovingCodeTest.kt`,
`scene-runtime/src/test/kotlin/com/pandulapeter/kubrikoCreator/sceneRuntime/generated/GeneratedMovementTest.kt`, the golden files

**Decision:** cap a frame's movement at 100 ms (recommended: Actors move in step with Timers and animations down to 10
frames per second, and a real hitch still can't throw them far), at 33 ms as now, or not at all. The cost of 100 ms:
below 30 frames per second a fast Actor moves up to three times as far between two collision checks as today, so one
may pass through a thin wall or another Actor that it hits at 30 frames per second and up.

### Problem
Every generated Actor moves by its velocity times the frame's time, capped at 33 ms:

```kotlin
// ActorClassCode.kt
private const val MAXIMUM_MOVEMENT_DELTA_IN_MILLISECONDS = 33
const val MOVEMENT_LINE = "        body.position += velocity * (deltaTimeInMilliseconds.coerceAtMost($MAXIMUM_MOVEMENT_DELTA_IN_MILLISECONDS) / 1000f)"
```

`GeneratedMovement.MAXIMUM_STEP_IN_MILLISECONDS = 33` caps the moving Blocks the same way. The engine hands the real
time since the last tick (up to 2 s, `engine/CLAUDE.md` → Tick Dispatch), and Timers, routines, and animations use all
of it. Below 30 frames per second (a slow Android phone, the web, a busy laptop) Actors move slower than their speed
says, and out of step with everything timed: a platform that should reach its edge as a Timer fires arrives late. What
the cap buys (codegen `CLAUDE.md`: "so a hitch can't move a fast Actor through a thin one") holds: collisions are
checked once per frame, so the cap bounds how far an Actor moves between two checks, at every frame rate below 30.

### Fix
Raise both constants to 100 (`MAXIMUM_MOVEMENT_DELTA_IN_MILLISECONDS` and `MAXIMUM_STEP_IN_MILLISECONDS`), keeping
them equal, since `velocityTowards` lands on its place by dividing by the same capped time the update moves by. Reword
the KDoc of each ("so that a hitch, not a slow frame rate, is what is capped") and the codegen `CLAUDE.md` line "Movement
steps at most 33 ms at a time…" to say 100 ms, why, and that below 30 frames per second a fast Actor can pass a thin
one. Sub-stepping is not worth it: nothing else in a frame (collision, Timers) sub-steps.

### Tests
- `MovingCodeTest.theMovementCapIsTheSameInTheUpdateAndInGeneratedMovement`: reads `/codegen/GeneratedMovement.kt` from
  the classpath and checks its `MAXIMUM_STEP_IN_MILLISECONDS` value is the number in `ActorClassCode.MOVEMENT_LINE`.
- `GeneratedMovementTest` and `ActorTypeCodeGeneratorTest` replace the literal 33 with 100; add
  `GeneratedMovementTest.aSlowFrameMovesAsFarAsItsTime` (an 80 ms frame at speed 100 moves 8 units).
- The behavior test for moving Blocks in `01-proof-and-foundations.md` covers a 50 ms frame once it lands.

## M4: Keep a regeneration from writing the class of a type being converted to code

**Challenged:** sound
**Kind:** bug  ·  **Severity:** low
**Files:** `core/src/main/kotlin/com/pandulapeter/kubrikoCreator/actors/store/BlockTypesController.kt`,
`core/.../actors/store/CLAUDE.md`, `core/src/test/.../actors/store/BlockTypesControllerTest.kt`

### Problem
`regenerate` is synchronized with the store's writes (`b58c54209`), and a reload that read the files before a conversion
is read again (`typeGeneration`), so what is left is one interleaving. `convertToCode` waits for the writes, then
converts on the IO dispatcher, and only after that takes the type out of `_types`:

```kotlin
// BlockTypesController.convertToCode
if (!awaitWrites()) throw IOException("The changes before converting $name couldn't be saved.")
withContext(ioDispatcher) { repository.convertToCode(definition) }
typeGeneration++
...
setTypes(_types.value.filter { it.name != name })
```

While it is suspended, the write loop can start a batch for anything queued meanwhile (a Scene change queues
`PendingWrite.Regenerate`, another type's edit a save). That batch snapshots `_types.value`, which still holds the type,
and if its `regenerate` gets the store's lock after the conversion, it writes the generated class again beside the
converted one. The next batch removes it, but until then the project has the class twice (a build or the Scene
preview in that window compiles the block-built one), and the console reports a leftover removal nobody caused.

### Fix
Give the controller a `Mutex` (`writing`) held by `writePending` for its whole body, from the snapshot of the types to
the handling of the result, and by `convertToCode` from just after `awaitWrites()` until `setTypes` (the conversion's IO
included). A batch queued while the conversion runs then waits and snapshots the types without the converted one. Not
around `awaitWrites()` itself, which waits for `writePending` and would deadlock. Both run on the main thread
(`creator/CLAUDE.md` → Everywhere), so the mutex only orders suspensions. Make room in the file by moving
`reportFailure` and the retry delays into a small `WriteRetries` class. `actors/store/CLAUDE.md`: a conversion and a
batch never overlap.

### Tests
`BlockTypesControllerTest.aBatchQueuedWhileATypeIsConvertedDoesNotGenerateItsClassAgain`: a repository fake whose
`convertToCode` suspends on a latch, a `regenerate()` queued meanwhile, then the latch released; assert the batch's
`regenerate` received the types without the converted one, asserting only after `awaitIdle` on the dispatchers given.

## M10: Regenerate only what a batch's changes reach, and stop reading every sprite file per batch

**Challenged:** amended — the code location (package) joins the shape the cache is keyed by.
**Kind:** performance  ·  **Severity:** medium
**Files:** `core/src/main/kotlin/com/pandulapeter/kubrikoCreator/actors/store/BlockTypeStore.kt`,
`core/.../actors/store/GeneratedTypeCode.kt` (new), `core/.../sprites/SpriteSheetFiles.kt`,
`core/.../actors/codegen/CLAUDE.md`, `core/.../actors/store/CLAUDE.md`,
`src/test/kotlin/com/pandulapeter/kubrikoCreator/benchmark/CreatorBenchmarkTest.kt`, tests named below

### Problem
Every batch (100 ms after the last edit) that changes a type runs `BlockTypeStore.regenerate` over the whole project:
it walks the sources and stats every Kotlin file (`KotlinWordFiles.read`), walks the sprite folder and reads every
sprite's JSON again (`SpriteSheetFiles.sheetsOf` → `SpriteFolderStore.textOf(file)` on each file, every time), and runs
`ActorTypeCodeGenerator.generateActorType` or `ManagerTypeCodeGenerator.generateManagerType` for every type, only to
compare each text with the one written last (`GeneratedCodeFiles.writeUnlessChangedByHand`). The `lastGeneration`
short cut helps only batches that changed no type. On a Tesselar-sized project, each Block added costs a full
generation.

### Fix
1. **Measure first:** `CreatorBenchmarkTest` gains a step timing `regenerate` alone after one Block is added to one
   type of the 200-type project, reported beside "Add a Block … (until written)".
2. **Sprites:** `SpriteSheetFiles` keeps each file's `FileStamp` (`project/FileStamp`) with its text and sheet, and
   reads a file again only when its stamp changed, as `SceneMusicCache` does.
3. **Per-type text:** a `GeneratedTypeCode` cache in the store keeps, per type, its generated text and the key it was
   made from: the type's own definition, plus a `ProjectShape` value holding only what a type's code reads of the rest
   of the project: every type's name, kind, parent, Properties, states, Timers, routines' names, custom Blocks'
   signatures (name, parameters, result, whether it takes time), sprite and collision settings, the families, the
   collidable types, sprite sheets, Kubriko version, the code location (`BlockTypeStore.codeLocation` is read from the
   settings, whose package a reload can change), custom Events, and the Kotlin words and parents (never another
   type's Event bodies). Write `ProjectShape` from an audit of what `ActorTypeCodeGenerator`, `ManagerTypeCodeGenerator`,
   `BlockScope`, and `GeneratedFamilies` read of `actorTypes`, `managerTypes`, and `families`; anything the audit can't
   pin goes into the shape. A type whose definition and the shape are unchanged reuses its text. The support files
   (registry, Scenes, wiring) are generated as now, since they read everything.
4. Only if the measurement still shows the source walk: let the workspace's watcher (`ProjectChanges`) tell the store
   whether a source file changed, rather than walking per batch.

`regenerate` stays synchronized and the cache lives under the same lock. An `Overwrite` (M5) bypasses the cache for its
file. `actors/store/CLAUDE.md` gains the cache rule; `codegen/CLAUDE.md` gains: what a type's code reads of other types
goes into `ProjectShape`, or the cache serves stale code.

### Tests
- `GeneratedTypeCodeTest.everyTypesCodeIsTheSameWithAndWithoutTheCache`: over `EveryBlockTypes` (core's test fixtures),
  for every pair of types T and U, change U's Event bodies without changing its shape, and assert T's cached text equals
  a fresh generation; then change U's shape and assert T is generated again. This is what catches an input missing from
  the shape.
- `SpriteSheetFilesTest.anUnchangedFileIsNotReadAgain` (new, in `core/src/test/.../sprites`: a file made unreadable
  after the first read, its stamp kept, still gives its sheet).

## G12: Load Scenes one at a time, and keep the last Scene's Actors from reaching the next

**Challenged:** amended — a send is stamped by its sender (the Actor's own stamp, or `sceneChanges` for a Manager)
rather than by `sceneStarted` at queue time, which would drop a Manager's sends while a new Scene's `SceneStart` waits
for the batch thread; the lock order is stated (verified: `onAdded` runs in queue order, and neither the queue lock
nor the camera lock runs Blocks).
**Kind:** bug  ·  **Severity:** low
**Files:** `core/src/main/kotlin/com/pandulapeter/kubrikoCreator/actors/codegen/ScenesCodeGenerator.kt`,
`core/.../actors/codegen/CustomEventDelivery.kt`, `core/.../actors/codegen/CameraCode.kt`,
`core/.../actors/codegen/ActorLifecycleEmitter.kt`, `core/.../actors/codegen/CLAUDE.md`,
`core/src/test/.../actors/codegen/ScenesCodeGeneratorTest.kt`, `CustomEventCodeTest.kt`, `CameraCodeTest.kt`, the golden files

### Problem
In the generated `GeneratedScenes`, `goTo` and `restart` run on whichever thread a Block runs on: the frame's, or
Kubriko's batch thread for an Actor's added Event. `load` reads and writes `currentScene` and `loading` with no
synchronization (neither is `@Volatile`):

```kotlin
private fun load(scene: String, isFirst: Boolean) {
    currentScene = scene
    loading?.cancel()
    loading = scope.launch { ... actorManager.removeAll(); actorManager.add(managerActors) ... }
}
```

Two concurrent calls can both cancel the old job and both launch, so two Scenes load into one; and a cancelled job past
its last suspension point still removes and adds. Left from G6 (`1c9be9846`, which drops queued custom Events at a
Scene change): the queues are cleared in the job, but an Actor of the old Scene whose add was queued before the
`removeAll` gets its `onAdded` on the batch thread after the clear, so its added Event's send reaches the new Scene.
The same Actor also reads the new `sceneChanges` in `onAdded`, so when `removeAll` removes it, its removed Event runs
as if it were removed while the Scene plays (`ActorLifecycleEmitter.appendOnRemoved`'s `leftWithScene`), and it may
move the camera of the new Scene.

### Fix
In the generated class (common code, so no `synchronized`; the spin lock pattern of `_withQueueLock` and
`withCameraLock`, through `AtomicsCode`):
- A `_loadLock` held by `goTo`, `restart`, and `load` for their bookkeeping, and by the job for its apply step.
  `currentScene` becomes `@Volatile`, written only under it; `load` increments a `_loads` counter and the job captures
  it, then applies (`startScene`, `removeAll`, the adds) under the lock only if `_loads` is still its number. `restart`'s
  `loading?.isActive` check is made under the lock too. The apply step takes `withCameraLock` (`startScene`) and
  `_withQueueLock` (the clears) inside `_loadLock`, never the other way round: neither of those runs a Block, so nothing
  holding them reaches `goTo` or `restart`. Reading the Scene (`deserializeActors`) stays outside the lock.
- A batch-ordered Scene start: the apply step adds, right after `removeAll`, a fresh instance of a private
  `SceneStart(number)` Actor (never serialized, invisible, no traits), whose `onAdded` sets a `@Volatile sceneStarted =
  number`. The engine runs `onAdded` in the order the operations were queued (`engine/CLAUDE.md` → Actor Batch
  Processing), so every Actor queued before the Scene change gets its `onAdded` before it, and every Actor of the new
  Scene after. A fresh instance each time, since re-adding one already present calls nothing.
- Actors stamp `sceneChangesWhenAdded = scenes.sceneStarted` (`ActorLifecycleEmitter.appendOnAdded`), not
  `sceneChanges`; `leftWithScene` and the camera's `isOfSceneShown` keep comparing with `sceneChanges`, which the apply
  step still increments before `removeAll`. An old Actor whose `onAdded` runs late is then stamped with the old number
  and counts as having left with its Scene.
- Each queued custom Event send gets a stamp column (`IntArray`, `CustomEventDelivery.columnsOf`), passed by the call
  site: an Actor type's send passes its own `sceneChangesWhenAdded` (so a type that sends one keeps it:
  `keepsSceneChanges` becomes true for it; a removed Actor's is `NOT_IN_SCENE`, so its late sends are dropped too), a
  Manager type's `sceneChanges` as it reads it then.
  `_sendQueued…` drops a send whose stamp isn't `sceneChanges`. Not `sceneStarted` read at queue time: between the apply
  step's `startScene` and `SceneStart`'s `onAdded` on the batch thread, `sceneStarted` still holds the old number while
  `sceneChanges` holds the new, so a Manager's send from the frame thread in that window would be dropped, though
  Managers belong to every Scene. The clear in the job stays as memory hygiene.
- The first Scene adds no `SceneStart` and changes no number, as now.

The window this can't close: an Actor a Manager adds from the frame thread exactly between the apply step's
`removeAll` and its `SceneStart` add is stamped with the old number; the codegen `CLAUDE.md` says so. Update its lines on
"Added and removed Events" and "Custom Events" for the stamps.

### Tests
- `ScenesCodeGeneratorTest`: the load lock, the `_loads` check, and the `SceneStart` add after `removeAll`.
- `CustomEventCodeTest.aQueuedSendCarriesTheSceneItWasQueuedIn` (an Actor type's send passes its
  `sceneChangesWhenAdded`, a Manager type's `sceneChanges`) and `aSendFromAnEndedSceneIsDropped` (generated text).
- `CameraCodeTest`, `ActorTypeCodeGeneratorTest`: the stamp reads `sceneStarted`.
- Once `01-proof-and-foundations.md`'s harness lands: a behavior test where an old Scene's Actor added during a Go to
  Scene sends a custom Event from its added Event, which no Actor or Manager of the new Scene receives, and whose removed
  Event doesn't run.

## I5: Delete the checkpoint contents no assistant turn holds any longer

**Challenged:** amended — `release` no longer takes the monitor `take` holds for a whole project walk (it would block the
main thread); comparison-only copies keep a checkpoint from being shared by two holders, one of which would free the
other's content; a failed Undo keeps its checkpoints; joined to A12's forgetting and A1's baseline.
**Kind:** bug  ·  **Severity:** low
**Files:** `core/src/main/kotlin/com/pandulapeter/kubrikoCreator/project/FileCheckpoints.kt`,
`commands/src/main/kotlin/com/pandulapeter/kubrikoCreator/commands/AssistantTurns.kt`, `core/.../project/CLAUDE.md`,
`core/src/test/.../project/FileCheckpointsTest.kt`, `commands/src/test/.../commands/TurnUndoTest.kt`

### Problem
`FileCheckpoints.take()` keeps every distinct content of every project file under `.kubriko/local/checkpoints`
(`keep(file.readBytes())`), and nothing ever deletes one until the next session's first `take`. Since `3a5ad25a7`,
`AssistantTurns.keep`, `forget`, and an undo drop a turn's `FileCheckpoint`s from memory, but their content files stay on
disk: a long session of AI turns over a project with large sprites or music grows the folder by every version of every
file a turn touched. The first `take` copying the whole project is what undo needs and stays; when it is taken belongs
with A12 (`assistant-and-commands.md`), which moves it off the turn's start.

### Fix
- `FileCheckpoint` gets an internal `isReleased` flag; `FileCheckpoints` counts, per content hash, the unreleased
  checkpoints holding it (incremented in `take`).
- `FileCheckpoints.release(checkpoint)`: marks it (an atomic flag, so a second release does nothing) and hands it to a
  `ConcurrentLinkedQueue` of released checkpoints, never taking the class's monitor: `take` holds that monitor for the
  whole walk of the project, seconds on a large one, and `AssistantTurns` releases on the main thread. `take()` first
  drains the queue (decrementing each released checkpoint's hashes), then deletes the content files whose count is 0
  and that `known` doesn't name (the next `take` reuses `known`'s hashes without reading the file again, so those must
  stay), then walks.
- `FileCheckpoint.forComparing()`: a copy with the same hashes that is never counted and refuses `restore` and
  `contentAt` (`IllegalArgumentException`), for holders that only compare (`changesUntil`): A12's `lastChecked` and A1's
  approval baseline. Releasing is per object, so a checkpoint two holders share would lose its content when the first
  lets go; these copies keep any checkpoint from having two holders.
- `AssistantTurns` releases a turn's `before` and whatever later checkpoints it holds wherever it drops the turn (`keep`,
  `forget`, A12's forgetting of the oldest turns, and `undo` once `restore` succeeded, not when it throws and the turn is
  put back), and the checkpoints `newPageMistakes` takes for one look, unless A12 keeps that look as the turn's `after`
  (`pageBefore` reads content from `after`). `filesOthersChanged` takes no checkpoint of its own.
- If A1 or A12 landed before this, convert their holders to `forComparing()` copies here.
- `project/CLAUDE.md`: checkpoint contents live as long as a turn holds them.

### Tests
`FileCheckpointsTest.aReleasedCheckpointsContentIsDeletedByTheNextTake`,
`contentStillKnownIsKeptAfterItsCheckpointIsReleased`, `restoringFromAnUnreleasedCheckpointStillWorks`,
`releasingWhileATakeRunsDoesNotWaitForIt` (a release from another thread returns while `take` is held in its walk),
`aComparingCopyNeverHoldsContent`; `TurnUndoTest.keepingATurnReleasesItsCheckpoints` (the store folder holds no file only
that turn's checkpoint named) and `aFailedUndoKeepsItsCheckpoints`.

## I8: Refuse the names Windows keeps for devices wherever a name becomes a file or a folder

**Challenged:** amended — the project's custom Blocks are files named after them (`.kubriko/projectBlocks/<name>.json`,
`NamedDefinitionFiles.projectBlocks`), and their lowercase names (`con`, `aux`, `nul`, `com1`) pass every rule today, so
`CustomBlockNaming` refuses the reserved names too; and the loader of custom Events and project custom Blocks, which
reads file names by these rules, then reports such a file as misnamed, which is said.
**Kind:** bug  ·  **Severity:** low
**Files:** `core/src/main/kotlin/com/pandulapeter/kubrikoCreator/actors/NameFlaw.kt`, `core/.../actors/NameProblem.kt`,
`core/.../actors/BlockTypeNaming.kt` (types and, through it, custom Events), `core/.../actors/FolderPaths.kt` (folders and
pages), `core/.../scenes/SceneNaming.kt`, `core/.../actors/ResourceKind.kt`, `core/.../screenplay/DocumentNaming.kt`,
`core/.../actors/codegen/ManagerComposables.kt`, `core/.../actors/CustomBlockNaming.kt`,
`template/src/main/kotlin/com/pandulapeter/kubrikoCreator/template/ProjectNaming.kt`,
`template/.../template/TemplateProblem.kt`, `src/main/kotlin/com/pandulapeter/kubrikoCreator/ui/texts/NameProblemTexts.kt`,
the app's and template's `strings.xml`, the matching tests

### Problem
`CON`, `PRN`, `AUX`, `NUL`, `COM0` to `COM9`, and `LPT0` to `LPT9`, in any case and with any extension, can't be file
or folder names on Windows. Every naming rule built on `NameFlaw.of` accepts them, e.g. `SceneNaming.validate("con")`,
an Actor type `Aux` (`.kubriko/actors/Aux.json`, `Aux.kt`), a page or folder `nul`, a sprite `com1`, a Composable
`con` (`ManagerComposables.pathOf` → `con.kt`), and a new project named "Con", whose `ProjectNaming.projectId` folder is
`con`. The project then can't be checked out or built on Windows, and Creator's own write there fails.

### Fix
- `NameFlaw.isReservedOnWindows(part: String): Boolean`: the part before its first `.`, trailing spaces dropped,
  compared ignoring case with the list above. A separate function rather than a new `NameFlaw` entry, since names that
  never become files (Properties, states, Timers, routines, rule groups) mustn't be refused.
- `NameProblem.NAME_RESERVED_ON_WINDOWS("Windows keeps that name for a device, so no file or folder can have it. Try
  another one.")`, with its `NameProblemTexts` line and string, checked in the `null ->` branch of `BlockTypeNaming`,
  `FolderPaths.validateName`, `SceneNaming.validate` (each part), `ResourceKind`'s `validateParts`, and
  `DocumentNaming.partProblemOf`; `ManagerComposables.isValidFunctionName` returns false for one.
- `CustomBlockNaming.validate` checks it in its `null ->` branch as well: a project custom Block is a file of its own
  (`NamedDefinitionFiles.projectBlocks`, `isValidName = CustomBlockNaming::isValid`), while a type's own are not; one
  rule for every custom Block is simpler than passing the owner to every caller (`AddEvent`, `RenameCustomBlock`,
  `validateCustomBlock`, the UI's `CustomBlockSection`), and only these lowercase device names (`con`, `prn`, `aux`,
  `nul`, `com0`…`com9`, `lpt0`…`lpt9`) are lost.
- `NamedDefinitionFiles` loads custom Events and project custom Blocks only under names its `isValidName` accepts
  (`CustomEventNaming::isValid`, which is `BlockTypeNaming.validate`, and `CustomBlockNaming::isValid`), so an existing
  `con.json` there is then reported like any other name the rules refuse; that is right, since the project can't be
  checked out on Windows with it, and with one project format there is nothing to migrate. The type store's own load
  check (`isWellFormed`, `isReserved`) is left as it is, so an existing `Aux.json` type still loads and only a new name
  or a rename is refused.
- `ProjectNaming.projectId` appends `-game` to an id that is reserved ("con" becomes "con-game"), and
  `validatePackageName` refuses a reserved segment with `TemplateProblem.PACKAGE_NAME_RESERVED_ON_WINDOWS` (its string in
  the template module).

### Tests
`NameFlawTest.theNamesWindowsKeepsAreFoundInAnyCaseAndWithAnyExtension` (and `console`, `COM10`, `conference` are not);
one case per validator (`BlockTypeNamingTest`, `ResourceKindTest`, `DocumentNamingTest`, `ManagerComposablesTest`,
`ProjectNamingTest`, and new `CustomBlockNamingTest`, `SceneNamingTest`, and `FolderPathsTest` in `core/src/test`, which
have none yet).

## G5: Carry a routine's Wait overshoot into the next Wait reached on the same frame

**Challenged:** sound
**Kind:** bug  ·  **Severity:** low
**Files:** `core/src/main/kotlin/com/pandulapeter/kubrikoCreator/actors/codegen/RoutineCode.kt`,
`core/.../actors/codegen/CLAUDE.md`, `core/src/test/.../actors/codegen/RoutineCodeTest.kt`,
`CustomBlockTakingTimeCodeTest.kt`, `NamedRoutineCodeTest.kt`, the golden files

### Problem
A Wait counts down and ends once it reaches zero, throwing away how far past zero the frame took it:

```kotlin
// RoutineCode.emitTimed, TimeBlock.Wait
current += "${prefix}Wait = ${NumberValueCode.milliseconds(block.seconds, scope)}"
...
current += "${prefix}Wait -= $DELTA_TIME"
current += "if (${prefix}Wait > 0) return"
```

A routine of Repeat forever, Wait 0.1 seconds, and Spawn at 60 frames per second spawns every 112 ms, not 100, and
drifts against a repeating Timer of 0.1 seconds, which carries its overshoot (`ActorClassCode.appendTimerCountdown`).

### Fix
In a routine whose Blocks hold a Wait (`waits`), declare a local `var _waitOvershoot = 0` beside `_run`. A Wait that
ends sets `_waitOvershoot = -${prefix}Wait`; a Wait that starts sets
`${prefix}Wait = (<milliseconds> - _waitOvershoot).coerceAtLeast(0)` and then `_waitOvershoot = 0`. A local rather than
a field, so the overshoot only carries within the frame it happened in: a Wait reached on a later frame (after a Wait
until, a moving Block, a custom Block taking time, or a Repeat forever's round) starts whole, and a routine restarted or
stopped meanwhile carries nothing. A Wait still takes at least one frame (its start still yields), so the carry is at
most one frame's time, as a Timer's. The codegen `CLAUDE.md` line on routines says so.

### Tests
`RoutineCodeTest.aWaitCarriesWhatTheLastWaitOvershotOnTheSameFrame` (the generated lines), and the existing Wait
expectations updated. The behavior test for Wait and Repeat forever in `01-proof-and-foundations.md` checks a 100 ms
Wait at 16 ms frames averages 100 ms over ten rounds.

## I17: Name the desktop installers after the game with only characters every file system takes

**Challenged:** sound
**Kind:** bug  ·  **Severity:** low
**Files:** `template/src/main/resources/templates/starter/build.gradle.kts.template`,
`template/src/main/resources/upgrades/GameIdentity-9.gradle.kts.template`,
`template/src/main/kotlin/com/pandulapeter/kubrikoCreator/template/InstallerNameUpgrade.kt` (new),
`template/.../template/TemplateSteps.kt`, `template/.../template/CLAUDE.md`, `template/src/test/.../template/ProjectUpgraderTest.kt`

### Problem
The game's name may hold any characters (`template/CLAUDE.md` → New projects), and the build hands it straight to
jpackage as the installer's and the app's file name:

```kotlin
// starter/build.gradle.kts.template
compose.desktop.application.nativeDistributions {
    packageName = gameName.get()
```

A game called "Space: The Return" or "AC/DC Tribute" can't be packaged on Windows (`:`, `/`, `\`, `*`, `?`, `"`, `<`,
`>`, `|`, and a trailing dot or space are refused there) or on macOS (`/`, `:`).

### Fix
In both templates, `packageName = gameName.get().replace(Regex("[\\\\/:*?\"<>|]"), " ").replace(Regex(" +"), " ").trim().trimEnd('.').ifEmpty { rootProject.name }`,
the window title and web page keeping the name as it is. A new template version: `InstallerNameUpgrade.BuildFileStep`
(version one above `ProjectUpgrader.CURRENT_VERSION`), added to the `build.gradle.kts` entry of `TemplateSteps.FILES`;
`isDone` when the line `    packageName = gameName.get()` isn't there, `change` replacing exactly that line, and null
(by hand) when it is there more than once. What a Linux package name has to be is left to `13-export.md`'s Linux export.

### Tests
`ProjectUpgraderTest.anInstallerNamedAfterTheGameIsUpgradedToItsSafeName` and `aChangedPackageNameLineIsLeftAlone`;
`ProjectTemplateIntegrationTest` (nightly) builds a template whose game name holds `:` and `/` with `createDistributable`.

## I21: Stop waiting for Gradle to confirm a cancelled operation after 30 seconds

**Challenged:** amended — a wait that gives up ends `run` with the caller's `CancellationException`, so the report is
made where `run` catches it before rethrowing; the connection keeps the unconfirmed operations rather than a flag that
never clears, so one confirmed later no longer keeps the connection open at close, as `GradleWrapperInstaller` checks
`hasEnded` at its own close.
**Kind:** bug  ·  **Severity:** low
**Files:** `gradle-session/src/main/kotlin/com/pandulapeter/kubrikoCreator/gradle/GradleProjectConnection.kt`,
`gradle-session/.../gradle/ToolingOutcome.kt`, `gradle-session/.../gradle/CLAUDE.md`,
`gradle-session/src/test/.../gradle/ToolingOutcomeTest.kt`

### Problem
`GradleProjectConnection.model` and `run` create `ToolingOutcome(cancel = cancellation::cancel)` with the default
`stopTimeout = Duration.INFINITE`, so a cancelled wait returns only once Gradle confirms the stop. A daemon that never
confirms (stuck in a task that ignores cancellation, or wedged) leaves every waiter hanging for good: Play after Stop
(`WorkspaceRunner.stopAndAwait` joins the session), and closing the project, whose `processes.build.close()` then blocks
an IO thread forever, since `ProjectConnection.close` waits for pending operations. `GradleWrapperInstaller` already
uses a 30 s limit and skips `close` for an operation that never confirmed.

### Fix
`GradleProjectConnection` passes `stopTimeout = 30.seconds` (a shared `ToolingOutcome.DEFAULT_STOP_TIMEOUT`, which
`GradleWrapperInstaller` uses too; the template module already depends on gradle-session). A cancelled wait still ends
by rethrowing the caller's `CancellationException` (`ToolingOutcome.await`), so `run` and `model` catch it around
`outcome.await()`: when `!outcome.hasEnded` by then, the wait gave up, so they add the outcome to the connection's
unconfirmed ones (a `ConcurrentLinkedQueue<ToolingOutcome<*>>`), and `run` reports a `GradleBuildEvent.Output` error
("Gradle didn't stop the build within 30 seconds; it may still be running.") before rethrowing. `close()` closes the
connection only when every unconfirmed outcome has ended by then (`hasEnded`), and otherwise leaves it open instead of
blocking, as the wrapper installer does for its one operation. Later operations keep using the connection (the Tooling
API runs them on another daemon while one is busy). `gradle/CLAUDE.md`'s first rule says "until Gradle stopped it, or
30 seconds".

### Tests
`ToolingOutcomeTest.aWaitGivesUpAfterTheDefaultStopTimeout` (with a short timeout injected) and
`anOperationThatNeverConfirmedHasNotEnded`. The close decision is a small function on the connection
(`shouldClose(unconfirmed: Collection<ToolingOutcome<*>>)`: true when every one has ended) with its own test, an
outcome completed after giving up included, since the connection itself needs a real Gradle.

## G11: Read a condition that names a deleted Actor type's state as false, as every broken reference does

**Challenged:** amended — the fix is right; it also turns a type converted to code into a missing one here (converted
types aren't in `actorTypeNames`), which the plan now says, and the test pins that an existing type outside a With
Actors section keeps today's answer.
**Kind:** bug  ·  **Severity:** low
**Files:** `core/src/main/kotlin/com/pandulapeter/kubrikoCreator/actors/codegen/ConditionCode.kt`,
`core/.../actors/codegen/CLAUDE.md`, `core/src/test/.../actors/codegen/StateCodeTest.kt`

### Problem
A condition naming something that doesn't exist reads `false`, whatever its comparison: a missing Property, a deleted
type in the distance and actor count conditions, and a state the type checked doesn't have. The deliberate exceptions,
pinned by tests, are a key not chosen (`anyComposeKeyIsHandledAndUnknownOnesAreLeftOut`) and a Result a custom Block lacks
(`aResultACustomBlockDoesNotHaveIsItsKindsDefault`), and an Actor that isn't another Actor's type is in none of its
states (`theOtherActorsStateIsCheckedThroughItsClassAndTheConstantsOfItsFamilysTopmostClass`). One case breaks the
rule: an "is in state" of a type that was deleted reads `true` under "not in", because the deleted type fails
`canOtherBe`, which is the check for "can't be of it":

```kotlin
// ConditionCode.stateCheckOf
val family = scope.family
if (family == null || !scope.canOtherBe(actorType)) return (!condition.isIn).toString()
```

### Fix
Before that line: `if (actorType !in scope.actorTypeNames) return "false"`. `actorTypeNames` is the block-built Actor
types (`BlockTypeStore.regenerate`'s `actorTypeNames`, passed by both generators, the Manager UI's conditions
included), so a type converted to code counts as missing here too, as it already does for With Actors (`runsFor`), and
its "not in" reads false as well. The codegen `CLAUDE.md` gains the rule in one line: a condition naming a Property,
type, or state that doesn't exist (a type converted to code included) is false under every comparison; a key not
chosen, a missing Result, and an Actor that can't be of a type are the exceptions, each for its reason.

### Tests
`StateCodeTest.aStateOfADeletedActorTypeIsNeverTrue`, for both "in" and "not in", inside a With Actors section, and
outside one (no other Actor), where "not in" of an existing type still reads true.

## M14: Let a type or a custom Event be renamed to a name differing only in capital letters

**Challenged:** amended — `moveWithoutReplacing` reports failure by returning false; a type's Kotlin body files, named
after it, were left out (refused today, and their `ReplaceFiles` move would delete the file it just wrote on such a
disk, either way); custom Events queue their move where `ProjectDefinitions` replaces one.
**Kind:** UX  ·  **Severity:** low
**Files:** `core/src/main/kotlin/com/pandulapeter/kubrikoCreator/actors/store/PendingWrite.kt`,
`core/.../actors/store/BlockTypeBatchWriter.kt`, `core/.../actors/store/BlockTypeRepository.kt`,
`core/.../actors/store/BlockTypeStore.kt`, `core/.../actors/store/CaseRenames.kt` (new),
`core/.../actors/store/NamedDefinitionFiles.kt`, `core/.../actors/store/BlockTypesController.kt`,
`core/.../actors/store/ProjectDefinitions.kt`,
`commands/src/main/kotlin/com/pandulapeter/kubrikoCreator/commands/actorTypes/RenameActorType.kt`,
`commands/.../commands/managerTypes/RenameManagerType.kt`, `commands/.../commands/customEvents/RenameCustomEvent.kt`,
`commands/.../commands/CLAUDE.md`, `git/src/main/.../git/JGitRepository.kt`,
`git/src/test/kotlin/com/pandulapeter/kubrikoCreator/testing/GitRepositoryContract.kt`, tests named below

**Decision:** make case-only renames work for types and custom Events, and keep folders refused with today's honest
reason (recommended: a type's or Event's name is code, where the case is the point, while a folder's only orders the
tree, and its rename touches Scenes, sprites, audio, and pages through `relocateFolder`), or do folders too.

### Problem
Since `5bb3352de` such a rename is refused with `NAME_DIFFERS_ONLY_IN_CASE` ("Rename it to another name first"). The
reason is real: `BlockTypesController.rename` queues `Save(new)` then `Delete(old)`, and on a disk that ignores case
`Player.json` and `PLAYER.json` are one file, so the delete would remove the type just written; the custom Events'
`NamedDefinitionFiles.delete(fileOf(old))` would do the same. Even without the delete, `writeTextAtomically` keeps the
old entry's case, so the file would stay `Player.json` holding `PLAYER`, which the next load reports as named other than
its file.

### Fix
- A `PendingWrite.RenameCase(kind, oldName, newName)` (and one for custom Events), queued by the controller's rename in
  place of `Delete(old)` when the names differ only in case, before the saves. The batch writer calls a new
  `BlockTypeRepository.renameCase`, which moves the definition file and the generated class to the new case through
  `File.moveWithoutReplacing` (foundation, which goes through a temporary name for a case-only move), updates
  `filesByName` and `GeneratedCodeFiles.forget(old)`, records both paths in `OwnWrites` (with C1's writers, when C1 is
  in), and then lets the save write over the moved file. `moveWithoutReplacing` returns false rather than throwing, so
  `renameCase` throws an `IOException` on false, and the batch stops there with the type as it was (the store's
  failed-write path). On a disk that tells case apart it is an ordinary move. `PendingWrite.withoutOverwrittenSaves`
  keeps it in place (it is an "other" write). `renameCase` is a new `BlockTypeRepository` member, so the fakes implement
  it. Custom Events have no controller rename: `RenameCustomEvent` replaces the Event (`changeCustomEvent` with
  `replacedName`), so `ProjectDefinitions` queues their `RenameCase` where it would queue the delete of the replaced name.
- A type's custom Blocks written in Kotlin live in files named after the type (`KotlinBodies.pathOf`), which
  `kotlinBodyFilesOfRenamedType` moves through `ReplaceFiles` as the old path deleted and the new one written. On a disk
  that ignores case the new path "exists" (it is the old file), so today such a rename is refused with
  `KOTLIN_BODY_FILE_TAKEN`: tell that case apart (`Files.isSameFile`) instead of refusing. And `ReplaceFiles.apply`
  makes its deletions before its writes, in `apply` and in its rollback, so neither the rename nor its inverse (old
  written, new deleted) deletes the file it just wrote under the other case. `TypeRenaming.kt`, `KotlinBodyFiles.kt`,
  and `ReplaceFiles.kt` join the files.
- The commands drop `isCaseOnlyRefused` for types and custom Events and validate the new name against the taken names
  minus the old one (`BlockTypeNaming.validate(newName, takenTypeNames() - oldName)`), so `TYPE_TAKEN` doesn't fire on
  the type itself. Undo is the same rename back.
- Git: on a case-insensitive disk git may keep the old case in its index. The `git` module stages a rename whose paths
  differ only in case as a removal of the old path and an addition of the new one; `GitRepositoryContract` gains the
  case.
- `commands/CLAUDE.md`: case-only renames are refused only for folders, Scenes, and resources.

### Tests
- `BlockTypeStoreTest.aCaseOnlyRenameLeavesOneFileNamedTheNewWay` (the directory listing holds exactly `PLAYER.json`
  and the generated `PLAYER.kt`), and the same for a custom Event.
- `BlockTypesControllerTest.aCaseOnlyRenameIsWrittenWithoutDeletingTheType` and `aFailedCaseOnlyMoveLeavesTheTypeAsItWas`.
- `RenameActorTypeTest.aCaseOnlyRenameMovesTheKotlinBodiesAndItsUndoMovesThemBack` (the listing holds one body file, named
  the new way, then the old way after Undo), and `ReplaceFilesTest.deletionsGoBeforeWrites`.
- `RenamingTest`: types and custom Events accept a case-only rename; folders still refuse it.
- `GitRepositoryContract.aCaseOnlyRenameIsCommittedWithTheNewCase`, run by the JGit repository and its fake.

## G15: Say once that a Scene couldn't be loaded when an Event asks for it every frame

**Challenged:** amended — reporting once leaves the retry itself running (a coroutine, a read, and an exception every
frame or two, and on the web a request each), so the chosen design also waits a second between tries.
**Kind:** bug  ·  **Severity:** low
**Files:** `core/…/actors/codegen/ScenesCodeGenerator.kt`, `core/src/test/…/actors/codegen/ScenesCodeGeneratorTest.kt`,
`core/src/test/resources/generated/GeneratedScenes.kt.txt`

### Problem

In the generated `GeneratedScenes`, `load` puts `currentScene` back to `shownScene` when the Scene's file can't be
read or decoded, so that `goTo` tries again when asked again. An Event that runs every frame with a Go to Scene to
such a Scene therefore starts a new `load` as soon as the last attempt ends: the file is read again, and
`Logger.log` and `println` report "The Scene … couldn't be loaded." again, every frame or two for as long as the
game runs.

### Fix

Chosen: 1.

1. **Report once per Scene name, and wait between tries**: a set of the names already reported, cleared when any
   Scene loads, and the time of the last failed try per name: `goTo` ignores a Scene that failed less than a second
   ago (`TimeSource.Monotonic`, no allocation in the frames that ask), so an Event asking every frame reads the file
   once a second rather than once a frame (on the web each read is a request), and a file that appears later is still
   found.
2. **A limit on tries**: after a few failures in a row for one name, `goTo` ignores it until another Scene loads.
   Stops the reads too, but a Scene that would have loaded on a later try never does.
3. **Leave it**: a Scene that can't be read is a broken project, and the repeated line is at least loud.

### Tests
- `ScenesCodeGeneratorTest`: the generated `load` reports through the guard, and a successful load clears it; the
  golden `GeneratedScenes.kt.txt` is updated (`KUBRIKO_CREATOR_UPDATE_GOLDEN=true`).
- With G14's harness (`../01-proof-and-foundations.md` → Generated code that runs), which this test waits for: a Go
  to Scene every frame to a missing Scene logs one line and reads its file once in 60 frames.

## I22: Don't force every generated file to the disk when many are written at once

**Challenged:** amended — leaving it is chosen, and what that takes is written down (one line in foundation's
`CLAUDE.md`), so the plan has an end.
**Kind:** optimization  ·  **Severity:** low
**Files:** `foundation/…/foundation/AtomicFileWrites.kt`, `core/…/actors/store/GeneratedCodeFiles.kt`,
`core/…/actors/codegen/GeneratedFile.kt`, `foundation/src/test/…/foundation/AtomicFileWritesTest.kt`,
`core/src/test/…/actors/store/` (the generated files' tests), `foundation/…/foundation/CLAUDE.md`

### Problem

Since `ab44ad2ab`, `writeTextAtomically` forces the new content to the disk (`FileChannel.force(true)`) before the
move. Measured on the development Mac (APFS, internal SSD, JDK 21), 400 files of 10 KB each, three rounds: 1.7 to 1.9
seconds forced (new files and replaced ones alike) against 0.09 to 0.12 seconds with the same temporary file and atomic
move without the force, so about 4.4 ms per file; the force alone on one file is 3.9 ms. Slower disks and Windows cost
more.

`GeneratedCodeFiles.writeUnlessChangedByHand` writes only the files whose text changed, so an ordinary edit pays for
one or two files. Everything is written at once when a project's code is generated for the first time, when a
Creator upgrade changes what is generated, and when a change reaches every type (a rename every type refers to):
about 2 seconds for 400 types, off the main thread.

### What was learned

Skipping the force for generated code alone is not safe as the code is: a file a power loss leaves empty or cut
short fails `GeneratedFile.isUnchanged` (no header, or a checksum that no longer matches), so
`writeUnlessChangedByHand` takes it for changed by hand and never writes it again, and the build stays broken until
the user discards the "changes made by hand". The force is what rules that out today.

### Fix

One of:

1. **Unforced writes for generated code, with torn files recognized**: `writeTextAtomically` gets a defaulted
   parameter the generated files' writer turns off, and an empty generated file counts as Creator's own (it is what an
   unforced move most often leaves after a power loss). A file cut in the middle would still pass for changed by
   hand; its header's checksum can't tell that from an edit.
2. **Leave it**: the cost is rare, off the main thread, and bounded (4 to 5 ms per file), and every file stays safe
   under one rule.

Chosen: 2. Carrying it out is one line in `foundation/…/foundation/CLAUDE.md`: generated code is forced to the disk
like every other file, because a file torn by a power loss fails `GeneratedFile.isUnchanged` and would be kept as
changed by hand; about 4 ms per file on an SSD, paid for every file only when everything is generated at once. This
plan is deleted with that commit. The first design is taken up again only when `CreatorBenchmarkTest` shows a first
generation long enough to matter.

### Tests
- For 1: `AtomicFileWritesTest` covers the unforced path's content, permissions, and link handling as the forced
  one's; the generated files' tests add that an empty generated file is written again and isn't listed as changed by
  hand, while one cut after its header is.

## Dropped after verification

None: every finding of this file still holds at `6cf9e992e`, G11, G12, M4, and M14 in the narrowed form the landed
commits left.
