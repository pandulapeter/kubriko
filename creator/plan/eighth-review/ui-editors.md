<!--
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# ui-editors: actorTypes, scenes, sprites, screenplay, customEvents, gameMap

Reviewed by reading only, at 2c10b836c: nothing was built, run, or measured. `verified` means the code path was traced
through its callers; every time in milliseconds is an estimate. Paths are relative to
`creator/`, `UI` = `src/main/kotlin/com/pandulapeter/kubrikoCreator/ui`.

### UI-EDITORS-1 Two equal health findings crash the Game map (duplicate lazy grid key)
severity: high · kind: bug · effort: S · verified (path and duplicate traced; the crash itself not run)
where: UI/gameMap/GameMapHealth.kt:38 `items(findings, key = { "health:$it" }, …)`; the duplicates come from
commands/…/context/HealthChecks.kt, `type.events.forEach { … add(HealthFinding(kind, RelationSubject.Type(type.name), other)) }`
(COLLISION_WITH_ABSENT_TYPE, REACTION_TO_ABSENT_TYPE, TIMER_NEVER_STARTED), which adds one finding per Event and names
neither the Event nor its state.
scenario: an Actor type has two Collision Events with `Wall`, one while `Idle` and one while `Running` (or simply the same
Event twice: `validateEvent` and `add_event` don't refuse it), and no Scene places a Wall yet. That gives two equal
data class instances, so two equal keys. Neither `healthFindings()`, `ProjectHealth`, nor `GameMapState` removes
duplicates (only `MissingReferenceChecks` does, for its own). Compose throws "Key … was already used" as soon as both rows
are laid out, and they are the first rows of the map. The window's exception handler recovers, but the map fails again
whenever it is shown. The same happens for two "Timer finished" Events of one Timer that is never started. The per-type
hints list (`HealthHintsList`) shows the same sentence twice, without crashing.
fix: `.distinct()` on the whole result of `HealthChecks.of` (and of `CommandContext.healthFindings()`, which adds more
lists after it), and, so that no future check can crash the map, keys that can't clash (index-based, or an occurrence
count). Tests: `HealthChecks` gives one finding for two such Events; `GameMapViewTest` shows a map given two equal findings.

### UI-EDITORS-2 A custom Block's own fields take the space of its Blocks, down to none
severity: high · kind: ux · effort: M · verified
where: UI/actorTypes/EventBlocks.kt:101-165: `Column { key(listIdentity) { Row(header); eventSection(event) } HorizontalDivider(); BlockList(… fillMaxSize()) }`;
the section is filled in UI/actorTypes/BlockTypeEditor.kt (`CustomBlockSection`, `RuleGroupSection`, `LocalValuesSection`).
scenario: the section is a plain Column that neither scrolls nor folds, measured before the list, and `BlockTypeEditorBody`
gives it only `fillMaxHeight()`. A custom Block shows its name, description, sentence, category, result, Kotlin choice, one
row per parameter, and one row per local value: around 300 dp before the first parameter, and some 45 dp for each row. With
6 parameters and 4 local values on a laptop screen the Blocks get no height at all, and the last rows are cut off with no way
to reach them. An ordinary Event with many local values has the same problem.
fix: make the header sections the first items of the Blocks' LazyColumn, so that all of it scrolls together. That needs an
offset in `lazyListDropTarget`/`laidOutRows` (which assume that the first `rowCount` items are the rows) and in
`animateScrollToItem(addedBlock.index)`. Smaller step: a fold (closed by default once there are Blocks) and a height limit
with scrolling. Test: an offscreen editor at 1280x720 with 8 parameters and 5 local values, whose last Block can be scrolled
to and dropped after.

