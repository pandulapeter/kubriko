<!--
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Sixth review: the editors

Plans for the editors' findings, verified against `main` after `6cf9e992e`. Paths starting with `ui/` are under
`creator/src/main/kotlin/com/pandulapeter/kubrikoCreator/`; other modules are named by their folder under `creator/`
(`ui-components/…`, `commands/…`, `core/…`). Tests of the app are under `creator/src/test/kotlin/…/kubrikoCreator/`.

The plans are independent.

## E12: Keep the sprite editor fast on large images

**Kind:** performance  ·  **Severity:** low
**Challenged:** sound
**Files:** `ui/sprites/SpriteStrokes.kt`, `ui/sprites/SpriteCanvas.kt`, `ui/sprites/SpriteImages.kt`,
`ui/sprites/SpriteEditor.kt`, `core/src/main/kotlin/com/pandulapeter/kubrikoCreator/sprites/pixels/PixelImage.kt`,
tests below

### Problem
While a line, rectangle, or ellipse is dragged, every pointer move rebuilds a whole-image overlay and converts it:

```kotlin
// ui/sprites/SpriteCanvas.kt
val overlay = remember(frame.width, frame.height, state.strokeShape) { overlayOf(frame.width, frame.height, state.strokeShape)?.toImageBitmap() }
// ui/sprites/SpriteStrokes.kt
val overlay = IntArray(width * height)
…
return PixelImage(width, height, overlay)   // the constructor copies the array again
```

`toImageBitmap` then copies the pixels once more (`toIntArray()`) and fills a byte array, so a 2048 × 2048 sprite
allocates about 64 MB per mouse move for a small rectangle. After each stroke, the editor counts the frame's colors in
composition on the main thread, boxing every pixel:

```kotlin
// ui/sprites/SpriteEditor.kt
frameColors = remember(frames.frames.getOrNull(frameIndex)) { frames.frames.getOrNull(frameIndex)?.colors()?.take(MAXIMUM_FRAME_COLORS).orEmpty() },
// core/…/PixelImage.kt
public fun colors(): List<Int> = pixels.filter { it ushr 24 != 0 }.groupingBy { it }.eachCount().entries…
```

### Fix
1. `overlayOf` returns the overlay of the shape's bounding box only (`SpriteOverlay(left, top, bitmap)` or null),
   writing the BGRA bytes straight from the pixel list into a box-sized `ByteArray` and installing them as
   `toImageBitmap` does (share that step as `imageBitmapOf(width, height, bytes)` in `SpriteImages.kt`), with no
   `PixelImage` in between. `SpriteCanvas` draws it at `geometry.positionOf(left, top)` sized by the box times the zoom.
2. `PixelImage.colors()` counts without boxing: copy the opaque pixels into an `IntArray`, sort it, count runs, and
   sort only the distinct colors by count (then by color, as now). Same result order, which `PixelImageTest` pins.
3. `SpriteEditor` reads the frame's colors through `produceState(emptyList(), frame) { value = withContext(Dispatchers.Default) { … } }`,
   so a large frame never stalls a stroke's frame; the palette shows the last colors meanwhile.
4. Leave pencil trails (`drawTrail`, already proportional to the stroke) and the shapes' pixel lists
   (`PixelShapes`, proportional to the shape) as they are.

### Tests
- `SpriteStrokesTest` (new): `theOverlayCoversOnlyTheShapesBounds` (offset and size) and an erased pixel's color.
- `core`: `PixelImageTest.colorsAreOrderedByUseThenByColor` still passes (add it if missing) and
  `colorsLeaveOutSeeThroughOnes`.

## E21: Keep the sprite editor on its sprite when the sprite is renamed, and close it when the sprite is gone

