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

Findings to turn into plans (`README.md` → Order, step 3). Unverified, as found at `d987efa4c`.

- **E4** MED C: no right-click menus on Scene canvas / SceneActorList.kt:105-131 rows (right-click pans, SceneCanvasGestures:86); add RightClickMenu (Duplicate, Remove, Add first/last, center camera, select all of type; empty: Add Actor here, Select all), RowActionsButton, Ctrl/Cmd-click multi-select in list.
- **E5** MED S(text)/C(rearrange): ui/scenes/SceneEditorPane.kt:325-378 header: 11 icon buttons ungrouped, Delete next to Close, name + scene_outdated don't ellipsize, Reload twice. Group; overflow menu for Reload/Settings/Delete.
- **E6** MED S-C: ui/scenes/SceneCanvas.kt:170-177 no trackpad pinch (LocalTrackpadPinches only in SpriteCanvas), wheel zoom not anchored at pointer, no zoom readout.
- **E9** C: ui/customEvents/CustomEventsEditor.kt:44 fixed width(220.dp), no PanelSplitter, no row menus/animateItem, sender/receiver not clickable, delete doesn't say usage.
- **E12** LOW-MED C: sprite editor cost on large images (SpriteCanvas.kt:67-69, SpriteStrokes.kt:89-95 overlayOf, SpriteEditor.kt:278 frame.colors(), SpriteImages.kt:32).
- **E20** C: SceneInspector.kt:63-66 multi-selection shows only a count; common fields via set_actors_values.
- **T5** MED C: commands EditBlock.kt:48 mergeKey merges every consecutive change to same Block into one undo; merge only typed edits of same field (like SetActorStateValue isTyped / mergePart).
- **T6** MED C: BlockRow.kt:147 row menu only Remove; add Move up/down (MoveBlock + BlockNesting), Duplicate (ReplaceBlocks), later Copy/Paste.
- **T7** MED C: BlockPalette.kt:83-105 no search, 11 icon-only category tabs; filter field across categories + custom Blocks; names as vertical list when wide.
- **T13** LOW-MED C: WorkspaceCenter.kt:282 key(definition.name) (:179 key(selection.path)), BlockTypeEditor.kt:96,105-106 remember(name): rename resets editor state.
- **T17** LOW S(routine)/C(all): renaming differs everywhere; RoutineName.kt:37-42 one-option menu -> click-to-rename.
- **T23** LOW ?: WorkspaceScreen.kt:166 Cmd+Z in focused field may not reach project undo (unverified).

Narrowed by what already landed:

- E5: only the rearrangement of the Scene header is left (group the buttons, an overflow menu for Reload, Settings, and
  Delete, one Reload); long text is cut short already.
- E6: only trackpad pinch zoom on the Scene canvas is left.
- T5: the commands take `isTyped` (`EditBlock.Input`, `EditText.Input`, commit `fdad7cb53`), but the UI never passes
  `false` for a choice made by picking, so two picks in a row in the same field are one undo step. Passing it means
  about 300 `onBlockChange` and `onValueChange` callbacks in 50 files of `ui/actorTypes`, and shared fields such as
  `NumberValueField` mix typing and picking in one callback. The contained alternative: a main-thread marker set around
  `CompactTextField`'s `onValueChange` call (every typed edit goes through it, `BufferedTextField` included) that
  `BlockTypeEditorActions.editBlock` and `editText` read as `isTyped`.
- T17: only making renaming work one way everywhere is left; a routine renames by a click on its name.
- T23 holds: with a text field focused, Cmd+Z never reaches the workspace's history handler, with or without edits in
  the field. Proposed: handle the shortcut in an `onPreviewKeyEvent` at `historyShortcutTarget`, and send it to the
  project's undo when the focused field has no edit of its own that isn't committed. Compose does not expose a field's
  undo state, so either Creator's fields report it, or the project's undo always wins (typed edits are merged commands
  already). A decision (`README.md`).