### UI-EDITORS-3 The sprite canvas draws the checkerboard square by square over the whole zoomed image on every mouse move
severity: high · kind: performance · effort: S · verified (counts computed, not timed)
where: UI/sprites/SpriteCheckerboard.kt:22-37 loops over all of `bounds`, called with the whole image by
UI/sprites/SpriteCanvas.kt:125 `drawCheckerboard(imageBounds)`; the same Canvas block reads `state.cursor` (line 169).
scenario: `clipRect` limits what is seen, not the loop. Squares are 8 px, so a 256x256 sprite at zoom 32 is 8192 px wide:
1024 x 1024 / 2 = 524,288 `drawRect` calls per frame. A 1024x1024 background at zoom 8 is the same, and at zoom 32 it is
8.4 million. Every pixel the pointer crosses changes `state.cursor`, and every step of a stroke or a pan redraws too, so
drawing on anything but a small sprite stutters or stops. Floating pixels draw up to two more checkerboards.
fix: intersect `bounds` with the canvas, starting at the first visible square and keeping its phase, or fill the rectangle
with one repeating 2x2-square `ImageShader` brush (a single call), shared with ui-components'
`Modifier.checkerboard`, which has the same loop and its own copy of the colors. Draw the cursor outline and the stroke in
a second Canvas over the image. Test: a function giving the visible squares stays bounded by the canvas size at any zoom.

### UI-EDITORS-4 Filling, shapes, and selections on a large sprite make boxed objects per pixel on the UI thread
severity: medium · kind: performance · effort: M · verified (path; times plausible)
where: `PixelShapes.floodFill`/`rectangle`/`ellipse` return `List<Pair<Int, Int>>` (floodFill also makes a List and four Pairs
per pixel, and boxes its queue); UI/sprites/SpriteStrokes.kt:45 `covered.distinct().filter { … }.map { … Pixel(…) }`;
UI/sprites/SpriteStrokes.kt:75 `pixelsOn`; UI/sprites/SpriteEditorState.kt `updateStroke`, `clearedPixels`.
scenario: sprites may be 4096x4096 (`EditSprite.MAXIMUM_SIZE`). A fill of an empty 1024x1024 image makes several million
objects and a million-entry hash set on the press, on the UI thread. A filled rectangle or ellipse is worked out from
scratch on every pointer move, so dragging one across such an image does that per move. Expect a freeze of a second or so
for the first, and an unusable drag for the second.
fix: represent covered pixels as a mask (an `IntArray` of colors, or a BitSet, with its bounds) in `PixelShapes`, a scanline
fill, and drop the `distinct()` (rectangle, ellipse, and fill never repeat a pixel). Draw a dragged shape as the overlay
bitmap directly from the mask. Test: the existing shape and fill tests against the mask, plus a 2048x2048 fill in the benchmark.