**Kind:** bug  ·  **Severity:** medium
**Challenged:** amended — a draft of a sprite that is gone goes with it and the console says so (`SaveSprite` refuses
a sprite that doesn't exist); the follower remembers the files' paths while the scan lists them, and follows before
the scan knows the new name, so the "can't be read" notice never shows for a rename; the editor's identity is
`SpriteEditorState`'s own.
**Files:** `commands/src/main/kotlin/com/pandulapeter/kubrikoCreator/commands/resources/RenameResource.kt`,
`core/src/main/kotlin/com/pandulapeter/kubrikoCreator/screenplay/MovedFiles.kt` (its KDoc names pages and documents),
`workspace/src/main/kotlin/com/pandulapeter/kubrikoCreator/workspace/SelectionController.kt`, `ui/WorkspaceCenter.kt`,
`ui/sprites/SpriteEditor.kt`, `ui/sprites/SpriteEditorState.kt`, a new `ui/sprites/OpenSpriteFollowing.kt`,
`ui/sprites/CLAUDE.md`, tests below

### Problem
`SelectionController.openSprite(path)` keeps the path in `WorkspaceSelection.Sprite`, and nothing updates it. A page
or document follows its file (`rememberOpenMarkdownText` asks `MovedFiles.whereIs` and calls `onMoved` or `onGone`);
a sprite has no such follower:

```kotlin
// ui/WorkspaceCenter.kt, SpriteContent (path is selection.path)
) = key(path) {
    SpriteEditor(
        path = path,
        file = remember(resources, path) { SpriteFiles.of(resources).files[path] },
```

So renaming the open sprite (the sidebar's Rename, `RenameResource` from the AI, or undoing either) leaves the editor
on the old path: after the resource scan `file` is null, `rememberSpriteFrames` answers `Unreadable`, and the center
reads "… can't be read: it isn't a PNG, JPEG, or WebP image, or it is gone" while the sidebar highlights nothing. A
draft with changes is still held by `SpriteEditorState` (`showSprite` clears it only for another path), unreachable
behind the notice, and the leave guard still asks to save it, to a path that is gone. Deleting the open sprite
(`DeleteResource`, undoing `CreateSprite`) leaves the same notice instead of closing. Sprite folders are virtual, so
only `RenameResource` changes a sprite's path.

### Fix
Several designs are reasonable; this is the one that reuses what pages have:

1. `RenameResource.apply` records the move in `context.movedFiles` by the paths from the project's root it already
   has (`moves`, the `PathMove`s of every `composeResources` folder holding the file), for a `movesOnly` restore too,
   so undo and redo are followed.
2. `SelectionController` gains `followSprite(path: String, newPath: String)`: when `current` is
   `WorkspaceSelection.Sprite(path)`, it sets `openText` to the new one **without** `leaving` (the user isn't leaving
   the sprite, so a draft must not ask), and does nothing otherwise.
3. `rememberOpenSpriteFollowing` (the new file, beside `SpriteEditing`): a `LaunchedEffect(selection, resources)` that,
   while the selected sprite isn't in `SpriteFiles.of(resources).files`, asks `movedFiles.whereIs` for each project path
   the sprite had, and calls `followSprite` when the destination is a sprite the scan knows, or
   `SelectionController.clear()` past the guard when the file is gone from the disk (checked on `Dispatchers.IO`, as
   `rememberOpenMarkdownText` does; a scan that is merely behind must not close the editor). It remembers the project
   paths of the sprite's files while the scan still lists them, which is what it asks `whereIs` with. The effect is
   keyed by `sprites.imagesRevision` too, which `RenameResource` raises at once, and follows as soon as `whereIs` names
   a file that exists, handing the editor that file until the scan lists it, so the "can't be read" notice never
   shows for a rename. A draft with changes of a sprite that is gone goes with it (`SaveSprite` refuses a sprite that
   doesn't exist), and the console says that the unsaved changes to it were dropped, so it isn't silent.
4. The draft follows: `SpriteEditorState.showSprite` gets a sibling `followSprite(newPath)` that only replaces
   `shownSprite`, and `WorkspaceCenter` keys the editor by an identity that a follow keeps (one `SpriteEditorState`
   holds: new when `showSprite` gets another path, kept by `followSprite`, as `MarkdownIdentity` keeps a moved page's)
   instead of `selection.path`, so zoom, pan, the frame shown, and the draft's own undo survive. `SpriteFramesRead`
   reads the new file, whose bytes equal what the draft was read from, so `onRead` raises no `outsideChange`.

### Tests
- `commands`: `RenameResourceTest.aRenamedSpriteIsRecordedAsMoved` and `undoingARenameRecordsTheMoveBack`.
- `workspace`: `SelectionControllerTest.followingASpriteKeepsItShownWithoutAsking` (a leave guard set, never called)
  and `followingASpriteThatIsNotShownChangesNothing`.
- App, offscreen with the shared fakes: rename the open sprite and the editor shows it under its new name with the
  sidebar's row highlighted, the "can't be read" notice never shown while the fake scan is held back; the same with a
  stroke drawn first, and the stroke is still there and Save writes the new path; delete the open sprite and the
  center shows the workspace hint, with a console line when a stroke was drawn first.

## Dropped after verification

- E5's long name and outdated note: cut short with an ellipsis by `735d5a1fb`.
- E6's zoom around the pointer and its readout: done by `58a108809`.