### UI-EDITORS-5 An outside change to a page throws away what was typed since the last pause
severity: medium · kind: bug · effort: M · verified (documented behaviour, shown here to lose text)
where: UI/screenplay/PageEditorState.kt:53-58 `onPageChanged` → `session = null; text = page`, without saving or keeping the draft;
UI/screenplay/PageEditor.kt:107-112 restarts the 600 ms delay on every letter.
scenario: the user types a paragraph on a page while the assistant ticks off a Planned item elsewhere on the same page (what the
writers' room does), or git or another program changes it. The delay only ends once typing pauses, so everything typed
without a pause is unsaved; the field disappears under the caret, the text is gone with no undo step, and the next keys go
nowhere. `ui/screenplay/CLAUDE.md` says that a change from elsewhere ends the typing, but not that text is lost, and
`aChangeMadeElsewhereWhileTypingEndsTyping` pins only the ending.
fix: re-anchor instead of dropping. When the changed page still holds the chunk as it was last saved (once, or nearest its old
place), build a new `Frame` around it and keep the draft and the caret. When the chunk itself changed, keep the draft as a
conflict (offer "Keep mine" and "Load theirs", as the sprite editor does). Also save at least every few seconds while typing
goes on. Tests in `PageEditorStateTest`: a change above, a change below, and a change inside the chunk typed into.

### UI-EDITORS-6 Choosing a sprite's frames makes two undo steps, and resizes the type even if cutting failed
severity: medium · kind: bug · effort: S · verified
where: UI/actorTypes/AppearanceColumn.kt:118-123 `onSheetChange(sprite, sheet)` then `onChange(SetAppearance.Input(…, width = width, height = height))`.
scenario: one Save in the frames dialog dispatches `SetSpriteSheet` and `SetAppearance`. Only the same command merges
(`Invocation.mergesWith`), so one Undo gives back the old size and leaves the sprite cut: a state the user never made, with the
whole sheet's size on a type drawn as one frame. `SetSpriteSheet.apply` can also fail (SPRITE_SHEET_DOES_NOT_FIT, a file that
can't be written) after validation passed, and the size changes anyway.
fix: one command for both, through `CompositeCommand` (it rolls back a failed part; it is `internal` to `commands`, so it needs a way in from the UI). Test: one undo
after cutting restores both, and a failing cut leaves the size.

### UI-EDITORS-7 The Actor list scrolls back to the selected Actor on every change to the Scene
severity: medium · kind: ux · effort: S · verified
where: UI/scenes/SceneActorList.kt:90-96 `LaunchedEffect(lastSelectedId, shown) { … if (…none { it.index == index }) listState.animateScrollToItem(index) }`.
scenario: `shown` is a new list after every load. With an Actor selected near the top, the user scrolls a list of 5,000
Actors to look for another one while the assistant places Actors, or an undo runs: each change animates the list back, so it
can't be browsed during an AI turn. The KDoc promises scrolling only "whenever it is selected elsewhere".
fix: scroll once per selection: key the effect by `lastSelectedId`, `query`, and whether the Actor is in `shown` (for one just
placed, which arrives with the next load), and not by the list. Test: with the list scrolled away, a changed `entries` leaves
`firstVisibleItemIndex`; a new selection scrolls.

### UI-EDITORS-8 With thousands of Actors selected, each arrow key repeat parses every one's JSON
severity: low · kind: performance · effort: S · verified (path; times plausible)
where: UI/scenes/SceneCanvasGestures.kt:257-265: `place(nudge)` → `movesOf` → `SceneDocument.positionOf(entry.state)` for every
Actor, on each repeat; UI/scenes/SceneInspector.kt:197-202 with SharedActorValues.kt:77 and :87 parses each state twice more after each load.
scenario: Select all in a Scene of 5,000 Actors, then hold an arrow: 5,000 JSON parses on the UI thread per repeat (about 30 a
second), then 10,000 for the inspector when the change comes back. A pointer drag avoids it by keeping `starts`.
fix: keep the starting positions in `Nudge` and read them again only in `onLoaded`; parse each state once in `SelectedActor`.
Test: a nudge of N Actors reads positions once per load.

### UI-EDITORS-9 The family of every Actor type is rebuilt several times per letter typed
severity: low · kind: performance · effort: S · verified (path; the cost matters only at the size stated)
where: UI/WorkspaceCenter.kt:131 (`KotlinParent.withSpritesDrawn` for the Scene, worked out with no Scene open too), :372-374
(`KotlinParent.of(definition, ActorTypeFamily(…))`), and UI/SidebarDragPreview.kt:58, all keyed by `blockTypes`, which changes
with every edit of any Block.
scenario: `TypeEditorContextCache` exists so that a keystroke doesn't rebuild the family, and these go around it. When a
hand-written parent draws its Actors, `of` runs for every type and each run goes through the whole family (`familyOf(rootOf)` and
`clashWith`), so F types of one family cost F x F per letter: 250,000 definition checks at 500.
fix: take the family from the cache's context; in `withSpritesDrawn` work the parent out once per root; and compute the Scene's
types only while a Scene is open. Test: counting calls of `clashWith` per family, or a benchmark case.

### UI-EDITORS-10 Rules are rows without keys, and their possible moves are worked out again on every edit of the type
severity: low · kind: bug/performance · effort: S · verified
where: UI/actorTypes/RulesSection.kt:118-134 (`keys` is computed, but `group.rules.forEach` has no `key(keys[index])`), and
`remember(rules, definition) { RuleDrops(rules, definition) }`, whose `up`/`down` run for every rule in composition.
scenario: after a move or a removal, hover, an open menu, focus, and the arrival fade stay with the position: adding a rule at the
top fades in the last row instead. Typing in any Block of the type replaces `definition`, so every rule asks
`RuleList.moved` again for its nearest places; rules inside sections, whose neighbours refuse, try gap after gap (R x R calls,
each scanning the rules).
fix: wrap the row in `key(keys[index])`, and work `up`/`down` out when a menu opens (offering both, disabled when there is none), or
key `RuleDrops` by the Decide the state Events alone. Test: the arrival flash is on the added rule; typing elsewhere calls `moved` never.

### UI-EDITORS-11 An operation dialog of the sprite editor applies an older number than the one it shows
severity: low · kind: bug · effort: S · verified
where: UI/sprites/SpriteOperationDialog.kt:62-70 and 113-119: `WholeNumber` reports only valid whole numbers, so `first` keeps the last
valid one, and Apply is enabled by `operation != null`.
scenario: Image > Scale, clear the "2" or type "2.5": the field is marked invalid, Apply stays enabled, and scales by 2.
fix: let the field report that it holds nothing valid (`Int?`), and disable Apply then. Test: Apply is disabled with "2.5" and with an empty field.

### UI-EDITORS-12 A refused save drops the offer to load the other version of the sprite
severity: low · kind: bug · effort: S · verified
where: UI/sprites/SpriteEditor.kt, `SpriteEditorState.save`: `keepOwnChanges()` runs before `onCommand(…)`, which may refuse or fail.
scenario: the assistant changed the sprite while the user drew; the user saves, and writing fails (a full disk, a read-only file).
The notice with "Load the change" is gone though nothing was saved, against the function's own KDoc ("one refused or failing leaves
it … as they were"). The other version can still be reached by discarding, so nothing is lost for good.
fix: rebase on success, in the same callback as `markSaved`. Test: a refusing `onCommand` leaves `outsideChange`.

## Checked and found solid

- State doesn't leak between types, sprites, or pages: the type editor sits in `key(kind, identity)`, sprites and pages have
  identities that survive a rename, and a half-typed name is committed to the type it was typed for.
- Buffered fields: `SentValues` tells late echoes from outside changes; typed changes merge into one undo step (`isTyped`) for
  Blocks, Properties, parameters, local values, Scene values, and texts. The Kotlin UI, page, and custom Event edits merge by their own keys.
- Blocks list: stable keys, content type, scopes and nesting worked out once per change, and only visible rows composed, so a
  letter in an Event of 300 Blocks recomposes about a screenful. Drags read the pointer only in draw and carry keys, so an edit
  during a drag can't drop onto the wrong Block.
- Actor IDs are made unique as a Scene is parsed, so a badly merged Scene can't crash the Actor list the way UI-EDITORS-1 crashes the map.
- `SceneView.load` applies only what changed, off the main thread, one load at a time; picking uses a grid; a held arrow key is
  one undo step and survives a reload; overlay layouts of Markers are measured once.
- The sprite draft's undo, its guard before leaving, its following of moved files, and its saves marked only on success;
  `PixelImage.with` ignores pixels outside the image, so a sprite resized elsewhere during a stroke can't crash it.
- Page links: only web and mail addresses open, after being shown; project files open outside only for kinds that can't run.
- Code added since a6b8dc72d here (the Solid switch, routine findings and texts) follows the existing patterns. A new Block kind is
  caught by exhaustive `when`s in the parameter editors.

Not read, or only skimmed: `scenes` SceneHandles, SceneHeader, SceneLayersButton, and the menus' action lists; `sprites`
SpriteToolColumn, SpriteToolOptionsBar, and SpriteOnionSkinControls; `screenplay` WritingHints; the small text and icon tables
of `actorTypes`. Nothing is claimed about them.
